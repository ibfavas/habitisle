package com.ibfavas.habitisle

import kotlinx.serialization.json.Json
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus

interface StorageAdapter {
    fun read(): String?
    fun write(json: String)
}

expect fun fileStorage(directory: String): StorageAdapter

// ignoreUnknownKeys drops the retired isPro flag found in saves and backups
// written before every feature became free.
private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

fun Goals.toJson(): String = json.encodeToString(this)

fun readGoals(data: String): Goals {
    val goals = json.decodeFromString<Goals>(data)
    require(goals.version == 1)
    val ids = goals.worlds.map { it.id }.toSet()
    require(ids.size == goals.worlds.size)
    require(if (goals.worlds.all { it.archived }) goals.activeId == null else goals.active?.archived == false)
    fun valid(value: String, size: Int) = value.isNotBlank() && value.length <= size && value == value.singleLine()
    require(goals.debugDayOffset >= 0)
    val worlds = goals.worlds.map { world ->
        require(valid(world.id, 128) && valid(world.title, 80))
        require(world.reminderHour in 0..23 && world.reminderMinute in 0..59)
        val duration = world.durationType
        require(when (duration) {
            Duration.Year -> world.islands.size == 4
            Duration.Endless -> world.islands.isNotEmpty()
            else -> world.islands.size == 1
        })
        require(world.activeIslandIndex in world.islands.indices)
        // Old saves used date for the check-in timestamp and null for empty tiles.
        // Once anchored, a goal keeps its original local dates across time zone changes.
        val legacy = world.startDate == null
        val start = world.startDate ?: world.createdAt.localDate()
        val islands = world.islands.mapIndexed { i, island ->
            require(island.index == i && valid(island.seasonLabel, 40))
            require(island.cols == duration.cols && island.rows == duration.rows)
            require(island.tiles.size == duration.cols * duration.rows)
            val tiles = island.tiles.mapIndexed { j, tile ->
                require(tile.index == j && tile.note.length <= 120 && tile.note == tile.note.singleLine())
                val date = start.plus(i * island.tiles.size + j, DateTimeUnit.DAY)
                if (legacy) {
                    require((tile.status == Status.Unlogged) == (tile.date == null))
                    tile.copy(date = date, recordedOn = tile.date?.takeIf { it != date })
                } else {
                    require(tile.date == date)
                    tile
                }
            }
            if (i > 0 && (i == world.activeIslandIndex || tiles.any { it.status != Status.Unlogged })) {
                // The final day of the preceding season may still be in its grace window.
                val prior = world.islands[i - 1].tiles
                require(prior.take(if (legacy) prior.size else prior.lastIndex).none { it.status == Status.Unlogged })
            }
            if (legacy && duration == Duration.Endless) require((island.next >= 0) == (i == world.islands.lastIndex))
            if (legacy) island.copy(tiles = tiles) else island
        }
        if (legacy) world.copy(islands = islands, startDate = start) else world
    }
    return goals.copy(worlds = worlds)
}
