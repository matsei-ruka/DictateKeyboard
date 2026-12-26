/*
 * Copyright (C) 2026 Matsei Ruka (Dictate Voice spinoff)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.dictate.ui

/**
 * Dictate Voice is the voice-only spinoff: no typing keyboard and no Smartbar. The keyboard window is the
 * compact [VoiceOnlyPanel], hardware keys go straight to the app, and the floating pill is the main surface.
 * One switch rather than a fork of the keyboard code, so the typing keyboard can come back by flipping it.
 */
object VoiceOnly {
    const val ENABLED = true

    /** Bumped every time the keyboard view starts, so the voice keyboard re-reads its saved prompts. */
    val shownTick = kotlinx.coroutines.flow.MutableStateFlow(0)

    fun onInputViewStarted() {
        shownTick.value += 1
    }
}
