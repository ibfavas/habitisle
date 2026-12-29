package com.ibfavas.habitisle

import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.*
import kotlinx.datetime.LocalDate

interface ReminderScheduler {
    fun sync(goals: Goals)
    fun notificationsAllowed(): Boolean
    suspend fun requestPermission(): Boolean
    fun openNotificationSettings()
}

// Each tap, including a second tap on the same goal, is a separate request.
class CheckInRequest(val goalId: String)

interface FileActions {
    val imageSavedMessage: String get() = "Image saved."
    suspend fun openBackup(): String?
    suspend fun saveBackup(json: String): Boolean
    suspend fun saveCard(image: ImageBitmap, share: Boolean): Boolean
}

internal enum class Sheet { New, Edit, Goals, More, Atlas, Settings, Insights, Tile, Share, Import }

internal enum class Preset(val title: String, val category: Category, val duration: Duration) {
    Walk("Morning Walk", Category.Fitness, Duration.Month),
    Focus("Deep Focus", Category.Focus, Duration.TwoMonths),
    Sugar("No Sugar", Category.Custom, Duration.Season)
}

internal class HabitState(
    private val storage: StorageAdapter,
    val files: FileActions,
    private val scope: CoroutineScope,
    val isDebugBuild: Boolean = false,
    val reminders: ReminderScheduler? = null
) {
    private var personal by mutableStateOf(Goals(1, emptyList(), null))
    private var sample by mutableStateOf<Goals?>(null)
    var day by mutableStateOf(today())
        private set
    val debugDayOffset get() = if (isDebugBuild) personal.debugDayOffset else 0
    fun unlocked(goal: GoalWorld, i: Int) = goal.unlocked(i, day, demo)
    var opening by mutableStateOf(true)
        private set
    var preset by mutableStateOf<Preset?>(null)
        private set
    val biome get() = personal.selectedBiome
    val haptics get() = personal.haptics
    val ambientAudio get() = personal.ambientAudio
    val sky get() = personal.skyMode
    val demo get() = sample != null
    val goals get() = sample ?: personal
    val world get() = goals.active!!
    lateinit var editing: GoalWorld
        private set
    class CheckIn(val before: GoalWorld, val day: Int)
    var undo by mutableStateOf<CheckIn?>(null)
        private set
    var loading by mutableStateOf(true)
    var loadError by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var sheet by mutableStateOf<Sheet?>(null)
    var message by mutableStateOf<String?>(null)
    var pending by mutableStateOf<Goals?>(null)
    var tile by mutableIntStateOf(0)
    var noteFocus by mutableStateOf(false)
    var map by mutableStateOf(MapState())

    suspend fun load() {
        loading = true
        try {
            val (current, date) = withContext(Dispatchers.IO) {
                val raw = storage.read()
                val saved = raw?.let(::readGoals) ?: personal
                val date = saved.effectiveDate(isDebugBuild)
                val current = saved.advanceTo(date)
                // Persist the migration and any missed days together, through the atomic adapter.
                if (raw != null) {
                    val updated = current.toJson()
                    if (raw != updated) storage.write(updated)
                }
                current to date
            }
            day = date
            personal = current
            reminders?.sync(current)
            loadError = false
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            loadError = true
        } finally {
            loading = false
        }
    }

    fun refreshDate(offset: Int = debugDayOffset) {
        if (loading || loadError || busy) return
        val next = if (isDebugBuild) personal.copy(debugDayOffset = offset) else personal
        val date = next.effectiveDate(isDebugBuild)
        if (date == day && next == personal) return
        perform("Couldn’t update the calendar.") {
            val updated = withContext(Dispatchers.Default) { next.advanceTo(date) }
            val previous = personal.active?.activeIslandIndex
            savePersonal(updated)
            day = date
            undo = null
            if (!demo && (previous != updated.active?.activeIslandIndex || map.preview != null)) {
                map.motion?.cancel()
                map = MapState()
                if (sheet == Sheet.Tile) dismiss()
            }
        }
    }

    var dockRequest by mutableStateOf<CheckInRequest?>(null)

    fun openCheckIn(request: CheckInRequest) {
        val goal = personal.worlds.firstOrNull { it.id == request.goalId && !it.archived }
        if (goal == null) {
            home()
            message = "Goal no longer available."
            return
        }
        val date = personal.effectiveDate(isDebugBuild)
        val target = goal.advanceTo(date)
        commit(personal.select(target), personalOnly = true) {
            map.motion?.cancel()
            map = MapState()
            day = date
            opening = false
            dismiss()
            dockRequest = request
        }
    }

    fun dismiss() {
        sheet = null
        pending = null
    }

    fun edit(goal: GoalWorld) {
        editing = goal
        sheet = Sheet.Edit
    }

    fun manage(goal: GoalWorld, delete: Boolean = false) {
        val current = goals.worlds.first { it.id == goal.id }
        val edited = goal.copy(islands = current.islands, activeIslandIndex = current.activeIslandIndex)
        val next = goals.manage(if (!demo && current.archived && !edited.archived) edited.advanceTo(day) else edited, delete)
        val switched = next.activeId != goals.activeId
        commit(next) {
            dismiss()
            if (next.active == null) home()
            else if (switched) {
                map.motion?.cancel()
                map = MapState()
            }
        }
    }

    fun newGoalSheet(fill: Preset? = null) {
        preset = fill
        sheet = Sheet.New
    }

    fun back() {
        if (sheet != null) dismiss() else home()
    }

    fun home() {
        undo = null
        map.motion?.cancel()
        sample = null
        opening = true
        dismiss()
    }

    fun toggleDemo() {
        if (busy) return
        if (demo) return home()
        sample = demoGoals()
        opening = false
        map = MapState()
        dismiss()
    }

    private fun perform(failure: String, action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                action()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                message = failure
            } finally {
                busy = false
            }
        }
    }

    private suspend fun savePersonal(next: Goals) {
        withContext(Dispatchers.IO) { storage.write(next.toJson()) }
        personal = next
        reminders?.sync(next)
    }

    fun preferences(biome: Biome = personal.selectedBiome, sky: SkyMode = personal.skyMode,
                    haptics: Boolean = personal.haptics, ambientAudio: Boolean = personal.ambientAudio) =
        perform("Couldn’t save settings.") {
            savePersonal(personal.copy(selectedBiome = biome, skyMode = sky,
                haptics = haptics, ambientAudio = ambientAudio))
        }

    private fun commit(next: Goals, personalOnly: Boolean = false, after: () -> Unit) =
        perform("Couldn’t save changes.") {
            if (demo && !personalOnly) sample = next else {
                savePersonal(next)
                sample = null
                loadError = false
            }
            undo = null
            after()
        }

    fun create(goal: GoalWorld) {
        commit(personal.add(goal), personalOnly = true) {
            map = MapState()
            opening = false
            dismiss()
        }
    }

    fun browseIsland(index: Int) {
        if (busy) return
        val from = world
        val open = unlocked(from, index)
        if (index == from.activeIslandIndex || !open) {
            map.panToIsland(from, index, scope, open)
        } else {
            commit(goals.select(from.copy(activeIslandIndex = index))) {
                map.panToIsland(from, index, scope, open)
            }
        }
    }

    private fun locked(goal: GoalWorld, island: Int, index: Int, date: LocalDate): Boolean {
        val target = goal.islands[island].tiles[index]
        if (demo || target.editable(date)) return false
        message = "Day ${goal.dayNumber(island, index)} · Unlocks ${target.date}"
        return true
    }

    fun select(goal: GoalWorld, island: Int = goal.activeIslandIndex, focus: Int? = null,
               inspect: Int? = null, focusNote: Boolean = false) {
        if (busy || goal.archived) return
        if (inspect != null && locked(goal, island, inspect, personal.effectiveDate(isDebugBuild))) return
        if (!unlocked(goal, island)) return
        val changed = goal.id != world.id || island != world.activeIslandIndex
        fun finish() {
            if (changed || opening) {
                map.motion?.cancel()
                map = MapState()
            } else map.preview = null
            opening = false
            map.focus = focus
            if (inspect == null) dismiss() else {
                noteFocus = focusNote
                tile = inspect
                sheet = Sheet.Tile
            }
        }
        if (!changed) finish()
        else commit(goals.select(goal.copy(activeIslandIndex = island))) { finish() }
    }

    fun log(index: Int, status: Status, note: String, island: Int = world.activeIslandIndex) {
        if (busy) return
        val before = world
        val now = personal.effectiveDate(isDebugBuild)
        if (!demo && now != day) {
            refreshDate()
            return
        }
        if (locked(before, island, index, now)) return
        val target = if (island == before.activeIslandIndex) before else before.copy(activeIslandIndex = island)
        val restored = status == Status.Thriving && target.island.tiles[index].status != status &&
            target.previous(index)?.status == Status.Missed
        commit(goals.select(target.log(index, status, note, now, demo))) {
            dismiss()
            if (target !== before || map.preview != null) map = MapState()
            map.pulse = index.takeIf { restored }
            undo = CheckIn(before, before.dayNumber(island, index))
        }
    }

    fun expire(checkIn: CheckIn) {
        if (undo === checkIn) undo = null
    }

    fun undoCheckIn(checkIn: CheckIn) {
        if (undo !== checkIn || goals.activeId != checkIn.before.id) return
        // The snapshot includes the original status, note, calendar date and focused island.
        commit(goals.select(checkIn.before)) { map.pulse = null }
    }

    fun reminder(enabled: Boolean, hour: Int, minute: Int) =
        commit(goals.select(world.copy(reminderEnabled = enabled, reminderHour = hour, reminderMinute = minute))) {}

    fun importFile() = perform("Invalid or unreadable HabitIsle backup.") {
        val data = files.openBackup() ?: return@perform
        pending = withContext(Dispatchers.Default) { readGoals(data) }
        sheet = Sheet.Import
    }

    fun replace() = commit(checkNotNull(pending).copy(debugDayOffset = debugDayOffset)
        .advanceTo(day), personalOnly = true) {
        dismiss()
        map = MapState()
        opening = personal.active == null
        message = "Backup restored."
    }

    fun exportFile() = perform("Couldn’t export backup.") {
        if (files.saveBackup(goals.copy(debugDayOffset = 0).toJson())) message = "Backup saved."
    }

    fun exportCard(card: ImageBitmap, share: Boolean) = perform("Couldn’t export image.") {
        if (files.saveCard(card, share)) message = files.imageSavedMessage
    }
}
