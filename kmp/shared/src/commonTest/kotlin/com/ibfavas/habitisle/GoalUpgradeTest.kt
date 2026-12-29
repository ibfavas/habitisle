package com.ibfavas.habitisle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.*

class GoalUpgradeTest {
    private val first = newGoal("25 pushups", Category.Fitness, Duration.Month, "pushups")
        .log(0, Status.Thriving, "Before breakfast")
    private val second = newGoal("Sketch", Category.Custom, Duration.Month, "sketch")

    @Test fun legacySaveAndArchiveRoundTrip() {
        val goals = Goals(1, listOf(first, second), first.id)
        val legacy = Json.encodeToString(goals)
        assertFalse("archived" in legacy || "biomeOverride" in legacy || "ambientAudio" in legacy)
        assertEquals(goals, readGoals(legacy))
        val edited = first.copy(title = "Push-ups", category = Category.Focus, reminderEnabled = true,
            reminderHour = 7, reminderMinute = 30, biomeOverride = Biome.Nordic, archived = true)
        val archived = readGoals(goals.manage(edited).toJson())
        assertEquals(second, archived.active)
        assertEquals(first.island, archived.worlds.first().island)
        val hidden = archived.manage(second.copy(archived = true))
        assertNull(readGoals(hidden.toJson()).active)
        assertEquals(edited.copy(archived = false), hidden.manage(edited.copy(archived = false)).active)
        assertFails { readGoals(hidden.copy(activeId = first.id).toJson()) }
    }

    @Test fun deletingSkipsArchivedAndPreservesOtherGoals() {
        val third = newGoal("Run", Category.Fitness, Duration.Month, "run")
        val goals = Goals(1, listOf(first, second.copy(archived = true), third), first.id)
        assertEquals(first, goals.manage(third, delete = true).active)
        val remaining = goals.manage(first, delete = true)
        assertEquals(third, remaining.active)
        val hidden = remaining.manage(third, delete = true)
        assertNull(readGoals(hidden.toJson()).active)
        assertEquals(listOf(second.copy(archived = true)), hidden.worlds)
        assertNull(hidden.manage(second, delete = true).active)
    }

    @Test fun streamsOnlyCrossConnectedLoggedPlots() {
        val spring = Land(first.island, first.id)
        assertEquals(1, spring.river.size)
        assertNull(spring.mouth)
        var goal = first.log(4, Status.Thriving, "", demo = true)
        assertEquals(1, Land(goal.island, goal.id).river.size)
        for (i in 1..3) goal = goal.log(i, if (i == 2) Status.Missed else Status.Thriving, "", demo = true)
        val connected = Land(goal.island, goal.id)
        assertEquals((0..4).toList(), connected.river.map { it.tile.index })
        assertNotNull(connected.mouth)
        assertTrue(connected.river.none { it.tile.status == Status.Unlogged })
    }

    @Test fun cullingUsesBothAxesAndCacheKeysArePerIsland() {
        val world = demoGoals().worlds.last()
        val scene = Scene(world)
        val size = Size(412f, 500f)
        assertTrue(world.activeIslandIndex in scene.inView(size, Camera()))
        assertTrue(scene.inView(size, Camera(Offset(0f, 3000f))).isEmpty())
        assertTrue(scene.inView(size, Camera(Offset(-3000f, 0f))).isEmpty())
        val logged = world.log(world.island.next, Status.Thriving, "")
        fun key(goal: GoalWorld, i: Int) = TerrainKey(goal.id, goal.islands[i], goal.category,
            i != goal.islands.lastIndex, Biome.Forest, SkyMode.Auto, 1f, false)
        assertEquals(key(world, 0), key(logged, 0))
        assertNotEquals(key(world, 1), key(logged, 1))
    }

    @Test fun demoUndoRestoresPreviousTileAndRejectsStaleAction() = runBlocking {
        val noFiles = object : StorageAdapter, FileActions {
            override fun read(): String? = null
            override fun write(json: String) = error("Demo wrote personal data")
            override suspend fun openBackup(): String? = null
            override suspend fun saveBackup(json: String) = false
            override suspend fun saveCard(image: ImageBitmap, share: Boolean) = false
        }
        val state = HabitState(noFiles, noFiles, CoroutineScope(Dispatchers.Unconfined))
        state.toggleDemo()
        val original = state.world
        state.log(3, Status.Thriving, "Updated")
        val checkIn = assertNotNull(state.undo)
        state.undoCheckIn(checkIn)
        assertEquals(original, state.world)
        state.log(26, Status.Rest, "")
        state.undoCheckIn(checkIn)
        assertEquals(Status.Rest, state.world.island.tiles[26].status)
        val current = assertNotNull(state.undo)
        state.expire(current)
        state.undoCheckIn(current)
        assertEquals(Status.Rest, state.world.island.tiles[26].status)
    }
}
