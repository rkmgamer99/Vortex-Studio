package com.vortexstudio.ai

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.vortexstudio.ai.audio.SfxType
import com.vortexstudio.ai.state.VortexViewModel
import com.vortexstudio.ai.ui.VortexApp

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: VortexViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val app = application as VortexApplication
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return VortexViewModel(
                    appContext = app.applicationContext,
                    prefs = app.preferences,
                    sfx = app.soundEffects
                ) as T
            }
        }
        viewModel = ViewModelProvider(this, factory)[VortexViewModel::class.java]

        if (savedInstanceState == null) {
            window.decorView.postDelayed({
                app.soundEffects.play(SfxType.APP_LAUNCH)
            }, 220L)
        }

        setContent {
            VortexApp(viewModel = viewModel)
        }
    }
}
