package com.wallpaper4.app

import android.app.Application
import com.wallpaper4.app.data.AppRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class Wallpaper4App : Application() {

    lateinit var repository: AppRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        repository = AppRepository(this)
        appScope.launch { repository.ensureDefaults() }
    }
}
