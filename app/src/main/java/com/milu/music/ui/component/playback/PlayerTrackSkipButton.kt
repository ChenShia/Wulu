package com.milu.music.ui.component.playback

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import com.milu.music.ui.component.Icon

@Composable
internal fun PlayerTrackSkipButton(
    direction: Int,
    tint: Color,
    iconSize: Dp,
    touchSize: Dp,
    onClick: () -> Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var relayKey by remember { mutableLongStateOf(0L) }
    val press = rememberPlayerControlPressFeedback(enabled, pressedScale = 0.84f)
    val haptic = LocalHapticFeedback.current
    PlayerControlIconButton(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (onClick()) relayKey++
        },
        modifier = modifier.then(press.modifier),
        enabled = enabled,
        minWidth = touchSize,
        minHeight = touchSize,
    ) {
        Box(
            modifier = Modifier.size(iconSize).graphicsLayer {
                val scale = press.scale.value
                scaleX = scale
                scaleY = scale
            },
        ) {
            MelismaSkipSymbol(
                direction = direction,
                tint = tint,
                iconSize = iconSize,
                relayKey = relayKey,
            )
        }
    }
}
