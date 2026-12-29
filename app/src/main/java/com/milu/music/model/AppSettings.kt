package com.milu.music.model

import com.milu.music.data.playlist.PlaylistSortConfig

/** Selects which auxiliary translation language is shown beside lyrics. */
enum class LyricsTranslationLanguage {
    AUTO,
    CHINESE,
    ENGLISH,
    ALL,
}

/** Controls whether the app follows the system appearance or forces a light/dark theme. */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

internal fun effectiveThemeMode(themeMode: ThemeMode, systemDark: Boolean): ThemeMode =
    if (themeMode == ThemeMode.SYSTEM) {
        if (systemDark) ThemeMode.DARK else ThemeMode.LIGHT
    } else {
        themeMode
    }

/** Selects the seed used when dynamic colors are enabled. */
enum class DynamicColorSource {
    DESKTOP,
    PLAYBACK_ARTWORK,
}

/** Selects the artwork-derived background rendered behind the full player. */
enum class PlaybackBackgroundStyle {
    BLURRED_ARTWORK,
    DYNAMIC_FLOW,
}

/** AliveSmusic-style playback weather overlay. */
enum class PlayerWeatherMode {
    NONE,
    SNOW,
    RAIN,
}

/** Selects the clip shape used for playback artwork. */
enum class CoverShape {
    DEFAULT,
    ROUNDED_RECT,
    CIRCLE,
    IMMERSIVE,
    IOS,
}

/** Selects the dynamic-flow appearance independently of the app theme. */
enum class DynamicFlowStyle {
    SYSTEM,
    LIGHT,
    DARK,
    ADAPTIVE,
    ;

    fun isDark(
        systemDark: Boolean,
        appDark: Boolean = systemDark,
        artworkDark: Boolean? = null,
    ): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
        ADAPTIVE -> artworkDark ?: appDark
    }
}

fun usesDarkPlaybackBackground(
    backgroundStyle: PlaybackBackgroundStyle,
    dynamicFlowDark: Boolean,
    appDark: Boolean,
    hasItem: Boolean,
): Boolean = when {
    backgroundStyle == PlaybackBackgroundStyle.DYNAMIC_FLOW -> dynamicFlowDark
    hasItem -> true
    else -> appDark
}

/**
 * Selects the navigation bar presentation.
 *
 * [LIQUID_GLASS] is persisted like the other values; runtime support is gated by the UI layer.
 */
enum class BottomBarStyle {
    NORMAL,
    FLOATING,
    LIQUID_GLASS,
    GLASS;

    val supportsSmallPlayerBar: Boolean
        get() = this != GLASS
}

enum class BottomBarLabelMode {
    ICON_ONLY,
    TEXT_ONLY,
    ICON_AND_TEXT,
}

internal fun availableBottomBarStyle(style: BottomBarStyle, glassSupported: Boolean): BottomBarStyle =
    if (style == BottomBarStyle.LIQUID_GLASS && !glassSupported) BottomBarStyle.NORMAL else style

/** Maps previous theme and navigation choices to the unified Glass presentation. */
internal fun resolveStoredNavigationStyle(
    stored: String?,
    legacyStyle: String?,
    floating: Boolean?,
): BottomBarStyle = when (stored) {
    "LIQUID_GLASS" -> BottomBarStyle.LIQUID_GLASS
    "GLASS", "OS4" -> BottomBarStyle.GLASS
    "NORMAL", "OS3_FLOATING" -> BottomBarStyle.NORMAL
    else -> when {
        legacyStyle == null && floating == null && stored != "FLOATING" -> BottomBarStyle.GLASS
        floating ?: (legacyStyle != null && legacyStyle != "NORMAL") -> BottomBarStyle.LIQUID_GLASS
        else -> BottomBarStyle.NORMAL
    }
}

/** Selects the Miuix navigation host transition preset. */
enum class NavigationTransitionStyle {
    MIUIX,
    AOSP,
}

/** Selects whether embedded or sidecar lyrics are attempted first. */
enum class LyricsSourcePriority {
    EMBEDDED,
    SIDECAR,
}

/** Selects the preferred parsed lyric format within each source. */
enum class LyricsFormatPriority(val format: LyricsFormat) {
    LRC(LyricsFormat.LRC),
    TTML(LyricsFormat.TTML),
}

enum class LyricAnimationMode {
    CURRENT_LINE,
    EXTEND_TO_ALL,
    ALWAYS,
    NEVER,
    ;

    fun usesWordAnimation(lineHasTimedWords: Boolean, documentHasTimedWords: Boolean): Boolean =
        when (this) {
            CURRENT_LINE -> lineHasTimedWords
            EXTEND_TO_ALL -> documentHasTimedWords
            ALWAYS -> true
            NEVER -> false
        }
}

fun resolveLyricAnimationMode(storedValue: String?, legacyForceWordByWord: Boolean?): LyricAnimationMode =
    if (storedValue != null) {
        LyricAnimationMode.entries.firstOrNull { it.name == storedValue }
            ?: LyricAnimationMode.CURRENT_LINE
    } else if (legacyForceWordByWord == true) {
        LyricAnimationMode.ALWAYS
    } else {
        LyricAnimationMode.CURRENT_LINE
    }

val PLAYBACK_SPEED_VALUES = (5..60).map { it * 5 / 100f }

fun normalizePlaybackSpeed(speed: Float): Float =
    speed.takeIf(PLAYBACK_SPEED_VALUES::contains) ?: 1f

const val DEFAULT_CUSTOM_BACKGROUND_BLUR_PERCENT = 0
const val DEFAULT_CUSTOM_BACKGROUND_CARD_BLUR_PERCENT = 50
const val DEFAULT_CUSTOM_BACKGROUND_CARD_OPACITY_PERCENT = 80
const val MIN_CUSTOM_BACKGROUND_CARD_OPACITY_PERCENT = 10
const val MAX_CUSTOM_BACKGROUND_CARD_OPACITY_PERCENT = 80
const val MAX_CUSTOM_BACKGROUND_DIM_PERCENT = 90

fun normalizeCustomBackgroundBlurPercent(percent: Int): Int = percent.coerceIn(0, 100)

internal fun resolveCustomBackgroundBlurPercent(storedPercent: Int?, legacyEnabled: Boolean?): Int =
    when (legacyEnabled) {
        false -> 0
        true -> normalizeCustomBackgroundBlurPercent(storedPercent ?: 50)
        null -> normalizeCustomBackgroundBlurPercent(storedPercent ?: DEFAULT_CUSTOM_BACKGROUND_BLUR_PERCENT)
    }

fun normalizeCustomBackgroundDimPercent(percent: Int): Int = percent.coerceIn(0, MAX_CUSTOM_BACKGROUND_DIM_PERCENT)

fun normalizeCustomBackgroundCardBlurPercent(percent: Int): Int = percent.coerceIn(0, 100)

fun normalizeCustomBackgroundCardOpacityPercent(percent: Int): Int =
    percent.coerceIn(MIN_CUSTOM_BACKGROUND_CARD_OPACITY_PERCENT, MAX_CUSTOM_BACKGROUND_CARD_OPACITY_PERCENT)

enum class TrackTransitionMode { DEFAULT, CROSSFADE, SMART }

data class TrackTransitionSettings(
    val mode: TrackTransitionMode = TrackTransitionMode.DEFAULT,
    val crossfadeSeconds: Int = 4,
    val smartTransitionOnRepeatOne: Boolean = true,
)

enum class TransientAudioFocusBehavior {
    KEEP_VOLUME,
    DUCK,
    PAUSE,
}

internal const val DEFAULT_REPLAY_GAIN_ENABLED = true

/** User-controlled preferences stored by the settings repository. */
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = false,
    val dynamicColorSource: DynamicColorSource = DynamicColorSource.PLAYBACK_ARTWORK,
    val customBackgroundId: String? = null,
    val customBackgroundEnabled: Boolean = true,
    val customBackgroundBlurPercent: Int = DEFAULT_CUSTOM_BACKGROUND_BLUR_PERCENT,
    val customBackgroundDimPercent: Int = 0,
    val customBackgroundCardBlurPercent: Int = DEFAULT_CUSTOM_BACKGROUND_CARD_BLUR_PERCENT,
    val customBackgroundCardOpacityPercent: Int = DEFAULT_CUSTOM_BACKGROUND_CARD_OPACITY_PERCENT,
    val playbackBackgroundStyle: PlaybackBackgroundStyle =
        PlaybackBackgroundStyle.DYNAMIC_FLOW,
    val dynamicFlowStyle: DynamicFlowStyle = DynamicFlowStyle.DARK,
    val showSongListArtwork: Boolean = true,
    val coverShape: CoverShape = CoverShape.DEFAULT,
    val artworkFlipAnimation: Boolean = true,
    val showSongListFileName: Boolean = false,
    val showSongListDuration: Boolean = true,
    val showListeningDuration: Boolean = false,
    val playbackSpeed: Float = 1f,
    val highPrecisionOutput: Boolean = true,
    val sleepTimerSeconds: Int = 600,
    val autoExtendSleepTimer: Boolean = false,
    val playbackPauseFade: Boolean = true,
    val trackTransition: TrackTransitionSettings = TrackTransitionSettings(),
    val audioFocusEnabled: Boolean = true,
    val transientAudioFocusBehavior: TransientAudioFocusBehavior = TransientAudioFocusBehavior.DUCK,
    val equalizerGains: List<Float> = List(10) { 0f },
    val replayGainEnabled: Boolean = DEFAULT_REPLAY_GAIN_ENABLED,
    /** 双极性人声分离强度 0..1：0.5=原声，>0.5=去人声留伴奏，<0.5=去伴奏留人声。 */
    val vocalMixStrength: Float = 0.5f,
    val playerWeatherMode: PlayerWeatherMode = PlayerWeatherMode.NONE,
    val autoPlayOnStart: Boolean = false,
    val terminateOnTaskRemoved: Boolean = false,
    val showNotificationPlaybackModeButton: Boolean = true,
    val showNotificationCloseButton: Boolean = true,
    val lyricFontScale: Float = 1f,
    val lyricFontWeight: Int = 400,
    val lyricAnimationMode: LyricAnimationMode = LyricAnimationMode.CURRENT_LINE,
    val lyricBlurEnabled: Boolean = false,
    val lyricAdvanceEnabled: Boolean = false,
    val centerLyrics: Boolean = false,
    val leftAlignPlayerTitle: Boolean = false,
    val hideControlsOnLyrics: Boolean = false,
    val showLyricsTranslation: Boolean = true,
    val autoLyricsReading: Boolean = true,
    val showLyricsRomanization: Boolean = true,
    val lyricsTranslationLanguage: LyricsTranslationLanguage = LyricsTranslationLanguage.AUTO,
    val showMiniPlayerLyrics: Boolean = true,
    val showArtworkLyrics: Boolean = false,
    val showDesktopLyrics: Boolean = false,
    val desktopLyricsLocked: Boolean = false,
    val desktopLyricsBackground: Boolean = true,
    val desktopLyricsShowTranslation: Boolean = true,
    val desktopLyricsTextArgb: Int = -1,
    val desktopLyricsTextSizeSp: Int = 18,
    val desktopLyricsTopOffsetDp: Int? = null,
    val audioCacheLimitMb: Int = com.milu.music.cloud.DEFAULT_AUDIO_CACHE_LIMIT_MB,
    val asmrSpaceEnabled: Boolean = false,
    val asmrSubtitleOnly: Boolean = false,
    val autoCheckUpdate: Boolean = true,
    val showMusicTagEditor: Boolean = true,
    val showLyricoEditor: Boolean = true,
    val showLunaBeatEditor: Boolean = true,
    val showSaltAudioEditor: Boolean = true,
    val showSaltAudioAnalyzer: Boolean = true,
    val lyricsSourcePriority: LyricsSourcePriority = LyricsSourcePriority.EMBEDDED,
    val lyricsFormatPriority: LyricsFormatPriority =
        LyricsFormatPriority.LRC,
    val blurEnabled: Boolean = true,
    val smallPlayerBar: Boolean = false,
    val immersiveMode: Boolean = false,
    val hideStatusBar: Boolean = false,
    val navigationRailExpanded: Boolean = true,
    val predictiveBackEnabled: Boolean = true,
    val navigationTransitionStyle: NavigationTransitionStyle =
        NavigationTransitionStyle.MIUIX,
    val hapticFeedbackEnabled: Boolean = false,
    val hiddenTrackUris: Set<String> = emptySet(),
    val playlistSortConfigs: Map<String, PlaylistSortConfig> = emptyMap(),
    val selectedBottomBarStyle: BottomBarStyle? = null,
    val bottomBarLabelMode: BottomBarLabelMode = BottomBarLabelMode.ICON_AND_TEXT,
    val homeCardOrder: List<String> = HomeCards.DEFAULT_ORDER,
    val homeCardHidden: Set<String> = emptySet(),
) {
    /** Backwards-compatible derived flag; only the circular shape crops playback artwork. */
    val circularArtwork: Boolean
        get() = coverShape == CoverShape.CIRCLE

    val statusBarHidden: Boolean
        get() = immersiveMode || hideStatusBar

    val effectiveSmallPlayerBar: Boolean
        get() = smallPlayerBar && bottomBarStyle.supportsSmallPlayerBar

    val bottomBarStyle: BottomBarStyle
        get() = selectedBottomBarStyle ?: BottomBarStyle.GLASS
}

/** Stable identifiers for customizable home cards. */
object HomeCards {
    const val HERO_DAILY = "hero_daily"
    const val HERO_ROAM = "hero_roam"
    const val DRAGON_BALL = "dragon_ball"
    const val STYLES = "styles"
    const val PLAYLISTS = "playlists"
    const val SONGS = "songs"
    const val CHARTS = "charts"
    const val RADIO = "radio"
    const val PODCASTS = "podcasts"

    val DEFAULT_ORDER = listOf(
        HERO_DAILY, HERO_ROAM, DRAGON_BALL, STYLES, PLAYLISTS, SONGS, CHARTS, RADIO, PODCASTS,
    )

    val TITLES = mapOf(
        HERO_DAILY to "每日推荐",
        HERO_ROAM to "私人漫游",
        DRAGON_BALL to "快捷入口",
        STYLES to "风格标签",
        PLAYLISTS to "推荐歌单",
        SONGS to "推荐歌曲",
        CHARTS to "排行榜",
        RADIO to "歌曲电台",
        PODCASTS to "热门播客",
    )

    fun resolveOrder(stored: String?): List<String> {
        if (stored.isNullOrBlank()) return DEFAULT_ORDER
        val parsed = stored.split(',').map { it.trim() }.filter { it in TITLES }
        return (parsed + DEFAULT_ORDER.filter { it !in parsed }).distinct()
    }
}
