package com.milu.music.ui.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text
import java.text.NumberFormat
import kotlin.math.pow

/**
 * Compose port of Vue Bits "Pulse Heart" (https://vue-bits.dev/micro/pulse-heart).
 *
 * The heart contracts to 30% (dot), flips color and count at the 40% mark, then
 * springs back with overshoot; the count rolls vertically over 350ms.
 * Total duration 560ms, beat 3%.
 */
@Composable
fun PulseHeartLikeButton(
    liked: Boolean,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 18.dp,
    idleColor: Color = Color(0xFF8B8B93),
    likedColor: Color = CloudLikeRed,
    fontSize: androidx.compose.ui.unit.TextUnit = 11.sp,
    zeroLabel: String? = null,
) {
    val textColor = if (liked) likedColor else idleColor
    var shownLiked by remember { mutableStateOf(liked) }
    var shownCount by remember { mutableStateOf(count) }
    var rollUp by remember { mutableStateOf(true) }
    val progress = remember { Animatable(0f) }

    LaunchedEffect(liked, count) {
        if (liked == shownLiked && count == shownCount) return@LaunchedEffect
        val targetLiked = liked
        val targetCount = count
        rollUp = targetCount > shownCount
        progress.snapTo(0f)
        var swapped = false
        progress.animateTo(1f, animationSpec = tween(560, easing = LinearEasing)) {
            if (!swapped && value >= 0.4f) {
                swapped = true
                shownLiked = targetLiked
                shownCount = targetCount
            }
        }
        shownLiked = targetLiked
        shownCount = targetCount
    }

    // Vue Bits swellOf(t, overshoot = 1.7), OUT = 0.4, dotSize = 0.3.
    val p = progress.value
    val swell = when {
        p <= 0f -> 0f
        p < 0.4f -> 1f - (1f - p / 0.4f).pow(3)
        else -> {
            val u = (p - 0.4f) / 0.6f - 1f
            val back = 1f + 2.7f * u.pow(3) + 1.7f * u.pow(2)
            1f - back
        }
    }
    val heartScale = (1f - 0.7f * swell).coerceIn(0.15f, 1.35f)
    val currentColor = if (shownLiked) likedColor else idleColor

    Row(
        modifier = modifier.clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (shownLiked) CloudHeartFilled else CloudHeartOutline,
            contentDescription = "点赞",
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer {
                    scaleX = heartScale
                    scaleY = heartScale
                },
            tint = currentColor,
        )
        val displayText = if (shownCount > 0) {
            NumberFormat.getIntegerInstance().format(shownCount)
        } else zeroLabel
        if (!displayText.isNullOrEmpty()) {
            Spacer(Modifier.width(if (iconSize >= 18.dp) 3.dp else 4.dp))
            AnimatedContent(
                targetState = displayText,
                transitionSpec = {
                    (slideInVertically { if (rollUp) it else -it } + fadeIn(tween(350))) togetherWith
                        (slideOutVertically { if (rollUp) -it else it } + fadeOut(tween(350)))
                },
                label = "pulseHeartCount",
            ) { text ->
                Text(
                    text = text,
                    fontSize = fontSize,
                    color = if (shownLiked) textColor else idleColor,
                )
            }
        }
    }
}
