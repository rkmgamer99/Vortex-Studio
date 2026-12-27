package com.vortexstudio.ai.audio

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.SoundEffectConstants
import android.view.View
import java.lang.ref.WeakReference

enum class SfxType {
    APP_LAUNCH,
    BUTTON_TAP,
    TAB_SWITCH,
    BUILD_START,
    WARNING_ERROR,
    BUILD_SUCCESS
}

class SoundEffectsManager(
    private val context: Context,
    private val isEnabledProvider: () -> Boolean
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val feedbackPrefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var attachedViewRef: WeakReference<View>? = null

    @Volatile
    private var lastObservedProviderState: Boolean? = null

    @Volatile
    private var explicitSoundOptIn: Boolean = feedbackPrefs.getBoolean(KEY_USER_OPTED_IN_SOUND, false)

    fun attachView(view: View) {
        attachedViewRef = WeakReference(view)
    }

    fun detachView() {
        attachedViewRef?.clear()
        attachedViewRef = null
    }

    fun isUiSoundActive(): Boolean {
        val providerState = runCatching { isEnabledProvider() }.getOrDefault(false)
        return providerState && explicitSoundOptIn
    }

    fun setUiSoundOptIn(enabled: Boolean) {
        explicitSoundOptIn = enabled
        feedbackPrefs.edit().putBoolean(KEY_USER_OPTED_IN_SOUND, enabled).apply()
    }

    fun play(type: SfxType, force: Boolean = false) {
        val shouldPlaySoftClick = resolveShouldPlaySoftClick(type, force)
        if (type != SfxType.APP_LAUNCH || force) {
            performHaptic(type)
        }
        if (shouldPlaySoftClick) {
            playSoftSystemClick()
        }
    }

    fun performHaptic(type: SfxType) {
        val constant = when (type) {
            SfxType.APP_LAUNCH -> HapticFeedbackConstants.CLOCK_TICK
            SfxType.BUTTON_TAP -> HapticFeedbackConstants.KEYBOARD_TAP
            SfxType.TAB_SWITCH -> HapticFeedbackConstants.CLOCK_TICK
            SfxType.BUILD_START -> HapticFeedbackConstants.CONTEXT_CLICK
            SfxType.WARNING_ERROR -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.REJECT
                } else {
                    HapticFeedbackConstants.LONG_PRESS
                }
            }
            SfxType.BUILD_SUCCESS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    HapticFeedbackConstants.CONFIRM
                } else {
                    HapticFeedbackConstants.VIRTUAL_KEY
                }
            }
        }
        runOnMain {
            try {
                attachedViewRef?.get()?.performHapticFeedback(constant)
            } catch (_: Throwable) {
            }
        }
    }

    private fun resolveShouldPlaySoftClick(type: SfxType, force: Boolean): Boolean {
        if (force) return true
        if (type == SfxType.APP_LAUNCH) return false

        val providerEnabled = runCatching { isEnabledProvider() }.getOrDefault(false)
        val previous = lastObservedProviderState
        if (previous != null && previous != providerEnabled) {
            setUiSoundOptIn(providerEnabled)
        }
        lastObservedProviderState = providerEnabled

        return providerEnabled && explicitSoundOptIn
    }

    private fun playSoftSystemClick() {
        runOnMain {
            try {
                attachedViewRef?.get()?.playSoundEffect(SoundEffectConstants.CLICK)
            } catch (_: Throwable) {
            }
        }
    }

    private fun runOnMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainHandler.post(action)
        }
    }

    fun release() {
        detachView()
        mainHandler.removeCallbacksAndMessages(null)
    }

    companion object {
        private const val PREFS_NAME = "vortex_ui_feedback_prefs"
        private const val KEY_USER_OPTED_IN_SOUND = "ui_sound_effects_opted_in"
    }
}
