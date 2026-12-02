package vn.noteri.feature.editor.canvas

import androidx.ink.brush.BrushBehavior
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.BrushPaint
import androidx.ink.brush.BrushTip
import androidx.ink.brush.EasingFunction
import androidx.ink.brush.ExperimentalInkCustomBrushApi
import androidx.ink.brush.InputToolType
import androidx.ink.brush.StockBrushes
import vn.noteri.feature.editor.input.WritingFeel as F

/**
 * "Bút mực": a gel/ballpoint feel built from Ink brush behaviours. Size follows pressure (damped), fast strokes
 * thin a little, and both ends taper gently. Finger input has no pressure, so it gets only the speed and taper
 * behaviours and still looks alive. Falls back to the stock pressure pen if the custom API refuses.
 */
object InkPenBrush {
    val family: BrushFamily by lazy { runCatching { build() }.getOrElse { StockBrushes.pressurePen() } }

    @OptIn(ExperimentalInkCustomBrushApi::class)
    private fun build(): BrushFamily {
        val pressure = BrushBehavior.builder()
            .setSource(BrushBehavior.Source.NORMALIZED_PRESSURE)
            .setSourceValueRangeStart(0f).setSourceValueRangeEnd(1f)
            .setTarget(BrushBehavior.Target.SIZE_MULTIPLIER)
            .setTargetModifierRangeStart(F.PRESSURE_MIN).setTargetModifierRangeEnd(F.PRESSURE_MAX)
            .setSourceOutOfRangeBehavior(BrushBehavior.OutOfRange.CLAMP)
            .setResponseCurve(EasingFunction.Predefined.EASE_IN_OUT)
            .setResponseTimeMillis(F.PRESSURE_DAMP_MS)
            .setEnabledToolTypes(setOf(InputToolType.STYLUS))
            .build()
        val speed = BrushBehavior.builder()
            .setSource(BrushBehavior.Source.INPUT_SPEED_IN_CENTIMETERS_PER_SECOND)
            .setSourceValueRangeStart(F.SPEED_SLOW_CM).setSourceValueRangeEnd(F.SPEED_FAST_CM)
            .setTarget(BrushBehavior.Target.SIZE_MULTIPLIER)
            .setTargetModifierRangeStart(1f).setTargetModifierRangeEnd(F.SPEED_THIN)
            .setSourceOutOfRangeBehavior(BrushBehavior.OutOfRange.CLAMP)
            .setResponseCurve(EasingFunction.Predefined.LINEAR)
            .setResponseTimeMillis(F.SPEED_DAMP_MS)
            .build()
        val taperStart = BrushBehavior.builder()
            .setSource(BrushBehavior.Source.INPUT_DISTANCE_TRAVELED_IN_CENTIMETERS)
            .setSourceValueRangeStart(0f).setSourceValueRangeEnd(F.TAPER_START_CM)
            .setTarget(BrushBehavior.Target.SIZE_MULTIPLIER)
            .setTargetModifierRangeStart(F.TAPER_START_MIN).setTargetModifierRangeEnd(1f)
            .setSourceOutOfRangeBehavior(BrushBehavior.OutOfRange.CLAMP)
            .setResponseCurve(EasingFunction.Predefined.EASE_OUT)
            .build()
        val taperEnd = BrushBehavior.builder()
            .setSource(BrushBehavior.Source.DISTANCE_REMAINING_IN_MULTIPLES_OF_BRUSH_SIZE)
            .setSourceValueRangeStart(0f).setSourceValueRangeEnd(F.TAPER_END_SIZES)
            .setTarget(BrushBehavior.Target.SIZE_MULTIPLIER)
            .setTargetModifierRangeStart(F.TAPER_END_MIN).setTargetModifierRangeEnd(1f)
            .setSourceOutOfRangeBehavior(BrushBehavior.OutOfRange.CLAMP)
            .setResponseCurve(EasingFunction.Predefined.EASE_OUT)
            .build()
        val tip = BrushTip(
            scaleX = 1f, scaleY = 1f, cornerRounding = 1f, slantDegrees = 0f, pinch = 0f, rotationDegrees = 0f,
            particleGapDistanceScale = 0f, particleGapDurationMillis = 0L,
            behaviors = listOf(pressure, speed, taperStart, taperEnd),
        )
        return BrushFamily(tip, BrushPaint(), "noteri:but-muc")
    }
}
