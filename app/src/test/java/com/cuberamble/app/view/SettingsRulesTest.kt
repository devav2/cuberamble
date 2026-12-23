package com.cuberamble.app.view

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsRulesTest {
    @Test fun resetsNeedTwoTaps() {
        val g = ConfirmGate(windowMs = 4000)
        assertFalse(g.tap("lessons", 0))
        assertTrue(g.isArmed("lessons", 100))
        assertTrue(g.tap("lessons", 1000))
        assertFalse(g.isArmed("lessons", 1100))
    }

    @Test fun aSlowSecondTapOnlyArmsAgain() {
        val g = ConfirmGate(windowMs = 4000)
        g.tap("solves", 0)
        assertFalse(g.tap("solves", 5000))
        assertTrue(g.tap("solves", 6000))
    }

    @Test fun tappingADifferentResetDoesNotConfirmTheFirst() {
        val g = ConfirmGate()
        g.tap("lessons", 0)
        assertFalse(g.tap("learned", 100))
        assertFalse(g.isArmed("lessons", 200))
    }

    @Test fun aboutTextIsHonestAboutTheApp() {
        assertTrue(About.privacy.any { it.contains("offline") })
        assertTrue(About.privacy.any { it.contains("No photos") })
        assertEquals("Version 2.4", About.versionLine("2.4"))
        assertEquals("Version unknown", About.versionLine(null))
    }
}
