package com.example.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri

object WhatsAppHelper {

    const val BAUHOUSE_WHATSAPP_PHONE = "+393343679633"
    private const val WHATSAPP_DIGITS_ONLY = "393343679633"

    fun buildSupportMessage(
        ownerName: String,
        dogName: String? = null,
        bookingId: String? = null,
        customTopic: String? = null
    ): String {
        val parts = mutableListOf<String>()
        parts += "Ciao BauHouse Ossona! Sono ${ownerName.ifBlank { "un cliente" }}."
        if (!dogName.isNullOrBlank()) {
            parts += "Il mio cane è $dogName."
        }
        if (!bookingId.isNullOrBlank()) {
            parts += "Prenotazione #$bookingId."
        }
        if (!customTopic.isNullOrBlank()) {
            parts += customTopic
        } else {
            parts += "Vorrei avere informazioni su asilo/pensione."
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
        val activity = context.findHostActivity()

        val nativeUri = Uri.Builder()
            .scheme("whatsapp")
            .authority("send")
            .appendQueryParameter("phone", WHATSAPP_DIGITS_ONLY)
            .appendQueryParameter("text", message)
            .build()

        val appIntent = Intent(Intent.ACTION_VIEW, nativeUri).apply {
            setPackage("com.whatsapp")
            if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            (activity ?: context).startActivity(appIntent)
            return
        } catch (_: ActivityNotFoundException) {
        }

        val businessIntent = Intent(Intent.ACTION_VIEW, nativeUri).apply {
            setPackage("com.whatsapp.w4b")
            if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            (activity ?: context).startActivity(businessIntent)
            return
        } catch (_: ActivityNotFoundException) {
        }

        val webUri = Uri.Builder()
            .scheme("https")
            .authority("api" + ".whatsapp.com")
            .appendPath("send")
            .appendQueryParameter("phone", WHATSAPP_DIGITS_ONLY)
            .appendQueryParameter("text", message)
            .build()

        val browserIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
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


