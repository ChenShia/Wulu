package com.milu.music.ui.component.animation

import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density

/**
 * Motion token scale ported from https://transitions.dev/skill.html (`_root.css`).
 * Match on usage, not raw numbers. Every transition in this file reads from this scale.
 */
object MotionTokens {
    // Durations (ms)
    const val DurationStagger = 40
    const val DurationMicro = 80
    const val DurationQuick = 150
    const val DurationFast = 250
    const val DurationMedium = 350
    const val DurationSlow = 400
    const val DurationVerySlow = 500

    // Easings — CSS cubic-bezier equivalents
    val EaseSmoothOut: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val EaseInOut: Easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
    val EaseOut: Easing = CubicBezierEasing(0f, 0f, 0.58f, 1f)
    val EaseLinear: Easing = LinearEasing
    val EaseBounce: Easing = CubicBezierEasing(0.34f, 1.36f, 0.64f, 1f)
    val EaseBounceStrong: Easing = CubicBezierEasing(0.34f, 3.85f, 0.64f, 1f)

    // Distances
    val DistanceMicro: Dp = 4.dp
    val DistanceSmall: Dp = 6.dp
    val DistanceBase: Dp = 8.dp
    val DistanceMedium: Dp = 12.dp
    val DistanceLarge: Dp = 30.dp

    // Scales
    const val ScaleLarge = 0.96f
    const val ScaleMedium = 0.97f
    const val ScaleSmall = 0.98f
    const val ScaleTiny = 0.99f

    // Blurs
    val BlurSmall: Dp = 2.dp
    val BlurMedium: Dp = 3.dp
    val BlurLarge: Dp = 8.dp

    // Aliases for the Compose easing names used by the legacy spring specs.
    val SmoothOut = EaseSmoothOut
    val StandardInOut = FastOutSlowInEasing
    val Decelerate = LinearOutSlowInEasing
}

/** Mirrors the `prefers-reduced-motion: reduce` guard shipped with every recipe. */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

/** 04-text-states-swap: old text exits up with blur, new text enters from below. */
fun textStatesSwapTransition(
    reducedMotion: Boolean = false,
    density: Density = Density(1f),
): ContentTransform {
    if (reducedMotion) return fadeIn(tween(0)) togetherWith fadeOut(tween(0))
    val duration = MotionTokens.DurationQuick
    val easing = MotionTokens.EaseInOut
    val distance = with(density) { MotionTokens.DistanceMicro.roundToPx() }
    return (
        fadeIn(tween(duration, easing = easing)) +
            slideInVertically(tween(duration, easing = easing)) { distance }
        ).togetherWith(
        fadeOut(tween(duration, easing = easing)) +
            slideOutVertically(tween(duration, easing = easing)) { -distance },
    )
}

/** Modifier that applies the recipe's 2dp exit blur to the outgoing text in [textStatesSwapTransition]. */
fun Modifier.textStatesSwapBlur(isEntering: Boolean, reducedMotion: Boolean = false): Modifier =
    if (!reducedMotion && !isEntering) blur(MotionTokens.BlurSmall) else this

/** 09-icon-swap: matching icon fades in; other fades out with scale 0.25. */
fun iconSwapTransition(reducedMotion: Boolean = false): ContentTransform {
    if (reducedMotion) return fadeIn(tween(0)) togetherWith fadeOut(tween(0))
    val duration = MotionTokens.DurationFast
    val easing = MotionTokens.EaseInOut
    return (
        fadeIn(tween(duration, easing = easing)) +
            scaleIn(tween(duration, easing = easing), initialScale = 0.88f)
        ).togetherWith(
        fadeOut(tween(duration, easing = easing)) +
            scaleOut(tween(duration, easing = easing), targetScale = 0.25f),
    )
}

/** 05-menu-dropdown / 06-modal: origin-aware surface scale, quick close, fast open. */
fun surfaceScaleEnter(reducedMotion: Boolean = false): EnterTransition =
    if (reducedMotion) fadeIn(tween(0))
    else fadeIn(tween(MotionTokens.DurationFast, easing = MotionTokens.EaseSmoothOut)) +
        scaleIn(
            tween(MotionTokens.DurationFast, easing = MotionTokens.EaseSmoothOut),
            initialScale = MotionTokens.ScaleMedium,
        )

fun surfaceScaleExit(reducedMotion: Boolean = false): ExitTransition =
    if (reducedMotion) fadeOut(tween(0))
    else fadeOut(tween(MotionTokens.DurationQuick, easing = MotionTokens.EaseSmoothOut)) +
        scaleOut(
            tween(MotionTokens.DurationQuick, easing = MotionTokens.EaseSmoothOut),
            targetScale = MotionTokens.ScaleTiny,
        )

/** 22-toast: rises in with fade + slight scale + cross-blur, leaves on the quick clock. */
fun toastEnterTransition(
    reducedMotion: Boolean = false,
    density: Density = Density(1f),
): EnterTransition =
    if (reducedMotion) fadeIn(tween(0))
    else fadeIn(tween(MotionTokens.DurationSlow, easing = MotionTokens.EaseSmoothOut)) +
        androidx.compose.animation.slideInVertically(
            tween(MotionTokens.DurationSlow, easing = MotionTokens.EaseSmoothOut),
        ) { with(density) { MotionTokens.DistanceBase.roundToPx() } } +
        scaleIn(
            tween(MotionTokens.DurationSlow, easing = MotionTokens.EaseSmoothOut),
            initialScale = MotionTokens.ScaleMedium,
        )

fun toastExitTransition(
    reducedMotion: Boolean = false,
    density: Density = Density(1f),
): ExitTransition =
    if (reducedMotion) fadeOut(tween(0))
    else fadeOut(tween(MotionTokens.DurationMedium, easing = MotionTokens.EaseSmoothOut)) +
        androidx.compose.animation.slideOutVertically(
            tween(MotionTokens.DurationMedium, easing = MotionTokens.EaseSmoothOut),
        ) { with(density) { MotionTokens.DistanceBase.roundToPx() } } +
        scaleOut(
            tween(MotionTokens.DurationMedium, easing = MotionTokens.EaseSmoothOut),
            targetScale = MotionTokens.ScaleMedium,
        )

/** Helper for state-swapped text with the 04 recipe's exit blur baked in. */
@Composable
fun <T> TransitionText(
    targetState: T,
    label: String = "transitionText",
    content: @Composable (T) -> Unit,
) {
    val reducedMotion = rememberReducedMotion()
    val density = LocalDensity.current
    androidx.compose.animation.AnimatedContent(
        targetState = targetState,
        transitionSpec = { textStatesSwapTransition(reducedMotion, density) },
        label = label,
    ) { state ->
        Box(modifier = Modifier.textStatesSwapBlur(isEntering = state == targetState, reducedMotion = reducedMotion)) {
            content(state)
        }
    }
}
