package dev.patrickgold.florisboard.dictate.arianne

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import dev.patrickgold.florisboard.R
import kotlin.math.PI
import kotlin.math.sin

/**
 * Draws the real generated artwork for each of the 11 Arianne pill themes, clipped to a circle.
 * Recording keeps the pulsing halo, ripple rings and breathing scale.
 */
object ArianneEmblemCanvas {
    private val cache = HashMap<String, Bitmap>()

    private fun resId(theme: AriannePillTheme): Int = when (theme) {
        AriannePillTheme.VALENTINO_CRIMSON -> R.drawable.arianne_theme_valentino_crimson
        AriannePillTheme.CAT_EYE_MILANO -> R.drawable.arianne_theme_cat_eye_milano
        AriannePillTheme.PERLA_OCCHIALI -> R.drawable.arianne_theme_perla_occhiali
        AriannePillTheme.ROSSA_64 -> R.drawable.arianne_theme_rossa_64
        AriannePillTheme.FIOCCO_SETA -> R.drawable.arianne_theme_fiocco_seta
        AriannePillTheme.PROFILO_ONDA -> R.drawable.arianne_theme_profilo_onda
        AriannePillTheme.DOLCE_VITA -> R.drawable.arianne_theme_dolce_vita
        AriannePillTheme.TOKYO_MUNARI -> R.drawable.arianne_theme_tokyo_munari
        AriannePillTheme.SGUARDO_PENNINO -> R.drawable.arianne_theme_sguardo_pennino
        AriannePillTheme.NOTTE_ORO -> R.drawable.arianne_theme_notte_oro
        AriannePillTheme.OLIVETTI_72 -> R.drawable.arianne_theme_olivetti_72
    }

    private fun bitmap(context: Context, theme: AriannePillTheme): Bitmap? {
        cache[theme.id]?.let { if (!it.isRecycled) return it }
        val decoded = BitmapFactory.decodeResource(context.resources, resId(theme)) ?: return null
        cache[theme.id] = decoded
        return decoded
    }

    fun draw(
        canvas: Canvas,
        theme: AriannePillTheme,
        width: Float,
        height: Float,
        recording: Boolean = false,
        pulse: Float = 0f,
        phase: Float = 0f,
        context: Context? = null,
    ) {
        val size = minOf(width, height)
        if (size <= 0f) return
        val cx = width / 2f
        val cy = height / 2f
        val s = size / 100f

        if (recording) {
            val energy = pulse.coerceIn(0f, 1f)
            val accentRgb = theme.accent.toInt() and 0x00FFFFFF
            val auraAlpha = (65 + (energy * 95f).toInt()).coerceIn(50, 165)
            val auraRadius = size * (0.48f + energy * 0.06f)
            val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, auraRadius.coerceAtLeast(1f),
                    intArrayOf((auraAlpha shl 24) or accentRgb, ((auraAlpha / 3) shl 24) or accentRgb, 0x00000000),
                    floatArrayOf(0f, 0.58f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawCircle(cx, cy, auraRadius, auraPaint)

            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (1.6f + energy * 1.4f) * s
            }
            for (ringIdx in 0..2) {
                val p = (phase + ringIdx / 3f) % 1f
                val r = size * (0.28f + p * (0.20f + energy * 0.05f))
                val a = ((1f - p) * (120f + energy * 110f)).toInt().coerceIn(0, 230)
                ringPaint.color = (a shl 24) or accentRgb
                canvas.drawCircle(cx, cy, r, ringPaint)
            }
        }

        canvas.save()
        if (recording) {
            val breath = 1f + 0.045f * sin(phase * 2f * PI.toFloat()) + 0.085f * pulse.coerceIn(0f, 1f)
            canvas.scale(breath, breath, cx, cy)
        }

        val bmp = context?.let { bitmap(it, theme) }
        if (bmp != null) {
            val radius = size * 0.46f
            val clip = Path().apply { addCircle(cx, cy, radius, Path.Direction.CW) }
            canvas.save()
            canvas.clipPath(clip)
            val dst = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(bmp, null, dst, paint)
            canvas.restore()
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = size * 0.025f
                color = theme.pillBorder.toInt()
            }
            canvas.drawCircle(cx, cy, radius, border)
        }
        canvas.restore()
    }
}
