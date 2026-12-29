package com.ibfavas.habitisle

internal enum class CoastlineShape { OVAL_HEADLAND, CRESCENT_COVE, TWIN_BLUFF }
internal enum class LandmarkAnchor { LEFT_RIDGE, CENTER_CREST, RIGHT_RIDGE }
internal enum class WatershedExit { FRONT_LEFT, FRONT_RIGHT, SPLIT_CASCADE }

internal enum class Archetype(val title: String) {
    EMERGING("Emerging"),
    WEATHERED_OUTPOST("Weathered Outpost"),
    RECLAIMED_GROVE("Reclaimed Grove"),
    STILLWATER_RETREAT("Stillwater Retreat"),
    STEADFAST_HOMESTEAD("Steadfast Homestead"),
    FLOURISHING_SANCTUARY("Flourishing Sanctuary"),
    SETTLED_ISLE("Settled Isle")
}

internal data class ClusterFeatures(
    val pools: List<Pair<Int, Int>>,
    val trails: List<IntRange>,
    val recoveries: List<Int>
)

// Derived only from the island's identity and ordered statuses. No clock, notes or saved fields.
internal data class IslandDNA(
    val coastlineShape: CoastlineShape,
    val landmarkAnchor: LandmarkAnchor,
    val watershedExit: WatershedExit,
    val islandCode: String,
    val archetype: Archetype,
    val subtitle: String,
    val waterFlowLevel: Float,
    val landmarkTier: Int,
    val erosionMask: Set<Int>,
    val elevationBonus: IntRange,
    val clusterFeatures: ClusterFeatures,
    val historyHash: Int
) {
    // Stable across platforms, including enum values whose default hashes depend on object identity.
    override fun hashCode() = historyHash
}

internal fun analyzeIslandEcology(world: GoalWorld, island: Island) = analyzeIslandEcology(world.id, island)

internal fun analyzeIslandEcology(worldId: String, island: Island): IslandDNA {
    val random = TileRandom(worldId, island.index, -1)
    val seed = random.next()
    val code = "#" + (seed and 0xffffu).toString(16).uppercase().padStart(4, '0')
    val coast = CoastlineShape.entries[(random.next() % 3u).toInt()]
    val anchor = LandmarkAnchor.entries[(random.next() % 3u).toInt()]
    val exit = WatershedExit.entries[(random.next() % 3u).toInt()]

    val tiles = island.tiles
    val counts = IntArray(Status.entries.size)
    val erosion = mutableSetOf<Int>()
    val pools = mutableListOf<Pair<Int, Int>>()
    val trails = mutableListOf<IntRange>()
    val recoveries = mutableListOf<Int>()
    var longRecoveries = 0
    var longest = IntRange.EMPTY
    var start = 0
    var hash = seed.toInt() * 31 + island.cols
    for ((i, tile) in tiles.withIndex()) {
        val status = tile.status
        hash = hash * 31 + status.ordinal
        counts[status.ordinal]++
        val previous = tiles.getOrNull(i - 1)?.status
        if (previous != status) start = i
        if (status == Status.Thriving && previous == Status.Missed) {
            recoveries.add(i)
            if (tiles.getOrNull(i - 2)?.status == Status.Missed) longRecoveries++
        }
        if (status == Status.Rest) {
            for (j in island.neighbors(i)) if (j > i && tiles[j].status == status) pools.add(i to j)
        }
        if (i == start || tiles.getOrNull(i + 1)?.status == status) continue
        when (status) {
            Status.Missed -> erosion.addAll(start..i)
            Status.Thriving -> if (i - start > longest.last - longest.first) longest = start..i
            Status.Partial -> trails.add(start..i)
            else -> Unit
        }
    }

    val logged = tiles.size - counts[Status.Unlogged.ordinal]
    val thriving = counts[Status.Thriving.ordinal]
    val rest = counts[Status.Rest.ordinal]
    val partial = counts[Status.Partial.ordinal]
    val missed = counts[Status.Missed.ordinal]
    // Compare integer counts so exact thresholds don't drift on different targets.
    val type = when {
        logged < 4 -> Archetype.EMERGING
        missed * 100 >= logged * 35 -> Archetype.WEATHERED_OUTPOST
        longRecoveries >= 2 && thriving * 100 >= logged * 45 -> Archetype.RECLAIMED_GROVE
        rest * 5 >= logged -> Archetype.STILLWATER_RETREAT
        partial * 4 >= logged -> Archetype.STEADFAST_HOMESTEAD
        thriving * 4 >= logged * 3 -> Archetype.FLOURISHING_SANCTUARY
        else -> Archetype.SETTLED_ISLE
    }
    val subtitle = when (type) {
        Archetype.EMERGING -> "More detail after four days"
        Archetype.WEATHERED_OUTPOST -> "$missed missed days · rocky shores"
        Archetype.RECLAIMED_GROVE -> "${recoveries.size} comebacks · shaped by recovery"
        Archetype.STILLWATER_RETREAT -> if (rest == 1) "A rest day formed a pond" else "$rest rest days · quiet waters"
        Archetype.STEADFAST_HOMESTEAD -> "Built on steady partial days"
        Archetype.FLOURISHING_SANCTUARY -> "$thriving thriving days · dense groves"
        Archetype.SETTLED_ISLE -> "A mix of woods and trails"
    }
    val weathered = type == Archetype.WEATHERED_OUTPOST
    val flow = (thriving / (tiles.size * .72f)).coerceAtMost(if (weathered) .22f else 1f)
    val growth = thriving + rest + partial * .5f
    val tier = when {
        logged == 0 -> 0
        weathered || growth < tiles.size * .25f -> 1
        type == Archetype.STEADFAST_HOMESTEAD || growth < tiles.size * .60f -> 2
        else -> 3
    }
    return IslandDNA(coast, anchor, exit, code, type, subtitle, flow, tier, erosion, longest,
        ClusterFeatures(pools, trails, recoveries), hash)
}
