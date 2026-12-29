package com.milu.music.ui.screen.playlist

import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.launch
import com.milu.cloud.api.CloudAlbumDetail
import com.milu.cloud.api.CloudPlaylist
import com.milu.cloud.api.CloudPlaylistInfo
import com.milu.music.R
import com.milu.music.cloud.toMusicTrack
import com.milu.music.model.MusicTrack
import com.milu.music.model.QueueInsertion
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop as miuixLayerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.milu.music.ui.component.Icon
import com.milu.music.ui.component.LazyColumn
import com.milu.music.ui.component.library.CloudPlaylistArtwork
import com.milu.music.ui.component.library.rememberCloudPlaylistArtworkColor
import com.milu.music.ui.component.library.MusicTrackDescriptionMode
import com.milu.music.ui.component.library.MusicTrackRow
import com.milu.music.ui.screen.home.LocalPlaylistCoverBoundsReporter
import com.milu.music.ui.screen.home.LocalPlaylistMorphState
import com.milu.music.ui.component.TopAppBar
import com.milu.music.ui.component.TopBarBackdrop
import com.milu.music.ui.component.NormalBarBlurRadius
import com.milu.music.ui.component.navigationBackIcon
import com.milu.music.ui.component.pageTextureBlur
import com.milu.music.ui.screen.playback.immersiveBackdropTone
import com.milu.music.ui.component.overScrollVertical
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.*
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private enum class CollectionTrackSort {
    Default,
    Title,
    Duration,
    Reverse,
}

/** Shared header model for Coda-style album and cloud playlist detail pages. */
internal data class CodaCollectionData(
    val id: Long,
    val title: String,
    val subtitle: String,
    val subtitleArtistId: Long? = null,
    val cover: String?,
    val stats: String,
    val metaLine: String = "",
    val description: String = "",
    val tracks: List<MusicTrack>,
    val isLikedPlaylist: Boolean = false,
)

private fun formatPublishDate(publishTime: Long): String {
    if (publishTime <= 0L) return ""
    // NetEase returns timestamps in milliseconds; guard against legacy seconds too.
    val millis = if (publishTime > 100_000_000_000L) publishTime else publishTime * 1000L
    val date = runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(millis)) }
        .getOrNull() ?: return ""
    return date.takeIf { it.startsWith("19") || it.startsWith("20") }.orEmpty()
}

internal fun collectionStats(tracks: List<MusicTrack>, totalCount: Int? = null): String = buildList {
    val count = totalCount?.takeIf { it >= tracks.size } ?: tracks.size
    add("$count 首歌曲")
    val complete = totalCount == null || totalCount <= tracks.size
    val minutes = tracks.sumOf { it.durationMs } / 60_000L
    if (complete && minutes > 0) add("$minutes 分钟")
}.joinToString(" · ")

private fun cleanAlbumDescription(raw: String): String = raw
    .replace(Regex("<br\\s*/?>"), "\n")
    .replace(Regex("<[^>]+>"), "")
    .replace("&nbsp;", " ")
    .replace("&amp;", "&")
    .lines()
    .map { it.trim() }
    .filter { it.isNotEmpty() }
    .joinToString("\n")
    .trim()

private data class MoreButtonBounds(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

@Composable
internal fun CodaAlbumDetailContent(
    detail: CloudAlbumDetail,
    currentTrackId: Long?,
    currentTrackContentUri: String?,
    bottomContentPadding: Dp,
    subscribed: Boolean = false,
    onToggleSubscribe: (Boolean) -> Unit = {},
    onOpenArtist: (Long) -> Unit = {},
    onOpenAlbumComments: (Long, String) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onTrackClick: (List<MusicTrack>, Int) -> Unit,
    onAddToQueue: (List<MusicTrack>, QueueInsertion, () -> Unit) -> Unit,
    onAddToPlaylist: (MusicTrack) -> Unit,
) {
    val album = detail.album
    val tracks = remember(detail) { detail.tracks.map { it.toMusicTrack() } }
    val publishDate = formatPublishDate(album.publishTime)
    CodaCollectionDetailContent(
        data = CodaCollectionData(
            id = album.id,
            title = album.title,
            subtitle = album.artist,
            subtitleArtistId = album.artistId?.takeIf { it > 0L },
            cover = album.cover,
            stats = collectionStats(tracks),
            metaLine = if (publishDate.isNotEmpty()) "发行日期：$publishDate" else "",
            description = cleanAlbumDescription(album.description),
            tracks = tracks,
        ),
        favoriteLabel = "收藏专辑",
        unfavoriteLabel = "取消收藏专辑",
        commentLabel = "专辑评论",
        favorited = subscribed,
        bottomContentPadding = bottomContentPadding,
        currentTrackId = currentTrackId,
        currentTrackContentUri = currentTrackContentUri,
        onToggleFavorite = onToggleSubscribe,
        onOpenSubtitleArtist = onOpenArtist,
        onOpenComments = onOpenAlbumComments,
        onBack = onBack,
        onTrackClick = onTrackClick,
        onAddToQueue = onAddToQueue,
        onAddToPlaylist = onAddToPlaylist,
    )
}

@Composable
internal fun CodaPlaylistDetailContent(
    playlist: CloudPlaylist,
    info: CloudPlaylistInfo?,
    tracks: List<MusicTrack>,
    currentTrackId: Long?,
    currentTrackContentUri: String?,
    bottomContentPadding: Dp,
    favorited: Boolean,
    onToggleFavorite: (Boolean) -> Unit,
    onOpenPlaylistComments: (Long, String) -> Unit,
    onBack: () -> Unit,
    onTrackClick: (List<MusicTrack>, Int) -> Unit,
    onShufflePlay: (List<MusicTrack>) -> Unit,
    onAddToQueue: (List<MusicTrack>, QueueInsertion, () -> Unit) -> Unit,
    onAddToPlaylist: (MusicTrack) -> Unit,
    hasMoreTracks: Boolean = false,
    loadingMoreTracks: Boolean = false,
    loadMoreTracksFailed: Boolean = false,
    onLoadMoreTracks: () -> Unit = {},
) {
    val title = info?.title?.takeIf { it.isNotBlank() } ?: playlist.title
    val created = formatPublishDate(info?.createTime ?: 0L)
    CodaCollectionDetailContent(
        data = CodaCollectionData(
            id = playlist.id,
            title = title,
            subtitle = info?.creatorName?.takeIf { it.isNotBlank() } ?: "网易云音乐",
            cover = info?.cover ?: playlist.cover,
            stats = collectionStats(tracks, info?.trackCount),
            metaLine = if (created.isNotEmpty()) "创建日期：$created" else "",
            description = cleanAlbumDescription(info?.description.orEmpty()),
            tracks = tracks,
            isLikedPlaylist = playlist.liked && !playlist.isAlbum,
        ),
        favoriteLabel = "收藏歌单",
        unfavoriteLabel = "取消收藏歌单",
        commentLabel = "歌单评论",
        favorited = favorited,
        bottomContentPadding = bottomContentPadding,
        currentTrackId = currentTrackId,
        currentTrackContentUri = currentTrackContentUri,
        onToggleFavorite = onToggleFavorite,
        onOpenComments = onOpenPlaylistComments,
        onBack = onBack,
        onTrackClick = onTrackClick,
        onShufflePlay = onShufflePlay,
        onAddToQueue = onAddToQueue,
        onAddToPlaylist = onAddToPlaylist,
        hasMoreTracks = hasMoreTracks,
        loadingMoreTracks = loadingMoreTracks,
        loadMoreTracksFailed = loadMoreTracksFailed,
        onLoadMoreTracks = onLoadMoreTracks,
    )
}

/**
 * Coda-style collection detail: warm artwork-tinted backdrop, liquid-glass controls,
 * floating sort/comment menu, real-time blurred sticky bar, searchable track list.
 */
@Composable
internal fun CodaCollectionDetailContent(
    data: CodaCollectionData,
    currentTrackId: Long?,
    currentTrackContentUri: String?,
    bottomContentPadding: Dp,
    favorited: Boolean = false,
    favoriteLabel: String = "收藏",
    unfavoriteLabel: String = "取消收藏",
    commentLabel: String = "评论",
    onToggleFavorite: (Boolean) -> Unit = {},
    onOpenSubtitleArtist: (Long) -> Unit = {},
    onOpenComments: (Long, String) -> Unit = { _, _ -> },
    onBack: () -> Unit,
    onTrackClick: (List<MusicTrack>, Int) -> Unit,
    onShufflePlay: (List<MusicTrack>) -> Unit = {},
    onAddToQueue: (List<MusicTrack>, QueueInsertion, () -> Unit) -> Unit,
    onAddToPlaylist: (MusicTrack) -> Unit,
    hasMoreTracks: Boolean = false,
    loadingMoreTracks: Boolean = false,
    loadMoreTracksFailed: Boolean = false,
    onLoadMoreTracks: () -> Unit = {},
) {
    val tracks = data.tracks
    var query by remember(data.id) { mutableStateOf("") }
    var sort by remember(data.id) { mutableStateOf(CollectionTrackSort.Default) }
    var descriptionExpanded by remember(data.id) { mutableStateOf(false) }
    var menuExpanded by remember(data.id) { mutableStateOf(false) }
    val heartScale = remember { Animatable(1f) }
    val heartHalo = remember { Animatable(0f) }
    var lastFavorite by remember(data.id) { mutableStateOf(favorited) }
    LaunchedEffect(favorited) {
        if (lastFavorite == favorited) return@LaunchedEffect
        lastFavorite = favorited
        if (favorited) {
            heartScale.snapTo(0.72f)
            heartScale.animateTo(1.16f, spring(dampingRatio = 0.42f, stiffness = 560f))
            heartScale.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 420f))
            heartHalo.snapTo(1f)
            heartHalo.animateTo(0f, tween(420))
        } else {
            heartScale.snapTo(0.88f)
            heartScale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 460f))
        }
    }
    var rootOrigin by remember { mutableStateOf(Offset.Zero) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var moreButtonGlobal by remember { mutableStateOf<MoreButtonBounds?>(null) }
    val moreButtonBounds = remember(rootOrigin, moreButtonGlobal) {
        moreButtonGlobal?.let { b ->
            MoreButtonBounds(
                left = b.left - rootOrigin.x,
                top = b.top - rootOrigin.y,
                right = b.right - rootOrigin.x,
                bottom = b.bottom - rootOrigin.y,
            )
        }
    }

    val sortedTracks = remember(tracks, sort) {
        when (sort) {
            CollectionTrackSort.Default -> tracks
            CollectionTrackSort.Title -> tracks.sortedBy { it.title.orEmpty() }
            CollectionTrackSort.Duration -> tracks.sortedByDescending { it.durationMs }
            CollectionTrackSort.Reverse -> tracks.reversed()
        }
    }
    val filtered = remember(sortedTracks, query) {
        if (query.isBlank()) sortedTracks else sortedTracks.filter {
            it.title.orEmpty().contains(query, ignoreCase = true) ||
                it.artist.orEmpty().contains(query, ignoreCase = true)
        }
    }
    val description = remember(data.description) { cleanAlbumDescription(data.description) }
    val statusBarTop = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val listState = rememberLazyListState()
    val morphState = com.milu.music.ui.screen.home.LocalPlaylistMorphState.current
    // Two acyclic layer backdrops:
    // - baseBackdrop records ONLY the static warm gradient (no glass surfaces inside),
    //   so header glass buttons that live inside the scrolling tree can sample it safely.
    // - contentBackdrop records the scrolling content; sticky bar and floating menu are
    //   siblings outside that layer and sample real-time blurred content from it.
    // Never sample a backdrop from inside the subtree recorded into that same backdrop:
    // that creates a cyclic RenderNode display list and crashes RenderThread.
    val baseBackdrop = rememberLayerBackdrop()
    val contentBackdrop = rememberLayerBackdrop()
    // Miuix blur engine recording layer for the sticky top bar's live Gaussian blur.
    val miuixBarBackdrop = top.yukonga.miuix.kmp.blur.rememberLayerBackdrop()
    val backdrop = baseBackdrop
    val density = LocalDensity.current

    val context = LocalContext.current
    DisposableEffect(context) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        val originalLight = controller?.isAppearanceLightStatusBars
        val originalColor = window?.statusBarColor
        controller?.isAppearanceLightStatusBars = false
        onDispose {
            if (originalLight != null) controller.isAppearanceLightStatusBars = originalLight
            if (originalColor != null) window.statusBarColor = originalColor
        }
    }

    // Keep the floating menu aligned with its anchor while the list scrolls, and close on scroll.
    LaunchedEffect(listState) {
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collect { menuExpanded = false }
    }

    val stickyBar by remember {
        androidx.compose.runtime.derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 160
        }
    }
    val stickyAlpha by animateFloatAsState(
        targetValue = if (stickyBar) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "collectionStickyBar",
    )
    val coverColor = rememberCloudPlaylistArtworkColor(data.id, data.cover)
    val fallbackTop = Color(0xFF2E2018)
    val fallbackBottom = Color(0xFF241A16)
    val targetTop = if (coverColor != null) {
        immersiveBackdropTone(lerp(fallbackTop, coverColor, 0.68f), dark = true)
    } else fallbackTop
    val targetBottom = if (coverColor != null) {
        immersiveBackdropTone(lerp(fallbackBottom, coverColor, 0.38f), dark = true)
    } else fallbackBottom
    val tintTop by animateColorAsState(targetTop, tween(420), label = "collectionCoverTop")
    val tintBottom by animateColorAsState(targetBottom, tween(420), label = "collectionCoverBottom")

    val darkThemeController = remember { ThemeController(colorSchemeMode = ColorSchemeMode.Dark) }
    val darkColors = darkThemeController.currentColors()
    MiuixTheme(colors = darkColors) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned {
                    rootOrigin = it.positionInRoot()
                    rootSize = it.size
                },
        ) {
            // Recording layer for the sticky bar's live Gaussian blur: wraps the gradient
            // and the scrolling content, but NOT the sticky bar itself (no cycles).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .miuixLayerBackdrop(miuixBarBackdrop),
            ) {
            // Layer 0: static gradient recorded into baseBackdrop only (no glass children).
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(baseBackdrop)
                    .background(Brush.verticalGradient(listOf(tintTop, tintBottom))),
            )
            // Layer 1: scrolling content recorded into contentBackdrop for overlays above.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(contentBackdrop),
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .overScrollVertical()
                        .alpha(morphState.contentAlpha),
                    state = listState,
                    contentPadding = PaddingValues(
                        top = statusBarTop + 12.dp,
                        bottom = bottomContentPadding + 24.dp,
                    ),
                    overscrollEffect = null,
                ) {
                    item(key = "coda_collection_header", contentType = "collection_header") {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CodaLiquidGlassIconButton(
                                    onClick = onBack,
                                    backdrop = backdrop,
                                    size = 44.dp,
                                    content = {
                                        Icon(
                                            imageVector = navigationBackIcon(),
                                            contentDescription = "返回",
                                            modifier = Modifier.size(20.dp),
                                            tint = Color.White,
                                        )
                                    },
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .codaLiquidGlass(backdrop, 22.dp)
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Search.toImageVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = Color.White.copy(alpha = 0.68f),
                                )
                                Spacer(Modifier.width(10.dp))
                                BasicTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    singleLine = true,
                                    cursorBrush = SolidColor(Color.White),
                                    textStyle = TextStyle(
                                        color = Color.White,
                                        fontSize = 14.sp,
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(26.dp))
                            val coverReporter = LocalPlaylistCoverBoundsReporter.current
                            Box(
                                modifier = Modifier
                                    .width(258.dp)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (morphState.hidesCover(data.id)) Color.Transparent
                                        else MiuixTheme.colorScheme.secondaryContainer,
                                    )
                                    .onGloballyPositioned { coords ->
                                        val rect: Rect = coords.boundsInRoot()
                                        coverReporter?.invoke(data.id, rect)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                CloudPlaylistArtwork(
                                    playlistId = data.id,
                                    coverUrl = data.cover,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .alpha(if (morphState.hidesCover(data.id)) 0f else 1f),
                                    cornerRadius = 14.dp,
                                )
                            }
                            Spacer(Modifier.height(22.dp))
                            Text(
                                text = data.title,
                                color = Color.White,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(10.dp))
                            val subtitleArtistId = data.subtitleArtistId?.takeIf { it > 0L }
                            Text(
                                text = data.subtitle,
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable(enabled = subtitleArtistId != null) {
                                    if (subtitleArtistId != null) onOpenSubtitleArtist(subtitleArtistId)
                                },
                            )
                            if (data.stats.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = data.stats,
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 12.sp,
                                )
                            }
                            Spacer(Modifier.height(22.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                if (data.isLikedPlaylist) {
                                    CodaLiquidGlassIconButton(
                                        onClick = { onShufflePlay(tracks) },
                                        backdrop = backdrop,
                                        size = 46.dp,
                                        content = {
                                            Icon(
                                                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_player_shuffle),
                                                contentDescription = "随机播放",
                                                modifier = Modifier.size(22.dp),
                                                tint = Color.White,
                                            )
                                        },
                                    )
                                } else {
                                    CodaLiquidGlassIconButton(
                                        onClick = { onToggleFavorite(!favorited) },
                                        backdrop = backdrop,
                                        size = 46.dp,
                                        content = {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .drawBehind {
                                                        val halo = heartHalo.value
                                                        if (halo > 0f) {
                                                            drawCircle(
                                                                color = Color(0xFFFF6B78).copy(alpha = 0.42f * halo),
                                                                radius = (size.minDimension / 2f) * (1f + (1f - halo) * 0.7f),
                                                            )
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = if (favorited) {
                                                        com.milu.music.ui.component.CloudHeartFilled
                                                    } else {
                                                        com.milu.music.ui.component.CloudHeartOutline
                                                    },
                                                    contentDescription = if (favorited) unfavoriteLabel else favoriteLabel,
                                                    modifier = Modifier
                                                        .size(22.dp)
                                                        .graphicsLayer {
                                                            scaleX = heartScale.value
                                                            scaleY = heartScale.value
                                                        },
                                                    tint = if (favorited) com.milu.music.ui.component.CloudLikeRed else Color.White,
                                                )
                                            }
                                        },
                                    )
                                }
                                Spacer(Modifier.width(18.dp))
                                Row(
                                    modifier = Modifier
                                        .height(46.dp)
                                        .width(186.dp)
                                        .clip(RoundedCornerShape(23.dp))
                                        .background(Color.White)
                                        .clickable {
                                            if (tracks.isNotEmpty()) onTrackClick(tracks, 0)
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = MiuixIcons.Symbol.Play.toImageVector(),
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = Color(0xFF1A1A1A),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "播放",
                                        color = Color(0xFF1A1A1A),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(Modifier.width(18.dp))
                                Box(
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        val p = coords.positionInRoot()
                                        moreButtonGlobal = MoreButtonBounds(
                                            left = p.x,
                                            top = p.y,
                                            right = p.x + coords.size.width,
                                            bottom = p.y + coords.size.height,
                                        )
                                    },
                                ) {
                                    CodaLiquidGlassIconButton(
                                        onClick = { menuExpanded = !menuExpanded },
                                        backdrop = backdrop,
                                        size = 46.dp,
                                        content = {
                                            Icon(
                                                imageVector = MiuixIcons.Symbol.More.toImageVector(),
                                                contentDescription = "更多操作",
                                                modifier = Modifier.size(22.dp),
                                                tint = Color.White,
                                            )
                                        },
                                    )
                                }
                            }
                            if (data.metaLine.isNotEmpty() || description.isNotEmpty()) {
                                Spacer(Modifier.height(20.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .codaLiquidGlass(backdrop, 16.dp, tintAlpha = 0.22f)
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                ) {
                                    if (data.metaLine.isNotEmpty()) {
                                        Text(
                                            text = data.metaLine,
                                            color = Color.White.copy(alpha = 0.72f),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                    if (description.isNotEmpty()) {
                                        if (data.metaLine.isNotEmpty()) Spacer(Modifier.height(8.dp))
                                        AnimatedContent(
                                            targetState = descriptionExpanded,
                                            transitionSpec = {
                                                (fadeIn(tween(200)) + slideInVertically { 8 }) togetherWith
                                                    (fadeOut(tween(140)) + slideOutVertically { -8 }) using
                                                    SizeTransform(clip = true)
                                            },
                                            label = "collectionDescriptionTransition",
                                        ) { expanded ->
                                            Column {
                                                Text(
                                                    text = description,
                                                    color = Color.White.copy(alpha = 0.86f),
                                                    fontSize = 13.sp,
                                                    lineHeight = 19.sp,
                                                    maxLines = if (expanded) Int.MAX_VALUE else 3,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (description.contains("\n") || description.length > 48) {
                                                    Text(
                                                        text = if (expanded) "收起" else "更多",
                                                        color = Color(0xFFFF8A94),
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Medium,
                                                        modifier = Modifier
                                                            .padding(top = 6.dp)
                                                            .clickable {
                                                                descriptionExpanded = !descriptionExpanded
                                                            },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(22.dp))
                        }
                    }
                    itemsIndexed(
                        items = filtered,
                        key = { _, track -> "coda_collection_track:${track.contentUri}" },
                        contentType = { _, _ -> "track" },
                    ) { index, track ->
                        MusicTrackRow(
                            track = track,
                            isCurrent = currentTrackId != null && track.id == currentTrackId ||
                                (currentTrackContentUri != null && track.contentUri == currentTrackContentUri),
                            onClick = { onTrackClick(filtered, index) },
                            onMoreClick = { onAddToPlaylist(track) },
                            descriptionMode = MusicTrackDescriptionMode.ArtistAndAlbum,
                        )
                    }
                    // Auto-page large cloud playlists (NetEase returns 50 tracks per page).
                    if (query.isBlank() && (hasMoreTracks || loadingMoreTracks || loadMoreTracksFailed)) {
                        item(key = "coda_collection_load_more", contentType = "load_more") {
                            LaunchedEffect(hasMoreTracks, loadingMoreTracks, loadMoreTracksFailed) {
                                if (hasMoreTracks && !loadingMoreTracks && !loadMoreTracksFailed) {
                                    onLoadMoreTracks()
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp)
                                    .clickable(enabled = loadMoreTracksFailed) { onLoadMoreTracks() },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (loadingMoreTracks) {
                                    InfiniteProgressIndicator(color = Color.White)
                                } else {
                                    Text(
                                        text = if (loadMoreTracksFailed) "加载失败，点击重试" else "正在加载更多…",
                                        color = Color.White.copy(alpha = 0.72f),
                                        fontSize = 13.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }

            // Sticky top bar with live Gaussian blur over the scrolling content (user request):
            // the bar samples the miuixBarBackdrop recording layer in real time.
            if (stickyBar) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = stickyAlpha },
                ) {
                    TopBarBackdrop(backdrop = miuixBarBackdrop) {
                        TopAppBar(
                            title = data.title,
                            expandable = false,
                            color = Color.Transparent,
                            navigationIcon = {
                                CodaLiquidGlassIconButton(
                                    onClick = onBack,
                                    backdrop = contentBackdrop,
                                    size = 40.dp,
                                    modifier = Modifier.padding(start = 16.dp),
                                    content = {
                                        Icon(
                                            imageVector = navigationBackIcon(),
                                            contentDescription = "返回",
                                            modifier = Modifier.size(19.dp),
                                            tint = Color.White,
                                        )
                                    },
                                )
                            },
                        )
                    }
                }
            }

            // Floating menu: rendered in the root Box as an overlay so opening it never
            // adds height to the header or pushes the track list down. Both scrim and menu
            // stay composed through their exit transitions.
            AnimatedVisibility(
                visible = menuExpanded,
                enter = fadeIn(tween(130)),
                exit = fadeOut(tween(120)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { menuExpanded = false },
                )
            }
            val anchor = moreButtonBounds
            if (anchor != null) {
                    val menuWidthPx = with(density) { 196.dp.toPx() }
                    val menuHeightPx = with(density) { 262.dp.toPx() }
                    val gapPx = with(density) { 6.dp.toPx() }
                    val edgePx = with(density) { 10.dp.toPx() }
                    val bottomSafePx = with(density) { (bottomContentPadding + 12.dp).toPx() }
                    val maxY = (rootSize.height - menuHeightPx - bottomSafePx).roundToInt()
                    val x = (anchor.right - menuWidthPx).roundToInt().coerceAtLeast(edgePx.roundToInt())
                    val y = (anchor.bottom + gapPx).roundToInt()
                        .coerceAtLeast(0)
                        .let { preferred -> if (maxY > 0) preferred.coerceAtMost(maxY) else preferred }
                    AnimatedVisibility(
                        visible = menuExpanded,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset { IntOffset(x, y) },
                        enter = fadeIn(tween(130)) +
                            scaleIn(
                                animationSpec = spring(dampingRatio = 0.74f, stiffness = 390f),
                                initialScale = 0.86f,
                                transformOrigin = TransformOrigin(0.85f, 0f),
                            ) +
                            slideInVertically { -8 },
                        exit = fadeOut(tween(100)) +
                            scaleOut(
                                animationSpec = tween(100),
                                targetScale = 0.94f,
                                transformOrigin = TransformOrigin(0.85f, 0f),
                            ),
                    ) {
                    Box(modifier = Modifier.width(196.dp).height(262.dp)) {
                        // Separate sibling backdrop captures the already-blurred menu surface, so
                        // glass rows sample the menu itself (no raw white Play button bleed-through
                        // and no RenderNode cycle).
                        val menuSurfaceBackdrop = rememberLayerBackdrop()
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .layerBackdrop(menuSurfaceBackdrop)
                                .codaLiquidGlass(
                                    backdrop = contentBackdrop,
                                    cornerRadius = 18.dp,
                                    tint = Color(0xFF1A120E),
                                    tintAlpha = 0.92f,
                                    blurRadius = 48.dp,
                                    showHighlight = true,
                                    enableLens = false,
                                    enableVibrancy = false,
                                ),
                        )
                        Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                            Text(
                                text = "曲目排序",
                                color = Color.White.copy(alpha = 0.62f),
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                            CollectionSortOption("默认排序", sort == CollectionTrackSort.Default, menuSurfaceBackdrop) {
                                sort = CollectionTrackSort.Default
                                menuExpanded = false
                            }
                            CollectionSortOption("按歌名排序", sort == CollectionTrackSort.Title, menuSurfaceBackdrop) {
                                sort = CollectionTrackSort.Title
                                menuExpanded = false
                            }
                            CollectionSortOption("按时长排序", sort == CollectionTrackSort.Duration, menuSurfaceBackdrop) {
                                sort = CollectionTrackSort.Duration
                                menuExpanded = false
                            }
                            CollectionSortOption("倒序排列", sort == CollectionTrackSort.Reverse, menuSurfaceBackdrop) {
                                sort = CollectionTrackSort.Reverse
                                menuExpanded = false
                            }
                            Spacer(
                                Modifier.height(1.dp).fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.14f)),
                            )
                            MenuAction(commentLabel, menuSurfaceBackdrop) {
                                menuExpanded = false
                                onOpenComments(data.id, data.title)
                            }
                            MenuAction("加入播放队列", menuSurfaceBackdrop) {
                                menuExpanded = false
                                if (tracks.isNotEmpty()) onAddToQueue(tracks, QueueInsertion.AFTER_CURRENT) {}
                            }
                        }
                    }
                    }
            }
        }
    }
}

@Composable
private fun CollectionSortOption(
    label: String,
    selected: Boolean,
    backdrop: LayerBackdrop,
    onClick: () -> Unit,
) {
    val pillProgress by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 340f),
        label = "collectionSortPill",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (pillProgress > 0.01f) {
                    Modifier.codaLiquidGlass(
                        backdrop = backdrop,
                        cornerRadius = 10.dp,
                        tint = Color(0xFFF3E7E0),
                        tintAlpha = 0.16f * pillProgress,
                        blurRadius = 14.dp,
                        showHighlight = pillProgress > 0.45f,
                        enableLens = false,
                        enableVibrancy = false,
                    )
                } else Modifier,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        androidx.compose.animation.AnimatedVisibility(
            visible = selected,
            enter = fadeIn(tween(140)) + scaleIn(
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
                initialScale = 0.5f,
            ),
            exit = fadeOut(tween(90)),
        ) {
            Text(
                text = "✓",
                color = Color(0xFFFF8A94),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun MenuAction(label: String, backdrop: LayerBackdrop, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val glassAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.14f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 360f),
        label = "menuActionGlass",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .then(
                if (glassAlpha > 0.01f) {
                    Modifier.codaLiquidGlass(
                        backdrop = backdrop,
                        cornerRadius = 10.dp,
                        tint = Color(0xFFF3E7E0),
                        tintAlpha = glassAlpha,
                        blurRadius = 12.dp,
                        showHighlight = pressed,
                        enableLens = false,
                        enableVibrancy = false,
                    )
                } else Modifier,
            )
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, color = Color.White, fontSize = 13.sp)
    }
}
