package dev.kalle.training

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

/** Matches Book Reader's bookshelf DETENT: a 32% low tick, at most once every 38 ms. */
internal class ScrollHaptics(context: Context) {
    private val vibrator = runCatching {
        if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        else @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
    }.getOrNull()?.takeIf { it.hasVibrator() }
    private val lowTick = Build.VERSION.SDK_INT >= 31 &&
        vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK) == true
    private var last = 0L

    fun tick(view: View) {
        val now = SystemClock.uptimeMillis()
        if (now - last < 38) return
        last = now
        if (lowTick && vibrator != null && Build.VERSION.SDK_INT >= 31) {
            val effect = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, .32f).compose()
            if (Build.VERSION.SDK_INT >= 33) vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
            else vibrator.vibrate(effect)
        } else view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
}
