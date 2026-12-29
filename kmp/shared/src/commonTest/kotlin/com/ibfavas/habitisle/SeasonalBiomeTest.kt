package com.ibfavas.habitisle

import androidx.compose.ui.geometry.Size
import kotlin.test.Test
import kotlin.test.assertEquals

class SeasonalBiomeTest {
    private val seasons = listOf(Biome.SPRING_BLOSSOM, Biome.Forest, Biome.Kyoto, Biome.Nordic)

    @Test fun deepWorkAndEndlessCycle() {
        val year = demoGoals().worlds.single { it.durationType == Duration.Year }
        assertEquals(seasons, year.islands.map { year.resolveIslandBiome(it.index, Biome.Mars) })
        assertEquals("Autumn · Island 3", year.islands[2].seasonTitle)
        val endless = newGoal("Walk", Category.Fitness, Duration.Endless)
        assertEquals(seasons + seasons, (0..7).map { endless.resolveIslandBiome(it, Biome.Mars) })
    }

    @Test fun overridesSurviveBackupAndShortGoalsKeepGlobalPalette() {
        for (duration in Duration.entries) {
            val world = newGoal("Read", Category.Focus, duration)
            if (!world.hasSeasons) assertEquals(Biome.Kyoto, world.resolveIslandBiome(0, Biome.Kyoto))
            for (choice in listOf(Biome.Mars, Biome.SPRING_BLOSSOM)) {
                val saved = Goals(1, listOf(world.copy(biomeOverride = choice)), world.id)
                val restored = readGoals(saved.toJson()).active!!
                for (i in restored.islands.indices) assertEquals(choice, restored.resolveIslandBiome(i, Biome.Forest))
            }
        }
    }

    @Test fun cameraFocusTracksPanningAtAnyZoom() {
        val scene = Scene(demoGoals().worlds.single { it.durationType == Duration.Year })
        val size = Size(1080f, 1500f)
        val scale = Viewport(size, scene.main).scale
        for (i in scene.world.islands.indices) for (zoom in listOf(.7f, 1f, 4f)) {
            val camera = Camera(-scene.center(i) * (scale * zoom), zoom)
            assertEquals(i, scene.focusedIsland(size, camera))
        }
    }
}
