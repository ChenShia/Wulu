package com.milu.music.ui.screen.playback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.milu.music.R
import com.milu.music.playback.vocalsep.VocalSepManager
import com.milu.music.ui.component.Icon
import com.milu.music.ui.component.OverlayBottomSheet
import com.milu.music.ui.component.overScrollVertical
import com.milu.music.ui.screen.playlist.CodaLiquidGlassSheetCard as Card
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * PEACE-MUSIC MSS/TFLite 人声分离控制面板。
 * 0.5 = 原声；>0.5 去人声留伴奏；<0.5 去伴奏留人声。
 */
@Composable
internal fun VocalSeparationSheet(
    show: Boolean,
    strength: Float,
    onStrengthChange: (Float) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val available by VocalSepManager.availableState
    val deviation = kotlin.math.abs(strength - 0.5f) * 2f
    val percentage = (deviation * 100).toInt()
    val modeLabel = when {
        deviation <= 0.02f -> stringResource(R.string.vocal_sep_original)
        strength > 0.5f -> stringResource(R.string.vocal_sep_accompaniment, percentage)
        else -> stringResource(R.string.vocal_sep_vocals, percentage)
    }
    val presets = listOf(
        stringResource(R.string.vocal_sep_original) to 0.5f,
        stringResource(R.string.vocal_sep_accompaniment_preset) to 1f,
        stringResource(R.string.vocal_sep_vocals_preset) to 0f,
    )
    OverlayBottomSheet(
        show = show,
        modifier = modifier,
        title = stringResource(R.string.vocal_sep_title),
        enableWindowDim = true,
        onDismissRequest = onDismiss,
        progressiveBlur = true,
        codaLiquidGlass = true,
        scrollOffset = { scrollState.value.toFloat() },
    ) { headerPadding ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .overScrollVertical(isEnabled = { scrollState.maxValue > 0 })
                .verticalScroll(scrollState, overscrollEffect = null)
                .padding(headerPadding)
                .padding(bottom = bottomPadding + 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = modeLabel,
                        color = MiuixTheme.colorScheme.onSurface,
                        style = MiuixTheme.textStyles.body1,
                    )
                    if (!available) {
                        Text(
                            text = stringResource(R.string.vocal_sep_unavailable),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.footnote1,
                        )
                    }
                }
                Slider(
                    value = strength,
                    onValueChange = onStrengthChange,
                    valueRange = 0f..1f,
                    steps = 20,
                    enabled = available,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.vocal_sep_vocals_preset),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.footnote1,
                    )
                    Text(
                        text = stringResource(R.string.vocal_sep_original),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.footnote1,
                    )
                    Text(
                        text = stringResource(R.string.vocal_sep_accompaniment_preset),
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        style = MiuixTheme.textStyles.footnote1,
                    )
                }
                Text(
                    text = stringResource(R.string.vocal_sep_subtitle),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.footnote1,
                )
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                presets.forEach { (label, value) ->
                    val isSelected = kotlin.math.abs(strength - value) < 0.02f
                    BasicComponent(
                        title = label,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = available,
                        onClick = {
                            onStrengthChange(value)
                            onDismiss()
                        },
                        endActions = if (isSelected) {
                            {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Ok.toImageVector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    tint = MiuixTheme.colorScheme.primary,
                                )
                            }
                        } else null,
                    )
                }
            }
        }
    }
}
