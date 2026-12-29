package com.ibfavas.habitisle

import kotlin.test.*
import kotlinx.datetime.plus

class WorldTest {
    @Test fun demoAndBackup() {
        val goals = demoGoals()
        assertEquals(goals, readGoals(goals.toJson()))
        val walk = goals.active!!
        val stats = Insights(walk)
        assertEquals(26, stats.logged)
        assertEquals(87, stats.completion)
        assertEquals(2, stats.comebacks)
        assertEquals(11, stats.best)
        assertEquals(1, stats.current)
        assertEquals(124, Insights(goals.worlds.last()).logged)
        assertEquals(360, Insights(goals.worlds.last()).total)
        assertFalse(goals.worlds.last().unlocked(2))
        val edited = walk.log(3, Status.Rest, "a\nb" + "c".repeat(160)).island.tiles[3]
        assertEquals(walk.island.tiles[3].date, edited.date)
        assertEquals(120, edited.note.length)
        assertTrue(edited.note.startsWith("a b"))
    }

    @Test fun validation() {
        val goals = demoGoals()
        val goal = goals.active!!
        fun reject(bad: GoalWorld) = assertFails { readGoals(Goals(1, listOf(bad), bad.id).toJson()) }
        reject(goal.copy(reminderHour = 24))
        reject(goal.copy(islands = listOf(goal.island.copy(rows = 5))))
        reject(goals.worlds.last().copy(activeIslandIndex = 3))
        reject(goal.copy(islands = listOf(goal.island.copy(tiles = goal.island.tiles.map {
            if (it.index == 0) it.copy(date = null) else it
        }))))
        assertFails { readGoals(goals.add(goal).toJson()) }
        assertFails { readGoals(goals.copy(version = 2).toJson()) }
        assertFails { readGoals("{}") }
    }

    @Test fun endlessAndCrossIslandRecovery() {
        var world = newGoal("Paint", Category.Custom, Duration.Endless)
        repeat(90) {
            world = world.log(it, if (it == 89) Status.Missed else Status.Thriving, "", world.island.tiles[it].date!!)
        }
        assertEquals(1, world.islands.size)
        world = world.advanceTo(world.island.tiles.last().date!!.plus(1, kotlinx.datetime.DateTimeUnit.DAY))
        assertEquals(2, world.islands.size)
        assertEquals(1, world.activeIslandIndex)
        assertEquals(Status.Missed, world.previous(0)?.status)
        world = world.log(0, Status.Thriving, "", world.island.tiles.first().date!!)
        assertEquals(1, Insights(world).comebacks)
        assertEquals(world, readGoals(Goals(1, listOf(world), world.id).toJson()).active)
    }
}
