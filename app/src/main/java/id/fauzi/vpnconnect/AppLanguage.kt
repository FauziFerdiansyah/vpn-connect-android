package id.fauzi.vpnconnect

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import java.util.Locale

/** In-app language choice. "Phone" follows the system language, which is also the default. */
enum class AppLanguage(val tag: String, @StringRes val label: Int) {
    System("", R.string.language_system),
    Indonesian("id", R.string.language_indonesian),
    English("en", R.string.language_english);

    companion object {
        private const val KEY = "language"
        private val perAppLocales = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

        private fun prefs(ctx: Context) = ctx.getSharedPreferences("ui", Context.MODE_PRIVATE)

        fun current(ctx: Context): AppLanguage {
            val tag = if (perAppLocales) {
                ctx.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags()
            } else {
                prefs(ctx).getString(KEY, "").orEmpty()
            }
            // Android still reports Indonesian with its legacy code "in".
            val language = Locale.forLanguageTag(tag.substringBefore(',')).language.let { if (it == "in") "id" else it }
            return entries.firstOrNull { it.tag.isNotEmpty() && it.tag == language } ?: System
        }

        /** Android 13+ keeps the choice itself (it also shows in the system "App languages" screen); older versions use prefs. */
        fun set(ctx: Context, language: AppLanguage) {
            if (perAppLocales) {
                ctx.getSystemService(LocaleManager::class.java).applicationLocales =
                    if (language == System) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(language.tag)
            } else {
                prefs(ctx).edit().putString(KEY, language.tag).apply()
            }
        }

        /** Applies the stored choice to a context on Android 12, where the system has no per-app language. */
        fun wrap(ctx: Context): Context {
            if (perAppLocales) return ctx
            val tag = prefs(ctx).getString(KEY, "").orEmpty().ifEmpty { return ctx }
            val config = Configuration(ctx.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
            return ctx.createConfigurationContext(config)
        }

        val needsRecreate get() = !perAppLocales
    }
}
