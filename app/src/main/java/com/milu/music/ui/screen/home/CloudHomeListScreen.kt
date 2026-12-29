package com.milu.music.ui.screen.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.milu.cloud.api.CloudHomeBlockKind
import com.milu.cloud.api.CloudPlaylist
import com.milu.cloud.api.CloudStyleTag
import com.milu.music.MeloxApplication
import com.milu.music.R
import com.milu.music.cloud.toMusicTrack
import com.milu.music.model.MusicTrack
import com.milu.music.ui.component.Icon
import com.milu.music.ui.component.IconButton
import com.milu.music.ui.component.LazyColumn
import com.milu.music.ui.component.PageScaffold
import com.milu.music.ui.component.TopAppBar
import com.milu.music.ui.component.TopBarBackdrop
import com.milu.music.ui.component.adjustPadding
import com.milu.music.ui.component.library.CloudPlaylistArtwork
import com.milu.music.ui.component.library.MusicTrackDescriptionMode
import com.milu.music.ui.component.library.MusicTrackRow
import com.milu.music.ui.component.library.TrackArtwork
import com.milu.music.ui.component.navigationBackIcon
import com.milu.music.ui.component.overScrollVertical
import com.milu.music.ui.component.topBarIconSize
import kotlinx.coroutines.CancellationException
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

internal enum class CloudHomeListKind { Recommendations, Playlists, Radar, Charts, Podcasts, Style }

private const val HOME_LIST_PAGE_SIZE = 30

// Swiss catalog palette: pure white canvas, near-black display ink, one sharp NetEase red accent.
private val DailyPaperTop = Color(0xFFFFFFFF)
private val DailyPaperBottom = Color(0xFFFAFAFA)
private val DailyInk = Color(0xFF111111)
private val DailyMuted = Color(0xFF838383)
// Monochrome editorial accent: near-black instead of NetEase red on the iOS liquid pages.
private val DailyAccent = DailyInk
private val DailyDivider = Color(0xFFECECEC)
private val DailyRule = Color(0xFFEFEFEF)
private val DailySearchSurface = Color(0xFFF2F2F2)

/** Theme-derived iOS liquid glass palette, so the page follows the app's Monet colors. */
internal data class IosLiquidPalette(
    val canvasTop: Color,
    val canvasBottom: Color,
    val glassFill: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val glassShadow: Color,
    val accent: Color,
    val onAccent: Color,
    val ink: Color,
    val muted: Color,
    val divider: Color,
)

@Composable
internal fun rememberIosLiquidPalette(): IosLiquidPalette {
    val scheme = MiuixTheme.colorScheme
    return IosLiquidPalette(
        canvasTop = scheme.background,
        canvasBottom = scheme.surfaceContainer,
        glassFill = Color.White.copy(alpha = 0.76f),
        glassBorder = Color.White.copy(alpha = 0.90f),
        glassHighlight = Color.White.copy(alpha = 0.85f),
        glassShadow = scheme.onSurface.copy(alpha = 0.08f),
        // Near-black accent keeps the iOS liquid catalog monochrome and matches the app ink.
        accent = DailyAccent,
        onAccent = Color.White,
        ink = scheme.onSurface,
        muted = scheme.onSurfaceVariantSummary,
        divider = scheme.onSurface.copy(alpha = 0.08f),
    )
}

/**
 * iOS-style liquid glass: translucent body, vertical refraction sheen, hairline rim,
 * top specular arc and bottom caustic. Brushes are built in [drawWithCache] so scrolling
 * never reallocates them on each frame.
 */
internal fun Modifier.iosLiquidGlass(
    cornerRadius: Dp,
    palette: IosLiquidPalette,
    fill: Color = palette.glassFill,
    rim: Color = palette.glassBorder,
    specular: Color = palette.glassHighlight,
    shadow: Color = palette.glassShadow,
    shadowElevation: Dp = 10.dp,
    darkSurface: Boolean = false,
): Modifier = this
    .graphicsLayer {
        this.shadowElevation = shadowElevation.toPx()
        this.ambientShadowColor = shadow
        this.spotShadowColor = shadow
    }
    .drawWithCache {
        val radius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
        val stroke = Stroke(width = 1.dp.toPx())
        val sheen = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (darkSurface) 0.24f else 0.52f),
                Color.White.copy(alpha = if (darkSurface) 0.02f else 0.06f),
                Color.White.copy(alpha = if (darkSurface) 0.10f else 0.22f),
            ),
        )
        val bottomStroke = 1.dp.toPx()
        val cornerInset = 6.dp.toPx()
        onDrawBehind {
            drawRoundRect(color = fill, cornerRadius = radius)
            drawRoundRect(brush = sheen, cornerRadius = radius)
            drawRoundRect(color = rim, cornerRadius = radius, style = stroke)
            drawLine(
                color = specular,
                start = Offset(radius.x + cornerInset, 1.dp.toPx()),
                end = Offset(size.width - radius.x - cornerInset, 1.dp.toPx()),
                strokeWidth = 1.4.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = (if (darkSurface) Color.White else Color.Black).copy(alpha = 0.10f),
                start = Offset(radius.x + cornerInset, size.height - 1.dp.toPx()),
                end = Offset(size.width - radius.x - cornerInset, size.height - 1.dp.toPx()),
                strokeWidth = bottomStroke,
                cap = StrokeCap.Round,
            )
        }
    }

@Composable
internal fun CloudHomeListScreen(
    kind: CloudHomeListKind,
    title: String,
    tagId: Long,
    tagName: String,
    currentTrackId: Long?,
    currentTrackContentUri: String?,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onTrackClick: (List<MusicTrack>, Int) -> Unit,
    onCloudPlaylistClick: (CloudPlaylist) -> Unit,
) {
    val context = LocalContext.current
    val cloud = remember(context) {
        (context.applicationContext as MeloxApplication).cloud
    }
    val authState by cloud.auth.state.collectAsStateWithLifecycle()
    val accountKey = authState.active?.let { it.id to authState.revision }
    val music = cloud.music
    val listState = rememberLazyListState()
    val scrollBehavior = MiuixScrollBehavior()

    var loading by remember(kind, tagId, music, accountKey) { mutableStateOf(true) }
    var failed by remember(kind, tagId, music, accountKey) { mutableStateOf(false) }
    var retryKey by remember(kind, tagId) { mutableIntStateOf(0) }
    var tracks by remember(kind, tagId, music, accountKey) { mutableStateOf<List<MusicTrack>>(emptyList()) }
    var playlists by remember(kind, tagId, music, accountKey) { mutableStateOf<List<CloudPlaylist>>(emptyList()) }
    var recommended by remember(kind, tagId, music, accountKey) { mutableStateOf<List<MusicTrack>>(emptyList()) }
    var tags by remember(kind, tagId, music, accountKey) { mutableStateOf<List<CloudStyleTag>>(emptyList()) }
    var selectedTagId by remember(kind, tagId) { mutableLongStateOf(if (kind == CloudHomeListKind.Style) tagId else 0L) }
    var searchQuery by remember(kind, tagId) { mutableStateOf("") }
    var nextCursor by remember(kind, tagId, music, accountKey) { mutableStateOf<Long?>(null) }
    var loadingMore by remember(kind, tagId) { mutableStateOf(false) }
    var loadMoreFailed by remember(kind, tagId) { mutableStateOf(false) }

    LaunchedEffect(kind, tagId, music, accountKey, retryKey) {
        loading = true
        failed = false
        loadMoreFailed = false
        nextCursor = null
        try {
            when (kind) {
                CloudHomeListKind.Recommendations -> {
                    val result = music.recommendations()
                    recommended = result.tracks.map { it.toMusicTrack() }
                    tags = try {
                        music.styleTags()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        emptyList()
                    }
                    tracks = recommended
                }
                CloudHomeListKind.Playlists -> {
                    playlists = try {
                        music.explorePlaylists("推荐歌单", 50)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        music.recommendedPlaylists()
                    }
                    if (playlists.isEmpty()) playlists = music.recommendedPlaylists()
                }
                CloudHomeListKind.Radar -> {
                    val fromHome = try {
                        music.homeBlocks()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        emptyList()
                    }
                    val merged = LinkedHashMap<Long, CloudPlaylist>()
                    fromHome.filter {
                        it.kind == CloudHomeBlockKind.Playlists &&
                            (it.title?.contains("雷达") == true || it.playlists.any { p -> "雷达" in p.title })
                    }.forEach { block ->
                        block.playlists.filter { "雷达" in it.title }.forEach { merged.putIfAbsent(it.id, it) }
                    }
                    CloudHomeBlocksController.DEFAULT_RADAR_PLAYLISTS.forEach { merged.putIfAbsent(it.id, it) }
                    playlists = merged.values.toList()
                }
                CloudHomeListKind.Charts -> {
                    playlists = music.explorePlaylists("排行榜", 50)
                }
                CloudHomeListKind.Podcasts -> {
                    tracks = music.podcasts(30).map { it.toMusicTrack() }
                }
                CloudHomeListKind.Style -> {
                    val page = music.styleSongs(tagId, 0L, HOME_LIST_PAGE_SIZE)
                    tracks = page.tracks.map { it.toMusicTrack() }
                    nextCursor = page.nextCursor
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        } finally {
            loading = false
        }
    }

    LaunchedEffect(selectedTagId, kind, music, accountKey) {
        if (kind != CloudHomeListKind.Recommendations || selectedTagId <= 0L) return@LaunchedEffect
        loading = true
        failed = false
        loadMoreFailed = false
        nextCursor = null
        try {
            val page = music.styleSongs(selectedTagId, 0L, HOME_LIST_PAGE_SIZE)
            tracks = page.tracks.map { it.toMusicTrack() }
            nextCursor = page.nextCursor
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            tracks = emptyList()
            failed = true
        } finally {
            loading = false
        }
    }

    val shouldLoadMore by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(shouldLoadMore, nextCursor, loading, loadingMore) {
        val cursor = nextCursor ?: return@LaunchedEffect
        if (!shouldLoadMore || loading || loadingMore || loadMoreFailed) return@LaunchedEffect
        val activeTag = if (kind == CloudHomeListKind.Recommendations) selectedTagId else tagId
        if (activeTag <= 0L) return@LaunchedEffect
        loadingMore = true
        try {
            val page = music.styleSongs(activeTag, cursor, HOME_LIST_PAGE_SIZE)
            tracks = tracks + page.tracks.map { it.toMusicTrack() }
            nextCursor = page.nextCursor
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadMoreFailed = true
        } finally {
            loadingMore = false
        }
    }

    val isCurrent: (MusicTrack) -> Boolean = { track ->
        if (currentTrackContentUri != null) {
            track.contentUri == currentTrackContentUri
        } else {
            currentTrackId != null && track.id == currentTrackId
        }
    }
    val isCatalogGrid = kind == CloudHomeListKind.Playlists ||
        kind == CloudHomeListKind.Radar ||
        kind == CloudHomeListKind.Charts ||
        kind == CloudHomeListKind.Podcasts
    val isIosLiquid = kind == CloudHomeListKind.Recommendations || kind == CloudHomeListKind.Style
    val iosPalette = rememberIosLiquidPalette()
    val visiblePlaylists = remember(playlists, searchQuery) {
        if (searchQuery.isBlank()) playlists
        else playlists.filter { it.title.contains(searchQuery.trim(), ignoreCase = true) }
    }
    val playlistGridRows = remember(visiblePlaylists) { visiblePlaylists.chunked(3) }
    val visibleTracks = remember(tracks, searchQuery, kind) {
        if (kind != CloudHomeListKind.Podcasts || searchQuery.isBlank()) tracks
        else {
            val q = searchQuery.trim()
            tracks.filter {
                (it.title?.contains(q, ignoreCase = true) == true) ||
                    (it.artist?.contains(q, ignoreCase = true) == true)
            }
        }
    }
    val trackGridRows = remember(visibleTracks) { visibleTracks.chunked(3) }

    PageScaffold(
        topBar = {
            TopBarBackdrop {
                TopAppBar(
                    title = "",
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = navigationBackIcon(),
                                contentDescription = stringResource(R.string.back),
                                modifier = Modifier.topBarIconSize(),
                            )
                        }
                    },
                )
            }
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        if (isIosLiquid) listOf(iosPalette.canvasTop, iosPalette.canvasBottom)
                        else listOf(DailyPaperTop, DailyPaperBottom),
                    ),
                )
                .scrollEndHaptic()
                .overScrollVertical(scrollBehavior = scrollBehavior)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = padding.adjustPadding(
                top = { it + 8.dp },
                bottom = { maxOf(it, bottomContentPadding) + 20.dp },
            ),
            overscrollEffect = null,
        ) {
            when {
                loading -> item(key = "loading") {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(180.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        InfiniteProgressIndicator(color = MiuixTheme.colorScheme.onSurface)
                    }
                }
                failed -> item(key = "failed") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = stringResource(R.string.cloud_home_error_description),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Text(
                            text = stringResource(R.string.cloud_home_retry),
                            modifier = Modifier
                                .padding(top = 14.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { retryKey++ }
                                .padding(horizontal = 18.dp, vertical = 9.dp),
                            style = MiuixTheme.textStyles.button,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
                else -> {
                    if (kind != CloudHomeListKind.Recommendations) {
                        item(key = "editorial_page_title") {
                            EditorialReveal(delayMillis = 0) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 16.dp),
                                ) {
                                    Text(
                                        text = title,
                                        style = androidx.compose.ui.text.TextStyle(
                                            fontSize = 34.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = (-1.2).sp,
                                            color = DailyInk,
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (isCatalogGrid) {
                                        CatalogSearchBar(
                                            query = searchQuery,
                                            onQueryChange = { searchQuery = it },
                                            placeholder = when (kind) {
                                                CloudHomeListKind.Charts -> "搜索榜单"
                                                CloudHomeListKind.Radar -> "搜索雷达歌单"
                                                CloudHomeListKind.Podcasts -> "搜索播客"
                                                else -> "搜索歌单"
                                            },
                                            modifier = Modifier.padding(top = 14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (kind == CloudHomeListKind.Recommendations && tags.isNotEmpty()) {
                        item(key = "style_header") {
                            EditorialReveal(delayMillis = 0) {
                                Row(
                                    modifier = Modifier.padding(start = 20.dp, top = 6.dp, bottom = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .height(2.dp)
                                            .background(iosPalette.accent),
                                    )
                                    Text(
                                        text = "风格推荐  /  STYLE",
                                        modifier = Modifier.padding(start = 9.dp),
                                        style = androidx.compose.ui.text.TextStyle(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.2.sp,
                                            color = DailyMuted,
                                        ),
                                    )
                                }
                            }
                        }
                        item(key = "style_tags") {
                            EditorialReveal(delayMillis = 80) {
                                LazyRow(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    item(key = "tag_recommend") {
                                        StyleTagChip(
                                            label = "推荐",
                                            selected = selectedTagId == 0L,
                                            palette = iosPalette,
                                            onClick = { selectedTagId = 0L },
                                        )
                                    }
                                    itemsIndexed(
                                        items = tags,
                                        key = { _, tag -> tag.id },
                                    ) { _, tag ->
                                        StyleTagChip(
                                            label = tag.name,
                                            selected = selectedTagId == tag.id,
                                            palette = iosPalette,
                                            onClick = { selectedTagId = tag.id },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (isCatalogGrid) {
                        if (kind == CloudHomeListKind.Podcasts) {
                            if (visibleTracks.isEmpty()) {
                                item(key = "empty") { HomeListEmptyMessage() }
                            } else {
                                itemsIndexed(
                                    items = trackGridRows,
                                    key = { rowIndex, row -> "podcast_row:$rowIndex:${row.firstOrNull()?.contentUri}" },
                                ) { rowIndex, row ->
                                    EditorialReveal(delayMillis = (rowIndex * 45).coerceAtMost(240)) {
                                        HomePodcastGridRow(
                                            tracks = row,
                                            onTrackClick = { track ->
                                                val index = visibleTracks.indexOfFirst { it.contentUri == track.contentUri }
                                                onTrackClick(visibleTracks, index.coerceAtLeast(0))
                                            },
                                        )
                                    }
                                }
                            }
                        } else if (visiblePlaylists.isEmpty()) {
                            item(key = "empty") {
                                HomeListEmptyMessage()
                            }
                        } else {
                            itemsIndexed(
                                items = playlistGridRows,
                                key = { rowIndex, row -> "catalog_row:$rowIndex:${row.firstOrNull()?.id}" },
                            ) { rowIndex, row ->
                                EditorialReveal(delayMillis = (rowIndex * 45).coerceAtMost(240)) {
                                    HomePlaylistGridRow(
                                        playlists = row,
                                        onCloudPlaylistClick = onCloudPlaylistClick,
                                    )
                                }
                            }
                        }
                    } else {
                        if (tracks.isEmpty()) {
                            item(key = "empty") {
                                HomeListEmptyMessage()
                            }
                        } else {
                            item(key = "track_header") {
                                val header = when (kind) {
                                    CloudHomeListKind.Recommendations -> {
                                        if (selectedTagId == 0L) {
                                            "每日推荐"
                                        } else {
                                            tags.firstOrNull { it.id == selectedTagId }?.name ?: tagName
                                        }
                                    }
                                    CloudHomeListKind.Style -> tagName
                                    CloudHomeListKind.Podcasts -> "推荐节目"
                                    else -> title
                                }
                                EditorialReveal(delayMillis = 140) {
                                            Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 16.dp)
                                        .iosLiquidGlass(
                                            cornerRadius = 24.dp,
                                            palette = iosPalette,
                                            shadowElevation = 12.dp,
                                        )
                                        .padding(horizontal = 20.dp, vertical = 18.dp),
                                ) {
                                    Text(
                                        text = if (kind == CloudHomeListKind.Recommendations && selectedTagId == 0L) {
                                            "DAILY PICKS  ·  为你精选"
                                        } else {
                                            "EDITOR'S SELECTION"
                                        },
                                            style = androidx.compose.ui.text.TextStyle(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 1.4.sp,
                                                color = iosPalette.accent,
                                            ),
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = header,
                                                modifier = Modifier.weight(1f),
                                                style = androidx.compose.ui.text.TextStyle(
                                                    fontSize = 30.sp,
                                                    fontWeight = FontWeight.Black,
                                                    letterSpacing = (-0.8).sp,
                                                    color = iosPalette.ink,
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(20.dp))
                                                    .iosLiquidGlass(
                                                        cornerRadius = 20.dp,
                                                        palette = iosPalette,
                                                        fill = iosPalette.accent.copy(alpha = 0.90f),
                                                        rim = Color.White.copy(alpha = 0.26f),
                                                        specular = Color.White.copy(alpha = 0.55f),
                                                        shadow = iosPalette.ink.copy(alpha = 0.18f),
                                                        shadowElevation = 6.dp,
                                                        darkSurface = true,
                                                    )
                                                    .clickable { onTrackClick(visibleTracks, 0) }
                                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                                            ) {
                                                Text(
                                                    text = "播放全部",
                                                    style = androidx.compose.ui.text.TextStyle(
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = iosPalette.onAccent,
                                                    ),
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 12.dp)
                                                .height(1.dp)
                                                .background(iosPalette.divider),
                                        )
                                    }
                                }
                            }
                            if (isIosLiquid) {
                                item(key = "ios_liquid_tracks") {
                                    EditorialReveal(delayMillis = 160) {
                                        IosLiquidTrackSection(
                                            tracks = visibleTracks,
                                            isCurrent = isCurrent,
                                            onTrackClick = onTrackClick,
                                            palette = iosPalette,
                                            modifier = Modifier.padding(horizontal = 16.dp),
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(
                                    items = tracks,
                                    key = { index, track -> "track:${track.contentUri}:$index" },
                                ) { index, track ->
                                    Column {
                                        EditorialReveal(delayMillis = (180 + minOf(index, 6) * 60)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = (index + 1).toString().padStart(2, '0'),
                                                    modifier = Modifier.padding(start = 10.dp).width(30.dp),
                                                    style = androidx.compose.ui.text.TextStyle(
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        fontFamily = FontFamily.Monospace,
                                                        color = if (index < 3) DailyAccent else DailyMuted,
                                                    ),
                                                )
                                                MusicTrackRow(
                                                    track = track,
                                                    isCurrent = isCurrent(track),
                                                    onClick = { onTrackClick(tracks, index) },
                                                    onMoreClick = null,
                                                    descriptionMode = MusicTrackDescriptionMode.ArtistAndAlbum,
                                                    contentPadding = PaddingValues(
                                                        start = 0.dp, top = 9.dp, end = 16.dp, bottom = 9.dp,
                                                    ),
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 54.dp, end = 20.dp)
                                                .height(1.dp)
                                                .background(DailyRule.copy(alpha = 0.6f)),
                                        )
                                    }
                                }
                            }
                            if (loadingMore) {
                                item(key = "loading_more") {
                                    Box(
                                        modifier = Modifier.fillMaxWidth().height(64.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        InfiniteProgressIndicator(color = MiuixTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialReveal(
    delayMillis: Int,
    content: @Composable () -> Unit,
) {
    val progress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 420, delayMillis = delayMillis),
        label = "editorialReveal",
    )
    Box(
        modifier = Modifier.graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * 16f
        },
    ) {
        content()
    }
}

@Composable
private fun StyleTagChip(
    label: String,
    selected: Boolean,
    palette: IosLiquidPalette,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = tween(160),
        label = "styleChipPress",
    )
    Box(
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(20.dp))
            .then(
                if (selected) {
                    Modifier.iosLiquidGlass(
                        cornerRadius = 20.dp,
                        palette = palette,
                        fill = palette.accent.copy(alpha = 0.90f),
                        rim = Color.White.copy(alpha = 0.26f),
                        specular = Color.White.copy(alpha = 0.55f),
                        shadow = palette.ink.copy(alpha = 0.18f),
                        shadowElevation = 6.dp,
                        darkSurface = true,
                    )
                } else {
                    Modifier.iosLiquidGlass(
                        cornerRadius = 20.dp,
                        palette = palette,
                        shadowElevation = 3.dp,
                    )
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) palette.onAccent else palette.ink,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun CatalogSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(DailySearchSurface),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(modifier = Modifier.width(14.dp))
        Icon(
            imageVector = MiuixIcons.Symbol.Search.toImageVector(),
            contentDescription = placeholder,
            modifier = Modifier.size(18.dp),
            tint = DailyMuted,
        )
        Spacer(modifier = Modifier.width(10.dp))
        androidx.compose.foundation.text.BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(
                color = DailyInk,
                fontSize = 14.sp,
            ),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(DailyAccent),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 14.sp,
                            color = DailyMuted,
                        ),
                    )
                }
                inner()
            },
        )
        Spacer(modifier = Modifier.width(14.dp))
    }
}

@Composable
private fun HomePlaylistGridRow(
    playlists: List<CloudPlaylist>,
    onCloudPlaylistClick: (CloudPlaylist) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        playlists.forEach { playlist ->
            HomePlaylistGridCard(
                playlist = playlist,
                onClick = { onCloudPlaylistClick(playlist) },
                modifier = Modifier.weight(1f),
            )
        }
        repeat(3 - playlists.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun HomePlaylistGridCard(
    playlist: CloudPlaylist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(160),
        label = "catalogCardPress",
    )
    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(DailyDivider),
            contentAlignment = Alignment.Center,
        ) {
            CloudPlaylistArtwork(
                playlistId = playlist.id,
                coverUrl = playlist.cover,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 8.dp,
            )
        }
        Text(
            text = playlist.title,
            modifier = Modifier.padding(top = 8.dp),
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = DailyInk,
                lineHeight = 19.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (playlist.count > 0) {
            Text(
                text = pluralStringResource(
                    R.plurals.playlist_card_song_count,
                    playlist.count,
                    playlist.count,
                ),
                modifier = Modifier.padding(top = 2.dp),
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = 12.sp,
                    color = DailyMuted,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HomePodcastGridRow(
    tracks: List<MusicTrack>,
    onTrackClick: (MusicTrack) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        tracks.forEach { track ->
            HomePodcastGridCard(
                track = track,
                onClick = { onTrackClick(track) },
                modifier = Modifier.weight(1f),
            )
        }
        repeat(3 - tracks.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun HomePodcastGridCard(
    track: MusicTrack,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(160),
        label = "podcastCardPress",
    )
    Column(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(8.dp))
                .background(DailyDivider),
        ) {
            TrackArtwork(
                contentUri = track.contentUri,
                dateModifiedEpochSeconds = track.dateModifiedEpochSeconds,
                fileSizeBytes = track.fileSizeBytes,
                modifier = Modifier.fillMaxSize(),
                size = 240.dp,
                cornerRadius = 8.dp,
            )
        }
        Text(
            text = track.title.orEmpty(),
            modifier = Modifier.padding(top = 8.dp),
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = DailyInk,
                lineHeight = 19.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = track.artist.orEmpty(),
            modifier = Modifier.padding(top = 2.dp),
            style = androidx.compose.ui.text.TextStyle(
                fontSize = 12.sp,
                color = DailyMuted,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun IosLiquidTrackSection(
    tracks: List<MusicTrack>,
    isCurrent: (MusicTrack) -> Boolean,
    onTrackClick: (List<MusicTrack>, Int) -> Unit,
    palette: IosLiquidPalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .iosLiquidGlass(cornerRadius = 26.dp, palette = palette, shadowElevation = 12.dp)
            .padding(vertical = 6.dp),
    ) {
        tracks.forEachIndexed { index, track ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onTrackClick(tracks, index) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = (index + 1).toString().padStart(2, '0'),
                    modifier = Modifier.width(32.dp),
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = if (index < 3) palette.accent else palette.muted,
                    ),
                )
                TrackArtwork(
                    contentUri = track.contentUri,
                    dateModifiedEpochSeconds = track.dateModifiedEpochSeconds,
                    fileSizeBytes = track.fileSizeBytes,
                    size = 52.dp,
                    cornerRadius = 10.dp,
                    modifier = Modifier.size(52.dp),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp, end = 8.dp),
                ) {
                    Text(
                        text = track.title.orEmpty(),
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isCurrent(track)) palette.accent else palette.ink,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(track.artist, track.album).joinToString(" · "),
                        modifier = Modifier.padding(top = 3.dp),
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 12.sp,
                            color = palette.muted,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val seconds = track.durationMs / 1000L
                Text(
                    text = "%02d:%02d".format(seconds / 60, seconds % 60),
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = palette.muted,
                    ),
                )
            }
            if (index < tracks.lastIndex) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 60.dp, end = 16.dp)
                        .height(0.7.dp)
                        .background(palette.divider),
                )
            }
        }
    }
}

@Composable
private fun HomeListEmptyMessage() {
    Box(
        modifier = Modifier.fillMaxWidth().height(160.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.cloud_home_action_empty),
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}
