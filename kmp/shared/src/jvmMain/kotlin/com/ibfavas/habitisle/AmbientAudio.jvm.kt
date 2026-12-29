package com.ibfavas.habitisle

import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.LineUnavailableException

internal actual fun playSurf(samples: ShortArray): () -> Unit {
    val data = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
    data.asShortBuffer().put(samples)
    val format = AudioFormat(surfRate.toFloat(), 16, 1, true, false)
    val clip = try {
        AudioSystem.getClip()
    } catch (_: IllegalArgumentException) {
        return {} // No mixer on a headless desktop.
    } catch (_: LineUnavailableException) {
        return {}
    }
    try {
        clip.open(format, data.array(), 0, data.capacity())
        clip.loop(Clip.LOOP_CONTINUOUSLY)
    } catch (_: LineUnavailableException) {
        clip.close()
    }
    return { clip.close() }
}
