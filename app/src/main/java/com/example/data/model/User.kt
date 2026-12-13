package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
enum class UserRole {
    CLIENT,
    ADMIN;

    companion object {
        fun fromString(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: CLIENT
    }
}

@Keep
@IgnoreExtraProperties
data class User(
    val uid: String = "",
    val email: String = "",
    val fullName: String = "",
    val phone: String = "",
    val role: String = UserRole.CLIENT.name,
    val emergencyContact: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val roleEnum: UserRole
        get() = UserRole.fromString(role)

    @get:Exclude
    val isAdmin: Boolean
        get() = roleEnum == UserRole.ADMIN

    fun toCreateMap(): Map<String, Any> = mapOf(
        "uid" to uid,
        "email" to email,
        "fullName" to fullName,
        "phone" to phone,
        "role" to UserRole.CLIENT.name,
        "emergencyContact" to emergencyContact,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toProfileUpdateMap(
        email: String = this.email,
        fullName: String = this.fullName,
        phone: String = this.phone,
        emergencyContact: String = this.emergencyContact
    ): Map<String, Any> = mapOf(
        "email" to email,
        "fullName" to fullName,
        "phone" to phone,
        "emergencyContact" to emergencyContact,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
