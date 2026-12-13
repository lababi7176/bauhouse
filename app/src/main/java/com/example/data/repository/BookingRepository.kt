package com.example.data.repository

import android.net.Uri
import com.example.data.model.BauHousePricingDefaults
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.DailyCapacity
import com.example.data.model.DogSize
import com.example.data.model.ServicePlan
import com.example.data.model.ServiceType
import com.example.data.model.UserSubscription
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.remote.unwrapFirestoreThrowable
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class BookingRepository(
    private val db: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val auth: FirebaseAuth
) {
    companion object {
        private const val COLLECTION_BOOKINGS = "bookings"
        private const val COLLECTION_CAPACITY = "daily_capacity"
        private const val COLLECTION_SUBSCRIPTIONS = "user_subscriptions"
        const val DEFAULT_MAX_DAYCARE_SPOTS = 15
        const val DEFAULT_MAX_BOARDING_SPOTS = 8

        private val DATE_FORMAT = ThreadLocal.withInitial {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Utente non autenticato.")

    fun observeClientBookings(userId: String): Flow<List<Booking>> =
        db.collection(COLLECTION_BOOKINGS)
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.startDate }
            }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(root, OperationType.LIST, COLLECTION_BOOKINGS)
                }
                throw root
            }

    fun observeAllBookings(): Flow<List<Booking>> =
        db.collection(COLLECTION_BOOKINGS)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.startDate }
            }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                handleFirestoreError(root, OperationType.LIST, COLLECTION_BOOKINGS)
                throw root
            }

    fun observeBookingById(bookingId: String): Flow<Booking?> =
        db.collection(COLLECTION_BOOKINGS).document(bookingId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(Booking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                handleFirestoreError(root, OperationType.GET, "$COLLECTION_BOOKINGS/$bookingId")
                throw root
            }

    fun observeCapacityRange(startDate: String, endDate: String): Flow<Map<String, DailyCapacity>> =
        db.collection(COLLECTION_CAPACITY)
            .whereGreaterThanOrEqualTo("dateString", startDate)
            .whereLessThanOrEqualTo("dateString", endDate)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(DailyCapacity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .associateBy { it.dateString }
            }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                handleFirestoreError(root, OperationType.LIST, COLLECTION_CAPACITY)
                throw root
            }

    fun observeDailyCapacity(dateString: String): Flow<DailyCapacity> =
        db.collection(COLLECTION_CAPACITY).document(dateString)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(DailyCapacity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: DailyCapacity(dateString = dateString)
                } else {
                    DailyCapacity(
                        dateString = dateString,
                        maxDaycareSpots = DEFAULT_MAX_DAYCARE_SPOTS,
                        bookedDaycareSpots = 0,
                        maxBoardingSpots = DEFAULT_MAX_BOARDING_SPOTS,
                        bookedBoardingSpots = 0
                    )
                }
            }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                handleFirestoreError(root, OperationType.GET, "$COLLECTION_CAPACITY/$dateString")
                throw root
            }

    suspend fun saveDailyCapacity(capacity: DailyCapacity): Result<Unit> {
        val path = "$COLLECTION_CAPACITY/${capacity.dateString}"
        return try {
            requireUserId()
            require(capacity.dateString.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
                "Formato data non valido (YYYY-MM-DD)."
            }
            require(capacity.maxDaycareSpots in 0..500 && capacity.maxBoardingSpots in 0..500) {
                "Capienza fuori dai limiti consentiti."
            }
            val ref = db.collection(COLLECTION_CAPACITY).document(capacity.dateString)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(capacity.toUpdateMap()).await()
            } else {
                ref.set(capacity.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Crea una prenotazione in transazione atomica Firestore:
     * 1. Legge tutte le DailyCapacity nel range richiesto e l'eventuale UserSubscription.
     * 2. Verifica disponibilità e crediti residui.
     * 3. Incrementa bookedDaycareSpots o bookedBoardingSpots, scala 1 credito dall'abbonamento se usato,
     *    e crea il documento Booking.
     */
    suspend fun createBookingWithTransaction(
        booking: Booking,
        subscriptionId: String?
    ): Result<String> {
        return try {
            val uid = requireUserId()
            require(booking.dogId.isNotBlank()) { "Seleziona un cane per la prenotazione." }
            val dates = enumerateDatesForBooking(
                startDate = booking.startDate,
                endDate = booking.endDate,
                isBoarding = booking.serviceTypeEnum == ServiceType.BOARDING
            )
            require(dates.isNotEmpty()) { "Intervallo date non valido." }

            val isBoarding = booking.serviceTypeEnum == ServiceType.BOARDING

            val bookingId = db.runTransaction { transaction ->
                // --- FASE 1: TUTTE LE LETTURE PRIMA DELLE SCRITTURE ---
                val capacityReads = dates.map { dateStr ->
                    val capRef = db.collection(COLLECTION_CAPACITY).document(dateStr)
                    Triple(dateStr, capRef, transaction.get(capRef))
                }

                val subRef = subscriptionId?.takeIf { it.isNotBlank() }?.let {
                    db.collection(COLLECTION_SUBSCRIPTIONS).document(it)
                }
                val subSnap = subRef?.let { transaction.get(it) }

                // --- FASE 2: VALIDAZIONI ---
                val capacityUpdates = capacityReads.map { (dateStr, capRef, capSnap) ->
                    val current = if (capSnap.exists()) {
                        capSnap.toObject(DailyCapacity::class.java)
                            ?: DailyCapacity(dateString = dateStr)
                    } else {
                        DailyCapacity(
                            dateString = dateStr,
                            maxDaycareSpots = DEFAULT_MAX_DAYCARE_SPOTS,
                            bookedDaycareSpots = 0,
                            maxBoardingSpots = DEFAULT_MAX_BOARDING_SPOTS,
                            bookedBoardingSpots = 0
                        )
                    }

                    if (isBoarding) {
                        if (current.bookedBoardingSpots + 1 > current.maxBoardingSpots) {
                            throw IllegalStateException("Posti pensione esauriti per il $dateStr.")
                        }
                    } else {
                        if (current.bookedDaycareSpots + 1 > current.maxDaycareSpots) {
                            throw IllegalStateException("Posti asilo esauriti per il $dateStr.")
                        }
                    }
                    Triple(capRef, capSnap.exists(), current)
                }

                var currentSubCredits = 0
                if (subSnap != null) {
                    if (!subSnap.exists()) {
                        throw IllegalStateException("Abbonamento selezionato non trovato.")
                    }
                    val sub = subSnap.toObject(UserSubscription::class.java)
                        ?: throw IllegalStateException("Abbonamento non valido.")
                    if (sub.userId != uid) {
                        throw IllegalStateException("Abbonamento non associato all'utente.")
                    }
                    if (!sub.active || sub.remainingCredits < 1) {
                        throw IllegalStateException("Abbonamento esaurito o non attivo.")
                    }
                    currentSubCredits = sub.remainingCredits
                }

                // --- FASE 3: TUTTE LE SCRITTURE ---
                capacityUpdates.forEach { (capRef, exists, current) ->
                    if (!exists) {
                        val initial = if (isBoarding) {
                            current.copy(bookedBoardingSpots = 1)
                        } else {
                            current.copy(bookedDaycareSpots = 1)
                        }
                        transaction.set(capRef, initial.toCreateMap())
                    } else {
                        val updateFields = if (isBoarding) {
                            mapOf(
                                "bookedBoardingSpots" to (current.bookedBoardingSpots + 1),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        } else {
                            mapOf(
                                "bookedDaycareSpots" to (current.bookedDaycareSpots + 1),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        }
                        transaction.update(capRef, updateFields)
                    }
                }

                if (subRef != null) {
                    val remaining = currentSubCredits - 1
                    transaction.update(
                        subRef,
                        mapOf(
                            "remainingCredits" to remaining,
                            "active" to (remaining > 0),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                val newBookingRef = db.collection(COLLECTION_BOOKINGS).document()
                val cleanBooking = booking.copy(
                    userId = uid,
                    status = BookingStatus.PENDING.name,
                    paidWithSubscriptionId = subscriptionId?.takeIf { it.isNotBlank() }
                )
                transaction.set(newBookingRef, cleanBooking.toCreateMap())
                newBookingRef.id
            }.await()

            Result.success(bookingId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, COLLECTION_BOOKINGS)
            Result.failure(e)
        }
    }

    suspend fun confirmBooking(bookingId: String): Result<Unit> {
        val path = "$COLLECTION_BOOKINGS/$bookingId"
        return try {
            requireUserId()
            db.collection(COLLECTION_BOOKINGS).document(bookingId)
                .update(
                    mapOf(
                        "status" to BookingStatus.CONFIRMED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelPendingBookingAsClient(bookingId: String): Result<Unit> {
        val path = "$COLLECTION_BOOKINGS/$bookingId"
        return try {
            requireUserId()
            db.collection(COLLECTION_BOOKINGS).document(bookingId)
                .update(
                    mapOf(
                        "status" to BookingStatus.CANCELLED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Annullamento lato ADMIN con transazione atomica:
     * libera i posti occupati su DailyCapacity e restituisce 1 credito all'abbonamento se usato.
     */
    suspend fun cancelBookingAsAdmin(booking: Booking): Result<Unit> {
        val path = "$COLLECTION_BOOKINGS/${booking.id}"
        return try {
            requireUserId()
            val isBoarding = booking.serviceTypeEnum == ServiceType.BOARDING
            val dates = enumerateDatesForBooking(booking.startDate, booking.endDate, isBoarding)

            db.runTransaction { transaction ->
                val bookingRef = db.collection(COLLECTION_BOOKINGS).document(booking.id)
                val capSnaps = dates.map { dateStr ->
                    val capRef = db.collection(COLLECTION_CAPACITY).document(dateStr)
                    capRef to transaction.get(capRef)
                }
                val subRef = booking.paidWithSubscriptionId?.takeIf { it.isNotBlank() }?.let {
                    db.collection(COLLECTION_SUBSCRIPTIONS).document(it)
                }
                val subSnap = subRef?.let { transaction.get(it) }

                capSnaps.forEach { (capRef, snap) ->
                    if (snap.exists()) {
                        val current = snap.toObject(DailyCapacity::class.java)
                        if (current != null) {
                            val fields = if (isBoarding) {
                                mapOf(
                                    "bookedBoardingSpots" to (current.bookedBoardingSpots - 1).coerceAtLeast(0),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            } else {
                                mapOf(
                                    "bookedDaycareSpots" to (current.bookedDaycareSpots - 1).coerceAtLeast(0),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            }
                            transaction.update(capRef, fields)
                        }
                    }
                }

                if (subRef != null && subSnap != null && subSnap.exists()) {
                    val sub = subSnap.toObject(UserSubscription::class.java)
                    if (sub != null) {
                        transaction.update(
                            subRef,
                            mapOf(
                                "remainingCredits" to (sub.remainingCredits + 1),
                                "active" to true,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                transaction.update(
                    bookingRef,
                    mapOf(
                        "status" to BookingStatus.CANCELLED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitDailyReport(
        booking: Booking,
        reportNote: String,
        photoUri: Uri?,
        mimeType: String?
    ): Result<Unit> {
        val path = "$COLLECTION_BOOKINGS/${booking.id}"
        return try {
            requireUserId()
            val cleanNote = reportNote.trim().take(1500)
            require(cleanNote.isNotBlank() || photoUri != null) {
                "Inserisci una nota o allega una foto del diario giornaliero."
            }

            var uploadedUrl = booking.dailyReportPhotoUrl
            if (photoUri != null) {
                val resolvedMime = if (mimeType?.startsWith("image/") == true) mimeType else "image/jpeg"
                val ref = storage.reference
                    .child("daily_reports/${booking.id}/report_${System.currentTimeMillis()}.jpg")
                val metadata = StorageMetadata.Builder()
                    .setContentType(resolvedMime)
                    .setCustomMetadata("ownerId", booking.userId)
                    .build()
                ref.putFile(photoUri, metadata).await()
                uploadedUrl = ref.downloadUrl.await().toString()
            }

            db.collection(COLLECTION_BOOKINGS).document(booking.id)
                .update(
                    mapOf(
                        "status" to BookingStatus.COMPLETED.name,
                        "dailyReportNote" to cleanNote,
                        "dailyReportPhotoUrl" to uploadedUrl,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun calculateTotalPriceCents(
        serviceType: ServiceType,
        dogSize: DogSize,
        startDate: String,
        endDate: String,
        extraMedication: Boolean,
        useSubscription: Boolean,
        catalog: List<ServicePlan>
    ): Long {
        val units = enumerateDatesForBooking(
            startDate = startDate,
            endDate = endDate,
            isBoarding = serviceType == ServiceType.BOARDING
        ).size.coerceAtLeast(1)

        val extraPlanPrice = catalog.firstOrNull { it.id == "extra_medication" }?.priceCents
            ?: BauHousePricingDefaults.EXTRA_MEDICATION_CENTS
        val extraTotal = if (extraMedication) extraPlanPrice * units else 0L

        if (useSubscription && (serviceType == ServiceType.SINGLE_DAY || serviceType == ServiceType.HALF_DAY)) {
            return extraTotal
        }

        val matchingPlan = catalog.firstOrNull { it.typeEnum == serviceType && it.creditsIncluded <= 1 }
        val basePrice = when (serviceType) {
            ServiceType.HALF_DAY -> matchingPlan?.priceCents ?: BauHousePricingDefaults.HALF_DAY_PRICE_CENTS
            ServiceType.SINGLE_DAY -> matchingPlan?.priceCents ?: BauHousePricingDefaults.FULL_DAY_PRICE_CENTS
            ServiceType.BOARDING -> matchingPlan?.priceCents ?: BauHousePricingDefaults.BOARDING_PRICE_CENTS
            ServiceType.SUBSCRIPTION -> 0L
        }
        val xlSurcharge = if (serviceType == ServiceType.BOARDING && dogSize == DogSize.XL) {
            matchingPlan?.xlSurchargeCents ?: BauHousePricingDefaults.BOARDING_XL_SURCHARGE_CENTS
        } else 0L

        return ((basePrice + xlSurcharge) * units) + extraTotal
    }

    fun enumerateDatesForBooking(
        startDate: String,
        endDate: String,
        isBoarding: Boolean
    ): List<String> {
        val fmt = DATE_FORMAT.get() ?: return listOf(startDate)
        return try {
            val start = fmt.parse(startDate) ?: return emptyList()
            val end = fmt.parse(endDate.ifBlank { startDate }) ?: start
            if (end.before(start)) return emptyList()

            val result = mutableListOf<String>()
            val cal = Calendar.getInstance().apply { time = start }
            val endCal = Calendar.getInstance().apply { time = end }

            if (isBoarding && startDate != endDate) {
                // In pensione, se check-in != check-out, conta ogni notte [startDate .. endDate)
                while (cal.before(endCal) && result.size < 60) {
                    result += fmt.format(cal.time)
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
            } else {
                while (!cal.after(endCal) && result.size < 60) {
                    result += fmt.format(cal.time)
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            if (result.isEmpty()) listOf(startDate) else result
        } catch (_: Exception) {
            listOf(startDate)
        }
    }
}
