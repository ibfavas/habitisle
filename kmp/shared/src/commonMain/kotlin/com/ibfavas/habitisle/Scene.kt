package com.ibfavas.habitisle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlinx.serialization.json.Json
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt

internal const val HW = 36f
internal const val HH = 18.5f

// Same JSON tuple, FNV-1a seed and Mulberry32 sequence as the web islands.
internal class TileRandom(id: String, island: Int, tile: Int) {
    private var state = 2166136261L.toInt()
    init {
        val tuple = "[${Json.encodeToString(id)},$island,$tile]"
        for (c in tuple) if (!c.isLowSurrogate()) state = (state xor c.code) * 16777619
    }
    fun next(): UInt {
        state += 0x6d2b79f5
        var n = (state xor (state ushr 15)) * (1 or state)
        n = n xor (n + (n xor (n ushr 7)) * (61 or n))
        return (n xor (n ushr 14)).toUInt()
    }
    fun unit() = (next().toDouble() / 4294967296.0).toFloat()
}

internal fun Island.project(i: Int): Offset {
    val x = i % cols - (cols - 1) * .5f
    val y = i / cols - (rows - 1) * .5f
    return Offset((x - y) * HW, (x + y) * HH)
}

internal fun Island.tileAt(point: Offset): Int? {
    val col = floor((point.y / HH + point.x / HW + cols) * .5f).toInt()
    val row = floor((point.y / HH - point.x / HW + rows) * .5f).toInt()
    return if (col in 0 until cols && row in 0 until rows) row * cols + col else null
}

internal data class Camera(val pan: Offset = Offset.Zero, val zoom: Float = 1f) {
    fun adjust(anchor: Offset, delta: Offset, factor: Float): Camera {
        val scale = (zoom * factor).coerceIn(.7f, 4f)
        return Camera(anchor + delta - (anchor - pan) * (scale / zoom), scale)
    }
}

internal class Viewport(size: Size, island: Island) {
    val center = Offset(size.width * .5f, size.height * .54f)
    val scale = minOf(size.width / ((island.cols + island.rows) * HW + 54f),
        size.height / ((island.cols + island.rows) * HH + 152f))
    fun unproject(screen: Offset, camera: Camera) = (screen - center - camera.pan) / (scale * camera.zoom)
}

// All four plots meeting at a vertex share its displacement. This keeps cliffs,
// water, taps and day markers on the same surface even on a deeply cut cove.
private fun Island.vertices(dna: IslandDNA): List<Offset> = List((cols + 1) * (rows + 1)) { i ->
    val col = i % (cols + 1)
    val row = i / (cols + 1)
    val u = 2f * col / cols - 1f
    val v = 2f * row / rows - 1f
    var x = u
    var y = v
    when (dna.coastlineShape) {
        CoastlineShape.OVAL_HEADLAND -> {
            x *= 1f - .19f * v * v
            y *= 1f - .19f * u * u
        }
        CoastlineShape.CRESCENT_COVE -> {
            x *= 1f - .10f * v * v
            val inlet = (1f - u * u) * (1f - u * u)
            y -= .52f * inlet * ((v + 1f) * .5f) + .13f * u * u * v
        }
        CoastlineShape.TWIN_BLUFF -> {
            // A narrow inlet between two headlands, with a shallower back ridge.
            val notch = .17f * maxOf(0f, u + v) * exp(-4f * (u - v) * (u - v))
            x -= .045f * u * v * v + notch
            y -= .045f * v * u * u + notch
        }
    }
    var relief = 0f
    var eroded = 0
    var count = 0
    for (r in row - 1..row) for (c in col - 1..col) {
        if (r !in 0 until rows || c !in 0 until cols) continue
        val tile = r * cols + c
        if (tile in dna.erosionMask) eroded++
        if (tile in dna.elevationBonus) relief += 6f
        if (dna.archetype == Archetype.FLOURISHING_SANCTUARY && tiles[tile].status == Status.Thriving)
            relief += 3f
        count++
    }
    val erosion = eroded.toFloat() / count
    if (col == 0 || col == cols || row == 0 || row == rows) {
        val cut = erosion * (if (dna.archetype == Archetype.WEATHERED_OUTPOST) .30f else .20f)
        x *= 1f - cut / cols
        y *= 1f - cut / rows
    }
    val a = x * cols * .5f
    val b = y * rows * .5f
    Offset((a - b) * HW, (a + b) * HH + 5f * erosion - relief / count)
}

internal class Plot(val tile: DayTile, island: Island, id: String, vertices: List<Offset>) {
    private val start = tile.index + tile.index / island.cols
    val top = vertices[start]
    val east = vertices[start + 1]
    val west = vertices[start + island.cols + 1]
    val front = vertices[start + island.cols + 2]
    // The inlet can make the last terrace concave. Its ridge diagonal stays
    // inside both halves, so use that for markers and split taps along it.
    val p = (top + front) * .5f
    val right = tile.index % island.cols == island.cols - 1
    val left = tile.index >= island.tiles.size - island.cols
    val noise = TileRandom(id, island.index, tile.index).let { random -> FloatArray(64) { random.unit() } }
    val neighbors = island.neighbors(tile.index).filter { island.tiles[it].status == tile.status }
    val dense = neighbors.size >= 2
    val backRight = tile.index < island.cols
    val backLeft = tile.index % island.cols == 0

    fun contains(point: Offset): Boolean {
        fun inside(a: Offset, b: Offset) =
            (b.x - a.x) * (point.y - a.y) >= (b.y - a.y) * (point.x - a.x)
        return if (inside(top, front)) inside(front, west) && inside(west, top)
            else inside(top, east) && inside(east, front)
    }
}

internal data class Watercourse(val route: List<Plot>, val mouth: Offset?, val left: Boolean)

internal class Land(val island: Island, id: String, val dna: IslandDNA = analyzeIslandEcology(id, island)) {
    private val grid = island.vertices(dna).let { corners -> island.tiles.map { Plot(it, island, id, corners) } }
    operator fun get(index: Int) = grid[index]
    val plots = grid.sortedBy { it.p.y }
    val next = island.next
    val coast = plots.filter { it.left || it.right || it.backLeft || it.backRight }
    val courses = watercourses()
    val river = courses.firstOrNull()?.route.orEmpty()
    val mouth = courses.firstOrNull()?.mouth
    val riverPlots = courses.flatMapTo(mutableSetOf()) { it.route }
    val wisps = plots.filter { it.tile.status == Status.Unlogged || it.tile.status == Status.Missed }
        .let { mist -> mist.sortedBy { it.noise[11] }.take((mist.size + 8) / 9) }
    val fireflies = plots.filter { it.tile.status == Status.Thriving && it.noise[4] < .28f }
    val stage = dna.landmarkTier
    private val ridge = Offset((dna.landmarkAnchor.ordinal - 1) * island.cols * HW * .36f, -island.rows * HH * .28f)
    val landmark = plots.filter { it.tile.status != Status.Unlogged }.minByOrNull {
        (it.p - ridge).getDistanceSquared() + (if (it in riverPlots) 1000f else 0f) +
            (if (it.tile.status == Status.Missed) 5000f else 0f)
    }

    private fun watercourses(): List<Watercourse> {
        val trees = plots.filter { it.tile.status == Status.Thriving }
        val source = trees.firstOrNull { it.neighbors.isNotEmpty() } ?: trees.firstOrNull()
            ?: plots.firstOrNull { dna.archetype == Archetype.WEATHERED_OUTPOST && it.tile.status == Status.Missed }
            ?: return emptyList()
        val first = riverRoute(source, dna.watershedExit == WatershedExit.FRONT_LEFT)
        if (first.mouth != null && dna.watershedExit != WatershedExit.SPLIT_CASCADE) return listOf(first)
        val other = riverRoute(source, !first.left)
        if (other.mouth == null) return listOf(first)
        if (first.mouth == null) return listOf(other)
        // Render the shared channel once, then fork at the last shared bend.
        val fork = other.route.indexOfLast { it in first.route }
        return listOf(first, other.copy(route = other.route.drop(fork)))
    }

    // Downhill dynamic programming. Prefer a connected, wet outlet near the middle
    // of the chosen cliff. A partially logged island can only drain over logged land.
    private fun riverRoute(source: Plot, left: Boolean): Watercourse {
        val score = IntArray(grid.size)
        val downstream = IntArray(grid.size) { -1 }
        for (i in grid.indices.reversed()) {
            val plot = grid[i]
            if (plot.tile.status == Status.Unlogged) continue
            val right = if (plot.right) -1 else i + 1
            val down = if (plot.left) -1 else i + island.cols
            val across = score.getOrElse(right) { 0 }
            val below = score.getOrElse(down) { 0 }
            val edge = if (left) plot.left else plot.right
            val middle = if (left) i % island.cols - island.cols / 2
                else i / island.cols - (island.rows / 2 + 1)
            val outlet = if (edge && plot.tile.status != Status.Missed) grid.size * 3 - kotlin.math.abs(middle) * 5 else 0
            val best = maxOf(outlet, across, below)
            score[i] = best + 1
            if (best > outlet) downstream[i] = when {
                across > below -> right
                below > across -> down
                plot.noise[42] < .5f -> right
                else -> down
            }
        }
        val route = buildList {
            var i = source.tile.index
            while (i >= 0) {
                add(grid[i])
                i = downstream[i]
            }
        }
        val last = route.last()
        val outlet = if ((if (left) last.left else last.right) && last.tile.status != Status.Missed && last !== source)
            (last.front + (if (left) last.west else last.east)) * .5f else null
        return Watercourse(route, outlet, left)
    }

    val halfSpan = (island.cols + island.rows) * HW / 2
    val layerWidth = (halfSpan * 2 + 160).toInt()
    val layerHeight = ((island.cols + island.rows) * HH + 210).toInt()
}

internal class Scene(val world: GoalWorld) {
    val main = world.island
    private val step = Offset(HW, HH) * (main.cols + 2.6f)
    private val profiles = mutableMapOf<Int, IslandDNA>()
    fun profile(i: Int) = profiles.getOrPut(i) { analyzeIslandEcology(world, world.islands[i]) }
    private val lands = mutableMapOf<Int, Land>()
    fun land(i: Int) = lands.getOrPut(i) { Land(world.islands[i], world.id, profile(i)) }
    fun center(i: Int) = step * (i - main.index).toFloat()
    // The inverse isometric column separates islands even at the far corners of a terrace.
    fun focusedIsland(size: Size, camera: Camera): Int {
        if (size.isEmpty() || world.islands.size == 1) return main.index
        val point = -camera.pan / (Viewport(size, main).scale * camera.zoom)
        val offset = (point.x / step.x + point.y / step.y) * .5f
        return (main.index + offset).roundToInt().coerceIn(world.islands.indices)
    }

    fun inView(size: Size, camera: Camera): IntRange {
        if (size.isEmpty()) return IntRange.EMPTY
        val view = Viewport(size, main)
        val scale = view.scale * camera.zoom
        val topLeft = (-view.center - camera.pan) / scale
        val bottomRight = topLeft + Offset(size.width, size.height) / scale
        val halfWidth = (main.cols + main.rows) * HW / 2 + 80
        val halfHeight = (main.cols + main.rows) * HH / 2 + 105
        val first = ceil(maxOf((topLeft.x - halfWidth) / step.x, (topLeft.y - halfHeight) / step.y)).toInt()
        val last = floor(minOf((bottomRight.x + halfWidth) / step.x, (bottomRight.y + halfHeight) / step.y)).toInt()
        return maxOf(0, main.index + first)..minOf(world.islands.lastIndex, main.index + last)
    }

    fun visible(point: Offset, radius: Float): IntRange {
        val first = floor((point.x - radius) / step.x).toInt() + main.index
        val last = floor((point.x + radius) / step.x).toInt() + main.index + 1
        return maxOf(0, first)..minOf(last, world.islands.lastIndex)
    }

    fun hit(point: Offset): Pair<Int, Int>? {
        for (i in visible(point, 0f)) {
            val local = point - center(i)
            land(i).plots.firstOrNull { it.contains(local) }?.let { return i to it.tile.index }
        }
        return null
    }
}
