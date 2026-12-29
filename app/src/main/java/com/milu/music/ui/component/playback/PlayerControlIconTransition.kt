package com.milu.music.ui.component.playback

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.SizeTransform
import com.milu.music.ui.component.animation.iconSwapTransition

/** 09-icon-swap (transitions.dev): 250ms ease-in-out, fade + scale 0.25 on exit. */
internal fun AnimatedContentTransitionScope<*>.playerControlIconTransition(
    reducedMotion: Boolean = false,
) = iconSwapTransition(reducedMotion).using(SizeTransform(clip = false))
