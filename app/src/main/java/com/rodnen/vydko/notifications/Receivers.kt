package com.rodnen.vydko.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.rodnen.vydko.VydkoApp
import com.rodnen.vydko.config.DayType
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

/** Періодично оновлює графік обраної черги, щоб нагадування працювали й при закритому застосунку. */
class ScheduleRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as VydkoApp).container
        return try {
            c.appCache.ensureLoaded()
            val provider = c.appCache.activeProvider
            val sel = c.appCache.getSelect(provider)
            val dso = sel.dsoId ?: return Result.success()
            val region = sel.regionId ?: return Result.success()
            val group = sel.group ?: return Result.success()
            c.scheduleService.build(provider, group, region, dso, DayType.TODAY)
            Result.success()
        } catch (e: Exception) {
            Result.success()
        }
    }
}
