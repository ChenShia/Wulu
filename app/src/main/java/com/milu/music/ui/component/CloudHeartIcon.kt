package com.milu.music.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/** NetEase Cloud Music "喜欢" heart: plump twin lobes, soft cleft, pointed tip. */
val CloudHeartFilled: ImageVector by lazy {
    ImageVector.Builder(
        name = "CloudHeartFilled",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).path(
        fill = SolidColor(Color.White),
        fillAlpha = 1f,
        stroke = null,
        pathFillType = PathFillType.NonZero,
    ) {
        moveTo(12f, 20.8f)
        curveTo(11.55f, 20.8f, 3.1f, 15.15f, 2.35f, 9.85f)
        curveTo(1.85f, 6.35f, 4.35f, 3.35f, 7.75f, 3.35f)
        curveTo(9.65f, 3.35f, 11.2f, 4.3f, 12f, 5.65f)
        curveTo(12.8f, 4.3f, 14.35f, 3.35f, 16.25f, 3.35f)
        curveTo(19.65f, 3.35f, 22.15f, 6.35f, 21.65f, 9.85f)
        curveTo(20.9f, 15.15f, 12.45f, 20.8f, 12f, 20.8f)
        close()
    }.build()
}

val CloudHeartOutline: ImageVector by lazy {
    ImageVector.Builder(
        name = "CloudHeartOutline",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).path(
        fill = null,
        stroke = SolidColor(Color.White),
        strokeAlpha = 1f,
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) {
        moveTo(12f, 20.8f)
        curveTo(11.55f, 20.8f, 3.1f, 15.15f, 2.35f, 9.85f)
        curveTo(1.85f, 6.35f, 4.35f, 3.35f, 7.75f, 3.35f)
        curveTo(9.65f, 3.35f, 11.2f, 4.3f, 12f, 5.65f)
        curveTo(12.8f, 4.3f, 14.35f, 3.35f, 16.25f, 3.35f)
        curveTo(19.65f, 3.35f, 22.15f, 6.35f, 21.65f, 9.85f)
        curveTo(20.9f, 15.15f, 12.45f, 20.8f, 12f, 20.8f)
        close()
    }.build()
}

val CloudLikeRed = Color(0xFFFF4D6D)

/**
 * Animated 喜欢 heart ported from UseAnimations' Heart Lottie (MIT).
 * 30fps / 10 frames = 0.33s click-toggle: the outlined heart bounces 100% -> 90% -> 100%
 * while the filled heart pops from 50% to 100% and fades in between frames 2 and 7.
 * Path coordinates are baked in 24x24 space so Canvas is always perfectly centered.
 */
private val HeartUseAnimationsPath24 = Path().apply {
    moveTo(20.840f, 4.918f)
    cubicTo(18.693f, 2.770f, 15.209f, 2.769f, 13.061f, 4.917f)
    cubicTo(13.061f, 4.917f, 13.060f, 4.918f, 13.059f, 4.918f)
    cubicTo(13.059f, 4.918f, 11.999f, 5.978f, 11.999f, 5.978f)
    cubicTo(11.999f, 5.978f, 10.939f, 4.918f, 10.939f, 4.918f)
    cubicTo(8.791f, 2.770f, 5.309f, 2.770f, 3.160f, 4.918f)
    cubicTo(1.012f, 7.066f, 1.012f, 10.550f, 3.160f, 12.698f)
    cubicTo(3.160f, 12.698f, 4.219f, 13.758f, 4.219f, 13.758f)
    cubicTo(4.219f, 13.758f, 11.999f, 21.539f, 11.999f, 21.539f)
    cubicTo(11.999f, 21.539f, 19.779f, 13.758f, 19.779f, 13.758f)
    cubicTo(19.779f, 13.758f, 20.840f, 12.698f, 20.840f, 12.698f)
    cubicTo(22.988f, 10.551f, 22.989f, 7.068f, 20.842f, 4.920f)
    cubicTo(20.841f, 4.919f, 20.841f, 4.919f, 20.840f, 4.918f)
    close()
}

@Composable
fun AnimatedHeartIcon(
    liked: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    outlineColor: Color = color,
) {
    val progress = remember { Animatable(if (liked) 1f else 0f) }
    LaunchedEffect(liked) {
        progress.animateTo(
            targetValue = if (liked) 1f else 0f,
            animationSpec = tween(durationMillis = 333, easing = FastOutSlowInEasing),
        )
    }
    val p = progress.value
    val outlineScale = 1f - 0.1f * (1f - kotlin.math.abs(p * 2f - 1f))
    val fillT = ((p - 0.2f) / 0.8f).coerceIn(0f, 1f)
    val fillAlpha = ((p - 0.2f) / 0.5f).coerceIn(0f, 1f)
    val fillScale = 0.5f + 0.5f * fillT
    // Once liked, the red fill replaces the white outline completely (no white halo).
    val outlineAlpha = (1f - fillAlpha).coerceIn(0f, 1f)
    val resolvedOutlineColor = androidx.compose.ui.graphics.lerp(outlineColor, color, fillT)
        .copy(alpha = outlineColor.alpha * outlineAlpha)
    androidx.compose.foundation.layout.Box(
        modifier = modifier,
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        if (outlineAlpha > 0f) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        scaleX = outlineScale
                        scaleY = outlineScale
                    },
            ) {
                val unit = size.minDimension / 24f
                scale(scaleX = unit, scaleY = unit, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                    drawPath(
                        path = HeartUseAnimationsPath24,
                        color = resolvedOutlineColor,
                        style = Stroke(
                            width = 2.1f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )
                }
            }
        }
        if (fillAlpha > 0f) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        scaleX = fillScale
                        scaleY = fillScale
                    },
            ) {
                val unit = size.minDimension / 24f
                scale(scaleX = unit, scaleY = unit, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                    drawPath(
                        path = HeartUseAnimationsPath24,
                        color = color.copy(alpha = fillAlpha),
                        style = Fill,
                    )
                }
            }
        }
    }
}
