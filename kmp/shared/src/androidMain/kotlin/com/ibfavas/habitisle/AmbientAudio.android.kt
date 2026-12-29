package com.ibfavas.habitisle

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.animation.ValueAnimator
import android.animation.Animator
import android.animation.AnimatorListenerAdapter

internal actual fun playSurf(samples: ShortArray): () -> Unit {
    val track = try {
        AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setSampleRate(surfRate).build())
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(samples.size * 2)
            .build()
    } catch (_: UnsupportedOperationException) {
        return {}
    }
    if (track.write(samples, 0, samples.size) != samples.size ||
        track.setLoopPoints(0, samples.size, -1) != AudioTrack.SUCCESS) {
        track.release()
        return {}
    }
    track.setVolume(0f)
    track.play()
    val fade = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 550
        addUpdateListener { track.setVolume(it.animatedValue as Float) }
        start()
    }
    return {
        val current = fade.animatedValue as? Float ?: 1f
        fade.cancel()
        fade.setFloatValues(current, 0f)
        fade.duration = 160
        fade.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) { track.release() }
        })
        fade.start()
    }
}
