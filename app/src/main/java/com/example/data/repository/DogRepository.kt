package com.example.data.repository

import android.net.Uri
import com.example.data.model.Dog
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.remote.unwrapFirestoreThrowable
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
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

class DogRepository(
    private val db: FirebaseFirestore,
    private val storage: FirebaseStorage,
    private val auth: FirebaseAuth
) {
    companion object {
        private const val COLLECTION_DOGS = "dogs"
        private val DATE_FORMAT = ThreadLocal.withInitial {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Devi accedere con Google prima di gestire i profili cane.")

    fun observeDogsForOwner(ownerId: String): Flow<List<Dog>> =
        db.collection(COLLECTION_DOGS)
            .whereEqualTo("ownerId", ownerId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Dog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase(Locale.ITALIAN) }
            }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == ownerId) {
                    handleFirestoreError(root, OperationType.LIST, COLLECTION_DOGS)
                }
                throw root
            }

    fun observeAllDogs(): Flow<List<Dog>> =
        db.collection(COLLECTION_DOGS)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Dog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.name.lowercase(Locale.ITALIAN) }
            }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                handleFirestoreError(root, OperationType.LIST, COLLECTION_DOGS)
                throw root
            }

    suspend fun getDogById(dogId: String): Result<Dog?> {
        val path = "$COLLECTION_DOGS/$dogId"
        return try {
            requireUserId()
            require(dogId.isNotBlank()) { "ID cane mancante." }
            val snap = db.collection(COLLECTION_DOGS).document(dogId).get().await()
            val dog = if (snap.exists()) {
                snap.toObject(Dog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(dog)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun saveDog(dog: Dog): Result<String> {
        val isNew = dog.id.isBlank()
        var docPath = if (isNew) COLLECTION_DOGS else "$COLLECTION_DOGS/${dog.id}"
        return try {
            val uid = requireUserId()
            val cleanName = dog.name.trim()
            require(cleanName.length in 1..80) { "Il nome del cane è obbligatorio (max 80 caratteri)." }
            require(dog.birthYear in 1995..2035) { "Anno di nascita non valido." }

            val sanitizedDog = dog.copy(
                ownerId = if (isNew) uid else dog.ownerId.ifBlank { uid },
                name = cleanName,
                breed = dog.breed.trim().take(80),
                microchipNumber = dog.microchipNumber.trim().take(40),
                vaccineExpiryDate = dog.vaccineExpiryDate.trim().take(20),
                antiparasiticExpiryDate = dog.antiparasiticExpiryDate.trim().take(20),
                allergies = dog.allergies.trim().take(500),
                pathologies = dog.pathologies.trim().take(500),
                behavioralNotes = dog.behavioralNotes.trim().take(1000)
            )

            if (isNew) {
                val docRef = db.collection(COLLECTION_DOGS).document()
                docPath = docRef.path
                docRef.set(sanitizedDog.toCreateMap()).await()
                Result.success(docRef.id)
            } else {
                val docRef = db.collection(COLLECTION_DOGS).document(dog.id)
                docPath = docRef.path
                docRef.update(sanitizedDog.toUpdateMap()).await()
                Result.success(dog.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteDog(dogId: String): Result<Unit> {
        val path = "$COLLECTION_DOGS/$dogId"
        return try {
            requireUserId()
            require(dogId.isNotBlank()) { "ID cane non valido." }
            db.collection(COLLECTION_DOGS).document(dogId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun uploadHealthBooklet(
        dogId: String,
        fileUri: Uri,
        mimeType: String?
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val safeDogId = dogId.ifBlank { "draft_${System.currentTimeMillis()}" }
            val resolvedMime = when {
                mimeType == "application/pdf" -> "application/pdf"
                mimeType?.startsWith("image/") == true -> mimeType
                else -> "image/jpeg"
            }
            val ext = if (resolvedMime == "application/pdf") "pdf" else "jpg"
            val ref = storage.reference
                .child("dogs/$uid/$safeDogId/health_booklet_${System.currentTimeMillis()}.$ext")
            val metadata = StorageMetadata.Builder()
                .setContentType(resolvedMime)
                .build()
            ref.putFile(fileUri, metadata).await()
            val url = ref.downloadUrl.await().toString()
            Result.success(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadDogPhoto(
        dogId: String,
        imageUri: Uri,
        mimeType: String?
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val safeDogId = dogId.ifBlank { "draft_${System.currentTimeMillis()}" }
            val resolvedMime = if (mimeType?.startsWith("image/") == true) mimeType else "image/jpeg"
            val ref = storage.reference
                .child("dogs/$uid/$safeDogId/profile_${System.currentTimeMillis()}.jpg")
            val metadata = StorageMetadata.Builder()
                .setContentType(resolvedMime)
                .build()
            ref.putFile(imageUri, metadata).await()
            val url = ref.downloadUrl.await().toString()
            Result.success(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun isVaccineExpired(vaccineExpiryDate: String): Boolean {
        if (vaccineExpiryDate.isBlank()) return false
        return try {
            val parsed = DATE_FORMAT.get()?.parse(vaccineExpiryDate.trim()) ?: return false
            val todayCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            parsed.before(todayCal.time)
        } catch (_: Exception) {
            false
        }
    }

    fun isVaccineExpiringSoon(vaccineExpiryDate: String, withinDays: Int = 30): Boolean {
        if (vaccineExpiryDate.isBlank()) return false
        return try {
            val parsed = DATE_FORMAT.get()?.parse(vaccineExpiryDate.trim()) ?: return false
            val todayCal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val limitCal = (todayCal.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, withinDays)
            }
            !parsed.before(todayCal.time) && !parsed.after(limitCal.time)
        } catch (_: Exception) {
            false
        }
    }
}
