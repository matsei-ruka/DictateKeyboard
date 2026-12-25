/*
 * Copyright (C) 2026 DevEmperor (Dictate)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.dictate.overlay

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.graphics.ColorUtils
import dev.patrickgold.florisboard.R
import dev.patrickgold.florisboard.dictate.arianne.AriannePillTheme
import dev.patrickgold.florisboard.dictate.data.prompts.PromptModel
import dev.patrickgold.florisboard.dictate.data.prompts.snippetBody
import kotlin.math.min

/**
 * Builds the floating pill's long-press menu as a card dressed in the active [AriannePillTheme]:
 * the theme's own pill surface, border and ink, a compact header with the theme's real medallion,
 * and one row per entry with its own line icon in a soft accent-tinted badge.
 *
 * Presentation only. Which entries appear, in which order, and what each one does stays with
 * [DictateBubbleController], which hands the finished rows over as [Entry] values.
 */
internal object AriannePromptMenuUi {

    /** One line icon of the menu. */
    enum class Glyph(@DrawableRes val res: Int) {
        LIVE(R.drawable.ic_arianne_menu_live),
        GRAMMAR(R.drawable.ic_arianne_menu_grammar),
        WRITING(R.drawable.ic_arianne_menu_writing),
        FORMAL(R.drawable.ic_arianne_menu_formal),
        FRIENDLY(R.drawable.ic_arianne_menu_friendly),
        SHORTER(R.drawable.ic_arianne_menu_shorter),
        TRANSLATE(R.drawable.ic_arianne_menu_translate),
        QUOTE(R.drawable.ic_arianne_menu_quote),
        FACT(R.drawable.ic_arianne_menu_fact),
        SPARK(R.drawable.ic_arianne_menu_spark),
        SNIPPET(R.drawable.ic_arianne_menu_snippet),
        LANGUAGE(R.drawable.ic_arianne_menu_language),
        CHECK(R.drawable.ic_arianne_menu_check),
        FILE(R.drawable.ic_arianne_menu_file),
        HISTORY(R.drawable.ic_arianne_menu_history),
        SETTINGS(R.drawable.ic_arianne_menu_settings),
    }

    sealed class Entry {
        class Row(
            val label: String,
            val glyph: Glyph,
            /** The signature live action: accent label and a stronger accent badge and wash. */
            val signature: Boolean = false,
            /** The active choice in a list of choices (the current language): bold, with a check. */
            val selected: Boolean = false,
            val onClick: () -> Unit,
        ) : Entry()

        object Divider : Entry()
    }

    /**
     * The icon for a saved prompt: by the library entry it came from, else by its (English) name,
     * else a bookmark for snippets and a sparkle for anything custom.
     */
    fun glyphFor(prompt: PromptModel): Glyph {
        when (prompt.libraryId?.lowercase()) {
            "fix-grammar" -> return Glyph.GRAMMAR
            "improve-writing" -> return Glyph.WRITING
            "make-formal" -> return Glyph.FORMAL
            "make-friendly" -> return Glyph.FRIENDLY
            "make-shorter" -> return Glyph.SHORTER
            "inspiring-quote" -> return Glyph.QUOTE
            "fun-fact" -> return Glyph.FACT
        }
        if (prompt.libraryId?.lowercase()?.startsWith("translate") == true) return Glyph.TRANSLATE
        val name = prompt.name.orEmpty().lowercase()
        return when {
            "grammar" in name || "grammatica" in name || "spelling" in name -> Glyph.GRAMMAR
            "translate" in name || "traduci" in name || "traduzione" in name -> Glyph.TRANSLATE
            "formal" in name || "formale" in name -> Glyph.FORMAL
            "friendly" in name || "amichevole" in name || "cordiale" in name -> Glyph.FRIENDLY
            "shorter" in name || "shorten" in name || "accorcia" in name || "concise" in name -> Glyph.SHORTER
            "quote" in name || "citazione" in name || "citazioni" in name -> Glyph.QUOTE
            "fun fact" in name || "funfact" in name || "curiosit" in name -> Glyph.FACT
            "improve" in name || "writing" in name || "rewrite" in name || "migliora" in name ||
                "riscrivi" in name || "polish" in name -> Glyph.WRITING
            prompt.snippetBody() != null -> Glyph.SNIPPET
            else -> Glyph.SPARK
        }
    }

    @DrawableRes
    fun medallionFor(theme: AriannePillTheme): Int = when (theme) {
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

    /** Colours derived once from the theme so every part of the card agrees. */
    private class Palette(theme: AriannePillTheme) {
        val surface = theme.pillBg.toInt() or OPAQUE
        val ink = theme.textPrimary.toInt() or OPAQUE
        val inkSoft = theme.textSecondary.toInt() or OPAQUE
        val border = theme.pillBorder.toInt() or OPAQUE
        val accent = theme.accent.toInt() or OPAQUE
        val dark = theme.isDark

        /** The accent, nudged towards the ink only as far as an icon needs to stay crisp on its badge. */
        val iconAccent: Int = run {
            var c = accent
            var i = 0
            while (ColorUtils.calculateContrast(c, badgeFill(false)) < 3.0 && i < 10) {
                c = ColorUtils.blendARGB(c, ink, 0.15f)
                i++
            }
            c
        }

        fun badgeFill(signature: Boolean): Int =
            ColorUtils.blendARGB(surface, accent, if (signature) 0.26f else if (dark) 0.18f else 0.14f)

        val signatureWash: Int get() = ColorUtils.setAlphaComponent(accent, if (dark) 0x24 else 0x16)
        val hairline: Int get() = ColorUtils.setAlphaComponent(ink, if (dark) 0x2E else 0x1F)
        val ripple: Int get() = ColorUtils.setAlphaComponent(accent, if (dark) 0x4D else 0x33)
        val scrollThumb: Int get() = ColorUtils.setAlphaComponent(ink, 0x40)
        val medallionRing: Int get() = ColorUtils.setAlphaComponent(accent, if (dark) 0x80 else 0x59)
    }

    /**
     * The full-screen, transparent scrim that carries the card in the middle and dismisses it on an
     * outside tap or Back.
     */
    fun build(
        context: Context,
        theme: AriannePillTheme,
        entries: List<Entry>,
        screenWidth: Int,
        screenHeight: Int,
        onDismiss: () -> Unit,
    ): View {
        val density = context.resources.displayMetrics.density
        fun dp(v: Float): Int = (v * density + 0.5f).toInt()
        fun dpf(v: Float): Float = v * density
        val p = Palette(theme)
        val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

        // --- Header: medallion, "Arianne", theme name -------------------------------------------
        val medallionSize = dp(38f)
        val medallion = ImageView(context).apply {
            setImageResource(medallionFor(theme))
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            clipToOutline = true
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
                setStroke(dp(1.5f).coerceAtLeast(1), p.medallionRing)
            }
            val ring = dp(1.5f).coerceAtLeast(1)
            setPadding(ring, ring, ring, ring)
        }
        val titles = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(context).apply {
                text = "Arianne"
                setTextColor(p.ink)
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16f)
                typeface = medium
                includeFontPadding = false
                letterSpacing = 0.01f
                maxLines = 1
            })
            addView(TextView(context).apply {
                text = theme.displayName
                setTextColor(p.inkSoft)
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f)
                includeFontPadding = false
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(3f) })
        }
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16f), dp(14f), dp(18f), dp(12f))
            addView(medallion, LinearLayout.LayoutParams(medallionSize, medallionSize))
            addView(titles, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { marginStart = dp(12f) })
        }

        // --- Rows ---------------------------------------------------------------------------------
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8f), dp(6f), dp(8f), dp(8f))
        }
        fun row(entry: Entry.Row): View {
            val badgeSize = dp(36f)
            val badge = FrameLayout(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpf(12f)
                    setColor(p.badgeFill(entry.signature))
                }
                addView(ImageView(context).apply {
                    setImageResource(entry.glyph.res)
                    imageTintList = ColorStateList.valueOf(p.iconAccent)
                }, FrameLayout.LayoutParams(dp(20f), dp(20f), Gravity.CENTER))
            }
            val label = TextView(context).apply {
                text = entry.label
                setTextColor(if (entry.signature) p.iconAccent else p.ink)
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15.5f)
                typeface = medium
                includeFontPadding = false
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            }
            return LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(50f)
                setPadding(dp(8f), dp(6f), dp(12f), dp(6f))
                val rowFill = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpf(14f)
                    setColor(if (entry.signature) p.signatureWash else Color.TRANSPARENT)
                }
                val mask = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpf(14f)
                    setColor(Color.WHITE)
                }
                background = RippleDrawable(ColorStateList.valueOf(p.ripple), rowFill, mask)
                isClickable = true
                isFocusable = true
                contentDescription = entry.label
                addView(badge, LinearLayout.LayoutParams(badgeSize, badgeSize))
                addView(label, LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f,
                ).apply { marginStart = dp(12f) })
                if (entry.selected) {
                    addView(ImageView(context).apply {
                        setImageResource(Glyph.CHECK.res)
                        imageTintList = ColorStateList.valueOf(p.iconAccent)
                    }, LinearLayout.LayoutParams(dp(18f), dp(18f)).apply { marginStart = dp(8f) })
                }
                setOnClickListener { entry.onClick() }
            }
        }
        fun divider(): View = object : View(context) {
            // No width of its own until stretched, so the rule never decides how wide the card is.
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val exact = MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY
                setMeasuredDimension(if (exact) MeasureSpec.getSize(widthMeasureSpec) else 0, dp(1f).coerceAtLeast(1))
            }
        }.apply { setBackgroundColor(p.hairline) }

        entries.forEach { entry ->
            when (entry) {
                is Entry.Row -> list.addView(row(entry), LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = dp(1f); bottomMargin = dp(1f) })
                Entry.Divider -> list.addView(divider(), LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(1f).coerceAtLeast(1),
                ).apply {
                    topMargin = dp(6f); bottomMargin = dp(6f)
                    marginStart = dp(10f); marginEnd = dp(10f)
                })
            }
        }

        // --- Card ---------------------------------------------------------------------------------
        val outerMargin = dp(16f)
        val maxCardWidth = min(dp(312f), screenWidth - 2 * outerMargin).coerceAtLeast(dp(200f))
        val minCardWidth = min(dp(252f), maxCardWidth)
        val maxCardHeight = min((screenHeight * 0.74f).toInt(), screenHeight - 2 * outerMargin)

        val scroll = ScrollView(context).apply {
            addView(list, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
            ))
            isVerticalScrollBarEnabled = true
            scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
            isScrollbarFadingEnabled = true
            scrollBarSize = dp(3f).coerceAtLeast(2)
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                verticalScrollbarThumbDrawable = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dpf(2f)
                    setColor(p.scrollThumb)
                }
                verticalScrollbarTrackDrawable = null
            } else {
                isVerticalScrollBarEnabled = false
            }
            isFillViewport = false
        }

        val card = object : LinearLayout(context) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                super.onMeasure(
                    MeasureSpec.makeMeasureSpec(maxCardWidth, MeasureSpec.AT_MOST),
                    MeasureSpec.makeMeasureSpec(maxCardHeight, MeasureSpec.AT_MOST),
                )
                if (measuredWidth < minCardWidth) {
                    super.onMeasure(
                        MeasureSpec.makeMeasureSpec(minCardWidth, MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(maxCardHeight, MeasureSpec.AT_MOST),
                    )
                }
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpf(24f)
                setColor(p.surface)
                setStroke(dp(1f).coerceAtLeast(1), p.border)
            }
            clipToOutline = true
            elevation = dpf(18f)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                outlineSpotShadowColor = if (p.dark) 0xCC000000.toInt() else 0x66000000
                outlineAmbientShadowColor = if (p.dark) 0x99000000.toInt() else 0x40000000
            }
            isClickable = true // swallow taps so they don't dismiss via the scrim
            addView(header, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ))
            addView(divider(), LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1f).coerceAtLeast(1),
            ).apply { marginStart = dp(16f); marginEnd = dp(16f) })
            addView(scroll, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT,
            ))
        }

        return object : FrameLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                    if (event.action == KeyEvent.ACTION_UP) onDismiss()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply {
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { onDismiss() }
            isFocusableInTouchMode = true
            addView(card, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ).apply { setMargins(outerMargin, outerMargin, outerMargin, outerMargin) })
        }
    }

    private const val OPAQUE = 0xFF000000.toInt()
}
