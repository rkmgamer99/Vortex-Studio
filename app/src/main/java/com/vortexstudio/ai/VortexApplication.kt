package com.vortexstudio.ai

import android.app.Application
import com.vortexstudio.ai.audio.SoundEffectsManager
import com.vortexstudio.ai.data.VortexPreferences

class VortexApplication : Application() {
    lateinit var preferences: VortexPreferences
        private set

    lateinit var soundEffects: SoundEffectsManager
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = VortexPreferences(this)
        soundEffects = SoundEffectsManager(this) {
            preferences.isSfxEnabled()
        }
    }

    override fun onTerminate() {
        soundEffects.release()
        super.onTerminate()
    }
}
