package com.ibfavas.habitisle

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlin.test.*

class CalendarTest {
    private val start = LocalDate(2024, 2, 28)
    private fun day(index: Int) = start.plus(index, DateTimeUnit.DAY)
    private fun goal(duration: Duration = Duration.Month) =
        newGoal("25 pushups", Category.Fitness, duration, startDate = start)

    @Test fun todayDoesNotAdvanceAndTomorrowIsLocked() {
        val world = goal()
        assertEquals(LocalDate(2024, 2, 29), world.island.tiles[1].date)
        assertFalse(world.loggedToday(start))
        val logged = world.log(0, Status.Thriving, "Done", start)
        assertTrue(logged.loggedToday(start))
        assertEquals(0, logged.entryOn(start)?.tile?.index)
        assertFalse(logged.loggedToday(day(1)))
        assertFailsWith<IllegalArgumentException> { logged.log(1, Status.Rest, "", start) }
        assertFailsWith<IllegalArgumentException> { world.log(29, Status.Missed, "", start) }
        assertEquals(Status.Partial, logged.log(0, Status.Partial, "Edit", start).entryOn(start)?.tile?.status)
        assertFalse(world.finished(day(29)))
        assertTrue(world.finished(day(30)))
        assertNull(world.entryOn(day(30)))
    }

    @Test fun graceMissedAndBackfillFollowCalendarDates() {
        val world = goal().advanceTo(day(3))
        assertEquals(listOf(Status.Missed, Status.Missed, Status.Unlogged, Status.Unlogged),
            world.island.tiles.take(4).map { it.status })
        val logged = world.log(3, Status.Thriving, "", day(3))
        assertTrue(logged.loggedToday(day(3)))
        assertFalse(logged.loggedToday(day(2)))
        val edited = logged.log(2, Status.Rest, "Yesterday", day(3)).log(0, Status.Partial, "Earlier", day(3))
        assertEquals(day(0), edited.island.tiles.first().date)
        assertEquals(edited, edited.advanceTo(day(3)))
        assertEquals(edited, edited.advanceTo(day(4)))
        val archived = goal().copy(archived = true)
        assertEquals(archived, archived.advanceTo(day(30)))
    }

    @Test fun newSeasonOpensDuringGraceAndEndlessCatchesUp() {
        for (duration in listOf(Duration.Year, Duration.Endless)) {
            val world = goal(duration).advanceTo(day(90))
            assertEquals(1, world.activeIslandIndex)
            assertTrue(world.unlocked(1, day(90)))
            assertEquals(Status.Unlogged, world.entryOn(day(89))?.tile?.status)
            val saved = world.log(0, Status.Rest, "", day(90))
            assertEquals(saved, readGoals(Goals(1, listOf(saved), saved.id).toJson()).active)
            assertEquals(Status.Missed, saved.advanceTo(day(91)).entryOn(day(89))?.tile?.status)
        }
        val long = goal(Duration.Endless).advanceTo(day(360))
        assertEquals(5, long.islands.size)
        assertEquals(day(360), long.island.tiles.first().date)
        assertFalse(long.finished(day(1000)))
        assertTrue(goal(Duration.Year).finished(day(360)))
    }

    @Test fun migrateOriginalNullDatesAndKeepAheadOfTimeEntries() {
        val base = newGoal("25 pushups", Category.Fitness, Duration.Month)
        val originalDay = base.createdAt.localDate()
        val legacy = base.copy(startDate = null, islands = listOf(base.island.copy(tiles = base.island.tiles.map {
            if (it.index < 3) it.copy(status = Status.Thriving, date = originalDay, note = "Test ${it.index}")
            else it.copy(date = null)
        })))
        val json = Goals(1, listOf(legacy), legacy.id).toJson().replace(",\"startDate\":null", "")
        val goals = readGoals(json)
        val migrated = goals.active!!
        assertEquals(3, Insights(migrated).logged)
        assertEquals(originalDay, migrated.island.tiles[2].recordedOn)
        assertEquals(originalDay.plus(2, DateTimeUnit.DAY), migrated.island.tiles[2].date)
        assertEquals("Test 2", migrated.island.tiles[2].note)
        assertEquals(goals, readGoals(goals.toJson()))
        val edited = migrated.log(2, Status.Rest, "Revised", originalDay)
        assertEquals(Status.Rest, edited.island.tiles[2].status)
        assertFails { edited.log(3, Status.Thriving, "", originalDay) }
    }

    @Test fun offsetOnlyAppliesToDebugAndDemoIsFree() {
        val saved = Goals(1, emptyList(), null, debugDayOffset = 2)
        assertEquals(day(2), saved.effectiveDate(true, start))
        assertEquals(start, saved.effectiveDate(false, start))
        val demo = demoGoals().active!!
        val next = demo.island.next
        val logged = demo.log(next, Status.Rest, "", demo = true).log(next+1, Status.Thriving, "", demo = true)
        assertEquals(next+2, logged.island.next)
    }
}
