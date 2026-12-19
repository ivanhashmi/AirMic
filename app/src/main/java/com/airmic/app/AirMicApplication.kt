package com.airmic.app

import android.app.Application
import com.airmic.app.audio.AudioEngine
import com.airmic.app.audio.LowLatencyAudioEngine
import com.airmic.app.audio.OutputDeviceMonitor

/**
 * Holds app-scoped singletons for the live microphone engine and output device monitor
 * so the foreground service and ViewModel stay cleanly synchronized.
 */
class AirMicApplication : Application() {

    lateinit var audioEngine: AudioEngine
        private set

    lateinit var outputDeviceMonitor: OutputDeviceMonitor
        private set

    override fun onCreate() {
        super.onCreate()
        audioEngine = LowLatencyAudioEngine(this)
        outputDeviceMonitor = OutputDeviceMonitor(this)
    }
}
