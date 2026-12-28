package com.nexopulse.android

import android.app.Application
import com.nexopulse.android.data.TelemetryRepository

/**
 * NexoPulse 应用入口：初始化全局单例采样仓库
 */
class NexoPulseApp : Application() {
    lateinit var telemetryRepository: TelemetryRepository
        private set

    override fun onCreate() {
        super.onCreate()
        telemetryRepository = TelemetryRepository(this)
    }
}
