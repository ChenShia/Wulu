package com.milu.music.ui.screen.home

import top.yukonga.miuix.kmp.icon.symbol.*
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.symbol.toImageVector
import com.milu.cloud.api.CloudHomeAction
import com.milu.cloud.api.CloudHomeActionKind
import com.milu.cloud.api.CloudHomeBlockKind
import com.milu.cloud.api.CloudPlaylist
import com.milu.cloud.api.CloudStyleTag
import com.milu.cloud.api.RecommendationType
import com.milu.music.R
import com.milu.music.cloud.toMusicTrack
import com.milu.music.model.MusicTrack
import com.milu.music.ui.component.Icon
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import com.milu.music.ui.component.LazyColumn
import com.milu.music.ui.component.PageCard
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import kotlinx.coroutines.flow.drop
import com.milu.music.ui.component.library.CloudPlaylistArtwork
import com.milu.music.ui.component.library.TrackArtwork
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.tween
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.milu.music.ui.component.PreferenceArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.milu.music.ui.component.animation.MotionTokens
import com.milu.music.ui.component.adjustPadding
import com.milu.music.ui.component.overScrollVertical
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import com.milu.music.ui.screen.playlist.CloudPlaylistsState
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import java.util.Calendar

@Composable
internal fun HomeScreen(
    cloudRecommendationController: CloudHomeRecommendationController,
    myCloudPlaylistsState: CloudPlaylistsState,
    blurEnabled: Boolean,
    onOpenPlaylists: () -> Unit,
    onOpenAccount: () -> Unit,
    onRecommendationClick: (MusicTrack, List<MusicTrack>) -> Unit,
    onRecommendationGestureActiveChanged: (Boolean) -> Unit,
    scrollBehavior: ScrollBehavior,
    listState: LazyListState,
    homeCardOrder: List<String> = com.milu.music.model.HomeCards.DEFAULT_ORDER,
    homeCardHidden: Set<String> = emptySet(),
    landscape: Boolean,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    onCloudPlaylistClick: (CloudPlaylist) -> Unit = {},
    onSearchClick: () -> Unit = {},
    roamActive: Boolean = false,
    onRoamStart: (List<MusicTrack>) -> Unit = {},
    onPlayQueue: (List<MusicTrack>) -> Unit = {},
    onPlayHotChart: () -> Unit = {},
    hotChartLoading: Boolean = false,
    onPlayHeartMode: () -> Unit = {},
    heartLoading: Boolean = false,
    onPlaySimilar: () -> Unit = {},
    similarLoading: Boolean = false,
    onPlayCloudTracks: (List<MusicTrack>, Int) -> Unit = { _, _ -> },
    onOpenRecommendations: () -> Unit = {},
    onOpenRadar: () -> Unit = {},
    onOpenHomeList: (CloudHomeListKind, String, Long) -> Unit = { _, _, _ -> },
) {
    val homeBlocksController = rememberCloudHomeBlocks()
    val cloudSongRadioController = rememberCloudSongRadio()
    val cloudPlaylistsController = rememberCloudRecommendedPlaylists()
    val cloudChartPlaylistsController = rememberCloudChartPlaylists()
    val podcastController = rememberCloudHomeTrackRow("podcasts") { music ->
        music.podcasts(HomeTrackRowLimit)
    }
    val cloudRecommendationState = cloudRecommendationController.state
    val cloudRecommendations = cloudRecommendationState as? CloudHomeRecommendationState.Loaded
    val recommendationTracks = cloudRecommendations?.tracks.orEmpty()
    val recommendationTitleRes = when (cloudRecommendations?.type) {
        RecommendationType.NewChineseSongs -> R.string.cloud_home_new_chinese_songs
        RecommendationType.Daily -> R.string.cloud_home_daily_recommendations
        null -> R.string.home_recommendation_title
    }
    val radioState = cloudSongRadioController.state
    val radioTracks = (radioState as? CloudSongRadioState.Loaded)?.tracks.orEmpty()
    val radioLoading = radioState is CloudSongRadioState.Loading
    val dragonActions = (homeBlocksController.state as? CloudHomeBlocksState.Loaded)
        ?.blocks?.firstOrNull { it.kind == CloudHomeBlockKind.DragonBall }
        ?.actions.orEmpty()
    val dailyCover = cloudRecommendations?.cover
    val roamCover = (radioState as? CloudSongRadioState.Loaded)?.cover
    val podcastTracks = (podcastController.state as? CloudSongRadioState.Loaded)
        ?.tracks.orEmpty()
    val recommendedCovers = (cloudPlaylistsController.state as? CloudRecommendedPlaylistsState.Loaded)
        ?.playlists.orEmpty().mapNotNull { it.cover }
    val chartCovers = (cloudChartPlaylistsController.state as? CloudRecommendedPlaylistsState.Loaded)
        ?.playlists.orEmpty().mapNotNull { it.cover }
    val podcastCover = (podcastController.state as? CloudSongRadioState.Loaded)?.cover
    val startRoam: () -> Unit = {
        when {
            radioTracks.isNotEmpty() -> onRoamStart(radioTracks)
            !radioLoading -> cloudSongRadioController.refresh()
        }
    }
    val cardRank: (String) -> Int = { id ->
        homeCardOrder.indexOf(id).takeIf { it >= 0 } ?: homeCardOrder.size
    }
    fun blockCardId(kind: CloudHomeBlockKind): String = when (kind) {
        CloudHomeBlockKind.Styles -> com.milu.music.model.HomeCards.STYLES
        CloudHomeBlockKind.Playlists -> com.milu.music.model.HomeCards.PLAYLISTS
        CloudHomeBlockKind.Songs -> com.milu.music.model.HomeCards.SONGS
        CloudHomeBlockKind.Podcasts -> com.milu.music.model.HomeCards.PODCASTS
        CloudHomeBlockKind.DragonBall -> com.milu.music.model.HomeCards.DRAGON_BALL
    }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical(scrollBehavior = scrollBehavior)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = contentPadding.adjustPadding(
                top = { it + 8.dp },
                bottom = { it + 24.dp },
            ),
            overscrollEffect = null,
        ) {
            item(key = "home_hero", contentType = "hero") {
                HomeSectionTitle(R.string.home_recommendation_title, topPadding = 6.dp)
                HomeEntranceCards(
                    dailyLoading = cloudRecommendationState is CloudHomeRecommendationState.Loading,
                    dailyTrackCount = recommendationTracks.size,
                    dailyCover = dailyCover,
                    roamActive = roamActive,
                    roamLoading = radioLoading,
                    roamCover = roamCover,
                    actions = dragonActions,
                    heartLoading = heartLoading,
                    similarLoading = similarLoading,
                    onDailyClick = onOpenRecommendations,
                    onRoamClick = startRoam,
                    onRadarClick = onOpenRadar,
                    onHeartClick = onPlayHeartMode,
                    onSimilarClick = onPlaySimilar,
                    onPlaylistsClick = {
                        onOpenHomeList(CloudHomeListKind.Playlists, "推荐歌单", 0L)
                    },
                    onChartsClick = {
                        onOpenHomeList(CloudHomeListKind.Charts, "排行榜", 0L)
                    },
                    onPodcastsClick = {
                        onOpenHomeList(CloudHomeListKind.Podcasts, "热门播客", 0L)
                    },
                    fallbackCovers = listOfNotNull(
                        recommendedCovers.getOrNull(2),
                        recommendedCovers.getOrNull(1),
                        recommendedCovers.getOrNull(0),
                        chartCovers.firstOrNull(),
                        dailyCover,
                        podcastCover,
                    ),
                    cardOrder = homeCardOrder,
                    cardHidden = homeCardHidden,
                )
            }
            when (val blocksState = homeBlocksController.state) {
                CloudHomeBlocksState.Loading -> item(key = "home_blocks_loading") {
                    HomeCloudSectionLoadingCard()
                }

                CloudHomeBlocksState.Failed -> {
                    if (com.milu.music.model.HomeCards.SONGS !in homeCardHidden) {
                        when {
                            recommendationTracks.isNotEmpty() -> item(key = "home_fallback_daily") {
                                HomeTrackSection(
                                    title = stringResource(recommendationTitleRes),
                                    tracks = recommendationTracks,
                                    onTrackClick = { index ->
                                        recommendationTracks.getOrNull(index)?.let { track ->
                                            onRecommendationClick(track, recommendationTracks)
                                        }
                                    },
                                )
                            }
                            cloudRecommendationState is CloudHomeRecommendationState.Loading ->
                                item(key = "home_fallback_daily_loading") { HomeCloudSectionLoadingCard() }
                            cloudRecommendationState is CloudHomeRecommendationState.Failed ->
                                item(key = "home_fallback_daily_failed") {
                                    HomeRecommendationRetryCard(onRetry = cloudRecommendationController::retry)
                                }
                            else -> item(key = "home_fallback_daily_empty") {
                                HomeCloudSectionMessageCard(
                                    title = stringResource(R.string.cloud_home_recommendations_empty),
                                )
                            }
                        }
                    }
                    if (radioTracks.isNotEmpty()) {
                        if (com.milu.music.model.HomeCards.RADIO !in homeCardHidden) {
                            item(key = "home_fallback_radio") {
                                HomeTrackSection(
                                    title = stringResource(R.string.cloud_home_song_radio_title),
                                    trailingText = stringResource(R.string.cloud_home_song_radio_refresh),
                                    onTrailingClick = cloudSongRadioController::refresh,
                                    tracks = radioTracks,
                                    onTrackClick = { index ->
                                        val rotated = radioTracks.drop(index) + radioTracks.take(index)
                                        if (rotated.isNotEmpty()) onRoamStart(rotated)
                                    },
                                )
                            }
                        }
                    }
                    if (com.milu.music.model.HomeCards.CHARTS !in homeCardHidden) {
                        item(key = "home_fallback_charts_title") {
                            HomeSectionTitle(R.string.cloud_home_charts_title)
                        }
                    }
                    item(key = "home_fallback_charts") {
                        when (val chartsState = cloudChartPlaylistsController.state) {
                            CloudRecommendedPlaylistsState.Loading -> HomeCloudSectionLoadingCard()
                            CloudRecommendedPlaylistsState.Failed -> HomeCloudSectionMessageCard(
                                title = stringResource(R.string.cloud_home_charts_failed),
                                description = stringResource(R.string.cloud_home_error_description),
                                actionLabel = stringResource(R.string.cloud_home_retry),
                                onAction = cloudChartPlaylistsController::retry,
                            )
                            is CloudRecommendedPlaylistsState.Loaded -> {
                                if (chartsState.playlists.isEmpty()) {
                                    HomeCloudSectionMessageCard(
                                        title = stringResource(R.string.cloud_home_charts_empty),
                                    )
                                } else {
                                    HomeCollectionRow(
                                        playlists = chartsState.playlists,
                                        onCloudPlaylistClick = onCloudPlaylistClick,
                                        landscape = landscape,
                                    )
                                }
                            }
                        }
                    }
                    if (com.milu.music.model.HomeCards.PLAYLISTS !in homeCardHidden) {
                        item(key = "home_fallback_playlists_title") {
                            HomeSectionTitle(R.string.cloud_home_recommended_playlists_title)
                        }
                    }
                    item(key = "home_fallback_playlists") {
                        when (val playlistsState = cloudPlaylistsController.state) {
                            CloudRecommendedPlaylistsState.Loading -> HomeCloudSectionLoadingCard()
                            CloudRecommendedPlaylistsState.Failed -> HomeCloudSectionMessageCard(
                                title = stringResource(R.string.cloud_home_recommended_playlists_failed),
                                description = stringResource(R.string.cloud_home_error_description),
                                actionLabel = stringResource(R.string.cloud_home_retry),
                                onAction = cloudPlaylistsController::retry,
                            )
                            is CloudRecommendedPlaylistsState.Loaded -> {
                                if (playlistsState.playlists.isEmpty()) {
                                    HomeCloudSectionMessageCard(
                                        title = stringResource(R.string.cloud_home_recommended_playlists_empty),
                                    )
                                } else {
                                    HomeCollectionRow(
                                        playlists = playlistsState.playlists,
                                        onCloudPlaylistClick = onCloudPlaylistClick,
                                        landscape = landscape,
                                    )
                                }
                            }
                        }
                    }
                    if (podcastTracks.isNotEmpty()) {
                        if (com.milu.music.model.HomeCards.PODCASTS !in homeCardHidden) {
                            item(key = "home_fallback_podcasts") {
                                HomeTrackSection(
                                    title = stringResource(R.string.cloud_home_podcasts_title),
                                    tracks = podcastTracks,
                                    onTrackClick = { index -> onPlayCloudTracks(podcastTracks, index) },
                                )
                            }
                        }
                    }
                }

                is CloudHomeBlocksState.Loaded -> {
                    val blocks = blocksState.blocks
                        .filter { blockCardId(it.kind) !in homeCardHidden }
                        .sortedBy { cardRank(blockCardId(it.kind)) }
                    blocks
                        .filter { it.kind != CloudHomeBlockKind.DragonBall }
                        .forEachIndexed { index, block ->
                            val keyPrefix = "home_block_${block.code}_$index"
                            when (block.kind) {
                                CloudHomeBlockKind.Styles -> {
                                    if (block.tags.isNotEmpty()) {
                                        item(key = "${keyPrefix}_title") {
                                            HomeSectionTitleText(
                                                title = block.title ?: "试试这些？你可能感兴趣的",
                                            )
                                        }
                                        item(key = "${keyPrefix}_tags") {
                                            HomeStyleTagsRow(
                                                tags = block.tags,
                                                onTagClick = { tag ->
                                                    onOpenHomeList(CloudHomeListKind.Style, tag.name, tag.id)
                                                },
                                            )
                                        }
                                    }
                                }

                                CloudHomeBlockKind.Playlists -> {
                                    if (block.playlists.isNotEmpty()) {
                                        val isRadar = block.title?.contains("雷达") == true ||
                                            block.playlists.any { "雷达" in it.title }
                                        item(key = "${keyPrefix}_title") {
                                            HomeSectionTitleText(
                                                title = block.title ?: if (isRadar) "雷达歌单" else "推荐歌单",
                                                trailingText = "更多",
                                                onTrailingClick = {
                                                    if (isRadar) {
                                                        onOpenRadar()
                                                    } else {
                                                        onOpenHomeList(
                                                            CloudHomeListKind.Playlists,
                                                            block.title ?: "推荐歌单",
                                                            0L,
                                                        )
                                                    }
                                                },
                                            )
                                        }
                                        item(key = "${keyPrefix}_row") {
                                            HomeCollectionRow(
                                                playlists = block.playlists,
                                                onCloudPlaylistClick = onCloudPlaylistClick,
                                                landscape = landscape,
                                            )
                                        }
                                    }
                                }

                                CloudHomeBlockKind.Songs -> {
                                    if (block.tracks.isNotEmpty()) {
                                        val tracks = block.tracks.map { it.toMusicTrack() }
                                        item(key = "${keyPrefix}_songs") {
                                            HomeTrackSection(
                                                title = block.title ?: "推荐歌曲",
                                                tracks = tracks,
                                                onTrackClick = { trackIndex ->
                                                    onPlayCloudTracks(tracks, trackIndex)
                                                },
                                            )
                                        }
                                    }
                                }

                                CloudHomeBlockKind.Podcasts -> {
                                    if (block.tracks.isNotEmpty()) {
                                        val tracks = block.tracks.map { it.toMusicTrack() }
                                        item(key = "${keyPrefix}_podcasts") {
                                            HomeTrackSection(
                                                title = block.title ?: "热门播客",
                                                trailingText = block.moreLabel,
                                                onTrailingClick = {
                                                    onOpenHomeList(
                                                        CloudHomeListKind.Podcasts,
                                                        block.title ?: "热门播客",
                                                        0L,
                                                    )
                                                },
                                                tracks = tracks,
                                                onTrackClick = { trackIndex ->
                                                    onPlayCloudTracks(tracks, trackIndex)
                                                },
                                            )
                                        }
                                    }
                                }

                                CloudHomeBlockKind.DragonBall -> Unit
                            }
                        }
                }
            }
        }
    }
}

private data class HomeEntranceCard(
    val key: String,
    val title: String,
    val subtitle: String,
    val imageUrl: String? = null,
    val gradient: List<Color>,
    val symbol: ImageVector,
    val loading: Boolean = false,
    val onClick: () -> Unit,
)

private data class HomeEntranceGroup(
    val cardId: String,
    val cards: List<HomeEntranceCard>,
)

/** Coda-style full-bleed artwork entrance cards with magnetic paging. */
@Composable
private fun HomeEntranceCards(
    dailyLoading: Boolean,
    dailyTrackCount: Int,
    dailyCover: String?,
    roamActive: Boolean,
    roamLoading: Boolean,
    roamCover: String?,
    actions: List<CloudHomeAction>,
    heartLoading: Boolean,
    similarLoading: Boolean,
    onDailyClick: () -> Unit,
    onRoamClick: () -> Unit,
    onRadarClick: () -> Unit,
    onHeartClick: () -> Unit,
    onSimilarClick: () -> Unit,
    onPlaylistsClick: () -> Unit,
    onChartsClick: () -> Unit,
    onPodcastsClick: () -> Unit,
    fallbackCovers: List<String>,
    cardOrder: List<String>,
    cardHidden: Set<String>,
) {
    val todaySymbol = remember { todayCalendarSymbol().toImageVector() }
    val roamSymbol = remember { MiuixIcons.Symbol.SoundWave.toImageVector() }
    val radarIcon = remember { MiuixIcons.Symbol.Compass.toImageVector() }
    val heartIcon = remember { MiuixIcons.Symbol.FavoritesFill.toImageVector() }
    val playlistIcon = remember { MiuixIcons.Symbol.Playlist.toImageVector() }
    val chartIcon = remember { MiuixIcons.Symbol.TopDownloads.toImageVector() }
    val similarIcon = remember { MiuixIcons.Symbol.Music2.toImageVector() }
    val podcastIcon = remember { MiuixIcons.Symbol.Mic.toImageVector() }

    val remoteActions = remember(actions) { actions.associateBy { it.kind } }
    val quickCards = listOf(
        HomeEntranceCard(
            key = "radar",
            title = remoteActions[CloudHomeActionKind.Radar]?.title?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.cloud_home_quick_radar),
            subtitle = "专属每日私人雷达",
            imageUrl = remoteActions[CloudHomeActionKind.Radar]?.image ?: fallbackCovers.getOrNull(0),
            gradient = listOf(Color(0xFF354B8C), Color(0xFF1B2445)),
            symbol = radarIcon,
            onClick = onRadarClick,
        ),
        HomeEntranceCard(
            key = "heart",
            title = remoteActions[CloudHomeActionKind.Heart]?.title?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.cloud_home_quick_heart),
            subtitle = "红心歌曲和相似推荐",
            imageUrl = remoteActions[CloudHomeActionKind.Heart]?.image ?: fallbackCovers.getOrNull(1),
            gradient = listOf(Color(0xFFC95C46), Color(0xFF6A2620)),
            symbol = heartIcon,
            loading = heartLoading,
            onClick = onHeartClick,
        ),
        HomeEntranceCard(
            key = "playlists",
            title = remoteActions[CloudHomeActionKind.Playlists]?.title?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.cloud_home_recommended_playlists_title),
            subtitle = "精选歌单每日上新",
            imageUrl = remoteActions[CloudHomeActionKind.Playlists]?.image ?: fallbackCovers.getOrNull(2),
            gradient = listOf(Color(0xFF3B6C7A), Color(0xFF1A3540)),
            symbol = playlistIcon,
            onClick = onPlaylistsClick,
        ),
        HomeEntranceCard(
            key = "charts",
            title = remoteActions[CloudHomeActionKind.Charts]?.title?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.cloud_home_charts_title),
            subtitle = "实时热歌榜单",
            imageUrl = remoteActions[CloudHomeActionKind.Charts]?.image ?: fallbackCovers.getOrNull(3),
            gradient = listOf(Color(0xFF7C4E86), Color(0xFF35203C)),
            symbol = chartIcon,
            onClick = onChartsClick,
        ),
        HomeEntranceCard(
            key = "similar",
            title = remoteActions[CloudHomeActionKind.Similar]?.title?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.cloud_home_quick_similar),
            subtitle = "相似歌曲不停播",
            imageUrl = remoteActions[CloudHomeActionKind.Similar]?.image ?: fallbackCovers.getOrNull(4),
            gradient = listOf(Color(0xFF4F7A5A), Color(0xFF213B2A)),
            symbol = similarIcon,
            loading = similarLoading,
            onClick = onSimilarClick,
        ),
        HomeEntranceCard(
            key = "podcasts",
            title = stringResource(R.string.cloud_home_podcasts_title),
            subtitle = "多种频道无限畅听",
            imageUrl = remoteActions[CloudHomeActionKind.Other]?.image ?: fallbackCovers.getOrNull(5),
            gradient = listOf(Color(0xFF8A6540), Color(0xFF3B291A)),
            symbol = podcastIcon,
            onClick = onPodcastsClick,
        ),
    )
    val dailySubtitle = when {
        dailyLoading && dailyTrackCount == 0 -> stringResource(R.string.cloud_home_quick_loading)
        dailyTrackCount > 0 -> stringResource(R.string.cloud_home_song_radio_description, dailyTrackCount)
        else -> stringResource(R.string.cloud_home_quick_daily_summary)
    }
    val roamSubtitle = when {
        roamActive -> stringResource(R.string.cloud_home_quick_roam_active)
        roamLoading -> stringResource(R.string.cloud_home_quick_loading)
        else -> stringResource(R.string.cloud_home_quick_roam_summary)
    }
    val groups = listOf(
        HomeEntranceGroup(
            cardId = com.milu.music.model.HomeCards.HERO_DAILY,
            cards = listOf(
                HomeEntranceCard(
                    key = "daily",
                    title = stringResource(R.string.cloud_home_quick_daily),
                    subtitle = dailySubtitle,
                    imageUrl = dailyCover,
                    gradient = listOf(Color(0xFF4C6156), Color(0xFF192520)),
                    symbol = todaySymbol,
                    loading = dailyLoading && dailyTrackCount == 0,
                    onClick = onDailyClick,
                ),
            ),
        ),
        HomeEntranceGroup(
            cardId = com.milu.music.model.HomeCards.HERO_ROAM,
            cards = listOf(
                HomeEntranceCard(
                    key = "roam",
                    title = stringResource(R.string.cloud_home_quick_roam),
                    subtitle = roamSubtitle,
                    imageUrl = roamCover,
                    gradient = listOf(Color(0xFF6E5B46), Color(0xFF2B2119)),
                    symbol = roamSymbol,
                    loading = roamLoading && !roamActive,
                    onClick = onRoamClick,
                ),
            ),
        ),
        HomeEntranceGroup(
            cardId = com.milu.music.model.HomeCards.DRAGON_BALL,
            cards = quickCards,
        ),
    ).filter { it.cardId !in cardHidden }
        .sortedBy { cardOrder.indexOf(it.cardId).takeIf { index -> index >= 0 } ?: cardOrder.size }
    val cards = groups.flatMap { it.cards }
    if (cards.isEmpty()) return
    val haptics = LocalHapticFeedback.current
    val pagerState = rememberPagerState(pageCount = { cards.size })
    LaunchedEffect(pagerState) {
        // Light haptic tick whenever the pager settles on a new card.
        snapshotFlow { pagerState.currentPage }
            .drop(1)
            .collect {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
    }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        // Extra end padding lets the final card snap flush-left instead of clamping.
        val tailPadding = (maxWidth - 196.dp - 32.dp).coerceAtLeast(0.dp)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            pageSize = PageSize.Fixed(196.dp),
            pageSpacing = 12.dp,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp + tailPadding),
            verticalAlignment = Alignment.Top,
        ) { page ->
            HomeEntranceArtworkCard(card = cards[page])
        }
    }
}

private fun todayCalendarSymbol() = when (Calendar.getInstance().get(Calendar.DAY_OF_MONTH)) {
    1 -> MiuixIcons.Symbol.Th1
    2 -> MiuixIcons.Symbol.Th2
    3 -> MiuixIcons.Symbol.Th3
    4 -> MiuixIcons.Symbol.Th4
    5 -> MiuixIcons.Symbol.Th5
    6 -> MiuixIcons.Symbol.Th6
    7 -> MiuixIcons.Symbol.Th7
    8 -> MiuixIcons.Symbol.Th8
    9 -> MiuixIcons.Symbol.Th9
    10 -> MiuixIcons.Symbol.Th10
    11 -> MiuixIcons.Symbol.Th11
    12 -> MiuixIcons.Symbol.Th12
    13 -> MiuixIcons.Symbol.Th13
    14 -> MiuixIcons.Symbol.Th14
    15 -> MiuixIcons.Symbol.Th15
    16 -> MiuixIcons.Symbol.Th16
    17 -> MiuixIcons.Symbol.Th17
    18 -> MiuixIcons.Symbol.Th18
    19 -> MiuixIcons.Symbol.Th19
    20 -> MiuixIcons.Symbol.Th20
    21 -> MiuixIcons.Symbol.Th21
    22 -> MiuixIcons.Symbol.Th22
    23 -> MiuixIcons.Symbol.Th23
    24 -> MiuixIcons.Symbol.Th24
    25 -> MiuixIcons.Symbol.Th25
    26 -> MiuixIcons.Symbol.Th26
    27 -> MiuixIcons.Symbol.Th27
    28 -> MiuixIcons.Symbol.Th28
    29 -> MiuixIcons.Symbol.Th29
    30 -> MiuixIcons.Symbol.Th30
    31 -> MiuixIcons.Symbol.Th31
    else -> MiuixIcons.Symbol.Date
}

@Composable
private fun HomeEntranceArtworkCard(
    card: HomeEntranceCard,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .width(196.dp)
            .height(272.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.verticalGradient(card.gradient))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = card.onClick,
            ),
    ) {
        if (card.imageUrl != null) {
            CloudPlaylistArtwork(
                playlistId = card.key.hashCode().toLong(),
                coverUrl = card.imageUrl,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 0.dp,
            )
            // Keep the artwork crisp above; blur only the lower caption band.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0.54f to Color.Transparent,
                                0.70f to Color.Black,
                                1f to Color.Black,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .scale(1.10f)
                        .blur(16.dp),
                ) {
                    CloudPlaylistArtwork(
                        playlistId = card.key.hashCode().toLong(),
                        coverUrl = card.imageUrl,
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 0.dp,
                    )
                }
            }
        } else {
            Icon(
                imageVector = card.symbol,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(64.dp),
                tint = Color.White.copy(alpha = 0.18f),
            )
        }
        if (card.loading) {
            InfiniteProgressIndicator(
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.50f to Color.Transparent,
                        0.76f to Color.Black.copy(alpha = 0.34f),
                        1f to Color.Black.copy(alpha = 0.70f),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, end = 14.dp, bottom = 16.dp),
        ) {
            Text(
                text = card.title,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = card.subtitle,
                modifier = Modifier.padding(top = 3.dp),
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HomeStyleTagsRow(
    tags: List<CloudStyleTag>,
    onTagClick: (CloudStyleTag) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 18.dp),
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(
            items = tags,
            key = { _, tag -> tag.id },
        ) { _, tag ->
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(MiuixTheme.colorScheme.secondaryContainer)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = { onTagClick(tag) },
                    )
                    .padding(horizontal = 16.dp, vertical = 9.dp),
            ) {
                Text(
                    text = tag.name,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun HomeSectionTitleText(
    title: String,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
    onTrailingClick: (() -> Unit)? = null,
    topPadding: Dp = 2.dp,
    endPadding: Dp = 16.dp,
) {
    val trailingInteractionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onTrailingClick != null) {
                    Modifier.clickable(
                        interactionSource = trailingInteractionSource,
                        indication = null,
                        onClick = onTrailingClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(start = 16.dp, top = topPadding, end = endPadding, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MiuixTheme.textStyles.title4,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (onTrailingClick != null) {
            PreferenceArrow(
                contentDescription = trailingText ?: title,
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        }
    }
}

@Composable
internal fun HomeAccountChip(
    nickname: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PageCard(
        modifier = modifier,
        cornerRadius = 18.dp,
        insideMargin = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.widthIn(max = 120.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = MiuixIcons.Symbol.Profile.toImageVector(),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MiuixTheme.colorScheme.primary,
            )
            Text(
                text = nickname?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.cloud_home_greeting_login),
                style = MiuixTheme.textStyles.footnote1,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Editorial three-song paging column: bold title + page dots in the header,
 * generous open rows, and a soft right-edge fade over the peeking next page.
 */
@Composable
private fun HomeTrackSection(
    title: String,
    tracks: List<MusicTrack>,
    onTrackClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
    onTrailingClick: (() -> Unit)? = null,
) {
    val pageCount = remember(tracks) { (tracks.size + 2) / 3 }
    val pagerState = rememberPagerState(pageCount = { pageCount })
    Column(modifier = modifier) {
        HomeTrackSectionHeader(
            title = title,
            pageCount = pageCount,
            currentPage = pagerState.currentPage,
            trailingText = trailingText,
            onTrailingClick = onTrailingClick,
        )
        HomeTrackColumns(
            tracks = tracks,
            onTrackClick = onTrackClick,
            pagerState = pagerState,
        )
    }
}

@Composable
private fun HomeTrackColumns(
    tracks: List<MusicTrack>,
    onTrackClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    pagerState: PagerState,
) {
    val groups = remember(tracks) { tracks.chunked(3) }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(pagerState) {
        // Light haptic tick whenever the pager settles on a new page.
        snapshotFlow { pagerState.currentPage }
            .drop(1)
            .collect {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
    }
    val surfaceColor = MiuixTheme.colorScheme.surface
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 18.dp)
            .drawWithCache {
                // Soften the cut of the peeking next column, matching the editorial reference.
                // Cache the gradient so horizontal paging never reallocates a Brush per frame.
                val fadeWidth = 22.dp.toPx()
                val fadeStart = size.width - fadeWidth
                val fadeBrush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, surfaceColor),
                    startX = fadeStart,
                    endX = size.width,
                )
                onDrawWithContent {
                    drawContent()
                    drawRect(
                        brush = fadeBrush,
                        topLeft = Offset(fadeStart, 0f),
                        size = Size(fadeWidth, size.height),
                    )
                }
            },
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            // Extra end padding lets the final page snap flush-left instead of
            // clamping mid-screen when the content runs out before the viewport.
            val tailPadding = (maxWidth - 280.dp - 32.dp).coerceAtLeast(0.dp)
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth(),
                pageSize = PageSize.Fixed(280.dp),
                pageSpacing = 16.dp,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp + tailPadding),
                verticalAlignment = Alignment.Top,
            ) { page ->
                val group = groups.getOrElse(page) { emptyList() }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    group.forEachIndexed { rowIndex, track ->
                        val index = page * 3 + rowIndex
                        HomeSongRow(
                            track = track,
                            onClick = { onTrackClick(index) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTrackSectionHeader(
    title: String,
    pageCount: Int,
    currentPage: Int,
    trailingText: String?,
    onTrailingClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 2.dp, end = 16.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MiuixTheme.textStyles.title4,
            fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onTrailingClick != null) {
            val interactionSource = remember { MutableInteractionSource() }
            Row(
                modifier = Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onTrailingClick,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!trailingText.isNullOrBlank()) {
                    Text(
                        text = trailingText,
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                }
                PreferenceArrow(
                    contentDescription = trailingText ?: title,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                )
            }
        } else if (pageCount > 1) {
            HomeTrackPageDots(
                pageCount = pageCount.coerceAtMost(5),
                currentPage = currentPage,
            )
        }
    }
}

@Composable
private fun HomeTrackPageDots(
    pageCount: Int,
    currentPage: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        repeat(pageCount) { index ->
            val active = index == currentPage.coerceIn(0, pageCount - 1)
            // 50-pagination (transitions.dev): active indicator glides with smooth-out token.
            val width by animateDpAsState(
                targetValue = if (active) 16.dp else 6.dp,
                animationSpec = tween(MotionTokens.DurationFast, easing = MotionTokens.EaseSmoothOut),
                label = "homePageDotWidth",
            )
            val alpha by animateFloatAsState(
                targetValue = if (active) 0.82f else 0.20f,
                animationSpec = tween(MotionTokens.DurationFast, easing = MotionTokens.EaseSmoothOut),
                label = "homePageDotAlpha",
            )
            Box(
                modifier = Modifier
                    .size(width = width, height = 6.dp)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.onSurface.copy(alpha = alpha)),
            )
        }
    }
}

@Composable
private fun HomeSongRow(
    track: MusicTrack,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = tween(160),
        label = "homeSongRowPress",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(78.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (pressed) {
                    MiuixTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                } else {
                    Color.Transparent
                },
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackArtwork(
            contentUri = track.contentUri,
            dateModifiedEpochSeconds = track.dateModifiedEpochSeconds,
            fileSizeBytes = track.fileSizeBytes,
            modifier = Modifier.size(52.dp),
            size = 52.dp,
            cornerRadius = 11.dp,
            showLoadingBackground = true,
        )
        Spacer(modifier = Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title ?: stringResource(R.string.music_unknown_title),
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist ?: stringResource(R.string.music_unknown_artist),
                modifier = Modifier.padding(top = 3.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HomeCollectionRow(
    playlists: List<CloudPlaylist>,
    onCloudPlaylistClick: (CloudPlaylist) -> Unit,
    modifier: Modifier = Modifier,
    landscape: Boolean = false,
) {
    val rowState = rememberLazyListState()
    val magneticFling = rememberMagneticCardFling(rowState)
    val lastCardWidth = if (landscape) 200.dp else 174.dp
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // Tail space so the last playlist card snaps flush-left instead of clamping.
        val tailWidth = (maxWidth - lastCardWidth - 16.dp).coerceAtLeast(0.dp)
        LazyRow(
            state = rowState,
            flingBehavior = magneticFling,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 18.dp),
            // HomeCollectionCard already insets 8.dp; 8.dp + 8.dp aligns cover art
            // with the 16.dp section title after magnetic snap.
            contentPadding = PaddingValues(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(
                items = playlists,
                key = { _, playlist -> playlist.id },
            ) { index, playlist ->
                HomeCollectionCard(
                    playlist = playlist,
                    width = if (landscape) 200.dp else if (index == 0) 246.dp else 174.dp,
                    onClick = { onCloudPlaylistClick(playlist) },
                )
            }
            if (playlists.size > 1 && tailWidth > 0.dp) {
                item(key = "page_tail", contentType = "tail") {
                    Spacer(modifier = Modifier.width(tailWidth))
                }
            }
        }
    }
}

@Composable
private fun HomeCollectionCard(
    playlist: CloudPlaylist,
    width: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val morphLauncher = LocalPlaylistMorphLauncher.current
    var artworkBounds by remember(playlist.id) { mutableStateOf(Rect.Zero) }
    Column(
        modifier = modifier
            .width(width)
            .height(254.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (artworkBounds.width > 0f && artworkBounds.height > 0f) {
                        morphLauncher?.invoke(playlist, artworkBounds)
                    }
                    onClick()
                },
            )
            .padding(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(174.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MiuixTheme.colorScheme.secondaryContainer)
                .onGloballyPositioned { artworkBounds = it.boundsInRoot() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = MiuixIcons.Symbol.Music1.toImageVector(),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MiuixTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.3f),
            )
            CloudPlaylistArtwork(
                playlistId = playlist.id,
                coverUrl = playlist.cover,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 12.dp,
            )
        }
        Text(
            text = playlist.title,
            modifier = Modifier.padding(top = 7.dp),
            style = MiuixTheme.textStyles.body2,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.weight(1f))
        if (playlist.count > 0) {
            Text(
                text = pluralStringResource(
                    R.plurals.playlist_card_song_count,
                    playlist.count,
                    playlist.count,
                ),
                modifier = Modifier.padding(top = 3.dp),
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HomeCloudSectionLoadingCard(
    modifier: Modifier = Modifier,
) {
    PageCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 18.dp),
        cornerRadius = 20.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
            contentAlignment = Alignment.Center,
        ) {
            InfiniteProgressIndicator(color = MiuixTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun HomeCloudSectionMessageCard(
    title: String,
    description: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    PageCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 18.dp),
        cornerRadius = 20.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.title4,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
            )
            if (description != null) {
                Text(
                    text = description,
                    modifier = Modifier.padding(top = 4.dp),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        if (actionLabel != null && onAction != null) {
            HomeEmptyActionRow(
                label = actionLabel,
                onClick = onAction,
            )
        }
    }
}

@Composable
private fun HomeRecommendationRetryCard(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PageCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 18.dp),
        cornerRadius = 20.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.cloud_home_error_title),
                style = MiuixTheme.textStyles.title4,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.cloud_home_error_description),
                modifier = Modifier.padding(top = 4.dp),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        HomeEmptyActionRow(
            label = stringResource(R.string.cloud_home_retry),
            onClick = onRetry,
        )
    }
}

@Composable
internal fun HomeEmptyActionRow(
    label: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
        BasicComponent(
            insideMargin = PaddingValues(horizontal = 20.dp),
            onClick = onClick,
        ) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.button,
                color = MiuixTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
internal fun HomeSectionTitle(
    stringRes: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    topPadding: Dp = 2.dp,
    endPadding: Dp = 16.dp,
    trailingText: String? = null,
    onTrailingClick: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val trailingInteractionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(start = 16.dp, top = topPadding, end = endPadding, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(stringRes),
            modifier = Modifier.weight(1f),
            style = MiuixTheme.textStyles.title4,
            fontWeight = FontWeight.Medium,
        )
        if (trailingText != null) {
            Text(
                text = trailingText,
                modifier = Modifier
                    .then(
                        if (onTrailingClick != null) {
                            Modifier.clickable(
                                interactionSource = trailingInteractionSource,
                                indication = null,
                                onClick = onTrailingClick,
                            )
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                style = MiuixTheme.textStyles.button,
                color = if (onTrailingClick != null) {
                    MiuixTheme.colorScheme.onSurfaceVariantActions
                } else {
                    MiuixTheme.colorScheme.onSurfaceVariantSummary
                },
                maxLines = 1,
            )
        }
        if (onClick != null) {
            PreferenceArrow(
                contentDescription = stringResource(stringRes),
                tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
            )
        }
    }
}

private const val HomeTrackRowLimit = 12

/** Magnetic card snapping with a light haptic tick whenever the row settles on a new card. */
@Composable
private fun rememberMagneticCardFling(
    state: LazyListState,
): androidx.compose.foundation.gestures.FlingBehavior {
    val fling = rememberSnapFlingBehavior(state)
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(state, haptics) {
        var lastIndex = state.firstVisibleItemIndex
        snapshotFlow {
            Triple(
                state.isScrollInProgress,
                state.firstVisibleItemIndex,
                state.firstVisibleItemScrollOffset,
            )
        }.collect { (scrolling, index, offset) ->
            // SnapFlingBehavior only settles flings. A slow drag release can stop at an
            // arbitrary offset, leaving every page after the first visually misaligned.
            if (!scrolling && offset > 2) {
                val info = state.layoutInfo
                val first = info.visibleItemsInfo.firstOrNull()
                val second = info.visibleItemsInfo.getOrNull(1)
                val step = if (first != null && second != null) {
                    second.offset - first.offset
                } else {
                    (first?.size ?: 0)
                }
                val target = if (first != null && offset > step / 2f) index + 1 else index
                state.animateScrollToItem(target.coerceIn(0, (info.totalItemsCount - 1).coerceAtLeast(0)))
            } else if (!scrolling && offset <= 2 && index != lastIndex) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                lastIndex = index
            }
        }
    }
    return fling
}
