/*
 * Copyright (C) 2026 DevEmperor (Dictate)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 */

package dev.patrickgold.florisboard.ime.keyboard

import android.view.KeyEvent
import dev.patrickgold.florisboard.lib.devtools.flogError
import dev.patrickgold.jetpref.datastore.model.PreferenceSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Which app each Sym + letter opens on a hardware keyboard, as it is written to preferences.
 *
 * Keyed by the lowercase letter ("a".."z") and holding a package name only: the app is started through
 * its own launcher entry, so a shortcut keeps working across updates that rename the launcher activity.
 * A letter holds one app; the same app may sit on more than one letter, which costs nothing and is
 * sometimes wanted (C for "camera" and F for "foto").
 */
@Serializable
data class HardwareAppShortcuts(
    val apps: Map<String, String> = emptyMap(),
) {
    /** Whether no letter has an app, in which case the Sym key is left entirely alone. */
    val isEmpty: Boolean
        get() = apps.none { (letter, pkg) -> isLetter(letter) && pkg.isNotBlank() }

    /** The package assigned to [letter], or null. Case does not matter. */
    fun packageFor(letter: Char): String? {
        val key = letter.lowercaseChar()
        if (key !in LETTERS) return null
        return apps[key.toString()]?.takeIf { it.isNotBlank() }
    }

    /** [letter] pointed at [pkg], replacing whatever it opened before. Anything but a–z is ignored. */
    fun with(letter: Char, pkg: String): HardwareAppShortcuts {
        val key = letter.lowercaseChar()
        if (key !in LETTERS || pkg.isBlank()) return this
        return HardwareAppShortcuts((apps + (key.toString() to pkg)).toSortedMap())
    }

    /** [letter] with no app. */
    fun without(letter: Char): HardwareAppShortcuts {
        val key = letter.lowercaseChar().toString()
        if (key !in apps) return this
        return HardwareAppShortcuts((apps - key).toSortedMap())
    }

    /** The letters that open [pkg], in alphabetical order. */
    fun lettersFor(pkg: String): List<Char> = LETTERS.filter { packageFor(it) == pkg }

    object Serializer : PreferenceSerializer<HardwareAppShortcuts> {
        override fun serialize(value: HardwareAppShortcuts): String {
            return Json.encodeToString(value)
        }

        override fun deserialize(value: String): HardwareAppShortcuts {
            return try {
                Json.decodeFromString(value)
            } catch (e: Throwable) {
                flogError { "Failed to deserialize HardwareAppShortcuts: ${e.message}" }
                Empty
            }
        }
    }

    companion object {
        val Empty = HardwareAppShortcuts()

        /** The letters a shortcut can be put on. */
        val LETTERS: List<Char> = ('a'..'z').toList()

        private fun isLetter(key: String): Boolean = key.length == 1 && key[0] in LETTERS

        /**
         * The letter of a hardware key, from its key code rather than from the character it types, so the
         * shortcut sits on the same key whatever the layout or the Sym/Alt layer would print there.
         */
        fun letterForKeyCode(keyCode: Int): Char? {
            if (keyCode < KeyEvent.KEYCODE_A || keyCode > KeyEvent.KEYCODE_Z) return null
            return 'a' + (keyCode - KeyEvent.KEYCODE_A)
        }
    }
}
