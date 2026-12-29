package com.milu.music.ui.screen.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle

/** Bridges Miuix's captured screen backdrop to Kyant0's real-time liquid-glass effects. */
class CodaMiuixBackdropAdapter(
    private val delegate: top.yukonga.miuix.kmp.blur.Backdrop,
) : Backdrop {
    override val isCoordinatesDependent: Boolean get() = delegate.isCoordinatesDependent
    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        with(delegate) {
            this@drawBackdrop.drawBackdrop(density, coordinates, layerBlock ?: {}, 1f)
        }
    }
}

/**
 * Real-time liquid glass built on Kyant0/Backdrop (Apache-2.0) and Kyant0/Shapes (Apache-2.0):
 * Gaussian blur + vibrancy + refraction lens with chromatic dispersion + specular edge highlight.
 * The backdrop must record the content behind this surface (never the surface itself).
 */
@Composable
internal fun Modifier.codaLiquidGlass(
    backdrop: Backdrop,
    cornerRadius: Dp,
    tint: Color = Color(0xFF4A352C),
    tintAlpha: Float = 0.26f,
    blurRadius: Dp = 6.dp,
    refractionHeight: Dp = 16.dp,
    refractionAmount: Dp = 16.dp,
    highlight: Highlight = Highlight.Default,
    showHighlight: Boolean = true,
    enableLens: Boolean = true,
    enableVibrancy: Boolean = true,
): Modifier {
    val shape = remember(cornerRadius) {
        if (cornerRadius >= 100.dp) Capsule() else RoundedRectangle(cornerRadius)
    }
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            if (enableVibrancy) vibrancy()
            blur(blurRadius.toPx())
            if (enableLens) {
                lens(
                    refractionHeight = refractionHeight.toPx(),
                    refractionAmount = refractionAmount.toPx(),
                    chromaticAberration = true,
                )
            }
        },
        highlight = if (showHighlight) ({ highlight }) else { null },
        shadow = { null },
        onDrawSurface = {
            drawRect(tint.copy(alpha = tintAlpha))
        },
    )
}

/** Fades a full-bleed glass surface smoothly into the content below (no boxed frame or seam). */
internal fun Modifier.codaTopBarGradientFade(
    fadeStartFraction: Float = 0.16f,
    fadeEndFraction: Float = 1f,
): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithCache {
        val span = (fadeEndFraction - fadeStartFraction).coerceAtLeast(0.01f)
        fun fraction(t: Float) = fadeStartFraction + span * t
        // Smooth ease-out ramp: several gentle stops avoid any visible horizontal boundary.
        val mask = Brush.verticalGradient(
            0f to Color.White,
            fraction(0.30f) to Color.White.copy(alpha = 0.94f),
            fraction(0.52f) to Color.White.copy(alpha = 0.70f),
            fraction(0.72f) to Color.White.copy(alpha = 0.34f),
            fraction(0.88f) to Color.White.copy(alpha = 0.10f),
            fadeEndFraction to Color.Transparent,
        )
        onDrawWithContent {
            drawContent()
            drawRect(mask, blendMode = BlendMode.DstIn)
        }
    }

@Composable
internal fun CodaLiquidGlassIconButton(
    onClick: () -> Unit,
    backdrop: Backdrop,
    size: Dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(size)
            .codaLiquidGlass(
                backdrop = backdrop,
                cornerRadius = size / 2,
                tintAlpha = 0.24f,
                blurRadius = 5.dp,
                refractionHeight = 14.dp,
                refractionAmount = 14.dp,
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * G2 continuous-corner liquid-glass card for bottom sheets. Samples the Miuix screen
 * backdrop captured behind the sheet; never samples the sheet's own subtree.
 */
@Composable
fun Modifier.codaSheetLiquidGlass(
    miuixBackdrop: top.yukonga.miuix.kmp.blur.Backdrop?,
    cornerRadius: Dp = 22.dp,
    tint: Color = Color(0xFF2A211C),
    tintAlpha: Float = 0.18f,
    blurRadius: Dp = 18.dp,
): Modifier {
    if (miuixBackdrop == null) return this
    val kyantBackdrop = remember(miuixBackdrop) { CodaMiuixBackdropAdapter(miuixBackdrop) }
    return this.codaLiquidGlass(
        backdrop = kyantBackdrop,
        cornerRadius = cornerRadius,
        tint = tint,
        tintAlpha = tintAlpha,
        blurRadius = blurRadius,
        // The sheet backdrop captures the root scaffold, including this card itself.
        // Both refraction and vibrancy re-draw captured content and would duplicate
        // the card's own text; pure real-time blur + highlight stays artifact-free.
        enableLens = false,
        enableVibrancy = false,
    )
}

/**
 * Drop-in liquid-glass card for bottom sheets.
 *
 * Uses Miuix's sheet-aware GlassCard instead of a Kyant0 drawBackdrop modifier: drawing a
 * backdrop inside a GlassBottomSheet's recorded subtree collapses the sheet's measured
 * height and stacks every row at the same Y coordinate.
 */
@Composable
fun CodaLiquidGlassSheetCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    insideMargin: androidx.compose.foundation.layout.PaddingValues =
        androidx.compose.foundation.layout.PaddingValues(0.dp),
    tint: Color = Color(0xFF2A211C),
    tintAlpha: Float = 0.16f,
    content: @Composable () -> Unit,
) {
    top.yukonga.miuix.kmp.glass.GlassCard(
        modifier = modifier,
        cornerRadius = cornerRadius,
        insideMargin = insideMargin,
    ) {
        content()
    }
}
