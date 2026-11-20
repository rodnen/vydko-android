package com.rodnen.vydko.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalConfiguration
import com.rodnen.vydko.R
import com.rodnen.vydko.config.Provider
import com.rodnen.vydko.data.local.ThemeMode
import com.rodnen.vydko.ui.common.ChoiceDialog
import com.rodnen.vydko.ui.common.OptionsBottomSheet
import com.rodnen.vydko.ui.common.SectionTitle
import com.rodnen.vydko.ui.common.SettingsGroup
import com.rodnen.vydko.ui.common.SettingsItem
import com.rodnen.vydko.ui.common.SettingsRow
import com.rodnen.vydko.ui.common.SubScreen
import com.rodnen.vydko.ui.main.MainViewModel
import com.rodnen.vydko.ui.preview.ScreenPreviews
import com.rodnen.vydko.ui.preview.VydkoPreview

private enum class Dlg { NONE, PROVIDER, THEME, LANGUAGE }

/** Stateful-обгортка: читає стан із [MainViewModel] і малює [SettingsScreenContent]. */
@Composable
fun SettingsScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onNotifications: () -> Unit,
    onSupport: () -> Unit,
    onAbout: () -> Unit,
    onBugReport: () -> Unit
) {
    val selection by vm.selection.collectAsState()
    val theme by vm.theme.collectAsState()
    val language by vm.language.collectAsState()
    val notif by vm.notificationSettings.collectAsState(initial = null)

    val sysLang = LocalConfiguration.current.locales[0].language
    val langTag = language ?: if (sysLang == "en") "en" else "uk"

    SettingsScreenContent(
        provider = selection.provider,
        theme = theme,
        langTag = langTag,
        notificationsEnabled = notif?.enabled == true,
        hasUpdate = vm.update != null,
        onSetProvider = { vm.setProvider(it) },
        onSetTheme = { vm.setTheme(it) },
        onSetLanguage = { vm.setLanguage(it) },
        onBack = onBack,
        onNotifications = onNotifications,
        onSupport = onSupport,
        onAbout = onAbout,
        onBugReport = onBugReport
    )
}

@Composable
private fun SettingsScreenContent(
    provider: Provider,
    theme: ThemeMode,
    langTag: String,
    notificationsEnabled: Boolean,
    hasUpdate: Boolean,
    onSetProvider: (Provider) -> Unit,
    onSetTheme: (ThemeMode) -> Unit,
    onSetLanguage: (String) -> Unit,
    onBack: () -> Unit,
    onNotifications: () -> Unit,
    onSupport: () -> Unit,
    onAbout: () -> Unit,
    onBugReport: () -> Unit,
    initialDialog: Dlg = Dlg.NONE
) {
    var dlg by rememberSaveable { mutableStateOf(initialDialog) }

    val themeLabel = when (theme) {
        ThemeMode.SYSTEM -> stringResource(R.string.system)
        ThemeMode.LIGHT -> stringResource(R.string.light)
        ThemeMode.DARK -> stringResource(R.string.dark)
    }
    val langLabel = if (langTag == "en") stringResource(R.string.lang_en) else stringResource(R.string.lang_uk)

    SubScreen(stringResource(R.string.settings), onBack) {
        SectionTitle(stringResource(R.string.settings_section_general))
        SettingsGroup(
            listOf(
                SettingsItem(
                    icon = R.drawable.ic_database,
                    title = stringResource(R.string.provider),
                    value = provider.label,
                    showChevron = true,
                    onClick = { dlg = Dlg.PROVIDER }
                ),
                SettingsItem(
                    icon = when (theme) {
                        ThemeMode.DARK -> R.drawable.ic_moon
                        ThemeMode.LIGHT -> R.drawable.ic_sun
                        else -> R.drawable.ic_system
                    },
                    title = stringResource(R.string.theme),
                    value = themeLabel,
                    showChevron = true,
                    onClick = { dlg = Dlg.THEME }
                ),
                SettingsItem(
                    icon = R.drawable.ic_globe,
                    title = stringResource(R.string.language),
                    value = langLabel,
                    showChevron = true,
                    onClick = { dlg = Dlg.LANGUAGE }
                ),
                SettingsItem(
                    icon = if (notificationsEnabled) R.drawable.ic_bell_ringing else R.drawable.ic_bell_slash,
                    title = stringResource(R.string.outage_notifications),
                    value = if (notificationsEnabled) stringResource(R.string.enabled) else stringResource(R.string.disabled),
                    onClick = onNotifications,
                    showArrow = true
                )
            )
        )

        SectionTitle(stringResource(R.string.settings_section_other))
        SettingsRow(R.drawable.ic_heart, stringResource(R.string.support_project), showArrow = true, onClick = onSupport)
        SettingsRow(
            R.drawable.ic_info, stringResource(R.string.about_extension),
            showDot = hasUpdate, showArrow = true, onClick = onAbout
        )
        SettingsRow(R.drawable.ic_bug, stringResource(R.string.report_bug), danger = true, showArrow = true, onClick = onBugReport)
    }

    when (dlg) {
        Dlg.PROVIDER -> OptionsBottomSheet(
            options = Provider.entries.map { it to it.label },
            selected = provider,
            onSelect = onSetProvider,
            onDismiss = { dlg = Dlg.NONE }
        )
        Dlg.THEME -> OptionsBottomSheet(
            options = listOf(
                ThemeMode.SYSTEM to stringResource(R.string.system),
                ThemeMode.LIGHT to stringResource(R.string.light),
                ThemeMode.DARK to stringResource(R.string.dark)
            ),
            selected = theme,
            onSelect = onSetTheme,
            onDismiss = { dlg = Dlg.NONE }
        )
        Dlg.LANGUAGE -> OptionsBottomSheet(
            options = listOf(
                "uk" to stringResource(R.string.lang_uk),
                "en" to stringResource(R.string.lang_en)
            ),
            selected = langTag,
            onSelect = onSetLanguage,
            onDismiss = { dlg = Dlg.NONE }
        )
        Dlg.NONE -> Unit
    }
}

// --- Preview ---

@Composable
private fun PreviewSettings(
    theme: ThemeMode = ThemeMode.SYSTEM,
    notificationsEnabled: Boolean = true,
    hasUpdate: Boolean = false,
    initialDialog: Dlg = Dlg.NONE
) = VydkoPreview(fillScreen = true) {
    SettingsScreenContent(
        provider = Provider.YASNO, theme = theme, langTag = "uk",
        notificationsEnabled = notificationsEnabled, hasUpdate = hasUpdate,
        onSetProvider = {}, onSetTheme = {}, onSetLanguage = {},
        onBack = {}, onNotifications = {}, onSupport = {}, onAbout = {}, onBugReport = {},
        initialDialog = initialDialog
    )
}

@ScreenPreviews
@Composable
private fun SettingsScreenPreview() = PreviewSettings(hasUpdate = true)

@ScreenPreviews
@Composable
private fun SettingsScreenDarkThemeNoNotificationsPreview() =
    PreviewSettings(theme = ThemeMode.LIGHT, notificationsEnabled = false)
