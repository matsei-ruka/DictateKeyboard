package dev.patrickgold.florisboard.dictate.arianne

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.sin
import android.graphics.Typeface

/**
 * Draws the 11 signature Arianne geometric emblems on any Android Canvas (used both by the
 * live floating pill in DictateBubbleController and by Compose previews in PillThemesScreen
 * and OnboardingScreen). Zero generic microphone icons.
 */
object ArianneEmblemCanvas {

    fun draw(
        canvas: Canvas,
        theme: AriannePillTheme,
        width: Float,
        height: Float,
        recording: Boolean = false,
        pulse: Float = 0f,
        phase: Float = 0f,
    ) {
        val size = minOf(width, height)
        if (size <= 0f) return
        val cx = width / 2f
        val cy = height / 2f
        val s = size / 100f

        val fillPrimary = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = theme.emblemPrimary.toInt()
        }
        val fillAccent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = theme.emblemAccent.toInt()
        }
        val fillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = theme.pillBg.toInt()
        }
        val strokePrimary = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = theme.emblemPrimary.toInt()
            strokeWidth = 3.2f * s
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val strokeAccent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = theme.emblemAccent.toInt()
            strokeWidth = 3.2f * s
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        // Live pulsing radial halo + 3 staggered concentric ripple rings while recording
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
        canvas.translate(cx - 50f * s, cy - 50f * s)

        when (theme) {
            AriannePillTheme.VALENTINO_CRIMSON -> {
                // C03 — Chignon Geometrico: Valentino Crimson circular bun + jet-black side-profile
                canvas.drawCircle(30f * s, 42f * s, 14.5f * s, fillAccent)
                // Paper-white hairpin arc separating bun and crown
                val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = theme.pillBg.toInt()
                    strokeWidth = 2.6f * s
                    strokeCap = Paint.Cap.ROUND
                }
                val pinPath = Path().apply {
                    moveTo(35f * s, 30f * s)
                    quadTo(39f * s, 42f * s, 35f * s, 54f * s)
                }
                canvas.drawPath(pinPath, pinPaint)

                // Minimalist Munari side profile facing right
                val profile = Path().apply {
                    moveTo(50f * s, 20f * s)
                    cubicTo(64f * s, 20f * s, 74f * s, 28f * s, 76f * s, 40f * s)
                    lineTo(77f * s, 45f * s)
                    lineTo(83f * s, 55f * s)
                    lineTo(77.5f * s, 57.5f * s)
                    lineTo(78.5f * s, 62f * s)
                    lineTo(76f * s, 64f * s)
                    cubicTo(76.5f * s, 68f * s, 73f * s, 71f * s, 66f * s, 72.5f * s)
                    lineTo(63f * s, 74.5f * s)
                    lineTo(63f * s, 85f * s)
                    lineTo(42f * s, 85f * s)
                    lineTo(42f * s, 66f * s)
                    cubicTo(36f * s, 61f * s, 34f * s, 52f * s, 35f * s, 43f * s)
                    cubicTo(36f * s, 30f * s, 41f * s, 20f * s, 50f * s, 20f * s)
                    close()
                }
                canvas.drawPath(profile, fillPrimary)

                // Serene almond eye arc in warm paper-white
                val eye = Path().apply {
                    moveTo(62f * s, 46.5f * s)
                    quadTo(67.5f * s, 43.5f * s, 72f * s, 47f * s)
                }
                canvas.drawPath(eye, pinPaint)

                // Crimson lip touch
                canvas.drawCircle(76.5f * s, 62.5f * s, 2.2f * s, fillAccent)
            }

            AriannePillTheme.CAT_EYE_MILANO -> {
                // M01 — Cobalt cat-eye spectacles + coral lip accent
                val leftLens = Path().apply {
                    moveTo(14f * s, 42f * s)
                    lineTo(44f * s, 45f * s)
                    cubicTo(45f * s, 58f * s, 36f * s, 63f * s, 26f * s, 62f * s)
                    cubicTo(17f * s, 61f * s, 13f * s, 52f * s, 14f * s, 42f * s)
                    close()
                }
                val rightLens = Path().apply {
                    moveTo(86f * s, 42f * s)
                    lineTo(56f * s, 45f * s)
                    cubicTo(55f * s, 58f * s, 64f * s, 63f * s, 74f * s, 62f * s)
                    cubicTo(83f * s, 61f * s, 87f * s, 52f * s, 86f * s, 42f * s)
                    close()
                }
                canvas.drawPath(leftLens, fillPrimary)
                canvas.drawPath(rightLens, fillPrimary)
                strokePrimary.strokeWidth = 4.2f * s
                canvas.drawLine(43f * s, 47f * s, 57f * s, 47f * s, strokePrimary)
                // Inner glint
                canvas.drawCircle(29f * s, 51f * s, 4.5f * s, fillBg)
                canvas.drawCircle(71f * s, 51f * s, 4.5f * s, fillBg)
                // Coral lip accent
                canvas.drawOval(RectF(41f * s, 72f * s, 59f * s, 80f * s), fillAccent)
            }

            AriannePillTheme.PERLA_OCCHIALI -> {
                // M03 — Champagne-gold round spectacles on midnight navy + pearl dot
                strokePrimary.strokeWidth = 4.5f * s
                canvas.drawCircle(31f * s, 50f * s, 17f * s, strokePrimary)
                canvas.drawCircle(69f * s, 50f * s, 17f * s, strokePrimary)
                canvas.drawLine(48f * s, 49f * s, 52f * s, 49f * s, strokePrimary)
                // Pearl highlights
                canvas.drawCircle(26f * s, 45f * s, 3.5f * s, fillAccent)
                canvas.drawCircle(64f * s, 45f * s, 3.5f * s, fillAccent)
                canvas.drawCircle(50f * s, 76f * s, 4.2f * s, fillAccent)
            }

            AriannePillTheme.ROSSA_64 -> {
                // M04 — Asymmetrical ink-black bob + crimson wave-lips
                val bob = Path().apply {
                    moveTo(22f * s, 72f * s)
                    cubicTo(16f * s, 42f * s, 26f * s, 18f * s, 52f * s, 18f * s)
                    cubicTo(76f * s, 18f * s, 84f * s, 36f * s, 78f * s, 56f * s)
                    lineTo(66f * s, 48f * s)
                    cubicTo(65f * s, 34f * s, 44f * s, 32f * s, 35f * s, 48f * s)
                    lineTo(35f * s, 72f * s)
                    close()
                }
                canvas.drawPath(bob, fillPrimary)
                // Crimson wave-lips
                strokeAccent.strokeWidth = 5.5f * s
                val lips = Path().apply {
                    moveTo(38f * s, 73f * s)
                    cubicTo(45f * s, 66f * s, 55f * s, 80f * s, 66f * s, 72f * s)
                }
                canvas.drawPath(lips, strokeAccent)
            }

            AriannePillTheme.FIOCCO_SETA -> {
                // M05 — Charcoal almond eyes + rose silk scarf-bow
                strokePrimary.strokeWidth = 4.2f * s
                val eyeL = Path().apply {
                    moveTo(20f * s, 42f * s)
                    quadTo(33f * s, 31f * s, 44f * s, 42f * s)
                }
                val eyeR = Path().apply {
                    moveTo(56f * s, 42f * s)
                    quadTo(67f * s, 31f * s, 80f * s, 42f * s)
                }
                canvas.drawPath(eyeL, strokePrimary)
                canvas.drawPath(eyeR, strokePrimary)
                // Geometric silk bow
                val bowL = Path().apply {
                    moveTo(50f * s, 68f * s)
                    lineTo(24f * s, 56f * s)
                    lineTo(24f * s, 80f * s)
                    close()
                }
                val bowR = Path().apply {
                    moveTo(50f * s, 68f * s)
                    lineTo(76f * s, 56f * s)
                    lineTo(76f * s, 80f * s)
                    close()
                }
                canvas.drawPath(bowL, fillAccent)
                canvas.drawPath(bowR, fillAccent)
                canvas.drawCircle(50f * s, 68f * s, 6f * s, fillPrimary)
            }

            AriannePillTheme.PROFILO_ONDA -> {
                // M06 — One-line olive-charcoal side profile + three ochre speech dots
                strokePrimary.strokeWidth = 4.6f * s
                val line = Path().apply {
                    moveTo(32f * s, 20f * s)
                    cubicTo(52f * s, 20f * s, 56f * s, 34f * s, 56f * s, 44f * s)
                    lineTo(64f * s, 54f * s)
                    lineTo(54f * s, 58f * s)
                    cubicTo(58f * s, 66f * s, 52f * s, 72f * s, 44f * s, 74f * s)
                    lineTo(44f * s, 84f * s)
                }
                canvas.drawPath(line, strokePrimary)
                // Three ascending ochre speech dots
                canvas.drawCircle(68f * s, 64f * s, 4.2f * s, fillAccent)
                canvas.drawCircle(76f * s, 56f * s, 5.2f * s, fillAccent)
                canvas.drawCircle(83f * s, 46f * s, 6.2f * s, fillAccent)
            }

            AriannePillTheme.DOLCE_VITA -> {
                // M07 — Deep plum oversized oval sunglasses frames
                canvas.drawOval(RectF(12f * s, 30f * s, 48f * s, 70f * s), fillPrimary)
                canvas.drawOval(RectF(52f * s, 30f * s, 88f * s, 70f * s), fillPrimary)
                strokePrimary.strokeWidth = 5f * s
                canvas.drawLine(45f * s, 48f * s, 55f * s, 48f * s, strokePrimary)
                // Warm ochre highlight arcs
                strokeAccent.strokeWidth = 3.2f * s
                canvas.drawArc(RectF(19f * s, 37f * s, 41f * s, 63f * s), 205f, 70f, false, strokeAccent)
                canvas.drawArc(RectF(59f * s, 37f * s, 81f * s, 63f * s), 205f, 70f, false, strokeAccent)
            }

            AriannePillTheme.TOKYO_MUNARI -> {
                // M08 — Risograph ink fringe arc + minimalist eyes + vermilion lip dot
                val fringe = Path().apply {
                    moveTo(16f * s, 46f * s)
                    cubicTo(18f * s, 18f * s, 82f * s, 18f * s, 84f * s, 46f * s)
                    quadTo(50f * s, 38f * s, 16f * s, 46f * s)
                    close()
                }
                canvas.drawPath(fringe, fillPrimary)
                canvas.drawCircle(35f * s, 56f * s, 4.2f * s, fillPrimary)
                canvas.drawCircle(65f * s, 56f * s, 4.2f * s, fillPrimary)
                canvas.drawCircle(50f * s, 75f * s, 7.5f * s, fillAccent)
            }

            AriannePillTheme.SGUARDO_PENNINO -> {
                // M09 — Warm peach eyes floating cleanly above a fountain-pen nib
                strokePrimary.strokeWidth = 4.2f * s
                val eL = Path().apply {
                    moveTo(20f * s, 34f * s)
                    quadTo(33f * s, 24f * s, 44f * s, 34f * s)
                }
                val eR = Path().apply {
                    moveTo(56f * s, 34f * s)
                    quadTo(67f * s, 24f * s, 80f * s, 34f * s)
                }
                canvas.drawPath(eL, strokePrimary)
                canvas.drawPath(eR, strokePrimary)
                // Sleek nib silhouette
                val nib = Path().apply {
                    moveTo(50f * s, 86f * s)
                    lineTo(34f * s, 56f * s)
                    lineTo(42f * s, 44f * s)
                    lineTo(58f * s, 44f * s)
                    lineTo(66f * s, 56f * s)
                    close()
                }
                canvas.drawPath(nib, fillPrimary)
                canvas.drawCircle(50f * s, 60f * s, 3.8f * s, fillBg)
                val slit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = theme.pillBg.toInt()
                    strokeWidth = 2.4f * s
                }
                canvas.drawLine(50f * s, 63f * s, 50f * s, 85f * s, slit)
            }

            AriannePillTheme.NOTTE_ORO -> {
                // M10 — Fine brushed-gold cat-eye & bob linework on matte obsidian
                strokePrimary.strokeWidth = 3.4f * s
                val bobArc = Path().apply {
                    moveTo(20f * s, 72f * s)
                    cubicTo(16f * s, 24f * s, 84f * s, 24f * s, 80f * s, 72f * s)
                }
                canvas.drawPath(bobArc, strokePrimary)
                val catL = Path().apply {
                    moveTo(24f * s, 46f * s)
                    lineTo(45f * s, 49f * s)
                    quadTo(35f * s, 60f * s, 24f * s, 46f * s)
                }
                val catR = Path().apply {
                    moveTo(76f * s, 46f * s)
                    lineTo(55f * s, 49f * s)
                    quadTo(65f * s, 60f * s, 76f * s, 46f * s)
                }
                canvas.drawPath(catL, strokePrimary)
                canvas.drawPath(catR, strokePrimary)
                canvas.drawLine(45f * s, 49f * s, 55f * s, 49f * s, strokePrimary)
                canvas.drawCircle(50f * s, 71f * s, 3.5f * s, fillAccent)
            }

            AriannePillTheme.OLIVETTI_72 -> {
                // O72 — Recessed Valentine-red square mechanical record keycap embossed with 'a'
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = 0xFF8C141B.toInt()
                }
                val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    color = theme.emblemPrimary.toInt()
                }
                val bevelHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = 0x55FFFFFF
                    strokeWidth = 2.6f * s
                }
                // 3D base keycap skirt
                canvas.drawRoundRect(RectF(14f * s, 18f * s, 86f * s, 88f * s), 16f * s, 16f * s, shadowPaint)
                // Raised top key face
                canvas.drawRoundRect(RectF(16f * s, 14f * s, 84f * s, 80f * s), 14f * s, 14f * s, topPaint)
                canvas.drawRoundRect(RectF(18f * s, 16f * s, 82f * s, 78f * s), 12f * s, 12f * s, bevelHighlight)
                // Embossed lowercase 'a'
                val letterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = theme.emblemAccent.toInt()
                    textSize = 48f * s
                    typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                val fm = letterPaint.fontMetrics
                val textY = 47f * s - (fm.ascent + fm.descent) / 2f
                canvas.drawText("a", 50f * s, textY, letterPaint)
            }
        }

        canvas.restore()
    }
}
