package com.example.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder

object WhatsAppHelper {

    const val BAUHOUSE_WHATSAPP_PHONE = "+393330000000"
    private const val WHATSAPP_DIGITS_ONLY = "393330000000"

    fun buildSupportMessage(
        ownerName: String,
        dogName: String? = null,
        bookingId: String? = null,
        customTopic: String? = null
    ): String {
        val parts = mutableListOf<String>()
        parts += "Ciao BauHouse Ossona! Sono ${ownerName.ifBlank { "un cliente" }}."
        if (!dogName.isNullOrBlank()) {
            parts += "Cane: $dogName."
        }
        if (!bookingId.isNullOrBlank()) {
            parts += "Rif. prenotazione: #$bookingId."
        }
        if (!customTopic.isNullOrBlank()) {
            parts += customTopic
        } else {
            parts += "Avrei bisogno di informazioni."
        }
        return parts.joinToString(" ")
    }

    fun openWhatsAppSupport(
        context: Context,
        ownerName: String,
        dogName: String? = null,
        bookingId: String? = null,
        customTopic: String? = null,
        onError: (String) -> Unit = {}
    ) {
        val message = buildSupportMessage(
            ownerName = ownerName,
            dogName = dogName,
            bookingId = bookingId,
            customTopic = customTopic
        )
        val encodedText = URLEncoder.encode(message, Charsets.UTF_8.name())
        val waUri = Uri.parse("https://wa.me/$WHATSAPP_DIGITS_ONLY?text=$encodedText")
        val activity = context.findHostActivity()

        // Try native WhatsApp app first, then fall back to browser wa.me link
        val appIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
            setPackage("com.whatsapp")
            if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            (activity ?: context).startActivity(appIntent)
            return
        } catch (_: ActivityNotFoundException) {
            // Fall through to WhatsApp Business or web browser
        }

        val businessIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
            setPackage("com.whatsapp.w4b")
            if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            (activity ?: context).startActivity(businessIntent)
            return
        } catch (_: ActivityNotFoundException) {
            // Fall through to web browser
        }

        val browserIntent = Intent(Intent.ACTION_VIEW, waUri).apply {
            if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            (activity ?: context).startActivity(browserIntent)
        } catch (_: ActivityNotFoundException) {
            onError("Nessuna app WhatsApp o browser disponibile per aprire la chat.")
        }
    }

    private tailrec fun Context?.findHostActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findHostActivity()
        else -> null
    }
}
