package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class DailyCapacity(
    val dateString: String = "",
    val maxDaycareSpots: Int = 15,
    val bookedDaycareSpots: Int = 0,
    val maxBoardingSpots: Int = 8,
    val bookedBoardingSpots: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val availableDaycareSpots: Int
        get() = (maxDaycareSpots - bookedDaycareSpots).coerceAtLeast(0)

    @get:Exclude
    val availableBoardingSpots: Int
        get() = (maxBoardingSpots - bookedBoardingSpots).coerceAtLeast(0)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "dateString" to dateString,
        "maxDaycareSpots" to maxDaycareSpots,
        "bookedDaycareSpots" to bookedDaycareSpots,
        "maxBoardingSpots" to maxBoardingSpots,
        "bookedBoardingSpots" to bookedBoardingSpots,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "maxDaycareSpots" to maxDaycareSpots,
        "bookedDaycareSpots" to bookedDaycareSpots,
        "maxBoardingSpots" to maxBoardingSpots,
        "bookedBoardingSpots" to bookedBoardingSpots,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
