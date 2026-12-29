package com.ibfavas.habitisle

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import kotlin.uuid.Uuid

@Serializable
enum class Category {
    @SerialName("fitness") Fitness, @SerialName("focus") Focus,
    @SerialName("mindfulness") Mindfulness, @SerialName("custom") Custom
}

@Serializable
enum class Duration(val label: String, val cols: Int, val rows: Int) {
    @SerialName("30d") Month("30 days", 5, 6),
    @SerialName("60d") TwoMonths("60 days", 6, 10),
    @SerialName("90d") Season("90 days", 9, 10),
    @SerialName("1y") Year("1 year", 9, 10),
    @SerialName("endless") Endless("Endless", 9, 10)
}

@Serializable
enum class Status {
    @SerialName("thriving") Thriving, @SerialName("partial") Partial,
    @SerialName("rest") Rest, @SerialName("missed") Missed,
    @SerialName("unlogged") Unlogged
}

@Serializable
data class DayTile(val index: Int, val date: LocalDate?, val status: Status, val note: String,
                   val recordedOn: LocalDate? = null) {
    fun editable(day: LocalDate) = status != Status.Unlogged || checkNotNull(date) <= day
}

@Serializable
data class Island(
    val index: Int, val seasonLabel: String, val cols: Int, val rows: Int, val tiles: List<DayTile>
) {
    val next get() = tiles.indexOfFirst { it.status == Status.Unlogged }
    fun neighbors(i: Int) = buildList {
        if (i >= cols) add(i - cols)
        if (i + cols < tiles.size) add(i + cols)
        if (i % cols != 0) add(i - 1)
        if (i % cols != cols - 1) add(i + 1)
    }
}

private fun Duration.island(index: Int, start: LocalDate): Island {
    val label = if (this == Duration.Year || this == Duration.Endless)
        listOf("Spring", "Summer", "Autumn", "Winter")[index % 4] else "Island 1"
    return Island(index, label, cols, rows, List(cols * rows) {
        DayTile(it, start.plus(index * cols * rows + it, DateTimeUnit.DAY), Status.Unlogged, "")
    })
}

internal fun Instant.localDate() = toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date
fun today() = Clock.System.now().localDate()

@Serializable
data class GoalWorld(
    val id: String, val title: String, val category: Category, val durationType: Duration,
    val createdAt: Instant, val activeIslandIndex: Int, val islands: List<Island>,
    val reminderEnabled: Boolean = false, val reminderHour: Int = 9, val reminderMinute: Int = 0,
    val archived: Boolean = false, val biomeOverride: Biome? = null,
    val startDate: LocalDate? = null
) {
    val island get() = islands[activeIslandIndex]
    fun unlocked(i: Int, day: LocalDate = today(), demo: Boolean = false): Boolean {
        if (i !in islands.indices) return false
        if (demo) return i == 0 || islands[i - 1].next < 0
        return i == 0 || islands[i].tiles.first().editable(day) ||
            islands[i].tiles.any { it.status != Status.Unlogged }
    }

    fun dayNumber(i: Int, tile: Int) = i * durationType.cols * durationType.rows + tile + 1

    fun entryOn(day: LocalDate): JournalEntry? {
        val offset = checkNotNull(startDate).daysUntil(day)
        if (offset < 0) return null
        val size = durationType.cols * durationType.rows
        val section = islands.getOrNull(offset / size) ?: return null
        val tile = section.tiles[offset % size]
        return if (tile.date == day) JournalEntry(section.index, tile) else null
    }

    fun finished(day: LocalDate) = durationType != Duration.Endless && day > checkNotNull(islands.last().tiles.last().date)
    fun loggedToday(day: LocalDate) = entryOn(day)?.tile?.let { it.status != Status.Unlogged } == true

    fun advanceTo(day: LocalDate): GoalWorld {
        if (archived) return this
        val start = checkNotNull(startDate)
        val yesterday = day.minus(1, DateTimeUnit.DAY)
        val size = durationType.cols * durationType.rows
        val offset = start.daysUntil(day)
        val count = if (durationType == Duration.Endless) maxOf(islands.size, offset / size + 1) else islands.size
        val updated = List(count) { i ->
            val section = islands.getOrNull(i) ?: durationType.island(i, start)
            if (section.tiles.none { it.status == Status.Unlogged && checkNotNull(it.date) < yesterday }) section
            else section.copy(tiles = section.tiles.map {
                if (it.status == Status.Unlogged && checkNotNull(it.date) < yesterday) it.copy(status = Status.Missed)
                else it
            })
        }
        return copy(islands = updated, activeIslandIndex = (offset / size).coerceIn(updated.indices))
    }

    fun previous(i: Int) = if (i > 0) island.tiles[i - 1] else islands.getOrNull(activeIslandIndex - 1)?.tiles?.last()

    fun log(i: Int, status: Status, note: String, date: LocalDate = today(), demo: Boolean = false): GoalWorld {
        require(status != Status.Unlogged)
        val old = island.tiles[i]
        require(demo || old.editable(date)) { "Future day" }
        val tile = old.copy(status = status, note = note.singleLine().trim().take(120))
        val updated = island.copy(tiles = island.tiles.toMutableList().apply { set(i, tile) })
        val all = islands.toMutableList()
        all[activeIslandIndex] = updated
        if (demo && durationType == Duration.Endless && activeIslandIndex == all.lastIndex && updated.next < 0)
            all.add(durationType.island(all.size, checkNotNull(startDate)))
        return copy(islands = all)
    }
}

fun String.singleLine() = map { if (it in "\r\n\u2028\u2029") ' ' else it }.joinToString("")

fun newGoal(
    title: String, category: Category, duration: Duration,
    id: String = Uuid.random().toString(), createdAt: Instant = Clock.System.now(),
    startDate: LocalDate = createdAt.localDate()
): GoalWorld {
    require(title.isNotBlank() && title.length <= 80 && title == title.singleLine())
    return GoalWorld(id, title.trim(), category, duration, createdAt, 0,
        List(if (duration == Duration.Year) 4 else 1) { duration.island(it, startDate) }, startDate = startDate)
}

@Serializable
enum class Biome(val label: String) {
    Forest("Twilight Forest"), Kyoto("Kyoto Autumn"), Nordic("Nordic Snow"), Mars("Mars Terraform"),
    SPRING_BLOSSOM("Spring Blossom")
}

internal val GoalWorld.hasSeasons get() = durationType == Duration.Year || durationType == Duration.Endless
internal val Island.seasonTitle get() = "$seasonLabel · Island ${index + 1}"

internal fun GoalWorld.resolveIslandBiome(islandIndex: Int, globalBiome: Biome): Biome {
    biomeOverride?.let { return it }
    if (!hasSeasons) return globalBiome
    return when (islandIndex % 4) {
        0 -> Biome.SPRING_BLOSSOM
        1 -> Biome.Forest
        2 -> Biome.Kyoto
        else -> Biome.Nordic
    }
}

@Serializable
enum class SkyMode { Auto, Sunrise, Night, Rain }

@Serializable
data class Goals(
    val version: Int, val worlds: List<GoalWorld>, val activeId: String?,
    val selectedBiome: Biome = Biome.Forest, val skyMode: SkyMode = SkyMode.Auto,
    val haptics: Boolean = true, val ambientAudio: Boolean = false, val debugDayOffset: Int = 0
) {
    val active get() = worlds.find { it.id == activeId }
    fun effectiveDate(isDebugBuild: Boolean, local: LocalDate = today()) =
        if (isDebugBuild) local.plus(debugDayOffset, DateTimeUnit.DAY) else local
    fun advanceTo(day: LocalDate) = copy(worlds = worlds.map { it.advanceTo(day) })
    fun select(goal: GoalWorld) = copy(worlds = worlds.map { if (it.id == goal.id) goal else it }, activeId = goal.id)
    fun add(goal: GoalWorld) = copy(worlds = worlds + goal, activeId = goal.id)

    fun manage(goal: GoalWorld, delete: Boolean = false): Goals {
        val index = worlds.indexOfFirst { it.id == goal.id }
        require(index >= 0)
        val updated = worlds.toMutableList()
        if (delete) updated.removeAt(index) else updated[index] = goal
        val active = updated.find { it.id == activeId && !it.archived }
            ?: updated.drop(index).firstOrNull { !it.archived }
            ?: updated.firstOrNull { !it.archived }
        return copy(worlds = updated, activeId = active?.id)
    }
}

data class JournalEntry(val island: Int, val tile: DayTile)
class Insights(world: GoalWorld) {
    val counts = IntArray(Status.entries.size)
    val journal: List<JournalEntry>
    val total = world.islands.sumOf { it.tiles.size }
    val logged get() = total - counts[Status.Unlogged.ordinal]
    val completion get() = (100f * logged / total).roundToInt()
    val health: Int
    var current = 0
        private set
    var best = 0
        private set
    var comebacks = 0
        private set

    init {
        val entries = mutableListOf<JournalEntry>()
        var last = Status.Unlogged
        for (island in world.islands) for (tile in island.tiles) {
            val s = tile.status
            counts[s.ordinal]++
            if (s != Status.Unlogged) {
                if (last == Status.Missed && s == Status.Thriving) comebacks++
                current = if (s == Status.Missed) 0 else if (last == Status.Unlogged) 1 else current + 1
                best = maxOf(best, current)
                if (tile.note.isNotBlank()) entries.add(JournalEntry(island.index, tile))
            }
            last = s
        }
        journal = entries.sortedBy { it.tile.date }
        val good = counts[Status.Thriving.ordinal] + counts[Status.Rest.ordinal]
        val measured = good + counts[Status.Missed.ordinal]
        health = if (logged == 0) 0 else if (measured == 0) 65 else (100f * good / measured).roundToInt()
    }
}

fun demoGoals(now: Instant = Clock.System.now()): Goals {
    val date = now.toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date
    val walks = mapOf(
        3 to (Status.Partial to "A short loop before breakfast."),
        6 to (Status.Rest to "A slow Sunday."),
        11 to (Status.Missed to "Late meeting."),
        12 to (Status.Missed to ""), 13 to (Status.Missed to ""),
        14 to (Status.Thriving to "Back on the trail."),
        17 to (Status.Partial to "Ten minutes in the rain."),
        20 to (Status.Rest to "Stretching instead."),
        23 to (Status.Missed to ""), 24 to (Status.Missed to "A busy morning."),
        25 to (Status.Thriving to "Caught the sunrise.")
    )
    fun populate(title: String, category: Category, duration: Duration, id: String, count: Int): GoalWorld {
        val world = newGoal(title, category, duration, id, now - count.days, date.minus(count, DateTimeUnit.DAY))
        val islands = world.islands.map { island ->
            island.copy(tiles = island.tiles.map { tile ->
                val day = island.index * island.tiles.size + tile.index
                if (day >= count) tile else {
                    val (status, note) = if (world.category == Category.Fitness)
                        walks[day] ?: (Status.Thriving to "")
                    else when {
                        day % 7 == 6 -> Status.Rest
                        day % 19 == 4 -> Status.Missed
                        day % 5 == 2 -> Status.Partial
                        else -> Status.Thriving
                    } to if (day % 11 == 0) "Two focused sessions before lunch." else ""
                    tile.copy(status = status, note = note)
                }
            })
        }
        return world.copy(islands = islands, activeIslandIndex = count / islands.first().tiles.size)
    }
    val fitness = populate("Morning walks", Category.Fitness, Duration.Month, "demo-walk", 26)
    val focus = populate("Deep work", Category.Focus, Duration.Year, "demo-focus", 124)
    return Goals(1, listOf(fitness, focus), fitness.id)
}
