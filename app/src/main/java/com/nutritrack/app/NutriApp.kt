package com.nutritrack.app

import android.app.Application
import com.nutritrack.app.di.AppContainer
import com.nutritrack.app.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NutriApp : Application() {
    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannels(this)
        appScope.launch {
            container.foodRepository.seedIfEmpty()
            container.reminderScheduler.rescheduleAll(container.settingsRepository)
        }
    }
}
