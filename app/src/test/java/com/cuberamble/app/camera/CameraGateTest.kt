package com.cuberamble.app.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraGateTest {
    @Test fun noCameraNeverAsksAndNeverShowsTheFeed() {
        assertEquals(ScanGate.NO_CAMERA, CameraGate.gate(hasCamera = false, permitted = false, asked = false, failed = false))
        assertEquals(ScanGate.NO_CAMERA, CameraGate.gate(hasCamera = false, permitted = true, asked = true, failed = false))
        assertFalse(CameraGate.shouldAsk(hasCamera = false, permitted = false))
        assertNotNull(CameraGate.message(ScanGate.NO_CAMERA))
    }

    @Test fun cameraWithAccessIsReady() {
        assertEquals(ScanGate.READY, CameraGate.gate(hasCamera = true, permitted = true, asked = false, failed = false))
        assertNull(CameraGate.message(ScanGate.READY))
    }

    @Test fun refusedAccessSaysSo() {
        assertEquals(ScanGate.ASK, CameraGate.gate(hasCamera = true, permitted = false, asked = false, failed = false))
        assertEquals(ScanGate.DENIED, CameraGate.gate(hasCamera = true, permitted = false, asked = true, failed = false))
        assertTrue(CameraGate.shouldAsk(hasCamera = true, permitted = false))
    }

    @Test fun aFailedCameraFallsBackToTyping() {
        assertEquals(ScanGate.FAILED, CameraGate.gate(hasCamera = true, permitted = true, asked = false, failed = true))
        assertTrue(CameraGate.message(ScanGate.FAILED)!!.contains("type the colours"))
    }

    @Test fun lensPrefersBackThenFront() {
        assertEquals(Lens.BACK, CameraGate.lens(hasBack = true, hasFront = true))
        assertEquals(Lens.FRONT, CameraGate.lens(hasBack = false, hasFront = true))
        assertNull(CameraGate.lens(hasBack = false, hasFront = false))
    }
}
