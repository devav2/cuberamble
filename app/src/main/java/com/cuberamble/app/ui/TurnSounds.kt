package com.cuberamble.app.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.cuberamble.app.view.TurnSynth

/**
 * Plays the demo's turn click and solved chime. Each sound is made once and kept in a static
 * AudioTrack; any audio failure is ignored, since sound is only a nicety.
 */
class TurnSounds {
    private val clickTrack = runCatching { track(TurnSynth.click()) }.getOrNull()
    private val chimeTrack = runCatching { track(TurnSynth.chime()) }.getOrNull()

    fun click() = play(clickTrack)
    fun chime() = play(chimeTrack)

    fun release() {
        runCatching { clickTrack?.release() }
        runCatching { chimeTrack?.release() }
    }

    private fun play(t: AudioTrack?) {
        if (t == null) return
        runCatching {
            if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop()
            t.reloadStaticData()
            t.play()
        }
    }

    private fun track(pcm: ShortArray): AudioTrack {
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(TurnSynth.RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        t.write(pcm, 0, pcm.size)
        return t
    }
}

/**
 * The demo's sounds, made off the main thread. Until they are ready (a few milliseconds) turns are
 * silent; null means not ready yet.
 */
@Composable
fun rememberTurnSounds(): TurnSounds? {
    var sounds by remember { mutableStateOf<TurnSounds?>(null) }
    DisposableEffect(Unit) {
        var made: TurnSounds? = null
        var gone = false
        val job = kotlinx.coroutines.CoroutineScope(Dispatchers.Default).launch {
            val s = TurnSounds()
            try {
                withContext(Dispatchers.Main) { if (gone) s.release() else { made = s; sounds = s } }
            } catch (e: kotlinx.coroutines.CancellationException) {
                s.release()
                throw e
            }
        }
        onDispose {
            gone = true
            job.cancel()
            made?.release()
        }
    }
    return sounds
}
