package com.vortexstudio.ai.audio

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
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
    val soundManager = SoundManager(context)

    @Volatile
    private var attachedViewRef: WeakReference<View>? = null

    fun attachView(view: View) {
        attachedViewRef = WeakReference(view)
    }

    fun detachView() {
        attachedViewRef?.clear()
        attachedViewRef = null
    }

    fun isUiSoundActive(): Boolean {
        return runCatching { isEnabledProvider() }.getOrDefault(false)
    }

    fun setUiSoundOptIn(enabled: Boolean) {
        if (enabled) {
            soundManager.playTap()
        }
    }

    fun play(type: SfxType, force: Boolean = false) {
        if (type != SfxType.APP_LAUNCH || force) {
            performHaptic(type)
        }
        val shouldPlay = force || runCatching { isEnabledProvider() }.getOrDefault(false)
        if (shouldPlay) {
            when (type) {
                SfxType.APP_LAUNCH -> soundManager.playAppLaunch()
                SfxType.BUTTON_TAP -> soundManager.playTap()
                SfxType.TAB_SWITCH -> soundManager.playTabSwitch()
                SfxType.BUILD_START -> soundManager.playBuildStart()
                SfxType.WARNING_ERROR -> soundManager.playError()
                SfxType.BUILD_SUCCESS -> soundManager.playBuildSuccess()
            }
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

    private fun runOnMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            mainHandler.post(action)
        }
    }

    fun release() {
        detachView()
        soundManager.release()
        mainHandler.removeCallbacksAndMessages(null)
    }
}
