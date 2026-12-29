package com.milu.music.ui.component.playback

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.milu.music.model.PlayerWeatherMode
import kotlinx.coroutines.isActive
import kotlin.random.Random

private data class WeatherParticle(
    val x: Float,
    val y: Float,
    val speed: Float,
    val size: Float,
    val color: Color,
)

/**
 * 播放页降雪 / 降雨粒子覆盖层：
 * - 全屏粒子由 AliveSmusic 的确定性粒子场驱动（雪飘 + 风摆，雨斜落 + 拉丝）；
 * - 点按进度条时触发一次清理飞溅；
 * - 纯 Canvas 绘制，所有动画状态仅在绘制阶段读取，不触发页面重组，且不拦截触摸事件。
 */
@Composable
internal fun PlayerWeatherEffect(
    mode: PlayerWeatherMode,
    progressRect: Rect?,
    clearToken: Int,
    modifier: Modifier = Modifier,
    dark: Boolean = true,
) {
    if (mode == PlayerWeatherMode.NONE) return
    // Long linear tween ticks at the display refresh rate without wrapping during playback.
    val tickState = rememberInfiniteTransition(label = "playerWeatherTick").animateFloat(
        initialValue = 0f,
        targetValue = 1_000_000f,
        animationSpec = infiniteRepeatable(tween(1_000_000, easing = LinearEasing), RepeatMode.Restart),
        label = "playerWeatherTick",
    )
    val clearFlashState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(clearToken, mode) {
        clearFlashState.value = 1f
        while (isActive) {
            kotlinx.coroutines.delay(16)
            val next = clearFlashState.value - 0.06f
            clearFlashState.value = next.coerceAtLeast(0f)
            if (next <= 0f) break
        }
    }
    val startMs = remember(mode) { android.os.SystemClock.elapsedRealtime() }
    val rain = mode == PlayerWeatherMode.RAIN
    val tint = if (dark) Color.White else Color(0xFF3E4A5C)
    val particles = remember(mode, tint) {
        val r = Random(if (rain) 907 else 317)
        List(if (rain) 88 else 72) {
            val alpha = if (rain) 0.14f + r.nextFloat() * 0.16f else 0.28f + r.nextFloat() * 0.40f
            WeatherParticle(
                x = r.nextFloat(),
                y = r.nextFloat(),
                speed = if (rain) 0.55f + r.nextFloat() * 0.45f else 0.10f + r.nextFloat() * 0.14f,
                size = if (rain) 0.6f + r.nextFloat() * 0.9f else 0.5f + r.nextFloat(),
                color = tint.copy(alpha = alpha),
            )
        }
    }
    Canvas(modifier.fillMaxSize()) {
        tickState.value
        val t = (android.os.SystemClock.elapsedRealtime() - startMs) / 1_000f
        val px = 1.dp.toPx()
        drawParticles(particles, t, rain, px)
        val clearFlash = clearFlashState.value
        if (clearFlash > 0f && progressRect != null && progressRect.width > 0f) {
            val progress = 1f - clearFlash
            val cx = progressRect.center.x
            val cy = progressRect.center.y
            val flashColor = tint.copy(alpha = 0.55f * clearFlash)
            for (i in 0..11) {
                val angle = (i / 12f) * kotlin.math.PI.toFloat() * 2f
                val dist = (10f + 42f * progress) * px
                val radius = (2.6f * clearFlash * px).coerceAtLeast(0.4f)
                drawCircle(
                    color = flashColor,
                    radius = radius,
                    center = Offset(cx + kotlin.math.cos(angle) * dist, cy + kotlin.math.sin(angle) * dist),
                )
            }
        }
    }
}

private fun DrawScope.drawParticles(
    particles: List<WeatherParticle>,
    t: Float,
    rain: Boolean,
    px: Float,
) {
    for (index in particles.indices) {
        val p = particles[index]
        val y = ((p.y + t * p.speed * if (rain) 1.35f else 0.42f) % 1f) * size.height
        val drift = if (rain) -0.06f * t else 0.028f * kotlin.math.sin(t * 0.55f + index)
        val x = (((p.x + drift) % 1f) + 1f) % 1f * size.width
        if (rain) {
            val length = (10f + p.size * 12f) * px
            drawLine(
                color = p.color,
                start = Offset(x, y),
                end = Offset(x - 5f * px, y + length),
                strokeWidth = (0.7f + p.size * 0.45f) * px,
            )
        } else {
            drawCircle(
                color = p.color,
                radius = p.size * 1.9f * px,
                center = Offset(x, y),
            )
        }
    }
}
