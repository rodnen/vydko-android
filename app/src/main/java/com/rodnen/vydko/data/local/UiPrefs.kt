package com.rodnen.vydko.data.local

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

enum class ThemeMode(val id: String) {
    SYSTEM("system"), DARK("dark"), LIGHT("light");

    fun next(): ThemeMode = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromId(id: String?) = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}

/**
 * Тема та мова — у SharedPreferences, бо їх потрібно читати синхронно на старті
 * (до створення Activity) і з BroadcastReceiver/Worker.
 */
class UiPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("vydko_ui", Context.MODE_PRIVATE)

    private val _theme = MutableStateFlow(ThemeMode.fromId(prefs.getString("theme", null)))
    val theme: StateFlow<ThemeMode> = _theme

    private val _language = MutableStateFlow(prefs.getString("locale", null))
    /** null — мова не вибрана явно (береться системна). */
    val language: StateFlow<String?> = _language

    fun applyTheme() = applyNightMode(_theme.value)

    fun setTheme(mode: ThemeMode) {
        prefs.edit().putString("theme", mode.id).apply()
        _theme.value = mode
        applyNightMode(mode)
    }

    fun setLanguage(tag: String) {
        prefs.edit().putString("locale", tag).apply()
        _language.value = tag
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    /** Мова для відображення: вибрана, або «uk», якщо системна не англійська. */
    fun effectiveLanguage(): String =
        _language.value ?: if (Locale.getDefault().language == "en") "en" else "uk"

    private fun applyNightMode(mode: ThemeMode) {
        AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            }
        )
    }

    /** Контекст з вибраною мовою — для сповіщень, які створюються поза Activity. */
    fun localized(base: Context): Context {
        val tag = _language.value ?: return base
        val config = android.content.res.Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return base.createConfigurationContext(config)
    }
}
