package com.ibfavas.habitisle

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.withContext
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
private fun Heading(title: String) = Label(title, 14, Stone, FontWeight.Medium, Modifier.padding(top = 10.dp))

@Composable
private fun Choice(name: String, chosen: Boolean, action: () -> Unit) {
    Box(Modifier.clip(radius).background(if (chosen) Moss else Raised)
        .clickable(role = Role.RadioButton, onClick = action).semantics { selected = chosen }
        .heightIn(min = 46.dp).padding(horizontal = 15.dp), Alignment.Center) {
        Label(name, 14, if (chosen) OnMoss else Ink, FontWeight.Medium)
    }
}

@Composable
internal fun NewGoal(state: HabitState) {
    var title by remember { mutableStateOf(state.preset?.title.orEmpty()) }
    var category by remember { mutableStateOf(state.preset?.category ?: Category.Fitness) }
    var duration by remember { mutableStateOf(state.preset?.duration ?: Duration.Month) }
    Field(title, "Goal name", 80) { title = it }
    Categories(category) { category = it }
    Heading("Duration")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Duration.entries.forEach {
            Choice(it.label, duration == it) { duration = it }
        }
    }
    if (duration == Duration.Year) Label("Four seasons of 90 days.", 14, Stone)
    if (state.demo) Label("Creating a goal leaves demo.", 14, Amber)
    Spacer(Modifier.height(8.dp))
    Action("Create goal", primary = true, enabled = title.isNotBlank() && !state.busy) {
        state.create(newGoal(title, category, duration, startDate = state.day))
    }
}

@Composable
internal fun Inspector(state: HabitState) {
    val tile = state.world.island.tiles[state.tile]
    if (!state.demo && !tile.editable(state.day)) {
        Label("Unlocks ${tile.date}", 15, Stone)
        return
    }
    var status by remember(tile) { mutableStateOf(tile.status) }
    var note by remember(tile) { mutableStateOf(tile.note) }
    Label(tile.date.toString(),14,Stone)
    StatusDock(status) { status = it }
    val focus = remember { FocusRequester() }
    Field(note, "Add a note", 120, Modifier.focusRequester(focus)) { note = it }
    LaunchedEffect(tile) { if (state.noteFocus) focus.requestFocus() }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { Label("${note.length} / 120", 12, Stone) }
    Action("Save check-in", primary = true, enabled = status != Status.Unlogged && !state.busy) {
        state.log(tile.index, status, note)
    }
}

@Composable
internal fun Atlas(state: HabitState) {
    for (goal in state.goals.worlds.filterNot { it.archived }) {
        Heading(goal.title)
        for (island in goal.islands) {
            val open = state.unlocked(goal, island.index)
            val count = island.tiles.count { it.status != Status.Unlogged }
            val biome = goal.resolveIslandBiome(island.index, state.biome)
            val sky = state.sky
            val preview by produceState<ImageBitmap?>(null, goal.id, island, goal.category, biome, sky) {
                value = withContext(Dispatchers.Default) { islandThumbnail(goal, island.index, biome, sky) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(78.dp, 55.dp).clip(radius).background(Night)
                    .clickable(enabled = open) { state.select(goal, island.index) }) {
                    preview?.let { Image(it, biome.label, Modifier.fillMaxSize()) }
                }
                MenuRow(if (goal.hasSeasons) island.seasonTitle else goal.durationType.label,
                    detail = if (open) "$count / ${island.tiles.size} days" else if (state.demo) "Finish the previous island" else "Unlocks ${island.tiles.first().date}",
                    selected = goal.id == state.world.id && island.index == goal.activeIslandIndex, enabled = open) {
                    state.select(goal, island.index)
                }
            }
        }
    }
}

@Composable
private fun Counter(label: String, value: Int, max: Int, change: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Label(label,13, Stone)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tool(Icon.Back, Modifier.semantics { contentDescription = "Decrease $label" }) { change((value + max - 1) % max) }
            Label(value.toString().padStart(2,'0'),22)
            Tool(Icon.Next, Modifier.semantics { contentDescription = "Increase $label" }) { change((value + 1) % max) }
        }
    }
}

@Composable
internal fun Settings(state: HabitState) {
    if (state.isDebugBuild) {
        Heading("Developer tools")
        Label("${state.day} · +${state.debugDayOffset} days", 13, Stone)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Action("Simulate +1 day", Modifier.weight(1f), enabled = !state.busy) {
                state.refreshDate(state.debugDayOffset + 1)
            }
            Action("Reset day offset", Modifier.weight(1f), enabled = !state.busy && state.debugDayOffset != 0) {
                state.refreshDate(0)
            }
        }
        Label("Reset keeps recorded days.", 13, Stone)
    }
    Heading("Island biome")
    BiomeChoices(state.biome) { state.preferences(biome = it) }
    Heading("Sky")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SkyMode.entries.forEach { mode ->
            Choice(mode.name, mode == state.sky) { state.preferences(sky = mode) }
        }
    }
    Toggle("Haptics", state.haptics, !state.busy) { state.preferences(haptics = it) }
    Toggle("Ambient audio", state.ambientAudio, !state.busy) { state.preferences(ambientAudio = it) }
    if (!state.opening) {
        val g = state.world
        Reminder(g, state) { state.reminder(it.reminderEnabled, it.reminderHour, it.reminderMinute) }
    }
    val archived = state.goals.worlds.filter { it.archived }
    if (archived.isNotEmpty()) {
        Heading("Archived goals")
        for (goal in archived) MenuRow(goal.title, detail = "Edit or restore") { state.edit(goal) }
    }
    Heading("Local data")
    MenuRow("Export JSON", detail = if (state.demo) "Demo goals only" else "All personal goals") { state.exportFile() }
    MenuRow("Import JSON", detail = "Review before replacing goals") { state.importFile() }
    Action(if (state.demo) "Leave demo" else "Try demo") { state.toggleDemo() }
}

@Composable
private fun Reminder(g: GoalWorld, state: HabitState, change: (GoalWorld) -> Unit) {
    val scheduler = state.reminders?.takeUnless { state.demo }
    val scope = rememberCoroutineScope()
    var requesting by remember { mutableStateOf(false) }
    var denied by remember(g.id) { mutableStateOf(false) }
    val focused = LocalWindowInfo.current.isWindowFocused
    var allowed by remember(scheduler) { mutableStateOf(scheduler?.notificationsAllowed() != false) }
    LaunchedEffect(focused, scheduler) {
        if (focused) {
            allowed = scheduler?.notificationsAllowed() != false
            if (allowed) denied = false
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Label("Daily reminder", 16)
            Label("Uses local time.",13,Stone)
        }
        Switch(g.reminderEnabled && allowed, { enable ->
            if (!enable || scheduler == null) change(g.copy(reminderEnabled = enable))
            else scope.launch {
                requesting = true
                try {
                    allowed = scheduler.requestPermission()
                    denied = !allowed
                    if (allowed) change(g.copy(reminderEnabled = true))
                } finally {
                    requesting = false
                }
            }
        }, enabled = !state.busy && !requesting, modifier = Modifier.semantics { contentDescription = "Daily reminder" })
    }
    if (!allowed && scheduler != null && (denied || g.reminderEnabled)) {
        Label("Notifications are off.", 14, Amber)
        TextButton(onClick = scheduler::openNotificationSettings) { Label("Open notification settings", 14) }
    }
    if (g.reminderEnabled && allowed) {
        Row(Modifier.fillMaxWidth().background(Raised,radius).padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly) {
            Counter("Hour",g.reminderHour,24) { change(g.copy(reminderHour = it)) }
            Counter("Minute",g.reminderMinute,60) { change(g.copy(reminderMinute = it)) }
        }
    }

}

@Composable
internal fun Journal(state: HabitState) {
    val g = state.world
    val stats = remember(g) { Insights(g) }
    val dna = remember(g, state.map) {
        val index = Scene(g).focusedIsland(state.map.viewport, state.map.camera)
        analyzeIslandEcology(g, g.islands[index])
    }
    Column {
        Label(dna.archetype.title, 22, weight = FontWeight.SemiBold, serif = true)
        Label(dna.subtitle, 14, Stone)
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
        for ((label, value) in listOf("Complete" to "${stats.completion}%", "Streak" to "${stats.current}",
            "Best" to "${stats.best}", "Comebacks" to "${stats.comebacks}")) {
            Column {
                Label(value,23,weight = FontWeight.SemiBold, serif = true)
                Label(label,13,Stone)
            }
        }
    }
    Spacer(Modifier.height(4.dp))
    Row(Modifier.fillMaxWidth().height(10.dp).clip(radius).background(Raised)) {
        for (status in Status.entries) {
            val count = stats.counts[status.ordinal]
            if (count > 0) Box(Modifier.weight(count.toFloat()).fillMaxHeight().background(status.color))
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        statuses.forEach { status ->
            Label("${status.name} ${stats.counts[status.ordinal]}",13,status.color)
        }
    }
    Heading("Journal")
    if (stats.journal.isEmpty()) Label("No notes yet.",15,Stone)
    for ((island, tile) in stats.journal) {
        MenuRow(tile.note, detail = "${tile.date} · ${tile.status.name}") {
            state.select(g, island, focus = tile.index)
        }
    }
}

@Composable
private fun Categories(category: Category, choose: (Category) -> Unit) {
    Heading("Category")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Category.entries.forEach { Choice(it.name, category == it) { choose(it) } }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Label(label, 15, modifier = Modifier.weight(1f))
        Switch(checked, change, enabled = enabled, modifier = Modifier.semantics { contentDescription = label })
    }
}

private val destructive = Color(0xffffa293)

@Composable
internal fun EditGoal(state: HabitState) {
    val original = state.editing
    var draft by remember(original) { mutableStateOf(original) }
    var confirming by remember { mutableStateOf(false) }
    Field(draft.title, "Goal name", 80) { draft = draft.copy(title = it) }
    if (draft.title.isBlank()) Label("Enter a goal name.", 13, destructive)
    Categories(draft.category) { draft = draft.copy(category = it) }
    Heading("Island biome")
    if (draft.hasSeasons) Label("Spring → Summer → Autumn → Winter", 13, Stone)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Choice(if (draft.hasSeasons) "Seasonal (Auto)" else "Use default", draft.biomeOverride == null) { draft = draft.copy(biomeOverride = null) }
        for (biome in Biome.entries) {
            Choice(biome.label, draft.biomeOverride == biome) {
                draft = draft.copy(biomeOverride = biome)
            }
        }
    }
    Reminder(draft, state) { draft = it }
    Toggle("Archive", draft.archived, !state.busy) { draft = draft.copy(archived = it) }
    if (draft.archived) Label("Restore from Settings.", 13, Stone)
    Action("Save changes", primary = true, enabled = draft.title.isNotBlank() && !state.busy) {
        state.manage(draft.copy(title = draft.title.trim()))
    }
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(radius)
        .clickable(enabled = !state.busy, role = Role.Button) { confirming = true }, Alignment.Center) {
        Label("Delete goal", 15, destructive, FontWeight.Medium)
    }
    if (confirming) {
        val stats = remember(original) { Insights(original) }
        val days = if (stats.logged == 1) "1 logged day" else "${stats.logged} logged days"
        val count = original.islands.sumOf { island -> island.tiles.count { it.note.isNotBlank() } }
        val notes = if (count == 1) "1 note" else "$count notes"
        val where = if (state.demo) "from this demo" else "on this device"
        AlertDialog(onDismissRequest = { if (!state.busy) confirming = false }, containerColor = Raised,
            title = { Label("Delete ‘${original.title}’?", 21, serif = true) },
            text = {
                Column {
                    Label("Permanently removes $days and $notes $where.", 15, Ink)
                    TextButton({ state.exportFile() }, enabled = !state.busy) { Label("Export backup", 14, Stone) }
                    state.message?.let { Label(it, 13, Amber) }
                }
            },
            dismissButton = {
                TextButton({ confirming = false }, enabled = !state.busy) { Label("Cancel") }
            },
            confirmButton = {
                TextButton({ state.manage(original, delete = true) }, enabled = !state.busy) {
                    Label("Delete goal", 15, destructive, FontWeight.SemiBold)
                }
            })
    }
}
