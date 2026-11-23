package com.rodnen.vydko.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.rodnen.vydko.MainActivity
import com.rodnen.vydko.R
import com.rodnen.vydko.config.Constants
import com.rodnen.vydko.core.Formatters
import com.rodnen.vydko.data.local.NotificationState
import com.rodnen.vydko.data.local.SettingsStore
import com.rodnen.vydko.data.local.UiPrefs
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Планувальник нагадувань. Замість chrome.alarms (щохвилини) ставить один точний будильник
 * на найближчий «крок» нагадування; приймач [OutageAlarmReceiver] повторно викликає [reschedule].
 */
class NotificationScheduler(
    private val context: Context,
    private val settings: SettingsStore,
    private val uiPrefs: UiPrefs
) {
    private val mutex = Mutex()

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, OutageAlarmReceiver::class.java).setAction(ACTION_ALARM),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    /** Моменти (хв «до події»), коли треба сповіщати: delay=30, freq=15 -> [30, 15, 0]. */
    private fun steps(delay: Int, frequency: Int): List<Int> {
        val freq = maxOf(frequency, 1)
        val list = mutableListOf<Int>()
        var t = delay
        while (t > 0) { list += t; t -= freq }
        list += 0
        return list
    }

    suspend fun saveOutageSchedule(dates: List<Long>) {
        val now = System.currentTimeMillis()
        settings.setNotificationDates(dates.distinct().filter { it > now }.sorted())
        reschedule()
    }

    /** Застосовує налаштування: фонове оновлення графіка + будильник. */
    suspend fun applySettings() {
        val s = settings.notificationSettings()
        val wm = WorkManager.getInstance(context)
        if (s.enabled) {
            wm.enqueueUniquePeriodicWork(
                WORK_NAME, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ScheduleRefreshWorker>(3, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
            )
        } else {
            wm.cancelUniqueWork(WORK_NAME)
        }
        reschedule()
    }

    /** Надсилає сповіщення, що вже настали, і ставить будильник на наступний крок. */
    suspend fun reschedule() = mutex.withLock {
        val s = settings.notificationSettings()
        if (!s.enabled) { cancelAlarm(); return@withLock }

        val steps = steps(s.delay, s.frequency)
        val saved = settings.notificationState()
        val now0 = System.currentTimeMillis()

        // Подія ще попереду, АБО вона щойно настала (в межах допуску) і для неї ще не
        // відправлено всі кроки. Раніше стояло `it > now`, тому коли будильник спрацьовував
        // рівно в момент події, вона відкидалась і фінальне сповіщення «зараз» губилось.
        val next = settings.notificationDates().firstOrNull { d ->
            d > now0 || (d > now0 - LATE_TOLERANCE_MS &&
                    !(saved?.eventKey == d.toString() && saved.sentCount >= steps.size))
        }
        if (next == null) { cancelAlarm(); return@withLock }

        var state = saved?.takeIf { it.eventKey == next.toString() }
            ?: NotificationState(eventKey = next.toString())

        if (state.sentCount < steps.size) {
            val now = System.currentTimeMillis()
            var due = -1
            for (i in state.sentCount until steps.size) {
                if (now >= next - steps[i] * 60_000L) due = i else break
            }
            if (due != -1) {
                val stepTime = next - steps[due] * 60_000L
                // Прострочені кроки НЕ показуємо (наприклад, якщо система не розбудила
                // застосунок і користувач відкрив його пізніше) — лише позначаємо як пропущені.
                val fresh = now - stepTime <= LATE_TOLERANCE_MS
                if (fresh) {
                    val minutesLeft = maxOf(0, Math.ceil((next - now) / 60_000.0).toInt())
                    fire(next, minutesLeft)
                }
                state = state.copy(
                    sentCount = due + 1,
                    lastSentAt = if (fresh) now else state.lastSentAt
                )
            }
        }
        settings.setNotificationState(state.copy(lastCheckedAt = System.currentTimeMillis()))

        val now = System.currentTimeMillis()
        var trigger: Long? = null
        for (i in state.sentCount until steps.size) {
            val t = next - steps[i] * 60_000L
            if (t > now) { trigger = t; break }
        }
        // Усі кроки відправлено — прокидаємось одразу після події, щоб перейти до наступної.
        setAlarm(trigger ?: (next + 1_000L))
    }

    private fun setAlarm(at: Long) {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = alarmIntent()
        val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        try {
            if (canExact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } catch (ignored: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    private fun cancelAlarm() {
        context.getSystemService(AlarmManager::class.java)?.cancel(alarmIntent())
    }

    private fun fire(eventTs: Long, minutesLeft: Int) {
        val ctx = uiPrefs.localized(context)
        val granted = Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!granted || !NotificationManagerCompat.from(context).areNotificationsEnabled()) return

        val title = if (minutesLeft > 0) ctx.getString(R.string.notification_outage_soon_title, minutesLeft.toString())
        else ctx.getString(R.string.notification_outage_now_title)
        val locale = ctx.resources.configuration.locales[0] ?: Locale.getDefault()
        val time = Formatters(locale).formatTime(eventTs)

        val open = PendingIntent.getActivity(
            context, 1, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, Constants.CHANNEL_OUTAGES)
            .setSmallIcon(R.drawable.ic_bell_ringing)
            .setContentTitle(title)
            .setContentText(ctx.getString(R.string.notification_outage_time, time))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(context).notify(NOTIF_ID, n) } catch (ignored: SecurityException) {}
    }

    companion object {
        const val ACTION_ALARM = "com.rodnen.vydko.OUTAGE_ALARM"
        const val WORK_NAME = "refresh_schedule"
        const val NOTIF_ID = 1001
        const val UPDATE_NOTIF_ID = 1002

        /** Наскільки пізно ще має сенс показувати сповіщення (10 хв). Довші запізнення пропускаються. */
        const val LATE_TOLERANCE_MS = 10 * 60_000L

        /** Чи дозволено системою точні будильники (на Android 12+ це окремий дозвіл). */
        fun canUseExactAlarms(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
            return context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
        }

        /** Екран системних налаштувань, де користувач вмикає «Будильники та нагадування». */
        fun exactAlarmSettingsIntent(context: Context): Intent =
            Intent(
                android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                android.net.Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        fun createChannels(context: Context, uiPrefs: UiPrefs) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val ctx = uiPrefs.localized(context)
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(Constants.CHANNEL_OUTAGES, ctx.getString(R.string.outage_notifications), NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = ctx.getString(R.string.channel_outages_description) }
            )
            nm.createNotificationChannel(
                NotificationChannel(Constants.CHANNEL_UPDATES, ctx.getString(R.string.channel_updates_name), NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
    }
}