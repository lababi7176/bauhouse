package com.example.ui.components

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object UiFormatters {

    private val isoFormat = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    }
    private val italianFormat = ThreadLocal.withInitial {
        SimpleDateFormat("dd/MM/yyyy", Locale.ITALIAN)
    }
    private val euroCurrencyFormat = NumberFormat.getCurrencyInstance(Locale.ITALY)

    fun formatCentsToEuro(cents: Long): String {
        return euroCurrencyFormat.format(cents / 100.0)
    }

    fun formatDateItalian(isoDate: String): String {
        if (isoDate.isBlank()) return "-"
        return try {
            val parsed = isoFormat.get()?.parse(isoDate.trim()) ?: return isoDate
            italianFormat.get()?.format(parsed) ?: isoDate
        } catch (_: Exception) {
            isoDate
        }
    }

    fun todayIsoString(): String {
        return isoFormat.get()?.format(Calendar.getInstance().time) ?: "2026-12-13"
    }

    fun addDaysToIso(baseIso: String, daysToAdd: Int): String {
        return try {
            val fmt = isoFormat.get() ?: return baseIso
            val date = fmt.parse(baseIso) ?: Calendar.getInstance().time
            val cal = Calendar.getInstance().apply {
                time = date
                add(Calendar.DAY_OF_YEAR, daysToAdd)
            }
            fmt.format(cal.time)
        } catch (_: Exception) {
            baseIso
        }
    }

    fun formatMillisToIso(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return isoFormat.get()?.format(cal.time) ?: todayIsoString()
    }

    fun parseIsoToMillis(isoDate: String): Long? {
        if (isoDate.isBlank()) return null
        return try {
            isoFormat.get()?.parse(isoDate.trim())?.time
        } catch (_: Exception) {
            null
        }
    }
}
