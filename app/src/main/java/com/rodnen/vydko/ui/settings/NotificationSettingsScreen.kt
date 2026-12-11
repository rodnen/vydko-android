package com.rodnen.vydko.ui.settings

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.rodnen.vydko.R
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.core.UiText
import com.rodnen.vydko.data.local.NotificationSettings
import com.rodnen.vydko.ui.common.GlassCard
import com.rodnen.vydko.ui.common.SectionDescription
import com.rodnen.vydko.ui.common.SectionTitle
import com.rodnen.vydko.ui.common.SubScreen
import com.rodnen.vydko.ui.main.MainViewModel
import com.rodnen.vydko.ui.main.NavActionBar
import com.rodnen.vydko.ui.main.NavButton
import com.rodnen.vydko.ui.preview.ScreenPreviews
import com.rodnen.vydko.ui.preview.VydkoPreview
import com.rodnen.vydko.ui.theme.Vydko
import com.rodnen.vydko.ui.theme.glass

private fun notificationsAllowed(ctx: Context): Boolean {
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(
            ctx,
            Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED
    ) return false
    return NotificationManagerCompat.from(ctx).areNotificationsEnabled()
}

private fun exactAlarmsAllowed(ctx: Context): Boolean =
    Build.VERSION.SDK_INT < 31 || (ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()

/** Stateful-обгортка: стан форми, перевірка дозволів, збереження. UI — у [NotificationSettingsContent]. */
@Composable
fun NotificationSettingsScreen(vm: MainViewModel, onBack: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val saved by vm.notificationSettings.collectAsState(initial = NotificationSettings())

    var enabled by remember(saved) { mutableStateOf(saved.enabled) }
    var delayText by remember(saved) { mutableStateOf(saved.delay.toString()) }
    var freqText by remember(saved) { mutableStateOf(saved.frequency.toString()) }

    // Дозволи перевіряємо заново щоразу, коли користувач повертається зі системних налаштувань.
    var notifOk by remember { mutableStateOf(notificationsAllowed(ctx)) }
    var exactOk by remember { mutableStateOf(exactAlarmsAllowed(ctx)) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                notifOk = notificationsAllowed(ctx); exactOk = exactAlarmsAllowed(ctx)
            }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }

    val permLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            notifOk = notificationsAllowed(ctx)
            if (!notifOk) openAppNotificationSettings(ctx)
        }

    val delay = delayText.toIntOrNull()
    val freq = freqText.toIntOrNull()

    val labelDelay = stringResource(R.string.dialog_timer_remind_before)
    val labelFreq = stringResource(R.string.dialog_timer_interval)

    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        else openAppNotificationSettings(ctx)
    }

    fun save() {
        fun check(v: Int?, raw: String, label: String): Boolean {
            if (v == null) {
                vm.toast(UiText.res(R.string.dialog_timer_integer_required, label)); return false
            }
            if (v !in Constants.NOTIFY_MIN..Constants.NOTIFY_MAX) {
                vm.toast(
                    UiText.res(
                        R.string.dialog_timer_value_range,
                        label,
                        Constants.NOTIFY_MIN,
                        Constants.NOTIFY_MAX
                    )
                )
                return false
            }
            return true
        }
        if (!check(delay, delayText, labelDelay) || !check(freq, freqText, labelFreq)) return
        if (enabled && !notifOk) requestNotificationPermission()
        vm.saveNotifications(NotificationSettings(enabled, delay!!, freq!!))
    }

    NotificationSettingsContent(
        enabled = enabled,
        delayText = delayText,
        freqText = freqText,
        notifOk = notifOk,
        exactOk = exactOk,
        onEnabledChange = { enabled = it },
        onDelayChange = { delayText = it },
        onFreqChange = { freqText = it },
        onGrantPermission = { requestNotificationPermission() },
        onOpenExactAlarms = { openExactAlarmSettings(ctx) },
        onSave = { save() },
        onBack = onBack,
        onClose = onClose
    )
}

@Composable
private fun NotificationSettingsContent(
    enabled: Boolean,
    delayText: String,
    freqText: String,
    notifOk: Boolean,
    exactOk: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onDelayChange: (String) -> Unit,
    onFreqChange: (String) -> Unit,
    onGrantPermission: () -> Unit,
    onOpenExactAlarms: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit
) {
    val c = Vydko.colors

    val delay = delayText.toIntOrNull()
    val freq = freqText.toIntOrNull()
    val inRange = { v: Int? -> v != null && v in Constants.NOTIFY_MIN..Constants.NOTIFY_MAX }
    val count = if (delay != null && freq != null && inRange(delay) && inRange(freq))
        maxOf(1, Math.ceil(delay.toDouble() / freq).toInt()) + 1 else null

    val labelDelay = stringResource(R.string.dialog_timer_remind_before)
    val labelFreq = stringResource(R.string.dialog_timer_interval)

    SubScreen(
        title = stringResource(R.string.dialog_timer_title),
        onBack = onBack,
        onClose = onClose,
        bottomBar = {
            NavActionBar(
                first = NavButton(
                    text = stringResource(R.string.dialog_cancel),
                    onClick = onBack,
                ),
                second = NavButton(
                    text = stringResource(R.string.dialog_save),
                    primary = true,
                    onClick = onSave,
                )
            )
        }
        ) {
        SectionTitle(stringResource(R.string.dialog_timer_notifications))

        GlassCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.dialog_timer_notifications_outage),
                        color = c.textSecondary, fontSize = 15.sp
                    )
                }
                Switch(
                    checked = enabled, onCheckedChange = onEnabledChange,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = c.accent,
                        checkedThumbColor = c.onAccent
                    )
                )
            }
        }

        SectionDescription(stringResource(R.string.dialog_timer_notifications_description))

        if (enabled && !notifOk) {
            GlassCard {
                Text(
                    stringResource(R.string.notifications_permission_needed),
                    color = c.statusBadgeDanger,
                    fontSize = 14.sp
                )
                TextButton(onClick = onGrantPermission) {
                    Text(
                        stringResource(R.string.notifications_grant_permission),
                        color = c.accentText
                    )
                }
            }
        }
        if (enabled && !exactOk) {
            GlassCard {
                Text(
                    stringResource(R.string.exact_alarms_hint),
                    color = c.textSecondary,
                    fontSize = 14.sp
                )
                TextButton(onClick = onOpenExactAlarms) {
                    Text(stringResource(R.string.exact_alarms_open_settings), color = c.accentText)
                }
            }
        }

        SectionTitle(
            stringResource(R.string.dialog_timer_time_title),
            enabled
        )

        GlassCard {
            NumberField(
                delayText,
                onDelayChange,
                labelDelay,
                stringResource(R.string.dialog_timer_until_start),
                enabled
            )
            NumberField(
                freqText,
                onFreqChange,
                labelFreq,
                stringResource(R.string.dialog_timer_between_notifications),
                enabled
            )
        }

        SectionDescription(
            stringResource(R.string.dialog_timer_time_description),
            enabled
        )


        Box(
            Modifier
                .fillMaxWidth()
                .glass(RoundedCornerShape(16.dp), highlighted = true)
                .padding(14.dp)
        ) {
            if (count != null) {
                val min = stringResource(R.string.dialog_timer_minutes)
                val countId = "count"

                val message = buildAnnotatedString {
                    appendInlineContent(countId, "$count")   // сюди підставиться Box із цифрою
                    append(
                        " ${stringResource(R.string.dialog_timer_notification_count)} " +
                                "${stringResource(R.string.dialog_timer_will_be_sent)} " +
                                "${stringResource(R.string.dialog_timer_first_prefix)} $delay $min " +
                                "${stringResource(R.string.dialog_timer_before_outage)}, " +
                                "${stringResource(R.string.dialog_timer_next_prefix)} $freq $min."
                    )
                }

                val inline = mapOf(
                    countId to InlineTextContent(
                        Placeholder(
                            width = (count.toString().length * 8 + 14).sp,
                            height = 20.sp,
                            placeholderVerticalAlign = PlaceholderVerticalAlign.Center
                        )
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(6.dp))
                                .background(c.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$count",
                                color = c.textForAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                style = TextStyle(
                                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    lineHeightStyle = LineHeightStyle(
                                        alignment = LineHeightStyle.Alignment.Center,
                                        trim = LineHeightStyle.Trim.Both
                                    )
                                )
                            )
                        }
                    }
                )

                Text(
                    message,
                    inlineContent = inline,
                    color = c.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 22.sp
                )
            }
        }
    }
}

@Composable
private fun NumberField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    suffix: String,
    enabled: Boolean
) {
    val c = Vydko.colors
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 3 && it.all(Char::isDigit)) onChange(it) },
        label = { Text(label) },
        suffix = {
            Text(
                "${stringResource(R.string.dialog_timer_minutes)} $suffix",
                color = c.textSecondary,
                fontSize = 13.sp,
                modifier = Modifier.alpha(if (enabled) 1f else 0.38f)
            )
        },
        shape = RoundedCornerShape(16.dp),
        singleLine = true,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun openAppNotificationSettings(ctx: Context) {
    val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(i) }
}

private fun openExactAlarmSettings(ctx: Context) {
    if (Build.VERSION.SDK_INT < 31) return
    val i = Intent(
        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
        Uri.parse("package:${ctx.packageName}")
    )
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { ctx.startActivity(i) }
}

// --- Preview ---

@Composable
private fun PreviewNotifications(
    enabled: Boolean,
    notifOk: Boolean = true,
    exactOk: Boolean = true,
    delayText: String = "30",
    freqText: String = "15"
) = VydkoPreview(fillScreen = true) {
    NotificationSettingsContent(
        enabled = enabled,
        delayText = delayText,
        freqText = freqText,
        notifOk = notifOk,
        exactOk = exactOk,
        onEnabledChange = {},
        onDelayChange = {},
        onFreqChange = {},
        onGrantPermission = {},
        onOpenExactAlarms = {},
        onSave = {},
        onBack = {},
        onClose = {}
    )
}

@ScreenPreviews
@Composable
private fun NotificationSettingsEnabledPreview() = PreviewNotifications(enabled = true)

@ScreenPreviews
@Composable
private fun NotificationSettingsDisabledPreview() = PreviewNotifications(enabled = false)

@ScreenPreviews
@Composable
private fun NotificationSettingsNoPermissionsPreview() =
    PreviewNotifications(enabled = true, notifOk = false, exactOk = false)
