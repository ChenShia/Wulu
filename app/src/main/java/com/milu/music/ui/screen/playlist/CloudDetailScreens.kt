package com.milu.music.ui.screen.playlist

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.milu.cloud.api.CloudAlbum
import com.milu.cloud.api.CloudAlbumDetail
import com.milu.cloud.api.CloudArtistDetail
import com.milu.cloud.api.CloudMusicRepository
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop as miuixLayerBackdrop
import com.milu.music.ui.component.TopAppBar
import com.milu.music.ui.component.TopBarBackdrop
import com.milu.music.MeloxApplication
import com.milu.music.R
import com.milu.music.cloud.toMusicTrack
import com.milu.music.data.playlist.PlaylistSortConfig
import com.milu.music.data.playlist.cloudTracksAsLocalPlaylist
import com.milu.music.model.MusicTrack
import com.milu.music.model.QueueInsertion
import com.milu.music.ui.component.Icon
import com.milu.music.ui.component.IconButton
import com.milu.music.ui.component.LazyColumn
import com.milu.music.ui.component.PageScaffold
import com.milu.music.ui.component.TopAppBar
import com.milu.music.ui.component.TopBarBackdrop
import com.milu.music.ui.component.adjustPadding
import com.milu.music.ui.component.library.CloudPlaylistArtwork
import com.milu.music.ui.component.library.rememberCloudPlaylistArtworkColor
import com.milu.music.ui.component.library.MusicTrackDescriptionMode
import com.milu.music.ui.component.library.MusicTrackRow
import com.milu.music.ui.component.navigationBackIcon
import com.milu.music.ui.component.overScrollVertical
import com.milu.music.ui.component.topBarIconSize
import com.milu.music.ui.screen.library.CloudArtistSongsState
import com.milu.music.ui.screen.playback.immersiveBackdropTone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private const val CLOUD_ARTIST_ALBUMS_PAGE_SIZE = 30
private const val CLOUD_ARTIST_HOT_SONG_LIMIT = 20
private const val CLOUD_ARTIST_HOT_PAGE_SIZE = 5

/**
 * MeloX-style immersive detail palette: area-average the avatar, split at the
 * 0.52 luminance threshold, mix toward 0.055 (dark) or 0.94 (light), then
 * retain part of the original chroma so the whole artist page inherits one
 * dominant hue while white text stays readable.
 */
private fun meloxArtistTone(base: Color): Color {
    val r = base.red.coerceIn(0f, 1f)
    val g = base.green.coerceIn(0f, 1f)
    val b = base.blue.coerceIn(0f, 1f)
    val luminance = r * 0.2126f + g * 0.7152f + b * 0.0722f
    val dark = luminance < 0.52f
    val neutral = if (dark) 0.055f else 0.94f
    val sourceWeight = if (dark) 0.38f else 0.30f
    val neutralWeight = 1f - sourceWeight
    var red = (r * sourceWeight + neutral * neutralWeight).coerceIn(0f, 1f)
    var green = (g * sourceWeight + neutral * neutralWeight).coerceIn(0f, 1f)
    var blue = (b * sourceWeight + neutral * neutralWeight).coerceIn(0f, 1f)
    red += (r - red) * 0.30f
    green += (g - green) * 0.30f
    blue += (b - blue) * 0.30f
    val mixedLuminance = red * 0.2126f + green * 0.7152f + blue * 0.0722f
    if (mixedLuminance > 0.34f) {
        val scale = 0.34f / mixedLuminance
        red = (red * scale).coerceIn(0f, 1f)
        green = (green * scale).coerceIn(0f, 1f)
        blue = (blue * scale).coerceIn(0f, 1f)
    }
    return Color(red, green, blue, 1f)
}
private val CloudArtistAvatarSize = 116.dp
private val CloudArtistAlbumCardWidth = 144.dp
private val CloudArtistAlbumCornerRadius = 14.dp

@Composable
fun CloudAlbumDetailScreen(
    albumId: Long,
    currentTrackId: Long?,
    currentTrackContentUri: String?,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    selectionExitRequest: Int,
    onSelectionModeChange: (Boolean) -> Unit,
    onTrackClick: (List<MusicTrack>, Int) -> Unit,
    onShufflePlay: (List<MusicTrack>) -> Unit,
    onAddToQueue: (List<MusicTrack>, QueueInsertion, () -> Unit) -> Unit,
    onAddToPlaylist: (MusicTrack) -> Unit,
    onOpenArtist: (Long) -> Unit = {},
    onOpenAlbumComments: (Long, String) -> Unit = { _, _ -> },
    miniPlayerTop: Float? = null,
    playerContentBounds: Rect = Rect.Zero,
) {
    val context = LocalContext.current
    val cloud = remember(context) {
        (context.applicationContext as MeloxApplication).cloud
    }
    val authState by cloud.auth.state.collectAsStateWithLifecycle()
    val accountKey = authState.active?.let { it.id to authState.revision }
    val subscribedAlbums by cloud.music.subscribedAlbums.collectAsStateWithLifecycle()
    val albumSubscribed = remember(albumId, subscribedAlbums) { subscribedAlbums.any { it.id == albumId } }
    val scope = rememberCoroutineScope()
    var detail by remember(albumId, cloud.music, accountKey) { mutableStateOf<CloudAlbumDetail?>(null) }
    var loading by remember(albumId, cloud.music, accountKey) { mutableStateOf(true) }
    var failed by remember(albumId, cloud.music, accountKey) { mutableStateOf(false) }
    var retryKey by remember(albumId) { mutableIntStateOf(0) }
    LaunchedEffect(albumId, cloud.music, accountKey, retryKey) {
        loading = true
        failed = false
        try {
            val loaded = cloud.music.album(albumId)
            detail = loaded
            if (loaded == null) failed = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        } finally {
            loading = false
        }
    }
    var sortConfig by remember(albumId) { mutableStateOf(PlaylistSortConfig()) }
    val tracks = detail?.tracks.orEmpty()
    val loadedDetail = detail
    if (loadedDetail != null && selectionExitRequest == 0) {
        CodaAlbumDetailContent(
            detail = loadedDetail,
            currentTrackId = currentTrackId,
            currentTrackContentUri = currentTrackContentUri,
            bottomContentPadding = bottomContentPadding,
            onBack = onBack,
            onTrackClick = onTrackClick,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            subscribed = albumSubscribed,
            onToggleSubscribe = { target ->
                scope.launch {
                    try {
                        cloud.music.setAlbumSubscribed(albumId, target)
                    } catch (_: Exception) {
                        // Login state is handled by the cloud account screen.
                    }
                }
            },
            onOpenArtist = onOpenArtist,
            onOpenAlbumComments = onOpenAlbumComments,
        )
        return
    }
    val localPlaylist = remember(detail, albumId) {
        cloudTracksAsLocalPlaylist(
            id = "cloud-album:$albumId",
            name = detail?.album?.title.orEmpty(),
            tracks = tracks,
        )
    }
    PlaylistDetailScreen(
        playlist = localPlaylist,
        libraryTracks = emptyList(),
        readableContentUris = emptySet(),
        currentTrackId = currentTrackId,
        artistGroups = emptyList(),
        bottomContentPadding = bottomContentPadding,
        onBack = onBack,
        selectionExitRequest = selectionExitRequest,
        onSelectionModeChange = onSelectionModeChange,
        onTrackClick = onTrackClick,
        onShufflePlay = onShufflePlay,
        onAddToQueue = onAddToQueue,
        onAddToPlaylist = onAddToPlaylist,
        onGoToAlbum = { _ -> },
        onGoToArtist = { _ -> },
        onExternalEditReturned = { _ -> },
        showMusicTagEditor = false,
        showLyricoEditor = false,
        showLunaBeatEditor = false,
        showSaltAudioEditor = false,
        showSaltAudioAnalyzer = false,
        onRename = {},
        onSetCustomCover = { false },
        onDelete = {},
        onRemoveEntries = {},
        onMoveEntry = { false },
        sortConfig = sortConfig,
        onSortConfigChange = { sortConfig = it },
        currentTrackContentUri = currentTrackContentUri,
        miniPlayerTop = miniPlayerTop,
        playerContentBounds = playerContentBounds,
        readOnly = true,
        loading = loading && detail == null,
        loadError = failed && detail == null,
        onRetry = { retryKey++ },
    )
}

@Composable
fun CloudArtistDetailScreen(
    artistId: Long,
    currentTrackId: Long?,
    currentTrackContentUri: String?,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    selectionExitRequest: Int,
    onSelectionModeChange: (Boolean) -> Unit,
    onTrackClick: (List<MusicTrack>, Int) -> Unit,
    onShufflePlay: (List<MusicTrack>) -> Unit,
    onAddToQueue: (List<MusicTrack>, QueueInsertion, () -> Unit) -> Unit,
    onAddToPlaylist: (MusicTrack) -> Unit,
    miniPlayerTop: Float? = null,
    playerContentBounds: Rect = Rect.Zero,
) {
    val context = LocalContext.current
    val cloud = remember(context) {
        (context.applicationContext as MeloxApplication).cloud
    }
    val authState by cloud.auth.state.collectAsStateWithLifecycle()
    val accountKey = authState.active?.let { it.id to authState.revision }
    val scope = rememberCoroutineScope()
    val songs = remember(artistId, cloud.music, accountKey) {
        CloudArtistSongsState(cloud.music, scope)
    }
    val albums = remember(artistId, cloud.music, accountKey) {
        CloudArtistAlbumsState(cloud.music, scope)
    }
    var profile by remember(artistId, cloud.music, accountKey) { mutableStateOf<CloudArtistDetail?>(null) }
    var profileLoading by remember(artistId, cloud.music, accountKey) { mutableStateOf(true) }
    var profileFailed by remember(artistId, cloud.music, accountKey) { mutableStateOf(false) }
    var retryKey by remember(artistId) { mutableIntStateOf(0) }
    LaunchedEffect(songs, artistId) {
        songs.load(artistId)
    }
    LaunchedEffect(albums, artistId) {
        albums.load(artistId)
    }
    LaunchedEffect(artistId, cloud.music, accountKey, retryKey) {
        profileLoading = true
        profileFailed = false
        try {
            val loaded = cloud.music.artistDetail(artistId)
            profile = loaded
            if (loaded == null) profileFailed = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            profileFailed = true
        } finally {
            profileLoading = false
        }
    }
    DisposableEffect(songs) {
        onDispose { songs.clear() }
    }
    DisposableEffect(albums) {
        onDispose { albums.clear() }
    }
    var selectedTrack by remember { mutableStateOf<MusicTrack?>(null) }
    val listState = rememberLazyListState()
    val artistStickyBar by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 160
        }
    }
    val artistStickyAlpha by animateFloatAsState(
        targetValue = if (artistStickyBar) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "artistStickyBar",
    )
    val navigator = LocalCloudNavigator.current
    val allSongs = songs.tracks
    val hotSongs = remember(profile, allSongs) {
        val hot = profile?.hotSongs.orEmpty().map { it.toMusicTrack() }.take(CLOUD_ARTIST_HOT_SONG_LIMIT)
        hot.ifEmpty { allSongs.take(CLOUD_ARTIST_HOT_SONG_LIMIT) }
    }
    val artistName = profile?.name?.takeIf { it.isNotBlank() }
        ?: allSongs.firstOrNull()?.artist?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.cloud_artist_unknown)
    val songCount = maxOf(profile?.songCount ?: 0, allSongs.size)
    val albumCount = maxOf(profile?.albumCount ?: 0, albums.albums.size)
    val playableTracks = if (allSongs.isNotEmpty()) allSongs else hotSongs
    val isCurrent: (MusicTrack) -> Boolean = { track ->
        if (currentTrackContentUri != null) {
            track.contentUri == currentTrackContentUri
        } else {
            currentTrackId != null && track.id == currentTrackId
        }
    }
    val openAlbum: (CloudAlbum) -> Unit = { album ->
        val open = navigator?.openAlbum
        if (open != null) {
            open(album.id)
        } else {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://music.163.com/album?id=${album.id}")))
        }
    }
    val shouldLoadMore by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(shouldLoadMore, songs.hasMore, songs.loadingMore, songs.loading) {
        if (shouldLoadMore && songs.hasMore && !songs.loading && !songs.loadingMore) {
            songs.loadMore()
        }
    }
    // Immersive avatar-derived color wash, matching the reference artist experience.
    val artistBackdrop = rememberLayerBackdrop()
    val miuixArtistBarBackdrop = top.yukonga.miuix.kmp.blur.rememberLayerBackdrop()
    val extractedColor = rememberCloudPlaylistArtworkColor(artistId, profile?.avatar)
    val targetTone = remember(extractedColor) {
        meloxArtistTone(extractedColor ?: Color(0xFF2B3A55))
    }
    val tone by animateColorAsState(targetTone, tween(420), label = "artistImmersiveTone")
    val deepTone = remember(tone) { lerp(tone, Color(0xFF090B0F), 0.54f) }
    val darkThemeController = remember { ThemeController(colorSchemeMode = ColorSchemeMode.Dark) }
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var followed by remember(artistId, profile) { mutableStateOf(profile?.followed ?: false) }
    LaunchedEffect(artistId, profile) {
        followed = profile?.followed ?: false
    }
    val toggleFollow: () -> Unit = {
        val next = !followed
        followed = next
        scope.launch {
            try {
                cloud.music.setArtistFollowed(artistId, next)
            } catch (_: Exception) {
                followed = !next
            }
        }
    }
    val hotPages = (hotSongs.size + CLOUD_ARTIST_HOT_PAGE_SIZE - 1) / CLOUD_ARTIST_HOT_PAGE_SIZE
    val hotPagerState = rememberPagerState(pageCount = { hotPages.coerceAtLeast(1) })
    val hotFling = PagerDefaults.flingBehavior(state = hotPagerState)
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(hotPagerState) {
        var lastPage = hotPagerState.currentPage
        snapshotFlow { hotPagerState.currentPage }.collect { page ->
            if (page != lastPage) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                lastPage = page
            }
        }
    }
    MiuixTheme(colors = darkThemeController.currentColors()) {
    PageScaffold(topBar = {}) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .miuixLayerBackdrop(miuixArtistBarBackdrop),
            ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(artistBackdrop)
                    .background(
                        Brush.verticalGradient(
                            0f to tone,
                            0.42f to lerp(tone, deepTone, 0.35f),
                            0.78f to deepTone,
                            1f to lerp(deepTone, Color(0xFF0A0C10), 0.42f),
                        ),
                    ),
            ) {
                if (!profile?.avatar.isNullOrBlank()) {
                    // Soft blurred color wash extracted from the avatar — no zoomed portrait,
                    // so the circular avatar stays the only recognizable image on the page.
                    val glowColor = extractedColor?.copy(alpha = 0.62f) ?: tone.copy(alpha = 0.55f)
                    // The radial gradient is already soft; skip a 72dp RenderEffect blur on a
                    // 560dp full-width layer, which cost a GPU blur pass on every artist scroll.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(560.dp)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        glowColor,
                                        tone.copy(alpha = 0.42f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.18f),
                                    0.30f to tone.copy(alpha = 0.26f),
                                    0.62f to deepTone.copy(alpha = 0.82f),
                                    1f to deepTone,
                                ),
                            ),
                    )
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical(),
                contentPadding = padding.adjustPadding(
                    top = { maxOf(it, statusBarTop + 6.dp) },
                    bottom = { maxOf(it, bottomContentPadding) + 16.dp },
                ),
                overscrollEffect = null,
            ) {
                item(key = "artist_back", contentType = "back") {
                    CodaLiquidGlassIconButton(
                        onClick = onBack,
                        backdrop = artistBackdrop,
                        size = 42.dp,
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp),
                        content = {
                            Icon(
                                imageVector = navigationBackIcon(),
                                contentDescription = stringResource(R.string.back),
                                modifier = Modifier.size(19.dp),
                                tint = Color.White,
                            )
                        },
                    )
                }
                item(key = "artist_profile", contentType = "profile") {
                    CloudArtistProfileHeader(
                        artistId = artistId,
                        name = artistName,
                        avatar = profile?.avatar,
                        description = profile?.description.orEmpty(),
                        songCount = songCount,
                        albumCount = albumCount,
                        loading = profileLoading && profile == null,
                        failed = profileFailed && profile == null,
                        canPlay = playableTracks.isNotEmpty(),
                        followed = followed,
                        backdrop = artistBackdrop,
                        onToggleFollow = toggleFollow,
                        onRetry = { retryKey++ },
                        onPlayAll = {
                            if (playableTracks.isNotEmpty()) onTrackClick(playableTracks, 0)
                        },
                        onShuffle = {
                            if (playableTracks.isNotEmpty()) onShufflePlay(playableTracks)
                        },
                    )
                }
                if (hotSongs.isNotEmpty()) {
                    item(key = "artist_hot_header", contentType = "header") {
                        CloudArtistSectionHeader(
                            title = stringResource(R.string.cloud_artist_hot_songs),
                            trailingContent = {
                                ArtistHotPageDots(
                                    pageCount = hotPages.coerceAtLeast(1),
                                    currentPage = hotPagerState.currentPage,
                                )
                            },
                        )
                    }
                    item(key = "artist_hot_pager", contentType = "hot_pager") {
                        HorizontalPager(
                            state = hotPagerState,
                            flingBehavior = hotFling,
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height((CLOUD_ARTIST_HOT_PAGE_SIZE * 68).dp),
                        ) { page ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                hotSongs.chunked(CLOUD_ARTIST_HOT_PAGE_SIZE)
                                    .getOrNull(page).orEmpty()
                                    .forEachIndexed { index, track ->
                                        val globalIndex = page * CLOUD_ARTIST_HOT_PAGE_SIZE + index
                                        MusicTrackRow(
                                            track = track,
                                            isCurrent = isCurrent(track),
                                            onClick = { onTrackClick(hotSongs, globalIndex) },
                                            onMoreClick = { selectedTrack = track },
                                            descriptionMode = MusicTrackDescriptionMode.ArtistAndAlbum,
                                        )
                                    }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            if (albums.albums.isNotEmpty() || albums.loading || albums.failed) {
                item(key = "artist_albums_header", contentType = "header") {
                    CloudArtistSectionHeader(
                        title = stringResource(R.string.cloud_artist_albums),
                    )
                }
                item(key = "artist_albums", contentType = "albums") {
                    when {
                        albums.albums.isNotEmpty() -> CloudArtistAlbumsRail(
                            albums = albums.albums,
                            onAlbumClick = openAlbum,
                        )
                        albums.loading -> Box(
                            modifier = Modifier.fillMaxWidth().height(96.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            InfiniteProgressIndicator(color = MiuixTheme.colorScheme.onSurface)
                        }
                        else -> CloudPlaylistsMessageCard(
                            message = stringResource(R.string.cloud_playlists_load_failed),
                            actionLabel = stringResource(R.string.cloud_playlists_retry),
                            onAction = albums::retry,
                        )
                    }
                }
            }
            item(key = "artist_all_songs_header", contentType = "header") {
                CloudArtistSectionHeader(
                    title = stringResource(R.string.cloud_artist_all_songs),
                    trailing = if (allSongs.isNotEmpty()) {
                        pluralStringResource(R.plurals.playlist_card_song_count, allSongs.size, allSongs.size)
                    } else {
                        null
                    },
                )
            }
            when {
                songs.loading && allSongs.isEmpty() -> item(key = "artist_songs_loading") {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        InfiniteProgressIndicator(color = MiuixTheme.colorScheme.onSurface)
                    }
                }
                songs.failed && allSongs.isEmpty() -> item(key = "artist_songs_failed") {
                    CloudPlaylistsMessageCard(
                        message = stringResource(R.string.cloud_playlists_load_failed),
                        actionLabel = stringResource(R.string.cloud_playlists_retry),
                        onAction = songs::retry,
                    )
                }
                allSongs.isEmpty() && songs.loaded -> item(key = "artist_songs_empty") {
                    CloudPlaylistsMessageCard(
                        message = stringResource(R.string.cloud_artist_empty),
                    )
                }
                else -> itemsIndexed(
                    items = allSongs,
                    key = { index, track -> "all:${track.contentUri}:$index" },
                    contentType = { _, _ -> "track" },
                ) { index, track ->
                    MusicTrackRow(
                        track = track,
                        isCurrent = isCurrent(track),
                        onClick = { onTrackClick(allSongs, index) },
                        onMoreClick = { selectedTrack = track },
                        descriptionMode = MusicTrackDescriptionMode.ArtistAndAlbum,
                    )
                }
            }
            if (allSongs.isNotEmpty() && (songs.hasMore || songs.loadingMore || songs.loadMoreFailed)) {
                item(key = "artist_songs_footer", contentType = "footer") {
                    CloudPlaylistsFooter(
                        loadingMore = songs.loadingMore,
                        loadMoreFailed = songs.loadMoreFailed,
                        hasMore = songs.hasMore,
                        onLoadMore = songs::loadMore,
                    )
                }
            }
        }
    }
            if (artistStickyBar) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = artistStickyAlpha },
                ) {
                    TopBarBackdrop(backdrop = miuixArtistBarBackdrop) {
                        TopAppBar(
                            title = artistName,
                            expandable = false,
                            navigationIcon = {
                                CodaLiquidGlassIconButton(
                                    onClick = onBack,
                                    backdrop = artistBackdrop,
                                    size = 42.dp,
                                    modifier = Modifier.padding(start = 16.dp),
                                    content = {
                                        Icon(
                                            imageVector = navigationBackIcon(),
                                            contentDescription = stringResource(R.string.back),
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
            }
    }
    if (selectedTrack != null) {
        CloudTrackActionsOverlay(
            track = selectedTrack,
            onDismiss = { selectedTrack = null },
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
        )
    }
    }
}

@Composable
private fun CloudArtistProfileHeader(
    artistId: Long,
    name: String,
    avatar: String?,
    description: String,
    songCount: Int,
    albumCount: Int,
    loading: Boolean,
    failed: Boolean,
    canPlay: Boolean,
    followed: Boolean,
    backdrop: Backdrop,
    onToggleFollow: () -> Unit,
    onRetry: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var introExpanded by remember(artistId) { mutableStateOf(false) }
    val retryInteraction = remember { MutableInteractionSource() }
    val expandInteraction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CloudArtistAvatar(
            artistId = artistId,
            avatar = avatar,
            name = name,
            modifier = Modifier.size(CloudArtistAvatarSize),
        )
        Text(
            text = name,
            modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 24.dp),
            style = MiuixTheme.textStyles.title1,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (loading) {
            Box(
                modifier = Modifier.padding(top = 14.dp).size(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                InfiniteProgressIndicator(color = Color.White)
            }
        } else {
            if (songCount > 0 || albumCount > 0) {
                Text(
                    text = stringResource(R.string.cloud_artist_stats, songCount, albumCount),
                    modifier = Modifier.padding(top = 6.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = Color.White.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center,
                )
            }
            if (failed) {
                Text(
                    text = stringResource(R.string.cloud_artist_load_failed) +
                        " · " + stringResource(R.string.cloud_playlists_retry),
                    modifier = Modifier
                        .clickable(
                            interactionSource = retryInteraction,
                            indication = null,
                            onClick = onRetry,
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MiuixTheme.textStyles.footnote1,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (description.isNotBlank()) {
            val expandable = description.length > 60 || description.count { it == '\n' } >= 2
            Text(
                text = description,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, top = 10.dp, end = 24.dp),
                style = MiuixTheme.textStyles.body2,
                color = Color.White.copy(alpha = 0.82f),
                textAlign = TextAlign.Center,
                maxLines = if (introExpanded) Int.MAX_VALUE else 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (expandable) {
                Text(
                    text = stringResource(
                        if (introExpanded) R.string.cloud_artist_intro_collapse else R.string.cloud_artist_intro_expand,
                    ),
                    modifier = Modifier
                        .clickable(
                            interactionSource = expandInteraction,
                            indication = null,
                            onClick = { introExpanded = !introExpanded },
                        )
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    style = MiuixTheme.textStyles.button,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtistGlassAction(
                label = stringResource(R.string.cloud_liked_play_all),
                icon = MiuixIcons.Symbol.Play.toImageVector(),
                backdrop = backdrop,
                enabled = canPlay,
                emphasized = true,
                onClick = onPlayAll,
                modifier = Modifier.weight(1.25f),
            )
            ArtistGlassAction(
                label = stringResource(R.string.cloud_liked_shuffle),
                backdrop = backdrop,
                enabled = canPlay,
                onClick = onShuffle,
                modifier = Modifier.weight(1f),
            )
            ArtistGlassAction(
                label = if (followed) "已关注" else "+ 关注",
                backdrop = backdrop,
                emphasized = followed,
                onClick = onToggleFollow,
                modifier = Modifier.weight(0.8f),
            )
        }
    }
}

@Composable
private fun ArtistGlassAction(
    label: String,
    backdrop: Backdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    enabled: Boolean = true,
    emphasized: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .codaLiquidGlass(
                backdrop = backdrop,
                cornerRadius = 24.dp,
                tint = Color.White,
                tintAlpha = (if (emphasized) 0.30f else 0.18f) + if (pressed) 0.10f else 0f,
                blurRadius = 18.dp,
                showHighlight = true,
                enableLens = false,
                enableVibrancy = false,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = Color.White,
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CloudArtistAvatar(
    artistId: Long,
    avatar: String?,
    name: String,
    modifier: Modifier = Modifier,
) {
    val initial = remember(name) { name.trim().take(1).uppercase() }
    Box(
        modifier = modifier
            .squircleClip(CloudArtistAvatarSize / 2)
            .background(MiuixTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (initial.isNotEmpty()) {
            Text(
                text = initial,
                style = MiuixTheme.textStyles.title1,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        if (!avatar.isNullOrBlank()) {
            CloudPlaylistArtwork(
                playlistId = artistId,
                coverUrl = avatar,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = CloudArtistAvatarSize / 2,
            )
        }
    }
}

@Composable
private fun CloudArtistSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MiuixTheme.textStyles.title4,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
        if (trailingContent != null) {
            trailingContent()
        } else if (trailing != null) {
            Text(
                text = trailing,
                style = MiuixTheme.textStyles.footnote1,
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ArtistHotPageDots(
    pageCount: Int,
    currentPage: Int,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(pageCount) { index ->
            val active = index == currentPage
            val width by animateDpAsState(
                targetValue = if (active) 16.dp else 6.dp,
                animationSpec = tween(220),
                label = "artistHotDotWidth",
            )
            val alpha by animateFloatAsState(
                targetValue = if (active) 0.92f else 0.32f,
                animationSpec = tween(220),
                label = "artistHotDotAlpha",
            )
            Box(
                modifier = Modifier
                    .size(width, 6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = alpha)),
            )
        }
    }
}

@Composable
private fun CloudArtistAlbumsRail(
    albums: List<CloudAlbum>,
    onAlbumClick: (CloudAlbum) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth().padding(bottom = 6.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(
            items = albums,
            key = { album -> album.id },
        ) { album ->
            val interaction = remember(album.id) { MutableInteractionSource() }
            val year = remember(album.publishTime) { albumYear(album.publishTime) }
            val trackCount = album.trackCount
            val countText = if (trackCount > 0) {
                pluralStringResource(R.plurals.playlist_card_song_count, trackCount, trackCount)
            } else {
                null
            }
            val meta = listOfNotNull(year, countText).joinToString(" · ")
            Column(
                modifier = Modifier
                    .width(CloudArtistAlbumCardWidth)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { onAlbumClick(album) },
                    ),
            ) {
                Box(
                    modifier = Modifier
                        .size(CloudArtistAlbumCardWidth)
                        .background(
                            color = MiuixTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(CloudArtistAlbumCornerRadius),
                        ),
                ) {
                    CloudPlaylistArtwork(
                        playlistId = album.id,
                        coverUrl = album.cover,
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = CloudArtistAlbumCornerRadius,
                    )
                }
                Text(
                    text = album.title,
                    modifier = Modifier.padding(top = 8.dp),
                    style = MiuixTheme.textStyles.body2,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        modifier = Modifier.padding(top = 2.dp),
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private fun albumYear(publishTime: Long): String? {
    if (publishTime <= 0L) return null
    val millis = if (publishTime < 100_000_000_000L) publishTime * 1000L else publishTime
    return runCatching {
        java.time.Instant.ofEpochMilli(millis)
            .atZone(java.time.ZoneId.systemDefault())
            .year
            .toString()
    }.getOrNull()
}

internal class CloudArtistAlbumsState(
    private val music: CloudMusicRepository,
    private val scope: CoroutineScope,
) {
    var artistId by mutableStateOf(0L)
        private set
    var albums by mutableStateOf<List<CloudAlbum>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var loaded by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var loadMoreFailed by mutableStateOf(false)
        private set
    var hasMore by mutableStateOf(false)
        private set
    private var nextOffset: Int? = null
    private var generation = 0
    private var job: Job? = null

    fun clear() {
        generation++
        job?.cancel()
        job = null
        artistId = 0L
        albums = emptyList()
        loading = false
        loaded = false
        failed = false
        loadingMore = false
        loadMoreFailed = false
        hasMore = false
        nextOffset = null
    }

    fun load(id: Long) {
        if (id <= 0L) {
            clear()
            return
        }
        if (id == artistId && (loading || loaded)) return
        generation++
        job?.cancel()
        artistId = id
        albums = emptyList()
        loading = true
        loaded = false
        failed = false
        loadingMore = false
        loadMoreFailed = false
        hasMore = false
        nextOffset = null
        request(id, offset = 0, initial = true)
    }

    fun retry() {
        if (artistId <= 0L) return
        if (albums.isEmpty()) {
            generation++
            job?.cancel()
            loading = true
            loaded = false
            failed = false
            loadingMore = false
            loadMoreFailed = false
            hasMore = false
            nextOffset = null
            request(artistId, offset = 0, initial = true)
        } else {
            loadMore()
        }
    }

    fun loadMore() {
        if (loading || loadingMore || !hasMore) return
        val offset = nextOffset ?: return
        loadMoreFailed = false
        request(artistId, offset, initial = false)
    }

    private fun request(id: Long, offset: Int, initial: Boolean) {
        val requestGeneration = generation
        if (initial) loading = true else loadingMore = true
        job = scope.launch {
            try {
                val page = music.artistAlbums(id, offset, CLOUD_ARTIST_ALBUMS_PAGE_SIZE)
                if (requestGeneration != generation) return@launch
                val known = if (initial) emptySet() else albums.mapTo(HashSet(), CloudAlbum::id)
                val incoming = page.items.filter { it.id !in known }
                albums = if (initial) incoming else albums + incoming
                val next = page.nextOffset?.takeIf { page.items.isNotEmpty() }
                nextOffset = next
                hasMore = next != null
                loaded = true
                failed = false
                loadMoreFailed = false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (requestGeneration != generation) return@launch
                if (initial) failed = true else loadMoreFailed = true
            } finally {
                if (requestGeneration == generation) {
                    loading = false
                    loadingMore = false
                }
            }
        }
    }
}
