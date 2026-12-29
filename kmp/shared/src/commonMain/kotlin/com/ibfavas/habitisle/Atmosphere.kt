package com.ibfavas.habitisle

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

internal enum class LandscapePalette(
    val earth: Color, val meadow: Color, val pine: Color, val leaf: Color,
    val light: Color, val sea: Color, val horizon: Color, val rock: Color, val slate: Color,
    val pineTip: Color = leaf, val stream: Color = Color(0xff71cfca), val steppingStone: Color = Color(0xffa7afa0)
) {
    SPRING_BLOSSOM(Color(0xff57925e), Color(0xffa9cf78), Color(0xff25714f), Color(0xffffadc4),
        Color(0xffffefd4), Color(0xff22515b), Color(0xff92bfc3), Color(0xff956d51), Color(0xffabbbb0),
        pineTip = Color(0xff89c952), stream = Color(0xff92e9f2), steppingStone = Color(0xffd9bd96)),
    Forest(Color(0xff4a7653), Color(0xff8ead60), Color(0xff154839), Color(0xff62ab65),
        Color(0xffc4d57c), Color(0xff183847), Color(0xff47616f), Color(0xff614936), Color(0xff899ba1)),
    Kyoto(Color(0xff91663c), Color(0xffd6a64d), Color(0xff80342c), Color(0xffeb7040),
        Color(0xffffc354), Color(0xff293947), Color(0xffad7060), Color(0xff6c4032), Color(0xffad9e90)),
    Nordic(Color(0xffa7c2cb), Color(0xfff0f5ee), Color(0xff2c5567), Color(0xffa7d4e4),
        Color(0xfff5faf6), Color(0xff1c3c52), Color(0xff769ba9), Color(0xff495967), Color(0xffc1d3dc)),
    Mars(Color(0xffae5136), Color(0xffdf8756), Color(0xff295653), Color(0xff74ba96),
        Color(0xffedce76), Color(0xff4e3230), Color(0xffd27852), Color(0xff873d2c), Color(0xffb39891))
}

internal val Biome.palette get() = when (this) {
    Biome.SPRING_BLOSSOM -> LandscapePalette.SPRING_BLOSSOM
    Biome.Forest -> LandscapePalette.Forest
    Biome.Kyoto -> LandscapePalette.Kyoto
    Biome.Nordic -> LandscapePalette.Nordic
    Biome.Mars -> LandscapePalette.Mars
}

internal fun SkyMode.resolved(): SkyMode {
    if (this != SkyMode.Auto) return this
    return when (Clock.System.now().toLocalDateTime(TimeZoneContext.System.currentTimeZone()).hour) {
        in 5..9 -> SkyMode.Sunrise
        in 20..23, in 0..4 -> SkyMode.Night
        else -> SkyMode.Auto
    }
}

internal fun LandscapePalette.horizonFor(sky: SkyMode, mode: SkyMode): Color = when (mode) {
    SkyMode.Sunrise -> if (sky == SkyMode.Auto) lerp(horizon, Color(0xffffba86), .48f) else Color(0xffe8a16c)
    SkyMode.Night -> lerp(horizon, Color(0xff142435), .63f)
    SkyMode.Rain -> Color(0xff59717c)
    SkyMode.Auto -> horizon
}

internal fun LandscapePalette.ecologyHorizon(sky: SkyMode, mode: SkyMode, type: Archetype): Color {
    val base = horizonFor(sky, mode)
    if (sky != SkyMode.Auto) return base
    return when (type) {
        Archetype.WEATHERED_OUTPOST -> lerp(base, Color(0xff94abb5), .36f)
        Archetype.STILLWATER_RETREAT -> lerp(base, Color(0xff80635b), .24f)
        else -> base
    }
}

internal fun LandscapePalette.ecologySea(type: Archetype) = when (type) {
    Archetype.WEATHERED_OUTPOST -> lerp(sea, Color(0xff475d69), .54f)
    Archetype.STILLWATER_RETREAT -> lerp(sea, Color(0xff123b3d), .52f)
    else -> sea
}

internal class Backdrop(horizon: Color, sea: Color) {
    val ridges = listOf(lerp(horizon, sea, .26f), lerp(horizon, sea, .56f), lerp(horizon, sea, .8f))
    val water = Brush.verticalGradient(0f to Night, .24f to horizon,
        .31f to lerp(horizon, sea, .42f), .45f to sea, .82f to lerp(sea, Night, .52f), 1f to Night, endY = 600f)
}
