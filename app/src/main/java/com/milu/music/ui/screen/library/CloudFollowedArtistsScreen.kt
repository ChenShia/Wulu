package com.milu.music.ui.screen.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.milu.cloud.api.CloudArtist
import com.milu.cloud.api.CloudMusicRepository
import com.milu.music.MeloxApplication
import com.milu.music.ui.component.Icon
import com.milu.music.ui.component.IconButton
import com.milu.music.ui.component.PageScaffold
import com.milu.music.ui.component.TopAppBar
import com.milu.music.ui.component.TopBarBackdrop
import com.milu.music.ui.component.adjustPadding
import com.milu.music.ui.component.library.CloudPlaylistArtwork
import com.milu.music.ui.component.navigationBackIcon
import com.milu.music.ui.component.overScrollVertical
import com.milu.music.ui.component.topBarIconSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private const val FOLLOWED_ARTISTS_PAGE_SIZE = 60

internal class CloudFollowedArtistsState(
    private val music: CloudMusicRepository,
    private val scope: CoroutineScope,
) {
    var artists by mutableStateOf<List<CloudArtist>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var loaded by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    private var nextOffset: Int? = 0
    val hasMore: Boolean get() = nextOffset != null
    private var generation = 0
    private var job: Job? = null

    fun clear() {
        generation++
        job?.cancel()
        job = null
        artists = emptyList()
        loading = false
        loaded = false
        failed = false
        loadingMore = false
        nextOffset = 0
    }

    fun load(uid: Long, retry: Boolean = false) {
        if (uid <= 0L) return
        if (loaded && !retry) return
        job?.cancel()
        val requestGeneration = ++generation
        nextOffset = 0
        loading = true
        loaded = false
        failed = false
        job = scope.launch {
            try {
                val page = music.followedArtists(uid, 0, FOLLOWED_ARTISTS_PAGE_SIZE)
                if (requestGeneration != generation) return@launch
                artists = page.items
                nextOffset = page.nextOffset
                loaded = true
            } catch (cancelled: CancellationException) {
                if (requestGeneration == generation) loading = false
                throw cancelled
            } catch (_: Exception) {
                if (requestGeneration == generation) {
                    failed = true
                    loaded = true
                }
            } finally {
                if (requestGeneration == generation) loading = false
            }
        }
    }

    fun loadMore(uid: Long) {
        val offset = nextOffset ?: return
        if (loadingMore || loading || failed) return
        job?.cancel()
        val requestGeneration = ++generation
        loadingMore = true
        job = scope.launch {
            try {
                val page = music.followedArtists(uid, offset, FOLLOWED_ARTISTS_PAGE_SIZE)
                if (requestGeneration != generation) return@launch
                artists = artists + page.items.filterNot { item -> artists.any { it.id == item.id } }
                nextOffset = page.nextOffset?.takeIf { it > offset }
            } catch (cancelled: CancellationException) {
                if (requestGeneration == generation) loadingMore = false
                throw cancelled
            } catch (_: Exception) {
                if (requestGeneration == generation) {
                    failed = true
                    nextOffset = null
                }
            } finally {
                if (requestGeneration == generation) loadingMore = false
            }
        }
    }
}

/** NetEase followed-artists grid, styled after the "专辑" collection grid. */
@Composable
internal fun CloudFollowedArtistsScreen(
    onBack: () -> Unit,
    onArtistClick: (Long) -> Unit,
    bottomContentPadding: Dp = 0.dp,
) {
    val context = LocalContext.current
    val cloud = remember(context) { (context.applicationContext as MeloxApplication).cloud }
    val uid = cloud.auth.state.value.active?.id ?: 0L
    val scope = rememberCoroutineScope()
    val state = remember(uid, cloud.music, scope) { CloudFollowedArtistsState(cloud.music, scope) }
    DisposableEffect(state) {
        onDispose { state.clear() }
    }
    LaunchedEffect(state, uid) {
        state.load(uid)
    }
    var query by remember { mutableStateOf("") }
    var resolving by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(notice) {
        if (notice == null) return@LaunchedEffect
        kotlinx.coroutines.delay(2600L)
        notice = null
    }
    // /weapi/user/getfollows/{uid} returns NetEase user ids, not artist ids.
    // Resolve the real artist id by exact name match before opening the artist page.
    val resolveArtist: (CloudArtist) -> Unit = { artist ->
        scope.launch {
            resolving = true
            try {
                val keyword = artist.name.trim()
                val results = cloud.music.searchArtists(keyword, limit = 12).items
                val match = results.firstOrNull { it.name.equals(keyword, ignoreCase = true) }
                    ?: results.firstOrNull {
                        it.name.contains(keyword, ignoreCase = true) ||
                            keyword.contains(it.name, ignoreCase = true)
                    }
                if (match != null && match.id > 0L) {
                    onArtistClick(match.id)
                } else {
                    notice = "未找到「$keyword」的歌手主页"
                }
            } catch (_: Exception) {
                notice = "歌手信息解析失败，请重试"
            } finally {
                resolving = false
            }
        }
    }
    val filtered = remember(state.artists, query) {
        val keyword = query.trim()
        if (keyword.isEmpty()) state.artists
        else state.artists.filter { it.name.contains(keyword, ignoreCase = true) }
    }
    val gridState = rememberLazyGridState()
    val scrollBehavior = MiuixScrollBehavior()
    val shouldLoadMore by remember(gridState) {
        derivedStateOf {
            val info = gridState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: return@derivedStateOf false
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 6
        }
    }
    LaunchedEffect(shouldLoadMore, state.hasMore, state.loadingMore, state.loading) {
        if (shouldLoadMore && state.hasMore && !state.loading && !state.loadingMore) {
            state.loadMore(uid)
        }
    }
    PageScaffold(
        topBar = {
            TopBarBackdrop {
                TopAppBar(
                    title = "关注歌手",
                    scrollBehavior = scrollBehavior,
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = navigationBackIcon(),
                                contentDescription = "返回",
                                modifier = Modifier.topBarIconSize(),
                            )
                        }
                    },
                )
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical(scrollBehavior = scrollBehavior)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            contentPadding = padding.adjustPadding(
                top = { it + 8.dp },
                bottom = { maxOf(it, bottomContentPadding) + 20.dp },
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            overscrollEffect = null,
        ) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }, key = "search") {
                FollowedArtistSearchBar(query = query, onQueryChange = { query = it })
            }
            items(
                items = filtered,
                key = { "artist:${it.id}" },
            ) { artist ->
                FollowedArtistTile(artist = artist, onClick = { resolveArtist(artist) })
            }
            if ((state.loading && state.artists.isEmpty()) || state.loadingMore) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }, key = "loading") {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        InfiniteProgressIndicator(color = MiuixTheme.colorScheme.onSurface)
                    }
                }
            }
            if (state.failed || (state.loaded && state.artists.isEmpty())) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }, key = "empty") {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = if (state.failed) "加载失败，点击重试" else "还没有关注歌手",
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            fontSize = 13.sp,
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { state.load(uid, retry = true) },
                            ),
                        )
                    }
                }
            }
        }
        if (resolving) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 96.dp),
            ) {
                InfiniteProgressIndicator(color = MiuixTheme.colorScheme.onSurface)
            }
        }
        val currentNotice = notice
        if (currentNotice != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(start = 24.dp, end = 24.dp, bottom = 120.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MiuixTheme.colorScheme.secondaryContainer)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    text = currentNotice,
                    color = MiuixTheme.colorScheme.onSurface,
                    fontSize = 13.sp,
                )
            }
        }
        }
    }
}

@Composable
private fun FollowedArtistSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(scheme.secondaryContainer),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(14.dp))
        Icon(
            imageVector = MiuixIcons.Symbol.Search.toImageVector(),
            contentDescription = "搜索",
            modifier = Modifier.size(18.dp),
            tint = scheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(color = scheme.onSurface, fontSize = 14.sp),
            cursorBrush = SolidColor(scheme.primary),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text(
                        text = "搜索关注歌手",
                        color = scheme.onSurfaceVariantSummary,
                        fontSize = 14.sp,
                    )
                }
                inner()
            },
        )
    }
}

@Composable
private fun FollowedArtistTile(
    artist: CloudArtist,
    onClick: () -> Unit,
) {
    val scheme = MiuixTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(104.dp)
                .clip(CircleShape)
                .background(scheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            val initial = artist.name.trim().take(1)
            if (initial.isNotEmpty()) {
                Text(
                    text = initial,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onSurfaceVariantSummary,
                )
            }
            if (!artist.avatar.isNullOrBlank()) {
                CloudPlaylistArtwork(
                    playlistId = artist.id,
                    coverUrl = artist.avatar,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 52.dp,
                )
            }
        }
    }
}
