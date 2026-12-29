package com.milu.music.ui.component.playback

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.milu.music.R
import com.milu.music.ui.component.Icon
import kotlinx.coroutines.launch
import android.provider.Settings

/**
 * Jetpack Compose port of the playback-control interaction design documented in
 * kmgcc/melismakit `MelismaControls` (Documentation/CONTROLS.md, Apache-2.0 repo but
 * Apple Swift/Metal only, so it cannot be linked into an Android APK).
 *
 * Implements the two signature behaviours:
 * - Play/Pause: exit symbol scale+fade out (0.19s, bounce 0.12), entering symbol delayed
 *   40ms scale 0.05 -> 1 with spring (0.45s, bounce 0.40); reduced motion -> 0.16s crossfade.
 * - Skip: three-arrow relay `[standby, gliding, exiting]` driven by a 0.48s bounce-0.45
 *   spring with continuous geometry at progress 0 and 1.
 */

@Composable
private fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

@Composable
internal fun MelismaPlayPauseSymbol(
    playWhenReady: Boolean,
    tint: Color,
    iconSize: Dp,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    AnimatedContent(
        modifier = modifier,
        targetState = playWhenReady,
        transitionSpec = {
            if (reduceMotion) {
                (fadeIn(tween(160)) togetherWith fadeOut(tween(160)))
            } else {
                val enter: EnterTransition = scaleIn(
                    initialScale = 0.05f,
                    animationSpec = spring(dampingRatio = 0.45f, stiffness = 190f),
                ) + fadeIn(tween(180, delayMillis = 40))
                val exit: ExitTransition = scaleOut(
                    targetScale = 0.05f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 340f),
                ) + fadeOut(tween(160))
                enter togetherWith exit
            }
        },
        label = "melismaPlayPauseHandoff",
    ) { playing ->
        Icon(
            painter = painterResource(
                if (playing) R.drawable.ic_player_pause else R.drawable.ic_player_play,
            ),
            contentDescription = stringResource(if (playing) R.string.pause else R.string.play),
            modifier = Modifier.size(iconSize),
            tint = tint,
        )
    }
}

@Composable
private fun MelismaArrowGlyph(
    next: Boolean,
    tint: Color,
    iconSize: Dp,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.size(iconSize)) {
        Icon(
            painter = painterResource(
                if (next) R.drawable.ic_player_next_triangle else R.drawable.ic_player_previous_triangle,
            ),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
        Icon(
            painter = painterResource(
                if (next) R.drawable.ic_player_next_bar else R.drawable.ic_player_previous_bar,
            ),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize).graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, (0.75f + 23.3972f) / 48f)
            },
        )
    }
}

/** Three-arrow relay: progress 0 and 1 produce identical visible geometry. */
@Composable
internal fun MelismaSkipSymbol(
    direction: Int,
    tint: Color,
    iconSize: Dp,
    relayKey: Long,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = rememberReduceMotion()
    val progress = remember { Animatable(1f) }
    LaunchedEffect(relayKey) {
        if (relayKey <= 0L || reduceMotion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        launch {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.45f, stiffness = 175f),
            )
        }
    }
    val next = direction > 0
    val travel = with(LocalDensity.current) { (iconSize * 0.72f).toPx() }
    Box(modifier = modifier.size(iconSize)) {
        if (reduceMotion || relayKey <= 0L) {
            MelismaArrowGlyph(next = next, tint = tint, iconSize = iconSize)
        } else {
            val p = progress.value.coerceIn(0f, 1f)
            // [standby -> exiting]
            MelismaArrowGlyph(
                next = next,
                tint = tint,
                iconSize = iconSize,
                modifier = Modifier.graphicsLayer {
                    translationX = direction * travel * p
                    alpha = (1f - p).coerceIn(0f, 1f)
                },
            )
            // [gliding -> standby]
            MelismaArrowGlyph(
                next = next,
                tint = tint,
                iconSize = iconSize,
                modifier = Modifier.graphicsLayer {
                    translationX = direction * travel * (p - 1f)
                    alpha = p.coerceIn(0f, 1f)
                },
            )
            // [trailing glider] fades in and out, zero at both ends for seamless restart
            MelismaArrowGlyph(
                next = next,
                tint = tint,
                iconSize = iconSize,
                modifier = Modifier.graphicsLayer {
                    translationX = direction * travel * (p - 2f)
                    alpha = (p * (1f - p) * 1.6f).coerceIn(0f, 1f)
                },
            )
        }
    }
}
