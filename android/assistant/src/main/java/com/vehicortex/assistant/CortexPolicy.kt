package com.vehicortex.assistant

import java.text.Normalizer
import java.util.Locale

/** Independently testable activation policy. The recognizer supplies actual decoded words. */
object CortexPolicy {
    @JvmStatic fun wakePhrase(transcript: String?): Boolean {
        val words = Normalizer.normalize(transcript.orEmpty().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").replace(Regex("[^a-z0-9]+"), " ").trim()
        return words == "hey cortex" || words == "hey korteks"
    }

    @JvmStatic fun transcript(stable: String, partial: String): String =
        listOf(stable,partial).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ").take(360)

    /** A model archive must stay under the expected root and app-private staging directory. */
    @JvmStatic fun modelEntry(name: String, root: String): String? {
        val parts = name.trimEnd('/').split('/')
        if (parts.firstOrNull() != root || parts.any { it.isEmpty() || it == "." || it == ".." || it.contains('\\') || it.contains(':') || it.any { c -> c.isISOControl() } }) return null
        if (parts.drop(1).any { it.startsWith(".") }) return null
        return parts.drop(1).joinToString("/")
    }

    @JvmStatic fun canCapture(foreground: Boolean, focused: Boolean, blocked: Boolean, permission: Boolean): Boolean =
        foreground && focused && !blocked && permission

    @JvmStatic fun canWake(home: Boolean, optIn: Boolean, modelReady: Boolean): Boolean =
        home && optIn && modelReady

    @JvmStatic fun canActivateKey(enabled: Boolean, focused: Boolean, panelOpen: Boolean, blocked: Boolean): Boolean =
        enabled && focused && !panelOpen && !blocked
}
