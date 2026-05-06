package com.smartclass.ai.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * Applies a [languageCode] locale to the given [Context] and returns a new
 * context with the updated configuration.
 *
 * Call this in [Activity.attachBaseContext] to ensure the locale is set before
 * any layout inflation happens.
 */
object LocaleHelper {

    fun applyLocale(context: Context, languageCode: String): Context {
        val locale = Locale(languageCode)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }

    /** Convenience: apply the locale stored in [LanguagePreferenceStore]. */
    fun applyStoredLocale(context: Context): Context {
        val code = LanguagePreferenceStore.getLanguageSync(context)
        return applyLocale(context, code)
    }
}
