package com.milu.music.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Bundle
import android.text.TextPaint
import android.text.TextUtils
import android.widget.RemoteViews
import androidx.media3.common.Player
import com.milu.music.MainActivity
import com.milu.music.R
import com.milu.music.playback.PlaybackService
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 2x2 home-screen music player widget. The launcher talks to [PlaybackService]
 * through explicit intents; the service pushes state back via [render].
 */
class WuluMusicWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        requestState(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_REFRESH -> render(context, intent)
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.milu.music.widget.ACTION_REFRESH"
        const val ACTION_REQUEST_STATE = "com.milu.music.widget.ACTION_REQUEST_STATE"
        const val ACTION_TOGGLE = "com.milu.music.widget.ACTION_TOGGLE"
        const val ACTION_NEXT = "com.milu.music.widget.ACTION_NEXT"
        const val ACTION_PREVIOUS = "com.milu.music.widget.ACTION_PREVIOUS"

        private const val EXTRA_TITLE = "title"
        private const val EXTRA_PLAYING = "playing"
        private const val EXTRA_ARTWORK = "artwork"

        // Proportional design spec (relative to widget width / height).
        private const val ASPECT = 0.94f
        private const val OUTER_RADIUS_RATIO = 0.207f
        private const val BORDER_RATIO = 0.029f
        private const val SCREEN_BOTTOM_RADIUS_RATIO = 0.045f
        private const val KEY_INNER_RADIUS_RATIO = 0.02f
        private const val KEY_GAP_RATIO = 0.012f
        private const val TITLE_HEIGHT_RATIO = 0.13f
        private const val KEYS_HEIGHT_RATIO = 0.22f
        private const val COVER_SAMPLE_DP = 220

        private const val BORDER_COLOR = 0xFFDCDCD9.toInt()
        private const val SHELL_COLOR = 0xFFECECEA.toInt()
        private const val KEY_FILL = 0xFFF3F3F1.toInt()
        private const val KEY_STROKE = 0xFFC9C9C6.toInt()
        private const val INK = 0xFF454548.toInt()

        fun providerComponent(context: Context): ComponentName =
            ComponentName(context, WuluMusicWidget::class.java)

        fun requestState(context: Context) {
            // Background service starts are restricted on Android 8+; render the idle
            // state immediately and let PlaybackService push live updates while active.
            render(context, Intent(ACTION_REFRESH))
        }

        fun broadcastState(context: Context, player: Player) {
            val metadata = player.mediaMetadata
            val state = Intent(ACTION_REFRESH).apply {
                putExtra(EXTRA_TITLE, metadata.title?.toString().orEmpty())
                putExtra(EXTRA_PLAYING, player.isPlaying)
                metadata.artworkData?.let { putExtra(EXTRA_ARTWORK, it) }
            }
            // Update AppWidgetManager directly: background broadcasts to a
            // non-exported receiver are dropped on newer Android versions.
            render(context, state)
        }

        internal fun render(context: Context, intent: Intent) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = intent.getIntArrayExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
                ?: manager.getAppWidgetIds(providerComponent(context))
            if (ids.isEmpty()) return

            val density = context.resources.displayMetrics.density
            val title = intent.getStringExtra(EXTRA_TITLE).orEmpty()
                .ifBlank { context.getString(R.string.widget_music_label) }
            val playing = intent.getBooleanExtra(EXTRA_PLAYING, false)
            val artworkBytes = intent.getByteArrayExtra(EXTRA_ARTWORK)
            val samplePx = (COVER_SAMPLE_DP * density).toInt().coerceAtLeast(96)
            val cover = artworkBytes?.let { decodeCover(it, samplePx) }
                ?: fallbackCover(context, samplePx)

            for (id in ids) {
                val options = manager.getAppWidgetOptions(id)
                val availW = averageOption(
                    options, AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,
                    AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH,
                ).coerceAtLeast(110f)
                val availH = averageOption(
                    options, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
                    AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT,
                ).coerceAtLeast(110f)
                val widthDp = min(availW, availH * ASPECT)
                val heightDp = widthDp / ASPECT
                val widthPx = (widthDp * density).roundToInt()
                val heightPx = (heightDp * density).roundToInt()

                val surface = drawSurface(
                    context = context,
                    widthPx = widthPx,
                    heightPx = heightPx,
                    density = density,
                    cover = cover,
                    title = title,
                    playing = playing,
                )

                val views = RemoteViews(context.packageName, R.layout.widget_music_2x2)
                views.setImageViewBitmap(R.id.widget_surface, surface)
                views.setOnClickPendingIntent(R.id.widget_root, launchAppPendingIntent(context))
                views.setOnClickPendingIntent(R.id.widget_previous, servicePendingIntent(context, ACTION_PREVIOUS, 1))
                views.setOnClickPendingIntent(R.id.widget_play, servicePendingIntent(context, ACTION_TOGGLE, 2))
                views.setOnClickPendingIntent(R.id.widget_next, servicePendingIntent(context, ACTION_NEXT, 3))

                manager.updateAppWidget(id, views)
            }
        }

        private fun drawSurface(
            context: Context,
            widthPx: Int,
            heightPx: Int,
            density: Float,
            cover: Bitmap,
            title: String,
            playing: Boolean,
        ): Bitmap {
            val outerR = OUTER_RADIUS_RATIO * widthPx
            val border = BORDER_RATIO * widthPx
            val innerR = outerR - border
            val screenBottomR = SCREEN_BOTTOM_RADIUS_RATIO * widthPx
            val keySmallR = KEY_INNER_RADIUS_RATIO * widthPx
            val keyGap = KEY_GAP_RATIO * widthPx
            val titleH = TITLE_HEIGHT_RATIO * heightPx
            val keysH = KEYS_HEIGHT_RATIO * heightPx
            val screenH = heightPx - 2f * border - titleH - keysH
            val keysTop = border + screenH + titleH
            val keysLeft = border
            val keysWidth = widthPx - 2f * border
            val keyW = (keysWidth - 2f * keyGap) / 3f

            val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val outerPath = roundCorners(
                0f, 0f, widthPx.toFloat(), heightPx.toFloat(),
                outerR, outerR, outerR, outerR,
            )
            canvas.save()
            canvas.clipPath(outerPath)

            // Outer border and concentric shell.
            canvas.drawPath(outerPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BORDER_COLOR })
            canvas.drawPath(
                roundCorners(
                    border, border, widthPx - border, heightPx - border,
                    innerR, innerR, innerR, innerR,
                ),
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SHELL_COLOR },
            )

            // Artwork screen: top corners concentric with the shell, bottom corners 4.5%.
            val screenLeft = border
            val screenTop = border
            val screenRight = widthPx - border
            val screenBottom = border + screenH
            val screenPath = roundCorners(
                screenLeft, screenTop, screenRight, screenBottom,
                innerR, innerR, screenBottomR, screenBottomR,
            )
            val scale = maxOf(
                (screenRight - screenLeft) / cover.width.toFloat(),
                (screenBottom - screenTop) / cover.height.toFloat(),
            )
            val shader = BitmapShader(cover, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            shader.setLocalMatrix(Matrix().apply {
                setScale(scale, scale)
                postTranslate(
                    screenLeft + ((screenRight - screenLeft) - cover.width * scale) / 2f,
                    screenTop + ((screenBottom - screenTop) - cover.height * scale) / 2f,
                )
            })
            canvas.drawPath(screenPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader })

            // Song title, left aligned between the artwork and the three keys.
            val titlePadding = 0.03f * widthPx
            val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK
                textSize = titleH * 0.46f
                textAlign = Paint.Align.LEFT
                isFakeBoldText = true
            }
            val availableTextWidth = keysWidth - titlePadding * 2f
            val fitted = TextUtils.ellipsize(title, textPaint, availableTextWidth, TextUtils.TruncateAt.END)
            val baseline = border + screenH + titleH / 2f -
                (textPaint.fontMetrics.ascent + textPaint.fontMetrics.descent) / 2f
            canvas.drawText(
                fitted.toString(),
                border + titlePadding,
                baseline,
                textPaint,
            )

            // Three physical keys; outer bottom corners concentric with the shell.
            val keyTop = keysTop
            val keyBottom = heightPx - border
            val cornerSpecs = arrayOf(
                floatArrayOf(keySmallR, keySmallR, keySmallR, innerR),
                floatArrayOf(keySmallR, keySmallR, keySmallR, keySmallR),
                floatArrayOf(keySmallR, keySmallR, innerR, keySmallR),
            )
            val icons = intArrayOf(
                R.drawable.ic_widget_prev_dark,
                if (playing) R.drawable.ic_widget_pause_dark else R.drawable.ic_widget_play_dark,
                R.drawable.ic_widget_next_dark,
            )
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = KEY_FILL }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = KEY_STROKE
                style = Paint.Style.STROKE
                strokeWidth = density.coerceAtLeast(1f)
            }
            for (i in 0..2) {
                val left = keysLeft + i * (keyW + keyGap)
                val right = left + keyW
                val c = cornerSpecs[i]
                val path = roundCorners(left, keyTop, right, keyBottom, c[0], c[1], c[2], c[3])
                canvas.drawPath(path, fillPaint)
                canvas.drawPath(path, strokePaint)
                val icon = runCatching { context.resources.getDrawable(icons[i], null) }.getOrNull()
                if (icon != null) {
                    val iconSize = (keysH * 0.44f).roundToInt()
                    val cx = ((left + right) / 2f).roundToInt()
                    val cy = ((keyTop + keyBottom) / 2f).roundToInt()
                    icon.setBounds(cx - iconSize / 2, cy - iconSize / 2, cx + iconSize / 2, cy + iconSize / 2)
                    icon.draw(canvas)
                }
            }
            canvas.restore()
            return bitmap
        }

        private fun roundCorners(
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            tl: Float,
            tr: Float,
            br: Float,
            bl: Float,
        ): Path = Path().apply {
            addRoundRect(
                RectF(left, top, right, bottom),
                floatArrayOf(tl, tl, tr, tr, br, br, bl, bl),
                Path.Direction.CW,
            )
        }

        private fun averageOption(options: Bundle, minKey: String, maxKey: String): Float {
            val min = options.getInt(minKey, 0)
            val max = options.getInt(maxKey, min)
            return (min + max) / 2f
        }

        private fun launchAppPendingIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            return PendingIntent.getActivity(
                context,
                4,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun servicePendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, PlaybackService::class.java).setAction(action)
            return PendingIntent.getService(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun fallbackCover(context: Context, targetPx: Int): Bitmap {
            val avatar = BitmapFactory.decodeResource(context.resources, R.drawable.ic_default_avatar)
                ?: return Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888).apply {
                    eraseColor(0xFFC7CDD8.toInt())
                }
            val scale = targetPx.toFloat() / maxOf(avatar.width, avatar.height)
            return Bitmap.createScaledBitmap(
                avatar,
                (avatar.width * scale).toInt().coerceAtLeast(1),
                (avatar.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        }

        private fun decodeCover(bytes: ByteArray, targetPx: Int): Bitmap? {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= targetPx) {
                sample *= 2
            }
            return BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply { inSampleSize = sample },
            )
        }
    }
}
