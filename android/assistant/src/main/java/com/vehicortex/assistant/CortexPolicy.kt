package com.vehicortex.assistant

/** Independently testable activation policy. Wake readiness refers exclusively to a separate wake engine. */
object CortexPolicy {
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

/** Only a matched, non-cancelled down/up pair can activate. Caller filters key codes and context. */
class VoiceKeyPress {
    private var down: Int? = null
    fun press(key: Int, repeat: Int): Boolean {
        if (repeat == 0) {
            if (down != null && down != key) { clear(); return false }
            down = key
        }
        return down == key
    }
    fun release(key: Int, canceled: Boolean): Boolean {
        val accepted = down == key && !canceled
        clear()
        return accepted
    }
    fun clear() { down = null }
}
