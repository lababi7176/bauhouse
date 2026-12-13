package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
enum class ServiceType(val label: String) {
    HALF_DAY("Asilo Mezza Giornata (4h)"),
    SINGLE_DAY("Asilo Giornata Intera (08:00-19:00)"),
    BOARDING("Pensione Notturna (24h)"),
    SUBSCRIPTION("Abbonamento / Carnet Asilo");

    companion object {
        fun fromString(raw: String?): ServiceType =
            entries.firstOrNull { it.name == raw } ?: SINGLE_DAY
    }
}

object BauHousePricingDefaults {
    const val HALF_DAY_PRICE_CENTS = 1800L
    const val FULL_DAY_PRICE_CENTS = 2500L
    const val BOARDING_PRICE_CENTS = 3000L
    const val BOARDING_XL_SURCHARGE_CENTS = 500L
    const val WEEKLY_SUB_5_PRICE_CENTS = 11000L
    const val CARNET_10_PRICE_CENTS = 22000L
    const val MONTHLY_SUB_20_PRICE_CENTS = 38000L
    const val EXTRA_MEDICATION_CENTS = 500L

    fun defaultCatalog(): List<ServicePlan> = listOf(
        ServicePlan(
            id = "half_day_4h",
            title = "Asilo Mezza Giornata (4h)",
            description = "Permanenza di 4 ore con gioco controllato, socializzazione e riposo.",
            type = ServiceType.HALF_DAY.name,
            creditsIncluded = 1,
            validityDays = 1,
            priceCents = HALF_DAY_PRICE_CENTS,
            xlSurchargeCents = 0L,
            active = true
        ),
        ServicePlan(
            id = "full_day",
            title = "Asilo Giornata Intera (08:00-19:00)",
            description = "Giornata completa in struttura con attività educative, area verde e relax.",
            type = ServiceType.SINGLE_DAY.name,
            creditsIncluded = 1,
            validityDays = 1,
            priceCents = FULL_DAY_PRICE_CENTS,
            xlSurchargeCents = 0L,
            active = true
        ),
        ServicePlan(
            id = "boarding_24h",
            title = "Pensione Notturna (24h)",
            description = "Soggiorno di 24 ore in box riscaldato/climatizzato con uscite quotidiane. Supplemento taglia XL: +5,00 €.",
            type = ServiceType.BOARDING.name,
            creditsIncluded = 1,
            validityDays = 1,
            priceCents = BOARDING_PRICE_CENTS,
            xlSurchargeCents = BOARDING_XL_SURCHARGE_CENTS,
            active = true
        ),
        ServicePlan(
            id = "sub_weekly_5",
            title = "Abbonamento Settimanale (5 ingressi)",
            description = "5 ingressi asilo giornata intera validi nella settimana.",
            type = ServiceType.SUBSCRIPTION.name,
            creditsIncluded = 5,
            validityDays = 14,
            priceCents = WEEKLY_SUB_5_PRICE_CENTS,
            xlSurchargeCents = 0L,
            active = true
        ),
        ServicePlan(
            id = "carnet_10",
            title = "Carnet 10 Ingressi Asilo",
            description = "Pacchetto flessibile da 10 ingressi asilo valido 90 giorni.",
            type = ServiceType.SUBSCRIPTION.name,
            creditsIncluded = 10,
            validityDays = 90,
            priceCents = CARNET_10_PRICE_CENTS,
            xlSurchargeCents = 0L,
            active = true
        ),
        ServicePlan(
            id = "sub_monthly_20",
            title = "Abbonamento Mensile (20 ingressi)",
            description = "20 ingressi asilo giornata intera con validità 30 giorni.",
            type = ServiceType.SUBSCRIPTION.name,
            creditsIncluded = 20,
            validityDays = 30,
            priceCents = MONTHLY_SUB_20_PRICE_CENTS,
            xlSurchargeCents = 0L,
            active = true
        ),
        ServicePlan(
            id = "extra_medication",
            title = "Extra Somministrazione Farmaci / Dieta Speciale",
            description = "Supplemento giornaliero per somministrazione farmaci o preparazione dieta speciale.",
            type = ServiceType.SINGLE_DAY.name,
            creditsIncluded = 0,
            validityDays = 1,
            priceCents = EXTRA_MEDICATION_CENTS,
            xlSurchargeCents = 0L,
            active = true
        )
    )
}

@Keep
@IgnoreExtraProperties
data class ServicePlan(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val type: String = ServiceType.SINGLE_DAY.name,
    val creditsIncluded: Int = 1,
    val validityDays: Int = 1,
    val priceCents: Long = 0L,
    val xlSurchargeCents: Long = 0L,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val typeEnum: ServiceType
        get() = ServiceType.fromString(type)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "title" to title,
        "description" to description,
        "type" to typeEnum.name,
        "creditsIncluded" to creditsIncluded,
        "validityDays" to validityDays,
        "priceCents" to priceCents,
        "xlSurchargeCents" to xlSurchargeCents,
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "title" to title,
        "description" to description,
        "type" to typeEnum.name,
        "creditsIncluded" to creditsIncluded,
        "validityDays" to validityDays,
        "priceCents" to priceCents,
        "xlSurchargeCents" to xlSurchargeCents,
        "active" to active,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
