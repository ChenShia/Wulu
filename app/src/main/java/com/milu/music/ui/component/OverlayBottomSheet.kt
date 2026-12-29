package com.milu.music.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.layout.BottomSheetDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassMaterial
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassBottomSheetDefaults
import top.yukonga.miuix.kmp.glass.GlassIconButton

@Composable
internal fun OverlayBottomSheet(
    show: Boolean,
    modifier: Modifier = Modifier,
    title: String? = null,
    startAction: @Composable (() -> Unit)? = null,
    endAction: @Composable (() -> Unit)? = null,
    enableWindowDim: Boolean = true,
    cornerRadius: Dp = BottomSheetDefaults.cornerRadius,
    sheetMaxWidth: Dp = BottomSheetDefaults.maxWidth,
    onDismissRequest: (() -> Unit)? = null,
    onDismissFinished: (() -> Unit)? = null,
    outsideMargin: DpSize = BottomSheetDefaults.outsideMargin,
    insideMargin: DpSize = GlassBottomSheetDefaults.InsideMargin,
    defaultWindowInsetsPadding: Boolean = true,
    dragHandleColor: Color = BottomSheetDefaults.dragHandleColor(),
    allowDismiss: Boolean = true,
    enableNestedScroll: Boolean = true,
    dimColor: Color = GlassBottomSheetDefaults.ScrimColor,
    headerBottomContent: @Composable () -> Unit = {},
    scrollOffset: (() -> Float)? = null,
    progressiveBlur: Boolean = false,
    codaLiquidGlass: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val isDark = top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val resolvedMaterial: GlassMaterial = if (codaLiquidGlass) {
        GlassMaterials.dialogGlass(isDark)
    } else GlassBottomSheetDefaults.material()
    val resolvedStroke = if (codaLiquidGlass) {
        GlassEdgeStrokes.forTheme(isDark)
    } else GlassBottomSheetDefaults.stroke()
    GlassBottomSheet(
        show = show,
        backdrop = LocalBottomSheetBlurBackdrop.current,
        modifier = modifier,
        material = resolvedMaterial,
        stroke = resolvedStroke,
        title = title,
        startAction = startAction,
        endAction = endAction,
        headerBottomContent = headerBottomContent,
        enableWindowDim = enableWindowDim,
        cornerRadius = cornerRadius,
        sheetMaxWidth = sheetMaxWidth,
        onDismissRequest = onDismissRequest ?: {},
        onDismissFinished = rememberRootOverlayDismissFinished(show, onDismissFinished),
        outsideMargin = outsideMargin,
        insideMargin = insideMargin,
        defaultWindowInsetsPadding = defaultWindowInsetsPadding,
        dragHandleColor = dragHandleColor,
        allowDismiss = allowDismiss,
        enableNestedScroll = enableNestedScroll,
        renderInRootScaffold = true,
        progressiveBlur = progressiveBlur,
        dimColor = dimColor,
        scrollOffset = scrollOffset,
        content = { headerPadding ->
            CompositionLocalProvider(LocalTopBarScrollContent provides null) {
                content(headerPadding)
            }
        },
    )
}

@Composable
internal fun BottomSheetHeaderButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    progressiveHeader: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (enabled && progressiveHeader) {
        GlassIconButton(onClick = onClick, modifier = modifier, content = content)
    } else {
        IconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            minWidth = GlassBottomSheetDefaults.ButtonSize,
            minHeight = GlassBottomSheetDefaults.ButtonSize,
            content = content,
        )
    }
}
