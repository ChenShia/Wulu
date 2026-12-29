package com.milu.music.ui.screen.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.milu.music.model.HomeCards
import com.milu.music.ui.component.Icon
import com.milu.music.ui.component.IconButton
import com.milu.music.ui.component.LazyColumn
import com.milu.music.ui.component.PageScaffold
import com.milu.music.ui.component.TopAppBar
import com.milu.music.ui.component.TopBarBackdrop
import com.milu.music.ui.component.adjustPadding
import com.milu.music.ui.component.OverlayBottomSheet
import com.milu.music.ui.component.navigationBackIcon
import com.milu.music.ui.component.overScrollVertical
import com.milu.music.ui.screen.home.iosLiquidGlass
import com.milu.music.ui.screen.home.rememberIosLiquidPalette
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Music1
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val Accent = Color(0xFF111111)
private val CardCorner = 20.dp

private fun cardCategory(id: String): String = when (id) {
    HomeCards.HERO_DAILY, HomeCards.HERO_ROAM, HomeCards.DRAGON_BALL -> "快捷入口"
    HomeCards.STYLES -> "风格"
    HomeCards.PLAYLISTS, HomeCards.SONGS, HomeCards.CHARTS, HomeCards.RADIO, HomeCards.PODCASTS -> "内容栏目"
    else -> "栏目"
}

private fun cardTint(id: String): List<Color> {
    val hue = ((id.hashCode() and 0xFF) % 360).toFloat()
    return listOf(
        Color.hsv(hue, 0.38f, 0.72f),
        Color.hsv((hue + 26f) % 360f, 0.46f, 0.38f),
    )
}

/**
 * Editorial card manager for the Coda home feed: reorder, hide/show, and re-add
 * cards. Changes persist immediately through DataStore.
 */
@Composable
internal fun HomeCardsSettingsScreen(
    order: List<String>,
    hidden: Set<String>,
    onOrderChange: (List<String>) -> Unit,
    onHiddenChange: (Set<String>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    var showAddPicker by remember { mutableStateOf(false) }
    val glassPalette = rememberIosLiquidPalette()
    val sortedIds = remember(order) { HomeCards.resolveOrder(order.joinToString(",")) }
    val hiddenIds = HomeCards.DEFAULT_ORDER.filter { it in hidden }
    val visibleCount = sortedIds.count { it !in hidden }

    Box(modifier = modifier.fillMaxSize()) {
        PageScaffold(
            topBar = {
                TopBarBackdrop {
                    TopAppBar(
                        title = "自定义首页卡片",
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(navigationBackIcon(), "返回")
                            }
                        },
                        actions = {
                            Text(
                                text = if (showAddPicker) "完成" else "添加卡片",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Accent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .iosLiquidGlass(
                                        cornerRadius = 16.dp,
                                        palette = glassPalette,
                                        shadowElevation = 3.dp,
                                    )
                                    .clickable { showAddPicker = !showAddPicker }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        },
                        expandable = false,
                    )
                }
            },
        ) { scaffoldPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .overScrollVertical(),
                contentPadding = scaffoldPadding.adjustPadding(
                    top = { it + 4.dp },
                    bottom = { maxOf(it, contentPadding.calculateBottomPadding()) + 28.dp },
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                overscrollEffect = null,
            ) {
                item(key = "home_cards_intro") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "首页布局",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = Accent,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "已启用 $visibleCount / ${sortedIds.size} 个栏目",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "使用上下箭头调整顺序，点击右侧状态切换显示",
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                itemsIndexed(
                    items = sortedIds,
                    key = { _, id -> id },
                ) { index, id ->
                    val visible = id !in hidden
                    val title = HomeCards.TITLES[id] ?: id
                    var entered by remember(id) { mutableStateOf(false) }
                    LaunchedEffect(id) {
                        kotlinx.coroutines.delay((index * 35).coerceAtMost(280).toLong())
                        entered = true
                    }
                    val entrance by animateFloatAsState(
                        targetValue = if (entered) 1f else 0f,
                        animationSpec = tween(durationMillis = 260),
                        label = "homeCardEntrance",
                    )
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .graphicsLayer {
                                alpha = entrance
                                translationY = (1f - entrance) * 12f
                            },
                        cornerRadius = CardCorner,
                        colors = CardDefaults.defaultColors(
                            color = if (visible) MiuixTheme.colorScheme.surface
                            else MiuixTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (visible) Accent else Color.Gray.copy(alpha = 0.45f)),
                            )
                            Spacer(Modifier.width(12.dp))
                            Box(
                                modifier = Modifier
                                    .size(30.dp, 34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        Brush.verticalGradient(cardTint(id)),
                                        alpha = if (visible) 1f else 0.38f,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Music1.toImageVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = Color.White.copy(alpha = 0.92f),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (visible) MiuixTheme.colorScheme.onSurface
                                    else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${index + 1} · ${cardCategory(id)}",
                                    fontSize = 11.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                )
                            }
                            // Two 44.dp touch-target ordering buttons in a subtle capsule.
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .iosLiquidGlass(
                                        cornerRadius = 12.dp,
                                        palette = glassPalette,
                                        shadowElevation = 3.dp,
                                    ),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 36.dp, height = 44.dp)
                                            .clickable(enabled = index > 0) {
                                                val swapped = sortedIds.toMutableList()
                                                val target = index - 1
                                                val tmp = swapped[target]
                                                swapped[target] = swapped[index]
                                                swapped[index] = tmp
                                                onOrderChange(swapped)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "↑",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (index > 0) MiuixTheme.colorScheme.onSurface
                                            else MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.30f),
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(width = 36.dp, height = 44.dp)
                                            .clickable(enabled = index < sortedIds.lastIndex) {
                                                val swapped = sortedIds.toMutableList()
                                                val target = index + 1
                                                val tmp = swapped[target]
                                                swapped[target] = swapped[index]
                                                swapped[index] = tmp
                                                onOrderChange(swapped)
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "↓",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (index < sortedIds.lastIndex) MiuixTheme.colorScheme.onSurface
                                            else MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.30f),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .then(
                                        if (visible) {
                                            Modifier.iosLiquidGlass(
                                                cornerRadius = 10.dp,
                                                palette = glassPalette,
                                                shadowElevation = 3.dp,
                                            )
                                        } else {
                                            Modifier.iosLiquidGlass(
                                                cornerRadius = 10.dp,
                                                palette = glassPalette,
                                                fill = Accent.copy(alpha = 0.88f),
                                                rim = Color.White.copy(alpha = 0.26f),
                                                specular = Color.White.copy(alpha = 0.55f),
                                                shadow = Accent.copy(alpha = 0.18f),
                                                shadowElevation = 4.dp,
                                                darkSurface = true,
                                            )
                                        },
                                    )
                                    .clickable {
                                        onHiddenChange(if (visible) hidden + id else hidden - id)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                            ) {
                                Text(
                                    text = if (visible) "隐藏" else "显示",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (visible) glassPalette.muted else Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }
        OverlayBottomSheet(
            show = showAddPicker,
            title = "添加首页卡片",
            onDismissRequest = { showAddPicker = false },
        ) { _ ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(
                    text = "点击下方卡片添加回首页",
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(10.dp))
                if (hiddenIds.isEmpty()) {
                    Text(
                        text = "所有卡片都已在首页中",
                        fontSize = 14.sp,
                        color = MiuixTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                    ) {
                        hiddenIds.forEach { id ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onHiddenChange(hidden - id)
                                        showAddPicker = false
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Accent.copy(alpha = 0.12f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(text = "+", fontSize = 18.sp, color = Accent)
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = HomeCards.TITLES[id] ?: id,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}
