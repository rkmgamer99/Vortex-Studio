package com.vortexstudio.ai

import android.app.Application
import com.vortexstudio.ai.data.VortexPreferences

class VortexApplication : Application() {
    lateinit var preferences: VortexPreferences
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = VortexPreferences(this)
    }
}
