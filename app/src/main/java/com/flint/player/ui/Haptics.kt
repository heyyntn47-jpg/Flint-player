// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 heyyntn47

package com.flint.player.ui

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.flint.player.data.Prefs

/**
 * The app's own haptics. Compose's built in haptics go through the view, which many phones ignore
 * (they need the system "touch feedback" switch on, and some skip the light text handle tick the
 * app asks for). This talks to the vibrator directly, with a short, soft tick.
 *
 * Taps and sliders get a tick, a long press gets a slightly firmer click. Calls that come too
 * fast (a slider being dragged) are thinned out so it never turns into a buzz.
 */
class FlintHaptics(context: Context) : HapticFeedback {

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Throwable) {
        null
    }

    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private var lastAt = 0L

    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
        if (!Prefs.hapticsEnabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return

        val now = SystemClock.uptimeMillis()
        if (now - lastAt < MIN_GAP_MS) return
        lastAt = now

        val firm = hapticFeedbackType == HapticFeedbackType.LongPress
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                @Suppress("DEPRECATION")
                v.vibrate(effect(v, firm), attributes)
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(if (firm) 18L else 10L)
            }
        } catch (_: Throwable) {
            // No vibrator permission or a busy motor: a missed tick is fine
        }
    }

    private fun effect(v: Vibrator, firm: Boolean): VibrationEffect {
        if (Build.VERSION.SDK_INT >= 29) {
            return VibrationEffect.createPredefined(
                if (firm) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK
            )
        }
        // Older phones: a short pulse, soft where the motor lets us pick the strength
        val ms = if (firm) 18L else 10L
        val amplitude = if (v.hasAmplitudeControl()) (if (firm) 90 else 55) else VibrationEffect.DEFAULT_AMPLITUDE
        return VibrationEffect.createOneShot(ms, amplitude)
    }

    private companion object {
        const val MIN_GAP_MS = 40L
    }
}
