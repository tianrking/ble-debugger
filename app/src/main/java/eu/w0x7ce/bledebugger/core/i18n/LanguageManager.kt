package eu.w0x7ce.bledebugger.core.i18n

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import eu.w0x7ce.bledebugger.R
import java.util.Locale

/**
 * Central locale registry matching res/xml/locales_config.xml.
 * To add a new language later (e.g. ja, de, fr, ko):
 * 1. Add res/values-<lang>/strings.xml
 * 2. Register <locale android:name="<tag>" /> in res/xml/locales_config.xml
 * 3. Add one entry to [AppLanguage] below.
 */
enum class AppLanguage(
    val tag: String,
    val shortBadge: String,
    @StringRes val labelRes: Int
) {
    SYSTEM(tag = "", shortBadge = "AUTO", labelRes = R.string.lang_system),
    ENGLISH(tag = "en", shortBadge = "EN", labelRes = R.string.lang_en),
    CHINESE_SIMPLIFIED(tag = "zh-CN", shortBadge = "中", labelRes = R.string.lang_zh_cn);

    fun toLocale(): Locale? = if (tag.isEmpty()) null else Locale.forLanguageTag(tag)

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { it.tag.equals(tag.orEmpty(), ignoreCase = true) } ?: SYSTEM
    }
}

object LanguageManager {

    /**
     * Syncs the selected app language with Android 13+ native [LocaleManager]
     * so System Settings → App Languages stays consistent with the in-app picker.
     */
    fun applySystemLocale(context: Context, language: AppLanguage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val lm = context.getSystemService(LocaleManager::class.java)
                lm?.applicationLocales = if (language == AppLanguage.SYSTEM) {
                    LocaleList.getEmptyLocaleList()
                } else {
                    LocaleList.forLanguageTags(language.tag)
                }
            }
        }
    }

    /**
     * Creates a localized [Context] & [Configuration] pair for instant flicker-free
     * Compose recomposition on all Android versions (API 26–35).
     */
    fun wrapContext(base: Context, language: AppLanguage): Pair<Context, Configuration> {
        val targetLocale = language.toLocale() ?: base.resources.configuration.locales.get(0)
        val config = Configuration(base.resources.configuration).apply {
            setLocale(targetLocale)
            setLayoutDirection(targetLocale)
        }
        return base.createConfigurationContext(config) to config
    }

    fun isChineseActive(context: Context): Boolean {
        val locale = context.resources.configuration.locales.get(0)
        return locale.language.equals("zh", ignoreCase = true)
    }
}
