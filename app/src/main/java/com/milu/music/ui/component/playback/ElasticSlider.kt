package com.milu.music.ui.component.playback

import android.provider.Settings
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

private const val TAU = (Math.PI * 2).toFloat()
private const val FIXED_STEP_SECONDS = 1f / 240f
private const val MAX_FRAME_SECONDS = 1f / 20f

/**
 * Motion snapshot of the Vue Bits ElasticSlider spring system.
 *
 * [fraction] drives the animated fill, [stretch] is the rubber-band extension in pixels,
 * [side] is +1 when pulled past the end and -1 when pulled past the start, and [active]
 * blends [thickness] into [activeThickness].
 */
@Stable
data class ElasticMotion(
    val fraction: Float = 0f,
    val stretch: Float = 0f,
    val side: Int = 1,
    val active: Float = 0f,
)

/**
 * Compose port of https://vue-bits.dev/components/elastic-slider
 *
 * Keeps the original spring parameters:
 * fillOmega = TAU / (dragging ? 0.09 : 0.3), fillZeta = dragging ? 1 : 0.86,
 * stretchOmega = TAU / 0.42, stretchZeta = 1 - 0.9 * bounce,
 * activeOmega = TAU / 0.32, rubber = 2 * (1 / (1 + e^(-over / maxStretch)) - 0.5) * maxStretch.
 */
@Stable
class ElasticSliderState(
    val thickness: Dp = 6.dp,
    val activeThickness: Dp = 12.dp,
    val maxStretch: Dp = 50.dp,
    val bounce: Float = 0.5f,
    val restOpacity: Float = 0.7f,
    initialFraction: Float = 0f,
) {
    var motion by mutableStateOf(ElasticMotion(initialFraction.coerceIn(0f, 1f)))
        private set
    var isRunning by mutableStateOf(false)
        private set

    var targetFraction: Float = initialFraction.coerceIn(0f, 1f)
        private set

    private var fraction = initialFraction.coerceIn(0f, 1f)
    private var velocityFraction = 0f
    private var stretch = 0f
    private var velocityStretch = 0f
    private var active = 0f
    private var velocityActive = 0f
    private var activeGoal = 0f
    private var side = 1
    private var held = false
    private var dragging = false

    val isDragging: Boolean get() = dragging

    /** External value update (playback tick, system volume change). Ignored while dragging. */
    fun syncFraction(value: Float) {
        if (dragging) return
        targetFraction = value.coerceIn(0f, 1f)
        kick()
    }

    /** Explicit commit used on tap/selection; also kicks the fill spring. */
    fun commitFraction(value: Float): Float {
        targetFraction = value.coerceIn(0f, 1f)
        kick()
        return targetFraction
    }

    fun beginGesture(lengthPx: Float, initialFraction: Float? = null) {
        dragging = true
        activeGoal = 1f
        if (initialFraction != null) commitFraction(initialFraction)
        kick()
    }

    /** Absolute-position drag, matching Vue Bits jumpToClick = true. */
    fun dragToPosition(positionPx: Float, lengthPx: Float): Float =
        dragToFraction(positionPx / lengthPx.coerceAtLeast(1f), lengthPx)

    /**
     * Drag in normalized coordinates. Values outside 0..1 drive the rubber-band stretch
     * while the committed target stays clamped.
     */
    fun dragToFraction(rawFraction: Float, lengthPx: Float): Float {
        val over = when {
            rawFraction < 0f -> -rawFraction * lengthPx
            rawFraction > 1f -> (rawFraction - 1f) * lengthPx
            else -> 0f
        }
        val limit = max(0f, maxStretch.value)
        if (over > 0f && limit > 0f) {
            val nextSide = if (rawFraction < 0f) -1 else 1
            side = nextSide
            held = true
            stretch = rubber(over, limit)
            velocityStretch = 0f
        } else if (held) {
            held = false
        }
        return commitFraction(rawFraction)
    }

    fun endGesture() {
        dragging = false
        held = false
        activeGoal = 0f
        kick()
    }

    /** Small elastic kick when a step/volume button is pressed at either bound. */
    fun bump(bumpSide: Int) {
        if (maxStretch.value <= 0f || dragging || abs(velocityStretch) > 40f || abs(stretch) > 2f) return
        side = if (bumpSide >= 0) 1 else -1
        velocityStretch = maxStretch.value * 5.5f
        kick()
    }

    fun kick() {
        isRunning = true
    }

    /** Integrates the three coupled springs. Returns false once the system has settled. */
    fun advance(elapsedSeconds: Float, reduceMotion: Boolean = false): Boolean {
        if (reduceMotion) {
            fraction = targetFraction
            velocityFraction = 0f
            if (!held) {
                stretch = 0f
                velocityStretch = 0f
            }
            active = activeGoal
            velocityActive = 0f
            motion = ElasticMotion(fraction, stretch, side, active)
            isRunning = false
            return false
        }

        val total = elapsedSeconds.coerceIn(0f, MAX_FRAME_SECONDS)
        val steps = max(1, ceil(total / FIXED_STEP_SECONDS).toInt())
        val dt = total / steps
        val fillOmega = TAU / if (dragging) 0.09f else 0.3f
        val fillZeta = if (dragging) 1f else 0.86f
        val stretchOmega = TAU / 0.42f
        val stretchZeta = 1f - 0.9f * bounce.coerceIn(0f, 0.95f)
        val activeOmega = TAU / 0.32f
        repeat(steps) {
            velocityFraction += (-fillOmega * fillOmega * (fraction - targetFraction) -
                2f * fillZeta * fillOmega * velocityFraction) * dt
            fraction += velocityFraction * dt
            if (!held) {
                velocityStretch += (-stretchOmega * stretchOmega * stretch -
                    2f * stretchZeta * stretchOmega * velocityStretch) * dt
                stretch += velocityStretch * dt
            }
            velocityActive += (-activeOmega * activeOmega * (active - activeGoal) -
                2f * 0.9f * activeOmega * velocityActive) * dt
            active += velocityActive * dt
        }
        val settled = abs(fraction - targetFraction) < 0.0004f &&
            abs(velocityFraction) < 0.002f &&
            (held || (abs(stretch) < 0.05f && abs(velocityStretch) < 0.5f)) &&
            abs(active - activeGoal) < 0.002f &&
            abs(velocityActive) < 0.005f
        if (settled) {
            fraction = targetFraction
            velocityFraction = 0f
            active = activeGoal
            velocityActive = 0f
            if (!held) {
                stretch = 0f
                velocityStretch = 0f
            }
        }
        motion = ElasticMotion(fraction.coerceIn(-0.05f, 1.05f), stretch.coerceIn(-maxStretch.value * 1.2f, maxStretch.value * 1.2f), side, active)
        if (!settled || dragging) return true
        isRunning = false
        return false
    }

    private fun rubber(distance: Float, limit: Float): Float =
        if (limit > 0f) 2f * (1f / (1f + exp(-distance / limit)) - 0.5f) * limit else 0f
}

@Composable
fun rememberElasticSliderState(
    thickness: Dp = 6.dp,
    activeThickness: Dp = 12.dp,
    maxStretch: Dp = 50.dp,
    bounce: Float = 0.5f,
    restOpacity: Float = 0.7f,
    initialFraction: Float = 0f,
): ElasticSliderState = remember {
    ElasticSliderState(
        thickness = thickness,
        activeThickness = activeThickness,
        maxStretch = maxStretch,
        bounce = bounce,
        restOpacity = restOpacity,
        initialFraction = initialFraction,
    )
}

/** Drives the spring loop only while [ElasticSliderState.isRunning] is true. */
@Composable
fun ElasticSliderRunner(state: ElasticSliderState) {
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    val running = state.isRunning
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            val active = withFrameNanos { now ->
                val elapsed = if (lastNanos == 0L) 0f else (now - lastNanos) / 1_000_000_000f
                lastNanos = now
                state.advance(elapsed, reduceMotion)
            }
            if (!active) break
        }
    }
}

/**
 * Draws the elastic track: thickness grows with [ElasticMotion.active], the whole track
 * stretches along the pulled end and thins across by up to 22%, and the fill stays clipped
 * inside the stretched capsule.
 */
internal fun DrawScope.drawElasticSlider(
    state: ElasticSliderState,
    activeColor: Color,
    trackColor: Color,
    rtl: Boolean = false,
    opacityMultiplier: Float = 1f,
    onDrawGlow: (DrawScope.(motion: ElasticMotion, trackHeight: Float) -> Unit)? = null,
) {
    val length = size.width
    if (length <= 0f || size.height <= 0f) return
    val m = state.motion
    val baseThickness = state.thickness.toPx() + (state.activeThickness.toPx() - state.thickness.toPx()) * m.active
    val limit = state.maxStretch.toPx()
    val across = if (limit > 0f) 1f - 0.22f * (m.stretch / limit).coerceIn(-1f, 1f) else 1f
    val thickness = max(1f, baseThickness * across)
    val scaledLength = max(1f, length * (1f + m.stretch / length))
    // Vue Bits anchors scale origin on the pulled end; mirror for RTL.
    val logicalSide = if (rtl) -m.side else m.side
    val logicalTrackLeft = if (logicalSide > 0) 0f else length - scaledLength
    val top = ((size.height - thickness) / 2f)
    val corner = CornerRadius(thickness / 2f)
    val alpha = (state.restOpacity + (1f - state.restOpacity) * m.active) * opacityMultiplier

    fun screenLeftFor(logicalLeft: Float, logicalWidth: Float): Float =
        if (rtl) size.width - logicalLeft - logicalWidth else logicalLeft

    val trackLeft = screenLeftFor(logicalTrackLeft, scaledLength)
    drawRoundRect(
        color = trackColor.copy(alpha = trackColor.alpha * alpha),
        topLeft = Offset(trackLeft, top),
        size = Size(scaledLength, thickness),
        cornerRadius = corner,
    )
    // CSS clip-path inset(... round radius) leaves a capsule of at least one thickness
    // at zero progress; preserve that start cap for playback progress parity.
    val minCap = min(thickness, scaledLength)
    val fillWidth = (scaledLength * m.fraction.coerceIn(0f, 1f)).coerceIn(minCap, scaledLength)
    if (fillWidth > 0f) {
        val fillLeft = screenLeftFor(logicalTrackLeft, fillWidth)
        drawRoundRect(
            color = activeColor.copy(alpha = activeColor.alpha * alpha),
            topLeft = Offset(fillLeft, top),
            size = Size(fillWidth, thickness),
            cornerRadius = CornerRadius(min(thickness, fillWidth) / 2f),
        )
    }
    onDrawGlow?.invoke(this, m, thickness)
}

/**
 * Standalone elastic slider (used by the iOS volume bar). Handles tap-to-jump, drag,
 * vertical-scroll cancellation, rubber-band overscroll and accessibility setProgress.
 */
@Composable
fun ElasticSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeEnd: (Float) -> Unit,
    activeColor: Color,
    trackColor: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    state: ElasticSliderState = rememberElasticSliderState(),
) {
    ElasticSliderRunner(state)
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnChangeEnd by rememberUpdatedState(onValueChangeEnd)
    LaunchedEffect(currentValue) {
        if (!state.isDragging) state.syncFraction(currentValue)
    }
    Box(
        modifier = modifier
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(0f, 1f), 0f..1f)
                if (enabled) {
                    setProgress { target ->
                        val clamped = target.coerceIn(0f, 1f)
                        state.commitFraction(clamped)
                        currentOnChange(clamped)
                        currentOnChangeEnd(clamped)
                        true
                    }
                }
            }
            .elasticPointerInput(state, enabled, currentOnChange, currentOnChangeEnd)
            .drawBehind {
                drawElasticSlider(
                    state = state,
                    activeColor = activeColor,
                    trackColor = trackColor,
                    rtl = false,
                )
            },
    )
}

private fun Modifier.elasticPointerInput(
    state: ElasticSliderState,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeEnd: (Float) -> Unit,
): Modifier = pointerInput(enabled, state) {
    if (!enabled) return@pointerInput
    elasticGesture(state, onValueChange, onValueChangeEnd)
}

private suspend fun PointerInputScope.elasticGesture(
    state: ElasticSliderState,
    onValueChange: (Float) -> Unit,
    onValueChangeEnd: (Float) -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val length = size.width.coerceAtLeast(1).toFloat()
        state.beginGesture(length)
        val tapped = state.dragToPosition(down.position.x, length)
        onValueChange(tapped)
        down.consume()
        var isDragging = false
        try {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (change.isConsumed || event.changes.any { it.id != down.id && it.pressed }) break
                val horizontal = abs(change.position.x - down.position.x)
                val vertical = abs(change.position.y - down.position.y)
                if (!isDragging) {
                    if (vertical > horizontal && vertical >= viewConfiguration.touchSlop) break
                    isDragging = horizontal >= viewConfiguration.touchSlop
                }
                if (!change.pressed) break
                val next = state.dragToPosition(change.position.x, length)
                onValueChange(next)
                change.consume()
            }
        } finally {
            val released = state.targetFraction
            state.endGesture()
            onValueChangeEnd(released)
        }
    }
}
