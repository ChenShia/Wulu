package com.milu.music.ui.screen.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.milu.cloud.api.CloudPlaylist
import com.milu.music.ui.component.library.CloudPlaylistArtwork
import kotlin.math.roundToInt

/** Cover rect + artwork captured at the moment a playlist card is tapped. */
internal data class PlaylistCoverMorph(
    val key: Long,
    val coverUrl: String?,
    val start: Rect,
)

internal data class PlaylistMorphState(
    val activeKey: Long?,
    val progress: Float,
) {
    fun hidesCover(key: Long): Boolean = activeKey == key && progress < 0.995f

    /** Detail content waits until the flying cover is nearly settled. */
    val contentAlpha: Float
        get() = if (activeKey == null) 1f else ((progress - 0.55f) / 0.45f).coerceIn(0f, 1f)
}

internal val LocalPlaylistMorphLauncher =
    staticCompositionLocalOf<((CloudPlaylist, Rect) -> Unit)?> { null }

internal val LocalPlaylistMorphState =
    staticCompositionLocalOf { PlaylistMorphState(null, 1f) }

internal val LocalPlaylistCoverBoundsReporter =
    staticCompositionLocalOf<((Long, Rect) -> Unit)?> { null }

/**
 * Floating shared-element cover that morphs from the tapped home card rect to
 * the detail screen cover rect. Drawn above route content, below player chrome.
 */
@Composable
internal fun PlaylistCoverMorphOverlay(
    morph: PlaylistCoverMorph?,
    target: Rect?,
    progress: Float,
) {
    if (morph == null) return
    // Hold at the tapped card rect until the detail cover is measured, then morph.
    val destination = target?.takeIf { it.width > 0f && it.height > 0f } ?: morph.start
    val density = LocalDensity.current
    // Spring progress already carries its own easing; only bound the elastic overshoot.
    val eased = progress.coerceIn(0f, 1.04f)
    val left = morph.start.left + (destination.left - morph.start.left) * eased
    val top = morph.start.top + (destination.top - morph.start.top) * eased
    val width = morph.start.width + (destination.width - morph.start.width) * eased
    val height = morph.start.height + (destination.height - morph.start.height) * eased
    val radius = 12f + 2f * eased
    Box(
        modifier = Modifier
            .offset {
                IntOffset(left.roundToInt(), top.roundToInt())
            }
            .size(
                width = with(density) { width.toDp() },
                height = with(density) { height.toDp() },
            )
            .clip(RoundedCornerShape(with(density) { radius.toDp() })),
    ) {
        CloudPlaylistArtwork(
            playlistId = morph.key,
            coverUrl = morph.coverUrl,
            modifier = Modifier.size(
                width = with(density) { width.toDp() },
                height = with(density) { height.toDp() },
            ),
            cornerRadius = with(density) { radius.toDp() },
        )
    }
}
