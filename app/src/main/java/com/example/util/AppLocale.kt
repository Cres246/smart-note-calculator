package com.example.util

import android.content.Context
import androidx.core.os.ConfigurationCompat
import java.util.Locale

/**
 * Centralized 2-language policy helper:
 * - System/App language == Turkish ("tr") -> Turkish (tr-TR)
 * - ALL other languages -> English (en-US)
 *
 * Strictly for UI copy and date/duration formatting; NEVER affects canonical math or number parsing.
 */
object AppLocale {
    val TURKISH: Locale = Locale.forLanguageTag("tr-TR")
    val ENGLISH: Locale = Locale.US

    fun isTurkish(locale: Locale = Locale.getDefault()): Boolean {
        return locale.language.equals("tr", ignoreCase = true)
    }

    fun isTurkish(context: Context): Boolean {
        val locale = ConfigurationCompat.getLocales(context.resources.configuration)[0]
            ?: Locale.getDefault()
        return isTurkish(locale)
    }

    fun effectiveLocale(locale: Locale = Locale.getDefault()): Locale {
        return if (isTurkish(locale)) TURKISH else ENGLISH
    }

    fun effectiveLocale(context: Context): Locale {
        return if (isTurkish(context)) TURKISH else ENGLISH
    }
}
