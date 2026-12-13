package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
enum class DogGender(val label: String) {
    M("Maschio"),
    F("Femmina");

    companion object {
        fun fromString(raw: String?): DogGender =
            entries.firstOrNull { it.name == raw } ?: M
    }
}

@Keep
enum class DogSize(val label: String) {
    S("Piccola (S)"),
    M("Media (M)"),
    L("Grande (L)"),
    XL("Taglia XL");

    companion object {
        fun fromString(raw: String?): DogSize =
            entries.firstOrNull { it.name == raw } ?: M
    }
}

@Keep
@IgnoreExtraProperties
data class Dog(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val breed: String = "",
    val birthYear: Int = 2022,
    val gender: String = DogGender.M.name,
    val size: String = DogSize.M.name,
    val neutered: Boolean = false,
    val microchipNumber: String = "",
    val vaccineExpiryDate: String = "",
    val antiparasiticExpiryDate: String = "",
    val allergies: String = "",
    val pathologies: String = "",
    val behavioralNotes: String = "",
    val healthBookletUrl: String = "",
    val photoUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val genderEnum: DogGender
        get() = DogGender.fromString(gender)

    @get:Exclude
    val sizeEnum: DogSize
        get() = DogSize.fromString(size)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "ownerId" to ownerId,
        "name" to name,
        "breed" to breed,
        "birthYear" to birthYear,
        "gender" to genderEnum.name,
        "size" to sizeEnum.name,
        "neutered" to neutered,
        "microchipNumber" to microchipNumber,
        "vaccineExpiryDate" to vaccineExpiryDate,
        "antiparasiticExpiryDate" to antiparasiticExpiryDate,
        "allergies" to allergies,
        "pathologies" to pathologies,
        "behavioralNotes" to behavioralNotes,
        "healthBookletUrl" to healthBookletUrl,
        "photoUrl" to photoUrl,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name,
        "breed" to breed,
        "birthYear" to birthYear,
        "gender" to genderEnum.name,
        "size" to sizeEnum.name,
        "neutered" to neutered,
        "microchipNumber" to microchipNumber,
        "vaccineExpiryDate" to vaccineExpiryDate,
        "antiparasiticExpiryDate" to antiparasiticExpiryDate,
        "allergies" to allergies,
        "pathologies" to pathologies,
        "behavioralNotes" to behavioralNotes,
        "healthBookletUrl" to healthBookletUrl,
        "photoUrl" to photoUrl,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
