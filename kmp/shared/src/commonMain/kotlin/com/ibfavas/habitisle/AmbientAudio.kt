package com.ibfavas.habitisle

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

internal const val surfRate = 16000
internal expect fun playSurf(samples: ShortArray): () -> Unit

// Two bands of filtered noise swell at different rates. Fade across the loop boundary.
private fun surf(rain: Boolean, mood: Int): ShortArray {
    val random = Random(728)
    val air = if (rain) 2350 else 620 + mood * 120
    var swell = 0.0
    var wash = 0.0
    val length = surfRate * 12
    return ShortArray(length) { i ->
        val noise = random.nextDouble(-1.0, 1.0)
        swell += (noise - swell) * .055
        wash += (noise - wash) * if (rain) .56 else .34
        val phase = 2 * PI * i / length
        val tide = .6 + .26 * sin(2 * phase) + .14 * sin(3 * phase)
        val fade = minOf(i, length - i - 1, 800) / 800.0
        ((swell * 5600 + wash * air * tide) * tide * fade).toInt().toShort()
    }
}

@Composable
internal fun AmbientAudio(sky: SkyMode, health: Int) {
    if (!LocalWindowInfo.current.isWindowFocused) return
    val mood = health / 25
    LaunchedEffect(sky, mood) {
        val samples = withContext(Dispatchers.Default) { surf(sky == SkyMode.Rain, mood) }
        val stop = playSurf(samples)
        try {
            awaitCancellation()
        } finally {
            stop()
        }
    }
}
