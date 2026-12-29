package com.example.calculator.ui.common

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import com.example.calculator.R

/**
 * Null-safe API 31+ haptic and clipboard helpers with cached vibrator, attributes, and effects
 * to avoid per-press Binder capability queries and allocations.
 */
object PlatformFeedback {
    private const val DEFAULT_AMPLITUDE = 150
    private const val TAP_CLICK_SCALE = 0.65f
    private const val TAP_TICK_SCALE = 0.85f
    private const val CONFIRM_CLICK_SCALE = 0.85f
    private const val ACTION_CLICK_SCALE = 1.0f
    private const val ACTION_THUD_SCALE = 0.90f

    private const val TAP_FALLBACK_DURATION_MS = 12L
    private const val TAP_FALLBACK_AMPLITUDE = 150
    private const val CONFIRM_FALLBACK_DURATION_MS = 18L
    private const val CONFIRM_FALLBACK_AMPLITUDE = 200
    private const val ACTION_FALLBACK_DURATION_MS = 30L
    private const val ACTION_FALLBACK_AMPLITUDE = 255

    private class HapticEngine(
        val vibrator: Vibrator,
        val hasAmplitudeControl: Boolean,
        val tapEffect: VibrationEffect,
        val confirmEffect: VibrationEffect,
        val actionEffect: VibrationEffect,
        val touchAttributes: VibrationAttributes?
    )

    @Volatile
    private var cachedEngine: HapticEngine? = null

    fun tap(context: Context) {
        val engine = engineFor(context) ?: return
        vibrateEffect(engine, engine.tapEffect)
    }

    fun confirm(context: Context) {
        val engine = engineFor(context) ?: return
        vibrateEffect(engine, engine.confirmEffect)
    }

    fun action(context: Context) {
        val engine = engineFor(context) ?: return
        vibrateEffect(engine, engine.actionEffect)
    }

    fun vibrate(context: Context, durationMs: Long, amplitude: Int = DEFAULT_AMPLITUDE) {
        val engine = engineFor(context) ?: return
        val resolvedAmplitude = resolveAmplitude(engine.hasAmplitudeControl, amplitude)
        vibrateEffect(engine, VibrationEffect.createOneShot(durationMs, resolvedAmplitude))
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return
        manager.setPrimaryClip(ClipData.newPlainText(label, trimmed))
        confirm(context)
        Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
    }

    private fun engineFor(context: Context): HapticEngine? {
        cachedEngine?.let { return it }
        synchronized(this) {
            cachedEngine?.let { return it }
            val appContext = context.applicationContext ?: context
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE)
                as? VibratorManager ?: return null
            val vibrator = manager.defaultVibrator
            if (!vibrator.hasVibrator()) return null

            val hasAmp = vibrator.hasAmplitudeControl()
            val clickSupported = vibrator.areAllPrimitivesSupported(
                VibrationEffect.Composition.PRIMITIVE_CLICK
            )
            val tickSupported = vibrator.areAllPrimitivesSupported(
                VibrationEffect.Composition.PRIMITIVE_TICK
            )
            val thudSupported = vibrator.areAllPrimitivesSupported(
                VibrationEffect.Composition.PRIMITIVE_THUD
            )

            val tapEffect = when {
                clickSupported -> VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, TAP_CLICK_SCALE)
                    .compose()
                tickSupported -> VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, TAP_TICK_SCALE)
                    .compose()
                else -> VibrationEffect.createOneShot(
                    TAP_FALLBACK_DURATION_MS,
                    resolveAmplitude(hasAmp, TAP_FALLBACK_AMPLITUDE)
                )
            }

            val confirmEffect = if (clickSupported) {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, CONFIRM_CLICK_SCALE)
                    .compose()
            } else {
                VibrationEffect.createOneShot(
                    CONFIRM_FALLBACK_DURATION_MS,
                    resolveAmplitude(hasAmp, CONFIRM_FALLBACK_AMPLITUDE)
                )
            }

            val actionEffect = if (clickSupported && thudSupported) {
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, ACTION_CLICK_SCALE)
                    .addPrimitive(
                        VibrationEffect.Composition.PRIMITIVE_THUD,
                        ACTION_THUD_SCALE,
                        0
                    )
                    .compose()
            } else if (
                vibrator.areAllEffectsSupported(VibrationEffect.EFFECT_HEAVY_CLICK) ==
                Vibrator.VIBRATION_EFFECT_SUPPORT_YES
            ) {
                VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
            } else {
                VibrationEffect.createOneShot(
                    ACTION_FALLBACK_DURATION_MS,
                    resolveAmplitude(hasAmp, ACTION_FALLBACK_AMPLITUDE)
                )
            }

            val touchAttributes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH)
            } else {
                null
            }

            return HapticEngine(
                vibrator = vibrator,
                hasAmplitudeControl = hasAmp,
                tapEffect = tapEffect,
                confirmEffect = confirmEffect,
                actionEffect = actionEffect,
                touchAttributes = touchAttributes
            ).also { cachedEngine = it }
        }
    }

    private fun vibrateEffect(engine: HapticEngine, effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            engine.touchAttributes != null
        ) {
            engine.vibrator.vibrate(effect, engine.touchAttributes)
        } else {
            engine.vibrator.vibrate(effect)
        }
    }

    private fun resolveAmplitude(hasAmplitudeControl: Boolean, amplitude: Int): Int {
        return if (hasAmplitudeControl) {
            amplitude.coerceIn(1, 255)
        } else {
            VibrationEffect.DEFAULT_AMPLITUDE
        }
    }
}
