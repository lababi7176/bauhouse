package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
enum class BookingStatus(val label: String) {
    PENDING("In attesa"),
    CONFIRMED("Confermata"),
    COMPLETED("Completata"),
    CANCELLED("Annullata");

    companion object {
        fun fromString(raw: String?): BookingStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class Booking(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val dogId: String = "",
    val dogName: String = "",
    val dogSize: String = DogSize.M.name,
    val serviceType: String = ServiceType.SINGLE_DAY.name,
    val startDate: String = "",
    val endDate: String = "",
    val status: String = BookingStatus.PENDING.name,
    val paidWithSubscriptionId: String? = null,
    val totalPriceCents: Long = 0L,
    val extraMedication: Boolean = false,
    val notes: String = "",
    val dailyReportNote: String = "",
    val dailyReportPhotoUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val statusEnum: BookingStatus
        get() = BookingStatus.fromString(status)

    @get:Exclude
    val serviceTypeEnum: ServiceType
        get() = ServiceType.fromString(serviceType)

    @get:Exclude
    val dogSizeEnum: DogSize
        get() = DogSize.fromString(dogSize)

    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "userName" to userName,
        "dogId" to dogId,
        "dogName" to dogName,
        "dogSize" to dogSizeEnum.name,
        "serviceType" to serviceTypeEnum.name,
        "startDate" to startDate,
        "endDate" to endDate,
        "status" to BookingStatus.PENDING.name,
        "paidWithSubscriptionId" to paidWithSubscriptionId,
        "totalPriceCents" to totalPriceCents,
        "extraMedication" to extraMedication,
        "notes" to notes,
        "dailyReportNote" to "",
        "dailyReportPhotoUrl" to "",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}
