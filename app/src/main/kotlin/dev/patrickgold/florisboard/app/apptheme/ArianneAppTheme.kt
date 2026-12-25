/*
 * Copyright (C) 2026 Matsei Ruka (Arianne)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.app.apptheme

import android.app.Activity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import dev.patrickgold.florisboard.dictate.arianne.AriannePillTheme

val LocalAriannePillTheme = staticCompositionLocalOf { AriannePillTheme.DEFAULT }

private const val OPAQUE = 0xFF000000.toInt()

private fun blend(a: Int, b: Int, ratio: Float): Color =
    Color(ColorUtils.blendARGB(a or OPAQUE, b or OPAQUE, ratio))

private fun contrastOn(bgArgb: Int): Color {
    val bg = bgArgb or OPAQUE
    val whiteContrast = ColorUtils.calculateContrast(0xFFFFFFFF.toInt(), bg)
    val darkContrast = ColorUtils.calculateContrast(0xFF141312.toInt(), bg)
    return if (whiteContrast >= darkContrast) Color.White else Color(0xFF141312)
}

/**
 * Soft rounded icon-badge fill matching [AriannePromptMenuUi.Palette.badgeFill].
 */
fun arianneBadgeFill(theme: AriannePillTheme, strong: Boolean = false): Color {
    val surface = theme.pillBg.toInt() or OPAQUE
    val accent = theme.accent.toInt() or OPAQUE
    val ratio = when {
        strong -> 0.24f
        theme.isDark -> 0.18f
        else -> 0.14f
    }
    return blend(surface, accent, ratio)
}

/**
 * Accent nudged toward the theme's ink until an icon inside [arianneBadgeFill] clears 3:1 contrast.
 */
fun arianneIconAccent(theme: AriannePillTheme): Color {
    val surface = theme.pillBg.toInt() or OPAQUE
    val accent = theme.accent.toInt() or OPAQUE
    val ink = theme.textPrimary.toInt() or OPAQUE
    val badge = arianneBadgeFill(theme).toArgb()
    var c = accent
    var i = 0
    while (ColorUtils.calculateContrast(c, badge) < 3.0 && i < 10) {
        c = ColorUtils.blendARGB(c, ink, 0.15f)
        i++
    }
    return Color(c)
}

fun arianneColorScheme(theme: AriannePillTheme): ColorScheme {
    val bg = theme.pillBg.toInt() or OPAQUE
    val border = theme.pillBorder.toInt() or OPAQUE
    val ink = theme.textPrimary.toInt() or OPAQUE
    val inkSoft = theme.textSecondary.toInt() or OPAQUE
    val accent = theme.accent.toInt() or OPAQUE
    val chipBg = theme.chipBg.toInt() or OPAQUE
    val chipText = theme.chipText.toInt() or OPAQUE
    val formalBg = theme.formalChipBg.toInt() or OPAQUE
    val formalText = theme.formalChipText.toInt() or OPAQUE

    val bgColor = Color(bg)
    val onBg = Color(ink)
    val onSurfaceVar = Color(inkSoft)
    val primary = Color(accent)
    val onPrimary = contrastOn(accent)
    val primaryContainer = Color(chipBg)
    val onPrimaryContainer = Color(chipText)
    val secondaryContainer = Color(formalBg)
    val onSecondaryContainer = Color(formalText)
    val outline = Color(border)
    val outlineVariant = Color(ColorUtils.setAlphaComponent(border, if (theme.isDark) 0xB8 else 0x99))

    // Subtle elevation ramp blended from pillBg toward chipBg/accent so cards & dialogs feel native.
    val scLowest = bgColor
    val scLow = blend(bg, chipBg, 0.35f)
    val scDefault = blend(bg, chipBg, 0.55f)
    val scHigh = blend(bg, chipBg, 0.78f)
    val scHighest = blend(bg, chipBg, 1.0f)

    return if (theme.isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = primary,
            onSecondary = onPrimary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = Color(theme.emblemAccent.toInt() or OPAQUE),
            onTertiary = contrastOn(theme.emblemAccent.toInt()),
            background = bgColor,
            onBackground = onBg,
            surface = bgColor,
            onSurface = onBg,
            surfaceVariant = primaryContainer,
            onSurfaceVariant = onSurfaceVar,
            surfaceTint = primary,
            outline = outline,
            outlineVariant = outlineVariant,
            surfaceContainerLowest = scLowest,
            surfaceContainerLow = scLow,
            surfaceContainer = scDefault,
            surfaceContainerHigh = scHigh,
            surfaceContainerHighest = scHighest,
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6),
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = primary,
            onSecondary = onPrimary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = Color(theme.emblemPrimary.toInt() or OPAQUE),
            onTertiary = contrastOn(theme.emblemPrimary.toInt()),
            background = bgColor,
            onBackground = onBg,
            surface = bgColor,
            onSurface = onBg,
            surfaceVariant = primaryContainer,
            onSurfaceVariant = onSurfaceVar,
            surfaceTint = primary,
            outline = outline,
            outlineVariant = outlineVariant,
            surfaceContainerLowest = scLowest,
            surfaceContainerLow = scLow,
            surfaceContainer = scDefault,
            surfaceContainerHigh = scHigh,
            surfaceContainerHighest = scHighest,
            error = Color(0xFFB3261E),
            onError = Color.White,
            errorContainer = Color(0xFFF9DEDC),
            onErrorContainer = Color(0xFF410E0B),
        )
    }
}

@Composable
fun ArianneAppTheme(
    theme: AriannePillTheme,
    content: @Composable () -> Unit,
) {
    val colors = remember(theme) { arianneColorScheme(theme) }
    val darkTheme = theme.isDark

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalAriannePillTheme provides theme) {
        MaterialTheme(
            colorScheme = colors,
            typography = Typography,
            content = content,
        )
    }
}
