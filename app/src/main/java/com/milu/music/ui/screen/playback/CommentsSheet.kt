package com.milu.music.ui.screen.playback

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.milu.cloud.api.CloudComment
import com.milu.cloud.api.CloudCommentOrder
import com.milu.cloud.api.CloudError
import com.milu.cloud.api.CloudException
import com.milu.cloud.api.CloudCommentPage
import com.milu.cloud.api.CloudCommentRepository
import com.milu.music.ui.component.DefaultUserAvatar
import com.milu.music.ui.component.LocalBottomSheetBlurBackdrop
import com.milu.music.ui.component.Icon
import com.milu.music.ui.component.PulseHeartLikeButton
import com.milu.music.ui.component.OverlayBottomSheet
import com.milu.music.ui.glass.GlassIconButton as RealGlassIconButton
import com.milu.music.ui.glass.GlassMaterials
import com.milu.music.ui.glass.GlassShape
import com.milu.music.ui.glass.GlassStrokes
import com.milu.music.ui.glass.glass
import com.milu.music.ui.component.library.CloudPlaylistArtwork
import com.milu.music.ui.component.overScrollVertical
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.*
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val commentOrders = listOf(
    CloudCommentOrder.Recommend to "推荐",
    CloudCommentOrder.Hot to "最热",
    CloudCommentOrder.Latest to "最新",
)
private val commentTimeFormatter = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)

/** Coda / Songguo style song comment sheet backed by NetEase Cloud Music. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun CommentsSheet(
    show: Boolean,
    threadId: String?,
    title: String = "评论",
    repository: CloudCommentRepository?,
    signedIn: Boolean,
    onRequireLogin: () -> Unit,
    onDismiss: () -> Unit,
) {
    var order by remember { mutableStateOf(CloudCommentOrder.Recommend) }
    var page by remember { mutableStateOf<CloudCommentPage?>(null) }
    var loading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var replyTarget by remember { mutableStateOf<CloudComment?>(null) }
    var activeFloor by remember { mutableStateOf<CloudComment?>(null) }
    var floorComments by remember { mutableStateOf<List<CloudComment>>(emptyList()) }
    var floorTotal by remember { mutableIntStateOf(0) }
    var floorNextTime by remember { mutableStateOf<Long?>(null) }
    var floorLoading by remember { mutableStateOf(false) }
    var floorError by remember { mutableStateOf<String?>(null) }
    val draft = rememberTextFieldState()
    val listState = rememberLazyListState()
    val floorListState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    suspend fun loadFloor(target: CloudComment, cursor: Long, append: Boolean) {
        if (threadId == null || repository == null) return
        floorLoading = true
        floorError = null
        try {
            val result = repository.replies(threadId, target.id, cursor, 20)
            floorComments = if (append) (floorComments + result.comments).distinctBy { it.id }
            else result.comments
            floorTotal = result.total
            floorNextTime = result.nextTime
        } catch (_: Exception) {
            if (!append) floorError = "回复加载失败，点此重试"
        } finally {
            floorLoading = false
        }
    }

    suspend fun loadPage(targetOrder: CloudCommentOrder, offset: Int, append: Boolean) {
        if (threadId == null || repository == null) return
        loading = true
        errorText = null
        try {
            val result = repository.list(threadId, targetOrder, offset, 20)
            page = if (append && page != null) {
                val merged = (page!!.comments + result.comments).distinctBy { it.id }
                result.copy(comments = merged)
            } else result
        } catch (_: Exception) {
            if (!append) errorText = "评论加载失败，点此重试"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(show, threadId, order) {
        if (show && threadId != null && repository != null) {
            page = null
            loadPage(order, 0, append = false)
        }
    }

    LaunchedEffect(show) {
        if (!show) {
            replyTarget = null
            activeFloor = null
            floorComments = emptyList()
            floorNextTime = null
            floorError = null
            errorText = null
            notice = null
            draft.edit { replace(0, length, "") }
        }
    }

    LaunchedEffect(activeFloor, threadId, repository) {
        val target = activeFloor
        if (show && target != null && threadId != null && repository != null) {
            floorComments = emptyList()
            floorTotal = target.replyCount
            floorNextTime = null
            loadFloor(target, -1L, append = false)
        }
    }

    val shouldLoadMoreReplies by remember(floorComments, floorNextTime, floorLoading) {
        derivedStateOf {
            activeFloor != null && !floorLoading && floorNextTime != null &&
                floorListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ==
                floorListState.layoutInfo.totalItemsCount - 1
        }
    }
    LaunchedEffect(shouldLoadMoreReplies) {
        if (shouldLoadMoreReplies) {
            val target = activeFloor ?: return@LaunchedEffect
            val cursor = floorNextTime ?: return@LaunchedEffect
            loadFloor(target, cursor, append = true)
        }
    }

    BackHandler(enabled = show && activeFloor != null) {
        activeFloor = null
        floorComments = emptyList()
        floorNextTime = null
        floorError = null
        replyTarget = null
    }

    val shouldLoadMore by remember(page, loading) {
        derivedStateOf {
            val current = page ?: return@derivedStateOf false
            !loading && current.nextOffset != null &&
                listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index == listState.layoutInfo.totalItemsCount - 2
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            val current = page ?: return@LaunchedEffect
            val next = current.nextOffset ?: return@LaunchedEffect
            loadPage(order, next, append = true)
        }
    }

    fun closeReplies() {
        activeFloor = null
        floorComments = emptyList()
        floorNextTime = null
        floorError = null
        replyTarget = null
    }
    val sheetBackdrop = LocalBottomSheetBlurBackdrop.current
    SharedTransitionLayout {
        val sharedScope = this
        OverlayBottomSheet(
            show = show,
            modifier = Modifier.fillMaxHeight(0.88f),
            title = title,
            insideMargin = DpSize(0.dp, 0.dp),
            codaLiquidGlass = true,
            progressiveBlur = false,
            startAction = {
                RealGlassIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.padding(start = 12.dp),
                    inheritTopBarMaterial = false,
                    backdrop = sheetBackdrop,
                    size = 44.dp,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Symbol.Close1.toImageVector(),
                        contentDescription = "关闭",
                        modifier = Modifier.size(26.dp),
                        tint = MiuixTheme.colorScheme.onSurface,
                    )
                }
            },
            headerBottomContent = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "评论 (${formatCommentCount(page?.total ?: 0)})",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        commentOrders.forEach { (option, label) ->
                            val selected = option == order
                            val accent by animateColorAsState(
                                targetValue = if (selected) Color(0xFFFF4D6D)
                                else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                animationSpec = spring(),
                                label = "commentTabColor",
                            )
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable {
                                    if (option != order) {
                                        order = option
                                        scope.launch { listState.scrollToItem(0) }
                                    }
                                },
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = accent,
                                    modifier = Modifier.padding(vertical = 5.dp),
                                )
                                val indicatorWidth by animateDpAsState(
                                    targetValue = if (selected) 22.dp else 10.dp,
                                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                                    label = "commentTabIndicator",
                                )
                                Box(
                                    modifier = Modifier
                                        .width(indicatorWidth)
                                        .height(2.dp)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(accent.copy(alpha = if (selected) 1f else 0.32f)),
                                )
                            }
                        }
                    }
                }
            },
            onDismissRequest = {
                if (activeFloor != null) closeReplies() else onDismiss()
            },
        ) { sheetPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = sheetPadding.calculateBottomPadding()),
        ) {
                AnimatedVisibility(
                    visible = activeFloor == null,
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(220)),
                ) {
                    val mainScope = this
                    Column(modifier = Modifier.fillMaxWidth()) {
            if (notice != null) {
                Text(
                    text = notice.orEmpty(),
                    fontSize = 12.sp,
                    color = Color(0xFFFF4D6D),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                )
            }
            Box(modifier = Modifier.weight(1f)) {
                when {
                    threadId == null || repository == null -> CommentPlaceholder("当前内容暂无可加载的网易云评论")
                    errorText != null -> CommentPlaceholder(
                        text = errorText.orEmpty(),
                        actionLabel = "重试",
                        onAction = { scope.launch { loadPage(order, 0, append = false) } },
                    )
                    loading && page == null -> CommentPlaceholder("正在加载评论…")
                    page != null && page!!.comments.isEmpty() -> CommentPlaceholder("还没有评论，来说点什么吧")
                    else -> {
                        val comments = page?.comments.orEmpty()
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize().overScrollVertical(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
                            overscrollEffect = null,
                        ) {
                            itemsIndexed(comments, key = { _, item -> item.id }) { index, comment ->
                                val sharedReplyBadgeModifier = with(sharedScope) {
                                    Modifier.sharedBounds(
                                        rememberSharedContentState(key = "reply_floor_${comment.id}"),
                                        animatedVisibilityScope = mainScope,
                                        resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                                    )
                                }
                                CommentRow(
                                    comment = comment,
                                    replyBadgeModifier = sharedReplyBadgeModifier,
                                    onLike = {
                                        if (!signedIn) {
                                            onRequireLogin()
                                        } else {
                                            val nextLiked = !comment.liked
                                            val updated = comments.toMutableList()
                                            updated[index] = comment.copy(
                                                liked = nextLiked,
                                                likedCount = (comment.likedCount + if (nextLiked) 1 else -1).coerceAtLeast(0),
                                            )
                                            page = page?.copy(comments = updated)
                                            scope.launch {
                                                try {
                                                    repository.like(threadId!!, comment.id, nextLiked)
                                                } catch (e: Exception) {
                                                    val rollback = page?.comments?.toMutableList()
                                                    if (rollback != null && index in rollback.indices) {
                                                        rollback[index] = comment
                                                        page = page?.copy(comments = rollback)
                                                    }
                                                    Log.w("CommentsSheet", "comment like failed", e)
                                                    notice = likeErrorMessage(e)
                                                }
                                            }
                                        }
                                    },
                                    onReply = {
                                        if (!signedIn) onRequireLogin()
                                        else replyTarget = comment
                                    },
                                    onOpenReplies = {
                                        activeFloor = comment
                                        replyTarget = comment
                                    },
                                )
                            }
                            if (loading && page != null) {
                                item(key = "loading_more") {
                                    Text(
                                        text = "加载更多评论…",
                                        fontSize = 12.sp,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.padding(vertical = 14.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            CommentInputBar(
                replyTarget = replyTarget,
                draft = draft,
                signedIn = signedIn,
                backdrop = sheetBackdrop,
                onCancelReply = { replyTarget = null },
                onRequireLogin = onRequireLogin,
                onSend = { text ->
                    if (threadId == null || repository == null) return@CommentInputBar
                    scope.launch {
                        try {
                            repository.post(threadId, text, replyTarget?.id)
                            draft.edit { replace(0, length, "") }
                            replyTarget = null
                            notice = "发送成功"
                            loadPage(order, 0, append = false)
                        } catch (_: Exception) {
                            notice = "发送失败，请检查登录状态或稍后再试"
                        }
                    }
                },
            )
                    }
                }
            AnimatedVisibility(
                visible = activeFloor != null,
                enter = fadeIn(tween(220)) + slideInVertically { it / 8 },
                exit = fadeOut(tween(220)) + slideOutVertically { it / 6 },
                modifier = Modifier.matchParentSize(),
            ) {
                val floorScope = this
                val target = activeFloor
                if (target != null) {
                    val sharedHeaderModifier = with(sharedScope) {
                        Modifier.sharedBounds(
                            rememberSharedContentState(key = "reply_floor_${target.id}"),
                            animatedVisibilityScope = floorScope,
                            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                        )
                    }
                    CommentRepliesPanel(
                        parent = target,
                        replies = floorComments,
                        total = floorTotal,
                        loading = floorLoading,
                        error = floorError,
                        signedIn = signedIn,
                        listState = floorListState,
                        draft = draft,
                        replyTarget = replyTarget,
                        backdrop = sheetBackdrop,
                        headerSharedModifier = sharedHeaderModifier,
                        onDismiss = ::closeReplies,
                        onRetry = { scope.launch { loadFloor(target, -1L, append = false) } },
                        onLike = { reply ->
                            if (!signedIn) {
                                onRequireLogin()
                            } else {
                                val nextLiked = !reply.liked
                                floorComments = floorComments.map { item ->
                                    if (item.id == reply.id) item.copy(
                                        liked = nextLiked,
                                        likedCount = (item.likedCount + if (nextLiked) 1 else -1).coerceAtLeast(0),
                                    ) else item
                                }
                                scope.launch {
                                    try {
                                        repository?.like(threadId!!, reply.id, nextLiked)
                                    } catch (e: Exception) {
                                        Log.w("CommentsSheet", "reply like failed", e)
                                        notice = likeErrorMessage(e)
                                    }
                                }
                            }
                        },
                        onReply = {
                            if (!signedIn) onRequireLogin()
                            else replyTarget = it
                        },
                        onCancelReply = { replyTarget = null },
                        onRequireLogin = onRequireLogin,
                        onSend = { text ->
                            if (threadId == null || repository == null) return@CommentRepliesPanel
                            scope.launch {
                                try {
                                    repository.post(threadId, text, replyTarget?.id ?: target.id)
                                    draft.edit { replace(0, length, "") }
                                    replyTarget = null
                                    notice = "发送成功"
                                    loadFloor(target, -1L, append = false)
                                } catch (_: Exception) {
                                    notice = "发送失败，请检查登录状态或稍后再试"
                                }
                            }
                        },
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun CommentRepliesPanel(
    parent: CloudComment,
    replies: List<CloudComment>,
    total: Int,
    loading: Boolean,
    error: String?,
    signedIn: Boolean,
    listState: LazyListState,
    draft: androidx.compose.foundation.text.input.TextFieldState,
    replyTarget: CloudComment?,
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop?,
    headerSharedModifier: Modifier,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onLike: (CloudComment) -> Unit,
    onReply: (CloudComment) -> Unit,
    onCancelReply: () -> Unit,
    onRequireLogin: () -> Unit,
    onSend: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(24.dp))
                .then(
                    if (backdrop != null) {
                        Modifier.textureBlur(
                            backdrop = backdrop,
                            shape = RoundedCornerShape(24.dp),
                            blurRadius = 26f,
                            colors = BlurDefaults.blurColors(
                                blendColors = listOf(
                                    BlendColorEntry(color = MiuixTheme.colorScheme.surface.copy(alpha = 0.82f)),
                                ),
                            ),
                        )
                    } else {
                        Modifier.background(MiuixTheme.colorScheme.surface.copy(alpha = 0.94f))
                    },
                ),
        ) {
            Row(
                modifier = headerSharedModifier
                    .fillMaxWidth()
                    .clickable(onClick = onDismiss)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "回复",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFFF4D6D),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFFFF4D6D).copy(alpha = 0.12f))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatCommentCount(total.coerceAtLeast(replies.size)),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = MiuixIcons.Symbol.ChevronBackward.toImageVector(),
                    contentDescription = "收起回复",
                    modifier = Modifier
                        .size(20.dp)
                        .graphicsLayer { rotationZ = 90f },
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
            )
            Box(modifier = Modifier.weight(1f)) {
            when {
                error != null -> CommentPlaceholder(
                    text = error,
                    actionLabel = "重试",
                    onAction = onRetry,
                )
                loading && replies.isEmpty() -> CommentPlaceholder("正在加载回复…")
                replies.isEmpty() -> CommentPlaceholder("还没有回复，来说点什么吧")
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().overScrollVertical(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
                    overscrollEffect = null,
                ) {
                    items(replies, key = { it.id }) { reply ->
                        CommentRepliesRow(
                            reply = reply,
                            onLike = { onLike(reply) },
                            onReply = { onReply(reply) },
                        )
                    }
                    if (loading) {
                        item(key = "loading_more_replies") {
                            Text(
                                text = "加载更多回复…",
                                fontSize = 12.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(vertical = 14.dp),
                            )
                        }
                    }
                }
            }
        }
        CommentInputBar(
            replyTarget = replyTarget ?: parent,
            draft = draft,
            signedIn = signedIn,
            backdrop = backdrop,
            onCancelReply = onCancelReply,
            onRequireLogin = onRequireLogin,
            onSend = onSend,
        )
}
}

@Composable
private fun CommentRepliesRow(
    reply: CloudComment,
    onLike: () -> Unit,
    onReply: () -> Unit,
) {
    var expanded by remember(reply.id) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (reply.avatarUrl != null) {
                CloudPlaylistArtwork(
                    playlistId = reply.id,
                    coverUrl = reply.avatarUrl,
                    modifier = Modifier.size(32.dp).clip(CircleShape),
                    cornerRadius = 16.dp,
                )
            } else {
                DefaultUserAvatar(
                    modifier = Modifier.size(32.dp),
                    contentDescription = reply.nickname,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = reply.nickname,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            val meta = if (reply.timeMs > 0L) commentTimeFormatter.format(Date(reply.timeMs)) else ""
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = sanitizeCommentText(reply.content),
            fontSize = 13.sp,
            lineHeight = 20.sp,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = if (expanded) Int.MAX_VALUE else 5,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(start = 42.dp),
        )
        Row(
            modifier = Modifier.padding(start = 42.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PulseHeartLikeButton(
                liked = reply.liked,
                count = reply.likedCount,
                onClick = onLike,
                iconSize = 15.dp,
                idleColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                likedColor = com.milu.music.ui.component.CloudLikeRed,
                zeroLabel = "赞",
            )
            Spacer(Modifier.width(20.dp))
            Row(
                modifier = Modifier.clickable(onClick = onReply),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.EditSubtitle.toImageVector(),
                    contentDescription = "回复",
                    modifier = Modifier.size(15.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "回复",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun CommentRow(
    comment: CloudComment,
    replyBadgeModifier: Modifier = Modifier,
    onLike: () -> Unit,
    onReply: () -> Unit,
    onOpenReplies: () -> Unit,
) {
    var expanded by remember(comment.id) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (comment.avatarUrl != null) {
                CloudPlaylistArtwork(
                    playlistId = comment.id,
                    coverUrl = comment.avatarUrl,
                    modifier = Modifier.size(36.dp).clip(CircleShape),
                    cornerRadius = 18.dp,
                )
            } else {
                DefaultUserAvatar(
                    modifier = Modifier.size(36.dp),
                    contentDescription = comment.nickname,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = comment.nickname,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            val meta = buildString {
                if (comment.timeMs > 0L) append(commentTimeFormatter.format(Date(comment.timeMs)))
                if (!comment.ipLocation.isNullOrBlank()) {
                    if (isNotEmpty()) append(" · ")
                    append(comment.ipLocation)
                }
            }
            if (meta.isNotBlank()) {
                Text(
                    text = meta,
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(8.dp))
            PulseHeartLikeButton(
                liked = comment.liked,
                count = comment.likedCount,
                onClick = onLike,
                iconSize = 18.dp,
                idleColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                likedColor = com.milu.music.ui.component.CloudLikeRed,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = sanitizeCommentText(comment.content),
            fontSize = 14.sp,
            lineHeight = 21.sp,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = if (expanded) Int.MAX_VALUE else 5,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(start = 46.dp),
        )
        val replyPreview = comment.replyPreview
        if (comment.replyCount == 0 && !replyPreview.isNullOrBlank()) {
            Text(
                text = sanitizeCommentText(replyPreview),
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 44.dp, top = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MiuixTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(horizontal = 9.dp, vertical = 6.dp),
            )
        }
        Row(
            modifier = Modifier.padding(start = 44.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.clickable(onClick = onReply),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = MiuixIcons.Symbol.EditSubtitle.toImageVector(),
                    contentDescription = "回复",
                    modifier = Modifier.size(15.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "回复",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            if (comment.replyCount > 0) {
                Spacer(Modifier.width(16.dp))
                Text(
                    text = "查看 ${formatCommentCount(comment.replyCount)} 条回复 ›",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFFF4D6D),
                    modifier = replyBadgeModifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFF4D6D).copy(alpha = 0.10f))
                        .clickable(onClick = onOpenReplies)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun CommentInputBar(
    replyTarget: CloudComment?,
    draft: androidx.compose.foundation.text.input.TextFieldState,
    signedIn: Boolean,
    backdrop: top.yukonga.miuix.kmp.blur.LayerBackdrop?,
    onCancelReply: () -> Unit,
    onRequireLogin: () -> Unit,
    onSend: (String) -> Unit,
) {
    val isDark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (backdrop != null) {
                        Modifier.glass(
                            backdrop = backdrop,
                            shape = GlassShape(22.dp),
                            material = GlassMaterials.dialogGlass(isDark),
                            stroke = GlassStrokes.forTheme(isDark),
                            shading = false,
                        )
                    } else {
                        Modifier.background(
                            MiuixTheme.colorScheme.surface.copy(alpha = 0.78f),
                            RoundedCornerShape(22.dp),
                        )
                    },
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
            ) {
                if (replyTarget != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable(onClick = onCancelReply),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "回复 @${replyTarget.nickname}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFFFF4D6D),
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        BasicTextField(
                            state = draft,
                            modifier = Modifier.fillMaxWidth(),
                            lineLimits = TextFieldLineLimits.SingleLine,
                            cursorBrush = SolidColor(Color(0xFFFF4D6D)),
                            textStyle = TextStyle(
                                color = MiuixTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                            ),
                        )
                        if (draft.text.isEmpty()) {
                            Text(
                                text = if (!signedIn) "登录网易云后发表评论" else "说点什么吧…",
                                fontSize = 14.sp,
                                color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                modifier = Modifier.align(Alignment.CenterStart),
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    val hasDraft = draft.text.isNotBlank()
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(19.dp))
                            .background(
                                MiuixTheme.colorScheme.onSurface.copy(
                                    alpha = if (hasDraft) 0.18f else 0.08f,
                                ),
                                RoundedCornerShape(19.dp),
                            )
                            .clickable {
                                if (!signedIn) {
                                    onRequireLogin()
                                } else {
                                    val content = draft.text.toString().trim()
                                    if (content.isNotBlank()) onSend(content)
                                }
                            }
                            .padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "发送",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onSurface.copy(
                                alpha = if (hasDraft) 0.95f else 0.45f,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentPlaceholder(
    text: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = actionLabel,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFF4D6D),
                modifier = Modifier.clickable(onClick = onAction),
            )
        }
    }
}

private fun likeErrorMessage(error: Exception): String = when ((error as? CloudException)?.error) {
    CloudError.LoginExpired -> "登录已过期，请重新登录后再点赞"
    CloudError.SecurityBlocked -> "网易云风控拦截，请稍后再试"
    CloudError.RateLimited -> "操作太频繁，请稍后再试"
    CloudError.NetworkError -> "网络异常，点赞失败"
    else -> "点赞失败，请稍后再试"
}

private fun formatCommentCount(value: Int): String = when {
    value >= 10000 -> String.format(Locale.CHINA, "%.1f万", value / 10000.0)
    else -> value.toString()
}

/**
 * Some NetEase comments stack hundreds of Unicode combining marks onto one base glyph
 * ("共820个字满级直接，拿去水经验" followed by 800 diacritics). Android stacks every mark
 * vertically in place, producing an unreadable column of garbage glyphs. Keep at most two
 * combining marks per base character so normal accented text still renders correctly.
 */
private fun sanitizeCommentText(raw: String): String {
    val out = StringBuilder(raw.length)
    var combiningRun = 0
    raw.forEach { ch ->
        val type = Character.getType(ch)
        val isCombining = type == Character.NON_SPACING_MARK.toInt() ||
            type == Character.ENCLOSING_MARK.toInt() ||
            type == Character.COMBINING_SPACING_MARK.toInt()
        if (isCombining) {
            combiningRun++
            if (combiningRun <= 2) out.append(ch)
        } else {
            combiningRun = 0
            out.append(ch)
        }
    }
    return out.toString()
}
