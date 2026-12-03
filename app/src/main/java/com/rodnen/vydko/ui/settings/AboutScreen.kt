package com.rodnen.vydko.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rodnen.vydko.R
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.config.VersionMessageType
import com.rodnen.vydko.core.Formatters
import com.rodnen.vydko.domain.UpdateResult
import com.rodnen.vydko.ui.common.GlassCard
import com.rodnen.vydko.ui.common.SubScreen
import com.rodnen.vydko.ui.main.InstallState
import com.rodnen.vydko.ui.main.MainViewModel
import com.rodnen.vydko.ui.main.UpdateInstallSection
import com.rodnen.vydko.ui.main.VersionState
import com.rodnen.vydko.ui.preview.ScreenPreviews
import com.rodnen.vydko.ui.preview.ThemePreviews
import com.rodnen.vydko.ui.preview.VydkoPreview
import com.rodnen.vydko.ui.theme.AppIcon
import com.rodnen.vydko.ui.theme.Vydko
import com.rodnen.vydko.ui.theme.glass
import kotlin.math.ceil

data class VersionText(
    val text: String,
    val type: VersionMessageType
)

internal fun openUrl(ctx: android.content.Context, url: String) {
    runCatching {
        ctx.startActivity(
            Intent(
                Intent.ACTION_VIEW, Uri.parse(url)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

/** Stateful-обгортка: читає стан із [MainViewModel] і малює [AboutScreenContent]. */
@Composable
fun AboutScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onPermissions: () -> Unit
) {
    LaunchedEffect(Unit) { vm.loadAboutInfo() }

    val ctx = LocalContext.current

    AboutScreenContent(
        appVersion = vm.appVersion,
        cacheBytes = vm.cacheBytes,
        versionState = vm.versionState,
        cachedVersionState = vm.cache.updateCheck?.let { VersionState.Done(it) } ?: VersionState.Idle,
        installState = vm.install,
        bannerUrl = vm.update?.url,

        onCheckUpdate = { vm.checkUpdate() },
        onClearCache = { vm.clearCache() },

        onStartUpdate = { vm.startUpdate(ctx) },
        onOpenDownloads = { vm.openDownloads(ctx) },

        onBack = onBack,
        onClose = onClose,
        onPermissions = onPermissions
    )
}

@Composable
private fun AboutScreenContent(
    appVersion: String,
    cacheBytes: Long,
    versionState: VersionState,
    installState: InstallState,
    bannerUrl: String?,

    onCheckUpdate: () -> Unit,
    onClearCache: () -> Unit,

    onStartUpdate: () -> Unit,
    onOpenDownloads: () -> Unit,

    onBack: () -> Unit,
    onClose: () -> Unit,
    onPermissions: () -> Unit,
    cachedVersionState: VersionState = VersionState.Idle
) {
    val c = Vydko.colors
    val ctx = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val fmt = remember(locale) { Formatters(locale) }

    val installDate = remember {
        runCatching {
            ctx.packageManager.getPackageInfo(
                ctx.packageName, 0
            ).firstInstallTime
        }.getOrNull()
    }

    SubScreen(stringResource(R.string.dialog_about_title), onBack, onClose) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                Modifier
                    .size(64.dp)
                    .glass(RoundedCornerShape(16.dp))
                    .background(c.appIconBg),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painterResource(R.drawable.ic_app_logo),
                    null,
                    Modifier.size(40.dp)
                )
            }

            Spacer(Modifier.width(8.dp))

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    stringResource(R.string.ext_name),
                    color = c.text,
                    fontSize = 20.sp,
                    textAlign = TextAlign.Start,
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    stringResource(R.string.app_description),
                    color = c.textSecondary,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Start
                )
            }
        }

        GlassCard {
            InfoLine(R.drawable.ic_info, stringResource(R.string.about_version), appVersion)

            HorizontalDivider(color = c.glassBorderSubtle)

            InfoLine(
                R.drawable.ic_puzzle_piece,
                stringResource(R.string.dialog_about_extension_id),
                ctx.packageName
            )

            HorizontalDivider(color = c.glassBorderSubtle)

            InfoLine(
                R.drawable.ic_calendar,
                stringResource(R.string.dialog_about_install_date),
                if (installDate != null) fmt.formatFullDate(installDate) else stringResource(R.string.install_date_unknown)
            )
        }

        GlassCard{
            InfoLine(
                icon = R.drawable.ic_github,
                label = stringResource(R.string.github_repo),
                value = Constants.GITHUB_URL.removePrefix("https://"),
                action = InfoAction.EXTERNAL,
                onClick = { openUrl(ctx, Constants.GITHUB_URL) }
            )

            HorizontalDivider(color = c.glassBorderSubtle)

            InfoLine(
                icon = R.drawable.ic_shield,
                label = stringResource(R.string.dialog_about_permissions),
                value = stringResource(R.string.dialog_about_view),
                action = InfoAction.SCREEN,
                onClick = onPermissions
            )
        }
        // Кеш
        GlassCard {
            InfoLine(
                R.drawable.ic_clear,
                stringResource(R.string.dialog_about_app_cache),
                fmt.formatBytes(cacheBytes)
            )

            HorizontalDivider(color = c.glassBorderSubtle)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .glass(RoundedCornerShape(14.dp))
                    .clickable(
                        onClick = onClearCache
                    )
                    .padding(vertical = 8.dp, horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.dialog_about_clear_cache),
                    color = c.textSecondary,
                    fontSize = 14.sp
                )
            }
        }

        // Оновлення
        val state = versionState

        val done = (state as? VersionState.Done)?.result as? UpdateResult.Success
        val updateAvailable = done?.cmp == -1

        GlassCard {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Перевірка оновлення
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .glass(RoundedCornerShape(14.dp))
                        .background(c.accent, RoundedCornerShape(14.dp))
                        .clickable(
                            enabled = state !is VersionState.Checking,
                            onClick = onCheckUpdate
                        )
                        .padding(vertical = 8.dp, horizontal = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        stringResource(R.string.dialog_about_check_update),
                        color = c.textForAccent,
                        fontSize = 14.sp
                    )

                    Spacer(Modifier.width(8.dp))

                    AppIcon(
                        R.drawable.ic_refresh,
                        tint = c.textForAccent,
                        size = 18.dp
                    )
                }

                // Інформація про перевірку
                val cachedUpdateState = cachedVersionState
                VersionStatusRow(if (state is VersionState.Idle) cachedUpdateState else state)

                // Встановлення оновлення
                if (updateAvailable) {
                    HorizontalDivider(color = c.glassBorderSubtle)
                    UpdateInstallSection(
                        state = installState,
                        onStart = onStartUpdate,
                        onOpenDownloads = onOpenDownloads,
                        onOpenRelease = {
                            openUrl(ctx, done.url ?: bannerUrl ?: Constants.GITHUB_URL)
                        }
                    )
                }
            }
        }
    }
}

/** Що відбувається після натискання на рядок. Визначає іконку в кінці. */
enum class InfoAction {
    NONE,       // лише інформація, без іконки і без кліку
    SCREEN,     // відкриває інший екран у застосунку → стрілка
    EXTERNAL    // відкриває браузер/зовнішній застосунок → значок "відкрити"
}

@Composable
private fun InfoLine(
    icon: Int,
    label: String,
    value: String,
    action: InfoAction = InfoAction.NONE,
    onClick: (() -> Unit)? = null
) {
    val c = Vydko.colors
    val clickable = action != InfoAction.NONE && onClick != null

    Row(
        Modifier
            .fillMaxWidth()
            .then(if (clickable) Modifier.clickable(onClick = onClick!!) else Modifier)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(icon, tint = c.text, size = 20.dp)
        Spacer(Modifier.width(10.dp))
        Text(label, color = c.text, fontSize = 12.sp)
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (clickable) c.accentText else c.text,
            fontSize = 12.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
        when (action) {
            InfoAction.SCREEN -> AppIcon(
                R.drawable.ic_arrow_next,
                tint = c.accentText,
                size = 16.dp,
                modifier = Modifier.padding(start = 8.dp)
            )

            InfoAction.EXTERNAL -> AppIcon(
                R.drawable.ic_open_external,
                tint = c.accentText,
                size = 16.dp,
                modifier = Modifier.padding(start = 8.dp)
            )

            InfoAction.NONE -> Unit
        }
    }
}

@Composable
fun PermissionsScreen(onBack: () -> Unit, onClose: () -> Unit) {
    val c = Vydko.colors
    val hosts = listOf(
        "app.yasno.ua" to R.drawable.ic_yasno,
        "www.dtek-dnem.com.ua" to R.drawable.ic_dtek,
        "www.dtek-kem.com.ua" to R.drawable.ic_dtek,
        "api.github.com" to R.drawable.ic_github,
        "docs.google.com" to R.drawable.ic_google
    )
    val perms = listOf(
        R.drawable.ic_globe to R.string.permission_internet,
        R.drawable.ic_bell to R.string.permission_notifications,
        R.drawable.ic_alarm to R.string.permission_exact_alarms,
        R.drawable.ic_clock to R.string.permission_boot
    )
    SubScreen(stringResource(R.string.dialog_permissions_title), onBack, onClose) {
        GlassCard {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .glass(RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(R.drawable.ic_globe, tint = c.accentText, size = 22.dp)
                }
                Spacer(Modifier.width(10.dp))
                Column(
                    Modifier.weight(1f)
                ) {
                    Text(
                        stringResource(R.string.dialog_permissions_host_title),
                        color = c.textSecondary,
                        fontSize = 13.sp
                    )
                    Text(
                        stringResource(R.string.dialog_permissions_host_description),
                        color = c.textSecondary,
                        fontSize = 11.sp
                    )
                }

            }

            HorizontalDivider(color = c.glassBorderSubtle)

            hosts.forEachIndexed() { index, (host, icon) ->
                if (index > 0) HorizontalDivider(color = c.glassBorderSubtle)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (index == 3) {
                        AppIcon(icon, tint = c.text, size = 22.dp)
                    } else {
                        Image(painterResource(icon), null, Modifier.size(22.dp))
                    }
                    Spacer(Modifier.size(10.dp))
                    Text(host, color = c.text, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Spacer(Modifier.size(10.dp))
                    Text(
                        stringResource(R.string.dialog_permissions_allowed),
                        color = c.statusBadgeOk,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.size(10.dp))
                    AppIcon(R.drawable.ic_check, tint = c.statusBadgeOk, size = 18.dp)
                }
            }
        }

        GlassCard {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .glass(RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    AppIcon(R.drawable.ic_lock, tint = c.accentText, size = 22.dp)
                }
                Spacer(Modifier.width(10.dp))
                Column(
                    Modifier.weight(1f)
                ) {
                    Text(
                        stringResource(R.string.dialog_permissions_android_title),
                        color = c.textSecondary,
                        fontSize = 13.sp
                    )
                    Text(
                        stringResource(R.string.dialog_permissions_extension_description),
                        color = c.textSecondary,
                        fontSize = 11.sp
                    )

                }

            }

            HorizontalDivider(color = c.glassBorderSubtle)

            perms.forEachIndexed { index, (icon, name) ->
                if (index > 0) HorizontalDivider(color = c.glassBorderSubtle)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(icon, tint = c.text, size = 20.dp)
                    Spacer(Modifier.size(10.dp))
                    Text(
                        stringResource(name),
                        color = c.text,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        stringResource(R.string.dialog_permissions_allowed),
                        color = c.statusBadgeOk,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.size(10.dp))
                    AppIcon(R.drawable.ic_check, tint = c.statusBadgeOk, size = 18.dp)
                }
            }
        }

        GlassCard {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppIcon(R.drawable.ic_info, tint = c.text, size = 22.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(R.string.dialog_permissions_disclaimer),
                    color = c.textSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

// --- Preview ---

@Composable
private fun PreviewAbout(versionState: VersionState, bannerUrl: String? = null) =
    VydkoPreview(fillScreen = true) {
        AboutScreenContent(
            appVersion = "1.0.0",
            cacheBytes = 48_231L,
            versionState = versionState,
            bannerUrl = bannerUrl,
            onCheckUpdate = {},
            onClearCache = {},
            onBack = {},
            onClose = {},
            onPermissions = {},
            installState = InstallState.Idle,
            onStartUpdate = {},
            onOpenDownloads = {}
        )
    }

@ScreenPreviews
@Composable
private fun AboutScreenIdlePreview() = PreviewAbout(VersionState.Idle)

@ScreenPreviews
@Composable
private fun AboutScreenUpdateAvailablePreview() = PreviewAbout(
    VersionState.Done(
        UpdateResult.Success(
            cmp = -1, latestVer = "1.2.0", url = "https://github.com"
        )
    ), bannerUrl = "https://github.com"
)

@ScreenPreviews
@Composable
private fun PermissionsScreenPreview() = VydkoPreview(fillScreen = true) {
    PermissionsScreen(onBack = {}, onClose = {})
}

@ThemePreviews
@Composable
private fun VersionStatusPreview() = VydkoPreview {
    GlassCard {
        VersionStatusRow(
            VersionText(
                stringResource(R.string.version_state_available, "1.2.0"),
                type = VersionMessageType.UPDATE_AVAILABLE
            )
        )
    }
}

@ThemePreviews
@Composable
private fun VersionStatusAllStatesPreview() = VydkoPreview {
    GlassCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VersionStatusRow(VersionText(stringResource(R.string.loading), VersionMessageType.LOADING))
            VersionStatusRow(VersionText(stringResource(R.string.version_state_available, "1.2.0"), VersionMessageType.UPDATE_AVAILABLE))
            VersionStatusRow(VersionText(stringResource(R.string.version_state_current), VersionMessageType.CURRENT))
            VersionStatusRow(VersionText(stringResource(R.string.version_state_newer), VersionMessageType.NEWER))
            VersionStatusRow(VersionText("Debug build", VersionMessageType.DEBUG))
            VersionStatusRow(VersionText("Alpha build", VersionMessageType.ALPHA))
            VersionStatusRow(VersionText("Beta build", VersionMessageType.BETA))
            VersionStatusRow(VersionText("Pre-release build", VersionMessageType.PRE_RELEASE))
            VersionStatusRow(VersionText(stringResource(R.string.version_rate_limit, "15"), VersionMessageType.ERROR))
            VersionStatusRow(VersionText(stringResource(R.string.version_check_error_reason, "Network error"), VersionMessageType.ERROR))
        }
    }
}

@Composable
private fun resolveVersionText(state: VersionState): VersionText? = when (state) {
    VersionState.Idle -> null

    VersionState.Checking -> VersionText(
        stringResource(R.string.loading),
        VersionMessageType.LOADING
    )

    is VersionState.Done -> when (val r = state.result) {
        is UpdateResult.Success -> when (r.cmp) {
            -1 -> VersionText(
                stringResource(R.string.version_state_available, r.latestVer),
                VersionMessageType.UPDATE_AVAILABLE
            )
            0 -> VersionText(
                stringResource(R.string.version_state_current),
                VersionMessageType.CURRENT
            )
            1 -> VersionText(
                stringResource(R.string.version_state_newer),
                VersionMessageType.NEWER
            )
            2 -> VersionText("Debug build", VersionMessageType.DEBUG)
            3 -> VersionText("Alpha build", VersionMessageType.ALPHA)
            4 -> VersionText("Beta build", VersionMessageType.BETA)
            5 -> VersionText("Pre-release build", VersionMessageType.PRE_RELEASE)
            else -> VersionText(
                stringResource(R.string.version_state_unknown),
                VersionMessageType.UNKNOWN
            )
        }

        is UpdateResult.RateLimited -> {
            val min = maxOf(
                1,
                ceil((r.resetAt - System.currentTimeMillis()) / 60000.0).toInt()
            )

            VersionText(
                stringResource(R.string.version_rate_limit, min.toString()),
                VersionMessageType.RATE_LIMITED
            )
        }

        is UpdateResult.Failure -> VersionText(
            stringResource(
                R.string.version_check_error_reason,
                r.message.asString()
            ),
            VersionMessageType.ERROR
        )
    }
}

@Composable
internal fun VersionStatusRow(
    versionText: VersionText,
    modifier: Modifier = Modifier
) {
    val c = Vydko.colors
    val color = when (versionText.type) {
        VersionMessageType.LOADING -> c.toastInfo
        VersionMessageType.UPDATE_AVAILABLE -> c.toastInfo
        VersionMessageType.CURRENT,
        VersionMessageType.NEWER -> c.toastOk
        VersionMessageType.DEBUG -> c.textSecondary
        VersionMessageType.ALPHA -> c.purple
        VersionMessageType.BETA -> c.blue
        VersionMessageType.PRE_RELEASE -> c.accentText
        VersionMessageType.UNKNOWN,
        VersionMessageType.RATE_LIMITED -> c.toastWarn
        VersionMessageType.ERROR -> c.toastDanger
    }


    val icon = when (versionText.type) {
        VersionMessageType.LOADING -> R.drawable.ic_refresh
        VersionMessageType.UPDATE_AVAILABLE -> R.drawable.ic_info
        VersionMessageType.CURRENT,
        VersionMessageType.NEWER -> R.drawable.ic_check
        VersionMessageType.DEBUG -> R.drawable.ic_bug
        VersionMessageType.ALPHA -> R.drawable.ic_potion_1
        VersionMessageType.BETA -> R.drawable.ic_potion_2
        VersionMessageType.PRE_RELEASE -> R.drawable.ic_rocket
        VersionMessageType.UNKNOWN,
        VersionMessageType.RATE_LIMITED -> R.drawable.ic_warning
        VersionMessageType.ERROR -> R.drawable.ic_error
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(
            icon,
            tint = color,
            size = 16.dp
        )

        Spacer(Modifier.width(8.dp))

        Text(
            text = versionText.text,
            color = color,
            fontSize = 13.sp,
            textAlign = TextAlign.Start
        )
    }
}

@Composable
internal fun VersionStatusRow(
    state: VersionState,
    modifier: Modifier = Modifier
) {
    val text = resolveVersionText(state) ?: return
    VersionStatusRow(versionText = text, modifier = modifier)
}
