package com.ibfavas.habitisle

import kotlin.test.*

class IslandEcologyTest {
    private val goal = newGoal("Trail", Category.Fitness, Duration.Month, "ridge")

    private fun island(history: String, origin: Island = goal.island) = origin.copy(
        tiles = origin.tiles.map {
            it.copy(status = when (history.getOrNull(it.index)) {
                'T' -> Status.Thriving
                'M' -> Status.Missed
                'R' -> Status.Rest
                'P' -> Status.Partial
                else -> Status.Unlogged
            })
        }
    )

    private fun profile(history: String) = analyzeIslandEcology(goal, island(history))

    @Test fun archetypesUseLoggedRatiosAndPriority() {
        assertEquals(Archetype.EMERGING, profile("MMM").archetype)
        assertEquals(Archetype.WEATHERED_OUTPOST, profile("M".repeat(7) + "T".repeat(13)).archetype)
        assertEquals(Archetype.RECLAIMED_GROVE, profile("MMTTTMMTTTTT").archetype)
        assertEquals(Archetype.SETTLED_ISLE, profile("MTTMTT").archetype)
        assertEquals(Archetype.STILLWATER_RETREAT, profile("RTTTT").archetype)
        assertEquals(Archetype.STEADFAST_HOMESTEAD, profile("PTTT").archetype)
        assertEquals(Archetype.FLOURISHING_SANCTUARY, profile("MTTT").archetype)
        assertEquals(Archetype.SETTLED_ISLE, profile("TPTMTT").archetype)
        val demo = demoGoals().worlds.first()
        assertEquals(Archetype.RECLAIMED_GROVE, analyzeIslandEcology(demo, demo.island).archetype)
    }

    @Test fun historyChangesReliefAndCacheButNotIdentity() {
        val dna = profile("MMTTTTPPPRR")
        assertEquals(setOf(0, 1), dna.erosionMask)
        assertEquals(2..5, dna.elevationBonus)
        assertEquals(listOf(2), dna.clusterFeatures.recoveries)
        assertEquals(listOf(6..8), dna.clusterFeatures.trails)
        assertTrue(profile("RR...R").clusterFeatures.pools.containsAll(listOf(0 to 1, 0 to 5)))
        assertTrue(profile("....RR").clusterFeatures.pools.isEmpty())
        assertEquals(dna, profile("MMTTTTPPPRR"))
        val edited = profile("TTTTMMPPPRR")
        assertNotEquals(dna.hashCode(), edited.hashCode())
        assertEquals(dna.coastlineShape, edited.coastlineShape)
        assertEquals(dna.landmarkAnchor, edited.landmarkAnchor)
        assertEquals(dna.watershedExit, edited.watershedExit)
        assertEquals(dna.islandCode, edited.islandCode)
        assertTrue(Regex("#[0-9A-F]{4}").matches(dna.islandCode))
        assertNotEquals(dna.islandCode, analyzeIslandEcology(goal, goal.island.copy(index = 1)).islandCode)
    }

    @Test fun actualGrowthGatesWaterAndLandmarks() {
        assertEquals(0, profile("").landmarkTier)
        assertEquals(1, profile("TTTT").landmarkTier)
        assertEquals(2, profile("T".repeat(10)).landmarkTier)
        assertEquals(3, profile("T".repeat(18)).landmarkTier)
        assertTrue(profile("TTTT").waterFlowLevel < .25f)
        assertTrue(profile("T".repeat(8)).waterFlowLevel in 0.25f..<0.55f)
        assertTrue(profile("T".repeat(14)).waterFlowLevel in 0.55f..<0.80f)
        assertTrue(profile("T".repeat(18)).waterFlowLevel in .8f..1f)
        val dry = profile("M".repeat(11) + "T".repeat(19))
        assertEquals(1, dry.landmarkTier)
        assertTrue(dry.waterFlowLevel < .25f)
    }

    @Test fun seededOutletsAndFoldedCoastsKeepEveryTileReachable() {
        val exits = mutableSetOf<WatershedExit>()
        val coasts = mutableSetOf<CoastlineShape>()
        for (duration in listOf(Duration.Month, Duration.TwoMonths, Duration.Season)) {
            val base = newGoal("Trail", Category.Fitness, duration, "seed")
            for (i in 0..15) {
                val world = base.copy(id = "seed$i")
                val full = island("T".repeat(90), base.island)
                val land = Land(full, world.id)
                exits.add(land.dna.watershedExit)
                coasts.add(land.dna.coastlineShape)
                val expected = when (land.dna.watershedExit) {
                    WatershedExit.FRONT_LEFT -> listOf(true)
                    WatershedExit.FRONT_RIGHT -> listOf(false)
                    WatershedExit.SPLIT_CASCADE -> listOf(false, true)
                }
                assertEquals(expected, land.courses.map { it.left })
                assertTrue(land.courses.all { it.mouth != null })
                val coast = island("TTMMTTRRPPM".repeat(6), base.island)
                val scene = Scene(world.copy(islands = listOf(coast)))
                for (plot in scene.land(0).plots) {
                    for (point in listOf(plot.p, (plot.p + plot.east) * .5f, (plot.p + plot.west) * .5f)) {
                        assertEquals(0 to plot.tile.index, scene.hit(point), "$duration seed$i")
                    }
                }
                for (course in scene.land(0).courses) {
                    assertTrue(course.route.none { it.tile.status == Status.Unlogged })
                    assertTrue(course.route.zipWithNext().all { (a, b) -> b.tile.index in coast.neighbors(a.tile.index) })
                }
            }
        }
        assertEquals(CoastlineShape.entries.toSet(), coasts)
        assertEquals(WatershedExit.entries.toSet(), exits)
    }
}
