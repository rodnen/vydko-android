package com.rodnen.vydko.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.rodnen.vydko.AppContainer
import com.rodnen.vydko.VydkoApp
import com.rodnen.vydko.config.DayType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Спрацьовує за будильником: надсилає сповіщення й ставить наступний будильник. */
class OutageAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as VydkoApp
        CoroutineScope(Dispatchers.Default).launch {
            try { app.container.notificationScheduler.reschedule() } finally { pending.finish() }
        }
    }
}

/** Після перезавантаження/оновлення застосунку/зміни часу відновлює будильник. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        val app = context.applicationContext as VydkoApp
        CoroutineScope(Dispatchers.Default).launch {
            try { app.container.notificationScheduler.applySettings() } finally { pending.finish() }
        }
    }
}

/**
 * Періодично оновлює графік обраної черги і, головне, ПЕРЕСТАВЛЯЄ будильник.
 * Якщо виробник/система скасували будильник, наступний запуск воркера його відновить.
 */
class ScheduleRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as VydkoApp).container
        try {
            refreshSchedule(c)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // мережа/парсинг — не критично, нижче все одно перестрахуємось
        }
        try {
            c.notificationScheduler.reschedule()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) { }
        return Result.success()
    }

    private suspend fun refreshSchedule(c: AppContainer) {
        c.appCache.ensureLoaded()
        val provider = c.appCache.activeProvider
        val sel = c.appCache.getSelect(provider)
        val dso = sel.dsoId ?: return
        val region = sel.regionId ?: return
        val group = sel.group ?: return
        c.scheduleService.build(provider, group, region, dso, DayType.TODAY)
    }
}