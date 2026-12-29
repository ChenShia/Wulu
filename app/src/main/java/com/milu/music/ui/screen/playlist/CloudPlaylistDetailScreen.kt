package com.milu.music.ui.screen.playlist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.milu.cloud.api.CloudPlaylist
import com.milu.music.MeloxApplication
import com.milu.music.cloud.toMusicTrack
import com.milu.music.model.MusicTrack
import com.milu.music.model.QueueInsertion
import com.milu.music.ui.component.navigationBackIcon
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import androidx.compose.ui.geometry.Rect

@Composable
fun CloudPlaylistDetailScreen(
    playlist: CloudPlaylist,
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
    onOpenPlaylistComments: (Long, String) -> Unit = { _, _ -> },
    miniPlayerTop: Float? = null,
    playerContentBounds: Rect = Rect.Zero,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val cloud = remember(context) {
        (context.applicationContext as MeloxApplication).cloud
    }
    val authState by cloud.auth.state.collectAsStateWithLifecycle()
    val accountKey = authState.active?.let { it.id to authState.revision }
    val scope = rememberCoroutineScope()
    val state = remember(playlist.id, cloud.music, accountKey) {
        CloudPlaylistDetailState(playlist.id, cloud.music, scope)
    }
    LaunchedEffect(state) { state.reload() }
    DisposableEffect(state) {
        onDispose { state.clear() }
    }
    var favorited by remember(playlist.id, accountKey) { mutableStateOf(playlist.liked) }
    LaunchedEffect(state.info) {
        state.info?.let { favorited = it.subscribed }
    }
    val tracks = remember(state.tracks) { state.tracks.map { it.toMusicTrack() } }

    if (state.loaded && state.tracks.isNotEmpty()) {
        CodaPlaylistDetailContent(
            playlist = playlist,
            info = state.info,
            tracks = tracks,
            currentTrackId = currentTrackId,
            currentTrackContentUri = currentTrackContentUri,
            bottomContentPadding = bottomContentPadding,
            favorited = favorited,
            onToggleFavorite = { target ->
                favorited = target
                scope.launch {
                    try {
                        cloud.music.setPlaylistSubscribed(playlist.id, target)
                    } catch (_: Exception) {
                        favorited = !target
                    }
                }
            },
            onOpenPlaylistComments = onOpenPlaylistComments,
            onBack = onBack,
            onTrackClick = onTrackClick,
            onShufflePlay = onShufflePlay,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            hasMoreTracks = state.hasMore,
            loadingMoreTracks = state.loadingMore,
            loadMoreTracksFailed = state.loadMoreFailed,
            onLoadMoreTracks = state::loadMore,
        )
        return
    }

    val backdrop = rememberLayerBackdrop()
    val darkThemeController = remember { ThemeController(colorSchemeMode = ColorSchemeMode.Dark) }
    val darkColors = darkThemeController.currentColors()
    MiuixTheme(colors = darkColors) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Record only the static gradient; glass buttons are siblings above it so
            // the recorded layer never contains a drawBackdrop node sampling itself.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
                    .background(Brush.verticalGradient(listOf(Color(0xFF2E2018), Color(0xFF241A16)))),
            )
            val statusBarTop = WindowInsets.statusBarsIgnoringVisibility
                .asPaddingValues().calculateTopPadding()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = statusBarTop + 12.dp)
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CodaLiquidGlassIconButton(
                        onClick = onBack,
                        backdrop = backdrop,
                        size = 44.dp,
                        content = {
                            com.milu.music.ui.component.Icon(
                                imageVector = navigationBackIcon(),
                                contentDescription = "返回",
                                tint = Color.White,
                            )
                        },
                    )
                }
                Spacer(Modifier.height(120.dp))
                if (state.failed) {
                    Text(
                        text = "歌单加载失败",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 15.sp,
                    )
                    Spacer(Modifier.height(12.dp))
                    CodaLiquidGlassIconButton(
                        onClick = state::retry,
                        backdrop = backdrop,
                        size = 44.dp,
                        content = {
                            Text(text = "重试", color = Color.White, fontSize = 13.sp)
                        },
                    )
                } else {
                    InfiniteProgressIndicator(color = Color.White)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "正在加载歌单…",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}
