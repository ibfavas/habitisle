package com.ibfavas.habitisle

import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil

// Island is an immutable data snapshot, including its index and complete tile revision.
// Title, reminders, selected season and the frame clock never invalidate the pixels.
internal data class TerrainKey(
    val worldId: String, val island: Island, val category: Category, val bridge: Boolean,
    val biome: Biome, val sky: SkyMode, val scale: Float, val fine: Boolean,
    val dna: IslandDNA = analyzeIslandEcology(worldId, island)
)

internal class TerrainImage(val bitmap: ImageBitmap, val land: Land, val scale: Float, val biome: Biome) {
    val bytes = bitmap.width * bitmap.height * 4
}

internal class IslandCache {
    private val entries = linkedMapOf<TerrainKey, TerrainImage>()
    private var bytes = 0

    operator fun get(key: TerrainKey): TerrainImage? = entries.remove(key)?.also { entries[key] = it }

    fun put(key: TerrainKey, image: TerrainImage) {
        bytes -= entries.remove(key)?.bytes ?: 0
        entries[key] = image
        bytes += image.bytes
        while (bytes > 48 * 1024 * 1024 && entries.size > 1) {
            bytes -= entries.remove(entries.keys.first())!!.bytes
        }
    }
}

internal fun bakeIsland(world: GoalWorld, key: TerrainKey): TerrainImage {
    // Each worker owns its drawing scope, brushes and scratch path.
    val art = IslandArt(Scene(world), key.biome, key.sky)
    val land = Land(key.island, key.worldId, key.dna)
    val w = ceil(land.layerWidth * key.scale).toInt()
    val h = ceil(land.layerHeight * key.scale).toInt()
    val bitmap = ImageBitmap(w, h)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(w.toFloat(), h.toFloat())) {
        translate(w / 2f, h / 2f) {
            scale(key.scale, key.scale, Offset.Zero) { art.paintLand(this, land, key.bridge, key.fine) }
        }
    }
    bitmap.prepareToDraw()
    return TerrainImage(bitmap, land, key.scale, key.biome)
}

@Composable
internal fun terrainImages(scene: Scene, map: MapState?, size: Size, globalBiome: Biome, sky: SkyMode): Map<Int, TerrainImage> {
    val world = scene.world
    val cache = remember(world.id) { IslandCache() }
    val visible by remember(scene, map, size) {
        derivedStateOf(structuralEqualityPolicy()) { scene.inView(size, map?.camera ?: Camera()) }
    }
    val bucket by remember(map) {
        derivedStateOf {
            val zoom = map?.camera?.zoom ?: 1f
            when {
                zoom < 1.15f -> 1.15f
                zoom < 1.85f -> 1.85f
                zoom < 2.75f -> 2.75f
                else -> 4f
            }
        }
    }
    val width = (scene.main.cols + scene.main.rows) * HW + 160f
    val scale = (Viewport(size, scene.main).scale * bucket).coerceIn(1f, 3072f / width)
    val images = mutableMapOf<Int, TerrainImage>()
    for (index in visible) key(world.id, index) {
        val dna = scene.profile(index)
        val request = TerrainKey(world.id, world.islands[index], world.category, (index < world.islands.lastIndex),
            world.resolveIslandBiome(index, globalBiome), sky, scale, bucket > 1.15f, dna)
        // Keep the previous resolution on screen during a pinch or an in-place edit.
        var image by remember { mutableStateOf(cache[request]) }
        LaunchedEffect(request) {
            image = cache[request] ?: withContext(Dispatchers.Default) { bakeIsland(world, request) }
                .also { cache.put(request, it) }
        }
        image?.let { images[index] = it }
    }
    return images
}
