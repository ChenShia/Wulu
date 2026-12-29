package com.milu.music.ui.screen.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.milu.cloud.api.CloudAccount
import com.milu.cloud.api.CloudPlaylist
import com.milu.music.MeloxApplication
import com.milu.music.R
import com.milu.music.cloud.cloudSongId
import com.milu.music.model.MusicTrack
import com.milu.music.model.QueueInsertion
import com.milu.music.ui.adaptiveWindowSize
import com.milu.music.ui.component.DefaultUserAvatar
import com.milu.music.ui.component.LazyColumn
import com.milu.music.ui.component.PageCard
import com.milu.music.ui.component.adjustPadding
import com.milu.music.ui.component.library.CloudPlaylistArtwork
import com.milu.music.ui.component.library.MusicTrackRow
import com.milu.music.ui.component.library.PlaylistGridHorizontalPadding
import com.milu.music.ui.component.library.gridViewportWidth
import com.milu.music.ui.component.library.playlistGridColumnCount
import com.milu.music.ui.component.library.responsiveGridColumnCount
import com.milu.music.ui.component.overScrollVertical
import com.milu.music.ui.screen.playlist.CloudPlaylistCard
import com.milu.music.ui.screen.playlist.CloudPlaylistsFooter
import com.milu.music.ui.screen.playlist.CloudPlaylistsLoadingCard
import com.milu.music.ui.screen.playlist.CloudPlaylistsMessageCard
import com.milu.music.ui.screen.playlist.CloudPlaylistsState
import com.milu.music.ui.screen.playlist.CloudTrackActionsOverlay
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Profile
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

internal enum class LibrarySection { LIKED, PLAYLISTS, RECENT }

@Composable
internal fun LibraryOverviewScreen(
    state: CloudPlaylistsState,
    listState: LazyListState,
    scrollBehavior: ScrollBehavior,
    onOpenAccount: () -> Unit,
    onCloudPlaylistClick: (CloudPlaylist) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    showOverview: Boolean = true,
    likedSongsState: CloudLikedSongsState? = null,
    recentSongsState: CloudRecentSongsState? = null,
    currentTrackId: Long? = null,
    currentTrackContentUri: String? = null,
    onTrackClick: (List<MusicTrack>, Int) -> Unit = { _, _ -> },
    onShuffleTracks: (List<MusicTrack>) -> Unit = {},
    onAddToQueue: (List<MusicTrack>, QueueInsertion, () -> Unit) -> Unit = { _, _, _ -> },
    onAddToPlaylist: (MusicTrack) -> Unit = {},
    onOpenFollowedArtists: () -> Unit = {},
) {
    val window = adaptiveWindowSize()
    val landscape = window.width > window.height
    val direction = LocalLayoutDirection.current
    var selectedSectionIndex by rememberSaveable {
        mutableIntStateOf(LibrarySection.PLAYLISTS.ordinal)
    }
    val selectedSection = if (showOverview) {
        LibrarySection.entries.getOrElse(selectedSectionIndex) { LibrarySection.PLAYLISTS }
    } else {
        LibrarySection.PLAYLISTS
    }
    var selectedTrack by remember { mutableStateOf<MusicTrack?>(null) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val columns = playlistGridColumnCount(
            landscape = landscape,
            availableWidth = contentPadding.gridViewportWidth(maxWidth, direction),
        )
        LazyColumn(
            state = listState,
            contentPadding = contentPadding.adjustPadding(
                top = { it + 12.dp },
                bottom = { it + 16.dp },
            ),
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical(scrollBehavior = scrollBehavior)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            overscrollEffect = null,
        ) {
            item(key = "library_profile_card", contentType = "profile") {
                LibraryProfileCard(
                    account = rememberLibraryCloudAccount(),
                    onClick = onOpenAccount,
                    onOpenFollowedArtists = onOpenFollowedArtists,
                )
            }
            if (showOverview) {
                item(key = "cloud_library_overview", contentType = "overview") {
                    LibrarySectionRow(
                        selected = selectedSection,
                        likedSongsState = likedSongsState,
                        playlistsState = state,
                        recentSongsState = recentSongsState,
                        onSelect = { selectedSectionIndex = it.ordinal },
                    )
                }
            }
            when (selectedSection) {
                LibrarySection.LIKED -> {
                    val liked = likedSongsState
                    when {
                        liked == null || (!liked.signedIn && !liked.loading) ->
                            item(key = "cloud_library_liked_guest", contentType = "empty") {
                                CloudPlaylistsMessageCard(
                                    message = stringResource(R.string.cloud_liked_guest),
                                    actionLabel = stringResource(R.string.cloud_library_sign_in),
                                    onAction = onOpenAccount,
                                )
                            }

                        liked.loginExpired ->
                            item(key = "cloud_library_liked_expired", contentType = "empty") {
                                CloudPlaylistsMessageCard(
                                    message = stringResource(R.string.cloud_library_login_expired),
                                    actionLabel = stringResource(R.string.cloud_library_open_account),
                                    onAction = onOpenAccount,
                                )
                            }

                        liked.tracks.isEmpty() && (liked.loading || !liked.loaded) ->
                            item(key = "cloud_library_liked_loading", contentType = "empty") {
                                CloudPlaylistsLoadingCard()
                            }

                        liked.tracks.isEmpty() && liked.failed ->
                            item(key = "cloud_library_liked_error", contentType = "empty") {
                                CloudPlaylistsMessageCard(
                                    message = stringResource(R.string.cloud_liked_load_failed),
                                    actionLabel = stringResource(R.string.cloud_library_retry),
                                    onAction = liked::refresh,
                                )
                            }

                        liked.tracks.isEmpty() ->
                            item(key = "cloud_library_liked_empty", contentType = "empty") {
                                CloudPlaylistsMessageCard(
                                    message = stringResource(R.string.cloud_liked_empty),
                                    actionLabel = stringResource(R.string.cloud_library_refresh),
                                    onAction = liked::refresh,
                                )
                            }

                        else -> {
                            val likedTracks = liked.tracks
                            item(key = "cloud_library_liked_header", contentType = "header") {
                                LikedSongsHeader(
                                    count = likedTracks.size,
                                    busy = liked.loading || liked.loadingMore,
                                    onPlayAll = { onTrackClick(likedTracks, 0) },
                                    onShuffle = { onShuffleTracks(likedTracks) },
                                )
                            }
                            itemsIndexed(
                                items = likedTracks,
                                key = { _, track -> "liked:${track.contentUri}" },
                                contentType = { _, _ -> "track" },
                            ) { index, track ->
                                LibraryTrackRow(
                                    track = track,
                                    currentTrackId = currentTrackId,
                                    currentTrackContentUri = currentTrackContentUri,
                                    onClick = { onTrackClick(likedTracks, index) },
                                    onMoreClick = { selectedTrack = track },
                                )
                            }
                            if (liked.loadingMore) {
                                item(key = "cloud_library_liked_footer", contentType = "footer") {
                                    CloudSearchLoadingItem()
                                }
                            }
                        }
                    }
                }

                LibrarySection.RECENT -> {
                    val recent = recentSongsState
                    item(key = "cloud_library_recent_header", contentType = "section_title") {
                        CloudPlaylistLibraryHeader(
                            title = stringResource(R.string.cloud_recent_title),
                            refreshLabel = stringResource(R.string.cloud_library_refresh),
                            refreshingLabel = stringResource(R.string.cloud_library_refreshing),
                            showRefresh = recent != null && recent.signedIn && !recent.loginExpired,
                            refreshing = recent?.loading == true,
                            onRefresh = { recent?.refresh() },
                        )
                    }
                    when {
                        recent == null || (!recent.signedIn && !recent.loading) ->
                            item(key = "cloud_library_recent_guest", contentType = "empty") {
                                CloudPlaylistsMessageCard(
                                    message = stringResource(R.string.cloud_recent_guest),
                                    actionLabel = stringResource(R.string.cloud_library_sign_in),
                                    onAction = onOpenAccount,
                                )
                            }

                        recent.loginExpired ->
                            item(key = "cloud_library_recent_expired", contentType = "empty") {
                                CloudPlaylistsMessageCard(
                                    message = stringResource(R.string.cloud_library_login_expired),
                                    actionLabel = stringResource(R.string.cloud_library_open_account),
                                    onAction = onOpenAccount,
                                )
                            }

                        recent.tracks.isEmpty() && (recent.loading || !recent.loaded) ->
                            item(key = "cloud_library_recent_loading", contentType = "empty") {
                                CloudPlaylistsLoadingCard()
                            }

                        recent.tracks.isEmpty() && recent.failed ->
                            item(key = "cloud_library_recent_error", contentType = "empty") {
                                CloudPlaylistsMessageCard(
                                    message = stringResource(R.string.cloud_recent_load_failed),
                                    actionLabel = stringResource(R.string.cloud_library_retry),
                                    onAction = recent::refresh,
                                )
                            }

                        recent.tracks.isEmpty() ->
                            item(key = "cloud_library_recent_empty", contentType = "empty") {
                                CloudPlaylistsMessageCard(
                                    message = stringResource(R.string.cloud_recent_empty),
                                    actionLabel = stringResource(R.string.cloud_library_refresh),
                                    onAction = recent::refresh,
                                )
                            }

                        else -> {
                            val recentTracks = recent.tracks
                            itemsIndexed(
                                items = recentTracks,
                                key = { _, track -> "recent:${track.contentUri}" },
                                contentType = { _, _ -> "track" },
                            ) { index, track ->
                                LibraryTrackRow(
                                    track = track,
                                    currentTrackId = currentTrackId,
                                    currentTrackContentUri = currentTrackContentUri,
                                    onClick = { onTrackClick(recentTracks, index) },
                                    onMoreClick = { selectedTrack = track },
                                )
                            }
                        }
                    }
                }

                LibrarySection.PLAYLISTS -> {
                    item(key = "cloud_library_title", contentType = "section_title") {
                        CloudPlaylistLibraryHeader(
                            title = stringResource(
                                if (showOverview) R.string.cloud_library_tab_playlists else R.string.cloud_library_title,
                            ),
                            refreshLabel = stringResource(R.string.cloud_library_refresh),
                            refreshingLabel = stringResource(R.string.cloud_library_refreshing),
                            showRefresh = state.signedIn && !state.loginExpired,
                            refreshing = state.loading,
                            onRefresh = state::refresh,
                        )
                    }
                    when {
                        state.loginExpired -> item(key = "cloud_library_login_expired", contentType = "empty") {
                            CloudPlaylistsMessageCard(
                                message = stringResource(R.string.cloud_library_login_expired),
                                actionLabel = stringResource(R.string.cloud_library_open_account),
                                onAction = onOpenAccount,
                            )
                        }
                        !state.signedIn -> item(key = "cloud_library_guest", contentType = "empty") {
                            CloudPlaylistsMessageCard(
                                message = stringResource(R.string.cloud_library_guest),
                                actionLabel = stringResource(R.string.cloud_library_sign_in),
                                onAction = onOpenAccount,
                            )
                        }
                        state.playlists.isEmpty() &&
                            (state.loading || !state.loaded) -> item(key = "cloud_library_loading", contentType = "empty") {
                            CloudPlaylistsLoadingCard()
                        }
                        state.playlists.isEmpty() && state.failed -> item(key = "cloud_library_error", contentType = "empty") {
                            CloudPlaylistsMessageCard(
                                message = stringResource(R.string.cloud_library_load_failed),
                                actionLabel = stringResource(R.string.cloud_library_retry),
                                onAction = state::retry,
                            )
                        }
                        state.playlists.isEmpty() -> item(key = "cloud_library_empty", contentType = "empty") {
                            CloudPlaylistsMessageCard(
                                message = stringResource(R.string.cloud_library_empty),
                                actionLabel = stringResource(R.string.cloud_library_refresh),
                                onAction = state::refresh,
                            )
                        }
                        else -> {
                            val playlists = state.playlists.filterNot { it.isAlbum }
                            val albums = state.playlists.filter { it.isAlbum }
                            if (playlists.isNotEmpty()) {
                                items(
                                    items = playlists.chunked(columns),
                                    key = { row -> "cloud_playlist_row_${row.first().id}" },
                                    contentType = { "cloud_playlist_row" },
                                ) { row ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = PlaylistGridHorizontalPadding)
                                            .padding(bottom = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        row.forEach { playlist ->
                                            CloudPlaylistCard(
                                                playlist = playlist,
                                                onClick = { onCloudPlaylistClick(playlist) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            if (state.hasMore || state.loadingMore || state.loadMoreFailed) {
                                item(key = "cloud_library_footer", contentType = "footer") {
                                    CloudPlaylistsFooter(
                                        loadingMore = state.loadingMore,
                                        loadMoreFailed = state.loadMoreFailed,
                                        hasMore = state.hasMore,
                                        onLoadMore = state::loadMore,
                                    )
                                }
                            }
                            }
                            if (albums.isNotEmpty()) {
                                item(key = "cloud_library_albums_header", contentType = "section_title") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .width(18.dp)
                                                    .height(2.dp)
                                                    .background(Color(0xFFFF4D6D)),
                                            )
                                            Text(
                                                text = "ALBUMS  ·  已收藏 ${albums.size}",
                                                modifier = Modifier.padding(start = 9.dp),
                                                style = androidx.compose.ui.text.TextStyle(
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    letterSpacing = 1.2.sp,
                                                    color = Color(0xFF8A8078),
                                                ),
                                            )
                                        }
                                        Text(
                                            text = stringResource(R.string.cloud_library_albums_title),
                                            modifier = Modifier.padding(top = 6.dp),
                                            style = androidx.compose.ui.text.TextStyle(
                                                fontSize = 30.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color(0xFF1D1B19),
                                            ),
                                        )
                                    }
                                }
                                items(
                                    items = albums.chunked(columns),
                                    key = { row -> "cloud_album_row_${row.first().id}" },
                                    contentType = { "cloud_album_row" },
                                ) { row ->
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = PlaylistGridHorizontalPadding)
                                            .padding(bottom = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        row.forEach { album ->
                                            CloudPlaylistCard(
                                                playlist = album,
                                                onClick = { onCloudPlaylistClick(album) },
                                                modifier = Modifier.weight(1f),
                                                square = true,
                                                flat = true,
                                            )
                                        }
                                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (selectedTrack?.contentUri?.cloudSongId() != null) {
        CloudTrackActionsOverlay(
            track = selectedTrack,
            onDismiss = { selectedTrack = null },
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
        )
    }
}

@Composable
private fun LibraryTrackRow(
    track: MusicTrack,
    currentTrackId: Long?,
    currentTrackContentUri: String?,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    MusicTrackRow(
        track = track,
        isCurrent = track.id == currentTrackId ||
            (currentTrackContentUri != null && track.contentUri == currentTrackContentUri),
        onClick = onClick,
        onMoreClick = onMoreClick,
    )
}

@Composable
private fun LibrarySectionRow(
    selected: LibrarySection,
    likedSongsState: CloudLikedSongsState?,
    playlistsState: CloudPlaylistsState,
    recentSongsState: CloudRecentSongsState?,
    onSelect: (LibrarySection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sections = remember { listOf(LibrarySection.LIKED, LibrarySection.PLAYLISTS, LibrarySection.RECENT) }
    val selectedIndex = sections.indexOf(selected).coerceAtLeast(0)
    val gap = 10.dp
    val cardHeight = 76.dp
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
    ) {
        val cardWidth = (maxWidth - gap * 2) / 3
        val indicatorOffset by animateDpAsState(
            targetValue = cardWidth * selectedIndex + gap * selectedIndex,
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
            label = "librarySectionIndicator",
        )
        Card(
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = indicatorOffset)
                .width(cardWidth)
                .height(cardHeight),
            cornerRadius = 20.dp,
            colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.primaryContainer),
        ) {}
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            LibrarySectionCard(
                title = stringResource(R.string.cloud_library_tab_liked),
                summary = songCountSummary(
                    count = likedSongsState?.tracks?.size ?: 0,
                    busy = likedSongsState == null || (likedSongsState.loading && likedSongsState.tracks.isEmpty()),
                ),
                selected = selected == LibrarySection.LIKED,
                onClick = { onSelect(LibrarySection.LIKED) },
                showSelectedBackground = false,
                modifier = Modifier.weight(1f).height(cardHeight),
            )
            LibrarySectionCard(
                title = stringResource(R.string.cloud_library_tab_playlists),
                summary = playlistCountSummary(
                    count = playlistsState.playlists.count { !it.isAlbum },
                    busy = playlistsState.loading && playlistsState.playlists.isEmpty(),
                    hasMore = playlistsState.hasMore,
                ),
                selected = selected == LibrarySection.PLAYLISTS,
                onClick = { onSelect(LibrarySection.PLAYLISTS) },
                showSelectedBackground = false,
                modifier = Modifier.weight(1f).height(cardHeight),
            )
            LibrarySectionCard(
                title = stringResource(R.string.cloud_library_tab_recent),
                summary = songCountSummary(
                    count = recentSongsState?.tracks?.size ?: 0,
                    busy = recentSongsState == null || (recentSongsState.loading && recentSongsState.tracks.isEmpty()),
                ),
                selected = selected == LibrarySection.RECENT,
                onClick = { onSelect(LibrarySection.RECENT) },
                showSelectedBackground = false,
                modifier = Modifier.weight(1f).height(cardHeight),
            )
        }
    }
}

@Composable
private fun songCountSummary(count: Int, busy: Boolean): String =
    if (busy) {
        stringResource(R.string.cloud_library_loading)
    } else {
        pluralStringResource(R.plurals.playlist_card_song_count, count, count)
    }

@Composable
private fun playlistCountSummary(count: Int, busy: Boolean, hasMore: Boolean): String = when {
    busy -> stringResource(R.string.cloud_library_loading)
    hasMore -> stringResource(R.string.cloud_library_playlist_count_more, count)
    else -> pluralStringResource(R.plurals.cloud_library_playlist_count, count, count)
}

@Composable
private fun LibrarySectionCard(
    title: String,
    summary: String,
    selected: Boolean,
    onClick: () -> Unit,
    showSelectedBackground: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val scheme = MiuixTheme.colorScheme
    val backgroundColor by animateColorAsState(
        targetValue = when {
            !showSelectedBackground -> Color.Transparent
            selected -> scheme.primaryContainer
            else -> CardDefaults.defaultColors().color
        },
        label = "librarySectionBackground",
    )
    val titleColor by animateColorAsState(
        targetValue = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
        label = "librarySectionTitleColor",
    )
    val summaryColor by animateColorAsState(
        targetValue = if (selected) {
            scheme.onPrimaryContainer.copy(alpha = 0.7f)
        } else {
            scheme.onSurfaceVariantSummary
        },
        label = "librarySectionSummaryColor",
    )
    Card(
        modifier = modifier,
        cornerRadius = 20.dp,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
        colors = CardDefaults.defaultColors(color = backgroundColor),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onClick,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = summary,
                modifier = Modifier.padding(top = 4.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = summaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CloudPlaylistLibraryHeader(
    title: String,
    refreshLabel: String,
    refreshingLabel: String,
    showRefresh: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 28.dp, top = 2.dp, end = 16.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MiuixTheme.textStyles.title4,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface,
        )
        if (showRefresh) {
            Text(
                text = if (refreshing) refreshingLabel else refreshLabel,
                modifier = Modifier
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        enabled = !refreshing,
                        onClick = onRefresh,
                    )
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                style = MiuixTheme.textStyles.button,
                color = if (refreshing) {
                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                } else {
                    MiuixTheme.colorScheme.primary
                },
            )
        }
    }
}

internal fun libraryPreviewColumnCount(landscape: Boolean, availableWidth: Dp): Int =
    if (landscape) responsiveGridColumnCount(
        availableWidth = availableWidth,
        horizontalPadding = 32.dp,
        minimumCellWidth = 360.dp,
        minimumColumns = 5,
        maximumColumns = 7,
    ) else 3

internal fun libraryPreviewColumns(
    count: Int,
    landscape: Boolean,
    availableWidth: Dp,
    packColumns: Boolean = false,
): List<List<Int>> {
    val columns = libraryPreviewColumnCount(landscape, availableWidth)
    val rows = if (landscape) 5 else 4
    val visibleCount = minOf(count, rows * columns)
    if (!packColumns) return (0 until visibleCount).groupBy { it % columns }.values.toList()

    val groups = List((visibleCount + rows - 1) / rows) { mutableListOf<Int>() }
    var index = 0
    repeat(rows) { row ->
        groups.forEachIndexed { column, group ->
            if (column * rows + row < visibleCount) group.add(index++)
        }
    }
    return groups
}

@Composable
private fun rememberLibraryCloudAccount(): CloudAccount? {
    val context = LocalContext.current.applicationContext
    val cloud = remember(context) { (context as MeloxApplication).cloud }
    val authState by cloud.auth.state.collectAsStateWithLifecycle()
    return authState.active
}

@Composable
private fun LibraryProfileCard(
    account: CloudAccount?,
    onClick: () -> Unit,
    onOpenFollowedArtists: () -> Unit = {},
) {
    val scheme = MiuixTheme.colorScheme
    val context = LocalContext.current.applicationContext
    val app = remember(context) { context as MeloxApplication }
    val totalDurationMs by remember(app) { app.listeningStatistics.observeTotalDurationMs() }
        .collectAsState(initial = 0L)
    LaunchedEffect(account?.id) {
        if (account != null && (account.signature.isNullOrBlank() ||
                account.followingCount == null || account.followerCount == null)
        ) {
            try {
                app.cloud.auth.refreshProfile()
            } catch (_: Exception) {
                // Keep the cached account if the profile cannot be refreshed right now.
            }
        }
    }
    PageCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(88.dp).clip(CircleShape)
                    .background(scheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                val avatarUrl = account?.avatar
                if (!avatarUrl.isNullOrBlank()) {
                    CloudPlaylistArtwork(
                        playlistId = account.id,
                        coverUrl = avatarUrl,
                        modifier = Modifier.matchParentSize().clip(CircleShape),
                        cornerRadius = 44.dp,
                    )
                } else {
                    DefaultUserAvatar(
                        modifier = Modifier.matchParentSize(),
                        contentDescription = null,
                    )
                }
            }
            Spacer(Modifier.size(12.dp))
            Text(
                text = account?.nickname ?: "Wulu用户",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
            )
            Spacer(Modifier.size(4.dp))
            Text(
                text = when {
                    account == null -> "点击登录网易云账号"
                    !account.signature.isNullOrBlank() -> account.signature.orEmpty()
                    else -> "这个人很懒，什么都没留下"
                },
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = scheme.onSurfaceVariantSummary,
            )
            Spacer(Modifier.size(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                LibraryProfileStat(
                    label = "关注",
                    value = account?.followingCount?.toString() ?: "--",
                    onClick = onOpenFollowedArtists,
                )
                LibraryProfileStat("粉丝", account?.followerCount?.toString() ?: "--")
                LibraryProfileStat("听歌时间", formatListeningDuration(totalDurationMs))
            }
        }
    }
}

private fun formatListeningDuration(durationMs: Long): String {
    val minutes = durationMs / 60_000L
    return when {
        minutes >= 60 -> {
            val hours = minutes / 60
            val rest = minutes % 60
            if (rest == 0L) "${hours} 小时" else "$hours 小时 $rest 分"
        }
        else -> "$minutes 分钟"
    }
}

@Composable
private fun LibraryProfileStat(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
) {
    val scheme = MiuixTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick,
                )
            } else Modifier,
        ),
    ) {
        Text(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface,
        )
        Text(
            text = label,
            fontSize = 12.sp,
            color = scheme.onSurfaceVariantSummary,
        )
    }
}
