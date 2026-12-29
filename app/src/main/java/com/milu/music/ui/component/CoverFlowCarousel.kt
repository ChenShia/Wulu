package com.milu.music.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Coda-inspired horizontal Cover Flow: 3D fanned covers with a fading mirror
 * reflection and a light haptic tick whenever the centered card changes.
 */
@Composable
fun <T> CoverFlowCarousel(
    items: List<T>,
    modifier: Modifier = Modifier,
    cardWidth: Dp = 210.dp,
    cardHeight: Dp = 210.dp,
    reflectionHeight: Dp = 68.dp,
    onSelect: (T) -> Unit = {},
    artwork: @Composable (T) -> Unit,
    caption: @Composable (T) -> Unit = {},
) {
    if (items.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    var centeredIndex by remember(items) { mutableIntStateOf(0) }
    val floorColor = MiuixTheme.colorScheme.surface

    // Light tick on each centered-card change (skip the initial composition).
    LaunchedEffect(listState) {
        var previous = 0
        snapshotFlow { centeredIndex }.collect { index ->
            if (index != previous) {
                previous = index
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }
    LaunchedEffect(listState) {
        snapshotFlow {
            val layoutInfo = listState.layoutInfo
            val center = layoutInfo.viewportStartOffset +
                (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset) / 2f
            val closest = layoutInfo.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2f) - center)
            }
            closest?.index ?: 0
        }.collect { centeredIndex = it }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val sidePadding = ((maxWidth - cardWidth) / 2f).coerceAtLeast(0.dp)
        LazyRow(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(listState),
            contentPadding = PaddingValues(horizontal = sidePadding),
            verticalAlignment = Alignment.Top,
        ) {
            itemsIndexed(items) { index, item ->
                val distance = (index - centeredIndex).toFloat()
                val absDistance = abs(distance)
                val rotationY = (-distance * 46f).coerceIn(-62f, 62f)
                val scale = (1f - absDistance * 0.13f).coerceIn(0.72f, 1f)
                val focusAlpha = (1f - absDistance * 0.22f).coerceIn(0.4f, 1f)
                Column(
                    modifier = Modifier.width(cardWidth),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .width(cardWidth)
                            .height(cardHeight)
                            .graphicsLayer {
                                this.rotationY = rotationY
                                scaleX = scale
                                scaleY = scale
                                this.alpha = focusAlpha
                                cameraDistance = 14f * density
                            }
                            .clickable { onSelect(item) },
                        contentAlignment = Alignment.Center,
                    ) {
                        artwork(item)
                    }
                    Spacer(Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .width(cardWidth)
                            .height(reflectionHeight)
                            .clipToBounds()
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            floorColor.copy(alpha = 0.72f),
                                            floorColor.copy(alpha = 0.96f),
                                        ),
                                    ),
                                )
                            },
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .width(cardWidth)
                                .height(cardHeight)
                                .graphicsLayer {
                                    this.rotationY = -rotationY
                                    scaleX = scale
                                    scaleY = -scale
                                    this.alpha = focusAlpha * 0.26f
                                    cameraDistance = 14f * density
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            artwork(item)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    caption(item)
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}
