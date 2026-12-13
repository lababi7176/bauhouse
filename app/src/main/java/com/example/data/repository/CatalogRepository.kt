package com.example.data.repository

import com.example.data.model.BauHousePricingDefaults
import com.example.data.model.ServicePlan
import com.example.data.model.UserSubscription
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.remote.unwrapFirestoreThrowable
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class CatalogRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    companion object {
        private const val COLLECTION_PLANS = "services_and_plans"
        private const val COLLECTION_SUBSCRIPTIONS = "user_subscriptions"
        private val DATE_FORMAT = ThreadLocal.withInitial {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Utente non autenticato.")

    fun observeServicePlans(activeOnly: Boolean = true): Flow<List<ServicePlan>> =
        db.collection(COLLECTION_PLANS)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ServicePlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { !activeOnly || it.active }
                    .sortedBy { it.priceCents }
            }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                handleFirestoreError(root, OperationType.LIST, COLLECTION_PLANS)
                throw root
            }

    suspend fun initializeDefaultCatalogIfEmpty(): Result<Boolean> {
        return try {
            requireUserId()
            val existing = db.collection(COLLECTION_PLANS).limit(1).get().await()
            if (!existing.isEmpty) {
                return Result.success(false)
            }
            val batch = db.batch()
            BauHousePricingDefaults.defaultCatalog().forEach { plan ->
                val ref = db.collection(COLLECTION_PLANS).document(plan.id)
                batch.set(ref, plan.toCreateMap())
            }
            batch.commit().await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, COLLECTION_PLANS)
            Result.failure(e)
        }
    }

    suspend fun saveServicePlan(plan: ServicePlan): Result<Unit> {
        val isNew = plan.id.isBlank()
        var docPath = if (isNew) COLLECTION_PLANS else "$COLLECTION_PLANS/${plan.id}"
        return try {
            requireUserId()
            require(plan.title.trim().length in 1..120) { "Il titolo del servizio è obbligatorio." }
            require(plan.priceCents >= 0L) { "Il prezzo non può essere negativo." }
            require(plan.xlSurchargeCents >= 0L) { "Il supplemento XL non può essere negativo." }

            val sanitized = plan.copy(
                title = plan.title.trim().take(120),
                description = plan.description.trim().take(500)
            )
            if (isNew) {
                val ref = db.collection(COLLECTION_PLANS).document()
                docPath = ref.path
                ref.set(sanitized.toCreateMap()).await()
            } else {
                val ref = db.collection(COLLECTION_PLANS).document(plan.id)
                docPath = ref.path
                ref.update(sanitized.toUpdateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePlanActive(planId: String, active: Boolean): Result<Unit> {
        val path = "$COLLECTION_PLANS/$planId"
        return try {
            requireUserId()
            require(planId.isNotBlank()) { "ID piano mancante." }
            db.collection(COLLECTION_PLANS).document(planId)
                .update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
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

    fun observeUserSubscriptions(userId: String): Flow<List<UserSubscription>> =
        db.collection(COLLECTION_SUBSCRIPTIONS)
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserSubscription::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.active }
            }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(root, OperationType.LIST, COLLECTION_SUBSCRIPTIONS)
                }
                throw root
            }

    suspend fun purchaseSubscription(plan: ServicePlan): Result<String> {
        var docPath = COLLECTION_SUBSCRIPTIONS
        return try {
            val uid = requireUserId()
            require(plan.id.isNotBlank()) { "Piano non valido." }
            require(plan.creditsIncluded > 0) { "Questo piano non include ingressi scalabili." }

            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, plan.validityDays.coerceAtLeast(1))
            }
            val expiryString = DATE_FORMAT.get()?.format(cal.time) ?: ""
            val subscription = UserSubscription(
                userId = uid,
                planId = plan.id,
                planTitle = plan.title,
                remainingCredits = plan.creditsIncluded,
                expiryDate = expiryString,
                active = true
            )
            val docRef = db.collection(COLLECTION_SUBSCRIPTIONS).document()
            docPath = docRef.path
            docRef.set(subscription.toCreateMap()).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
