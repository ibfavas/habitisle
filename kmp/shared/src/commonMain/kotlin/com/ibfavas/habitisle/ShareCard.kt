package com.ibfavas.habitisle

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// A different camera origin for an export or a locked preview never changes the saved season.
private fun DrawScope.portrait(world: GoalWorld, index: Int, globalBiome: Biome, sky: SkyMode, thumbnail: Boolean) {
    val scene = Scene(world.copy(activeIslandIndex = index))
    val biome = world.resolveIslandBiome(index, globalBiome)
    val art = IslandArt(scene, biome, sky)
    if (thumbnail) art.draw(this, connected = false, backdrop = null)
    else art.draw(this, connected = false)
}

// The widget uses the same UI-free island portrait as Wrapped.
fun widgetSnapshot(world: GoalWorld, biome: Biome, sky: SkyMode): ImageBitmap {
    val bitmap = ImageBitmap(420, 420)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(420f, 420f)) {
        portrait(world, world.activeIslandIndex, biome, sky, thumbnail = false)
    }
    return bitmap
}

internal fun islandThumbnail(world: GoalWorld, index: Int, globalBiome: Biome, sky: SkyMode): ImageBitmap {
    val image = ImageBitmap(240, 168)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(240f, 168f)) {
        portrait(world, index, globalBiome, sky, thumbnail = true)
    }
    image.prepareToDraw()
    return image
}

internal fun renderCard(world: GoalWorld, measurer: TextMeasurer, fonts: Typography, mark: Painter, biome: Biome, sky: SkyMode,
                        index: Int = world.activeIslandIndex): ImageBitmap {
    val bitmap = ImageBitmap(1080,1920)
    val canvas = Canvas(bitmap)
    val density = Density(1f, 1f)
    val scope = CanvasDrawScope()
    val stats = Insights(world)
    val dna = analyzeIslandEcology(world, world.islands[index])
    scope.draw(density, LayoutDirection.Ltr, canvas, Size(1080f,1920f)) {
        drawRect(Night)
        fun text(value: String, x: Int, y: Int, size: Int, color: Color = Ink, serif: Boolean = false,
                 width: Int = 928, lines: Int = 1) {
            val style = TextStyle(color = color, fontSize = size.sp, fontFeatureSettings = "tnum",
                fontWeight = if (serif) FontWeight.Bold else FontWeight.Medium,
                fontFamily = (if (serif) fonts.titleLarge else fonts.bodyMedium).fontFamily)
            val layout = measurer.measure(value, style, overflow = TextOverflow.Ellipsis, maxLines = lines,
                constraints = Constraints(maxWidth = width), density = density)
            drawText(layout, topLeft = Offset(x.toFloat(), y.toFloat()))
        }
        val season = if (world.hasSeasons) "    /    ${world.islands[index].seasonTitle}" else ""
        text("${world.category.name}    /    ${world.durationType.label}$season", 76, 78, if (world.hasSeasons) 32 else 38, Amber)
        text(world.title,76,154,76,serif = true,lines = 2)
        val strip = world.hasSeasons && world.islands.size > 1
        val heroHeight = if (strip) 745f else 955f
        inset(0f, 350f, 0f, size.height - 350f - heroHeight) {
            clipRect { portrait(world, index, biome, sky, thumbnail = false) }
        }
        if (strip) {
            // Endless cards show the four-island cycle containing the focused season.
            val start = index / 4 * 4
            val count = minOf(4, world.islands.size - start)
            for (slot in 0 until count) {
                val i = start + slot
                val x = (1080 - count * 236) / 2 + slot * 236
                inset(x + 8f, 1090f, 1080f - x - 228f, 1920f - 1244f) {
                    portrait(world, i, biome, sky, thumbnail = true)
                }
                text(world.islands[i].seasonTitle, x+12, 1246, 21,
                    if (i == index) world.resolveIslandBiome(i, biome).palette.leaf else Stone, width = 224)
            }
        }
        val days = if (world.durationType == Duration.Endless) "${stats.logged} days"
            else "${stats.logged} / ${stats.total} days"
        text(days,76,1310,76)
        text("${dna.archetype.title}  ·  ${stats.health}%",76,1410,43,Color(0xff92bf96),serif=true)
        text(dna.subtitle,76,1474,32,Stone)
        val metrics = listOf("Best streak" to stats.best, "Thriving" to stats.counts[Status.Thriving.ordinal],
            "Comebacks" to stats.comebacks)
        metrics.forEachIndexed { i, (name, value) ->
            text(value.toString(),76 + i*320,1550,64,serif=true,width=295)
            text(name,76 + i*320,1636,36,Stone,width=295)
        }
        val footer = measurer.measure(habitIsleName, density = density, style = TextStyle(
            fontFamily = fonts.titleLarge.fontFamily, fontWeight = FontWeight.Bold, fontSize = 48.sp))
        translate(64f, 1764f) { with(mark) { draw(Size(92f, 92f)) } }
        drawText(footer, topLeft = Offset(158f, 1810f - footer.size.height / 2f))
        text(dna.islandCode, 186 + footer.size.width, 1791, 28, Stone)
    }
    return bitmap
}

@Composable
internal fun SharePanel(state: HabitState) {
    val measurer = rememberTextMeasurer()
    val fonts = MaterialTheme.typography
    val mark = habitIsleMarkPainter()
    val world = state.world
    val index = remember(world, state.map) { Scene(world).focusedIsland(state.map.viewport, state.map.camera) }
    val card = remember(world, index, measurer, fonts, mark, state.biome, state.sky) {
        renderCard(world, measurer, fonts, mark, state.biome, state.sky, index)
    }
    Box(Modifier.fillMaxWidth(),Alignment.Center) {
        Image(card, "Island share card", Modifier.heightIn(max = 456.dp).aspectRatio(9f/16f)
            .clip(RoundedCornerShape(14.dp)))
    }
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Action("Save PNG",Modifier.weight(1f),enabled = !state.busy) { state.exportCard(card,false) }
        Action("Share",Modifier.weight(1f),primary = true,enabled = !state.busy) { state.exportCard(card,true) }
    }
}
