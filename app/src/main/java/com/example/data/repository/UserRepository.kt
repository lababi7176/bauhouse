package com.example.data.repository

import com.example.data.model.User
import com.example.data.model.UserRole
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.remote.unwrapFirestoreThrowable
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    companion object {
        private const val COLLECTION_USERS = "users"
        private const val COLLECTION_ADMINS = "admins"
        const val BOOTSTRAP_ADMIN_EMAIL = "lababi7176@gmail.com"
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Utente non autenticato con Google.")

    fun observeUser(uid: String): Flow<User?> = flow {
        require(uid.isNotBlank()) { "UID non valido" }
        val docRef = db.collection(COLLECTION_USERS).document(uid)
        docRef.snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(User::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(root, OperationType.GET, docRef.path)
                }
                throw root
            }
            .collect { emit(it) }
    }

    fun observeAllUsers(): Flow<List<User>> =
        db.collection(COLLECTION_USERS)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(User::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                handleFirestoreError(root, OperationType.LIST, COLLECTION_USERS)
                throw root
            }

    private suspend fun resolveUserEmail(firebaseUser: FirebaseUser): String {
        val directEmail = firebaseUser.email?.trim().orEmpty()
        if (directEmail.isNotBlank()) return directEmail

        val providerEmail = firebaseUser.providerData
            .firstNotNullOfOrNull { info -> info.email?.trim()?.takeIf { it.isNotBlank() } }
        if (!providerEmail.isNullOrBlank()) return providerEmail

        return try {
            val claims = firebaseUser.getIdToken(false).await().claims
            (claims["email"] as? String)?.trim().orEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        }
    }

    suspend fun checkIsAdminAccount(firebaseUser: FirebaseUser): Boolean {
        val resolvedEmail = resolveUserEmail(firebaseUser)
        val tokenEmailVerified = try {
            val claims = firebaseUser.getIdToken(false).await().claims
            (claims["email_verified"] as? Boolean) == true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        val isVerified = firebaseUser.isEmailVerified || tokenEmailVerified
        if (isVerified && resolvedEmail.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)) {
            return true
        }
        if (resolvedEmail.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)) {
            try {
                firebaseUser.reload().await()
                if (firebaseUser.isEmailVerified) return true
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Proceed to check /admins/{uid}
            }
        }
        return try {
            val adminSnap = db.collection(COLLECTION_ADMINS).document(firebaseUser.uid).get().await()
            adminSnap.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    suspend fun ensureClientProfile(firebaseUser: FirebaseUser): Result<User> {
        val path = "$COLLECTION_USERS/${firebaseUser.uid}"
        return try {
            val resolvedEmail = resolveUserEmail(firebaseUser)
            val docRef = db.collection(COLLECTION_USERS).document(firebaseUser.uid)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val existing = snapshot.toObject(
                    User::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: User(uid = firebaseUser.uid)
                val hydrated = if (existing.email.isBlank() && resolvedEmail.isNotBlank()) {
                    existing.copy(email = resolvedEmail)
                } else {
                    existing
                }
                Result.success(hydrated)
            } else {
                val displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
                    ?: resolvedEmail.substringBefore('@').takeIf { it.isNotBlank() }
                    ?: "Cliente BauHouse"
                val newUser = User(
                    uid = firebaseUser.uid,
                    email = resolvedEmail,
                    fullName = displayName,
                    phone = firebaseUser.phoneNumber.orEmpty(),
                    role = UserRole.CLIENT.name,
                    emergencyContact = ""
                )
                docRef.set(newUser.toCreateMap()).await()
                Result.success(newUser)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        fullName: String,
        phone: String,
        emergencyContact: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "$COLLECTION_USERS/${uid ?: "unauthenticated"}"
        return try {
            val currentUid = requireUserId()
            val trimmedName = fullName.trim()
            require(trimmedName.length in 1..100) { "Inserisci nome e cognome validi (max 100 caratteri)." }
            require(phone.trim().length <= 30) { "Numero di telefono troppo lungo." }
            require(emergencyContact.trim().length <= 150) { "Contatto di emergenza troppo lungo." }

            val email = auth.currentUser?.email.orEmpty().ifBlank { "cliente@bauhouseossona.it" }
            db.collection(COLLECTION_USERS).document(currentUid)
                .update(
                    mapOf(
                        "email" to email,
                        "fullName" to trimmedName,
                        "phone" to phone.trim(),
                        "emergencyContact" to emergencyContact.trim(),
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

    suspend fun updateUserRole(targetUid: String, role: UserRole): Result<Unit> {
        val path = "$COLLECTION_USERS/$targetUid"
        return try {
            requireUserId()
            require(targetUid.isNotBlank()) { "UID utente non valido." }
            db.collection(COLLECTION_USERS).document(targetUid)
                .update(
                    mapOf(
                        "role" to role.name,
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
}
