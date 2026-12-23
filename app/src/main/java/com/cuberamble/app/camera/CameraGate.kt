package com.cuberamble.app.camera

/** Which camera to read the cube with. */
enum class Lens { BACK, FRONT }

/** What the scan screen can show, before any camera code runs. */
enum class ScanGate {
    /** The device has no camera at all: offer typing the colours in. */
    NO_CAMERA,
    /** We still need to ask for camera access. */
    ASK,
    /** Access was refused. */
    DENIED,
    /** The camera started but then failed (in use, broken, or a policy blocks it). */
    FAILED,
    /** Show the live camera. */
    READY,
}

/**
 * The camera decisions, kept free of Android so they can be unit tested. The scan screen used to
 * assume a back camera, which crashed on devices without one.
 */
object CameraGate {
    /** Prefer the back camera; fall back to the front one; null when there is neither. */
    fun lens(hasBack: Boolean, hasFront: Boolean): Lens? = when {
        hasBack -> Lens.BACK
        hasFront -> Lens.FRONT
        else -> null
    }

    fun gate(hasCamera: Boolean, permitted: Boolean, asked: Boolean, failed: Boolean): ScanGate = when {
        !hasCamera -> ScanGate.NO_CAMERA
        failed -> ScanGate.FAILED
        permitted -> ScanGate.READY
        asked -> ScanGate.DENIED
        else -> ScanGate.ASK
    }

    /** Only ask for access when there is a camera to use and we haven't been told yes. */
    fun shouldAsk(hasCamera: Boolean, permitted: Boolean): Boolean = hasCamera && !permitted

    fun message(gate: ScanGate): String? = when (gate) {
        ScanGate.NO_CAMERA -> "This device has no camera. You can type the colours in instead."
        ScanGate.DENIED -> "Camera access is off. Allow it in Settings, or type the colours in instead."
        ScanGate.FAILED -> "The camera couldn't start. Close other apps using it and try again, or type the colours in."
        ScanGate.ASK, ScanGate.READY -> null
    }
}
