package com.cuberamble.app.view

/**
 * Destructive settings (reset lessons, clear learned algorithms, delete solves) need two taps:
 * the first arms the button, a second tap on the same one within [windowMs] does it.
 */
class ConfirmGate(val windowMs: Long = 4000) {
    private var armed: String? = null
    private var at = 0L

    /** True when [action] should run now; false when this tap only asked for confirmation. */
    fun tap(action: String, nowMs: Long): Boolean {
        val confirmed = armed == action && nowMs - at <= windowMs
        if (confirmed) { armed = null; return true }
        armed = action; at = nowMs
        return false
    }

    fun isArmed(action: String, nowMs: Long): Boolean = armed == action && nowMs - at <= windowMs

    /** How long until the armed reset stops waiting for its second tap; 0 when nothing is armed. */
    fun msLeft(nowMs: Long): Long = if (armed == null) 0 else (windowMs - (nowMs - at)).coerceAtLeast(0)
}

/** Text for the About section, kept here so it's checked by tests and stays true to the app. */
object About {
    const val TAGLINE = "Scan your cube, solve it, and learn to do it yourself: from your first solve to speedcubing."
    val privacy = listOf(
        "Works fully offline. The app has no internet access at all.",
        "The camera only reads sticker colours while you scan. No photos are saved or sent.",
        "No account, no ads and no tracking. Your progress and times stay on this phone.",
    )
    val credits = listOf(
        "3×3 solving uses Herbert Kociemba’s two-phase algorithm; the 2×2 is solved optimally.",
        "Built with Kotlin, Jetpack Compose, CameraX and OpenGL ES.",
        "Android Jetpack libraries are open source under the Apache License 2.0.",
    )
    fun versionLine(versionName: String?): String = "Version " + (versionName?.takeIf { it.isNotBlank() } ?: "unknown")
}
