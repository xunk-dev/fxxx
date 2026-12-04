package com.frameout.core.util
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import java.util.Locale
object LocaleHelper {
    @Volatile private var active: Locale? = null

    /**
     * The language the user chose in the app. Strings and RTL checks read this instead of
     * Locale.getDefault(), because the system can reset the default locale on configuration changes.
     */
    fun activeLocale(): Locale = active ?: Locale.getDefault()

    fun resolve(language: String): Locale {
        val tag = if (language == "auto") {
            AppLang.of(Resources.getSystem().configuration.locales.get(0).toLanguageTag())
        } else {
            language
        }
        return Locale.forLanguageTag(tag)
    }

    fun apply(context: Context, language: String): Context {
        val locale = resolve(language)
        active = locale
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return if (Build.VERSION.SDK_INT >= 24) {
            context.createConfigurationContext(config)
        } else {
            @Suppress("DEPRECATION")
            context.resources.updateConfiguration(config, context.resources.displayMetrics)
            context
        }
    }
}
