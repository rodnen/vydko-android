package com.rodnen.vydko

import android.app.Application
import com.rodnen.vydko.data.local.AppCache
import com.rodnen.vydko.data.local.OfflineStore
import com.rodnen.vydko.data.local.SettingsStore
import com.rodnen.vydko.data.local.TableCache
import com.rodnen.vydko.data.local.UiPrefs
import com.rodnen.vydko.data.remote.AddressService
import com.rodnen.vydko.data.remote.YasnoApi
import com.rodnen.vydko.domain.BugReporter
import com.rodnen.vydko.domain.ScheduleService
import com.rodnen.vydko.domain.UpdateInstaller
import com.rodnen.vydko.domain.UpdateService
import com.rodnen.vydko.notifications.NotificationScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Ручний DI-контейнер. */
class AppContainer(val app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settings = SettingsStore(app)
    val uiPrefs = UiPrefs(app)
    val appVersion: String = runCatching {
        app.packageManager.getPackageInfo(app.packageName, 0).versionName
    }.getOrNull() ?: "0.0.0"
    val appCache = AppCache(settings, appScope, appVersion)
    val yasnoApi = YasnoApi()
    val addressService = AddressService(app, yasnoApi)
    val tableCache = TableCache()
    val notificationScheduler = NotificationScheduler(app, settings, uiPrefs)
    val offlineStore = OfflineStore(app)
    val scheduleService = ScheduleService(app, yasnoApi, addressService, tableCache, notificationScheduler, offlineStore)
    val updateService = UpdateService(app, settings, uiPrefs, appCache)
    val updateInstaller = UpdateInstaller(app)
    val bugReporter = BugReporter(app)
}

class VydkoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.uiPrefs.applyTheme()
        NotificationScheduler.createChannels(this, container.uiPrefs)
        container.appScope.launch { container.notificationScheduler.applySettings() }
    }
}
