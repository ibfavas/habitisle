package com.ibfavas.habitisle

import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.semantics.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlin.time.Clock
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val palette = darkColorScheme(
    background = Night, surface = Surface, onSurface = Ink, onBackground = Ink,
    surfaceContainer = Raised, primary = Moss, onPrimary = OnMoss,
    onSurfaceVariant = Stone, secondary = Amber, outline = Stone
)

@Composable
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
fun App(storage: StorageAdapter, files: FileActions, isDebugBuild: Boolean = false,
        reminders: ReminderScheduler? = null, hostActive: Boolean = true,
        checkIn: CheckInRequest? = null, onCheckInHandled: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val state = remember(storage, files) {
        HabitState(storage, files, scope, isDebugBuild, reminders)
    }
    LaunchedEffect(state) { state.load() }
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(state, focused, state.loading) {
        if (state.loading) return@LaunchedEffect
        while (true) {
            state.refreshDate()
            val midnight = today().plus(1, DateTimeUnit.DAY).atStartOfDayIn(TimeZoneContext.System.currentTimeZone())
            // Also recheck after a clock or time zone change while the app stays open.
            delay((midnight - Clock.System.now()).inWholeMilliseconds.coerceIn(250L, 60_000L))
        }
    }
    LaunchedEffect(checkIn, state.loading, state.loadError, state.busy) {
        if (checkIn != null && !state.loading && !state.loadError && !state.busy) {
            state.openCheckIn(checkIn)
            onCheckInHandled()
        }
    }
    val feedback = LocalHapticFeedback.current
    LaunchedEffect(state.undo) {
        val checkIn = state.undo ?: return@LaunchedEffect
        if (state.haptics) feedback.performHapticFeedback(HapticFeedbackType.Confirm)
        delay(4000)
        state.expire(checkIn)
    }
    if (state.ambientAudio && !state.loading && hostActive) {
        val active = state.goals.active
        val health = remember(active) { active?.let { Insights(it).health } ?: 70 }
        AmbientAudio(state.sky, health)
    }
    @Suppress("DEPRECATION")
    BackHandler(enabled = state.sheet != null || !state.opening, onBack = state::back)
    LaunchedEffect(state.message) {
        if (state.message != null) {
            delay(3200)
            state.message = null
        }
    }
    MaterialTheme(colorScheme = palette, typography = HabitIsleTypography()) {
        Box(Modifier.fillMaxSize().background(Night).windowInsetsPadding(WindowInsets.safeDrawing)) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = Moss)
                state.loadError -> Column(Modifier.align(Alignment.Center).padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Label("Couldn’t open saved goals.", 20)
                    Label("Local data left untouched.", 15, Stone)
                    Action("Retry", primary = true) { scope.launch { state.load() } }
                    Action("Import backup") { state.importFile() }
                }
                state.opening -> LandingScreen(state)
                else -> Home(state)
            }
            if (state.sheet == null) {
                state.message?.let {
                    Label(it, 14, modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp)
                        .background(Raised,radius).padding(14.dp))
                }
            }
        }
        state.sheet?.let { Panels(state, it) }
    }
}

@Composable
private fun Home(state: HabitState) {
    val world = state.world
    val island = world.island
    val map = state.map
    val stats = remember(world) { Insights(world) }
    val target = if (state.demo) island.tiles.getOrNull(island.next)?.let { JournalEntry(island.index, it) }
        else world.entryOn(state.day)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(radius).clickable(role = Role.Button) { state.home() }
                .semantics { contentDescription = "Opening screen" }, Alignment.Center) {
                HabitIsleMark(Modifier.size(31.dp))
            }
            Row(Modifier.weight(1f).heightIn(min = 50.dp).clip(radius).clickable { state.sheet = Sheet.Goals },
                verticalAlignment = Alignment.CenterVertically) {
                Label(world.title, 20, Ink, FontWeight.SemiBold, Modifier.weight(1f, fill = false), serif = true, lines = 1)
                Spacer(Modifier.width(6.dp))
                Glyph(Icon.Down, Stone, 18)
            }
            Tool(Icon.Insights) { state.sheet = Sheet.Insights }
            Tool(Icon.Share) { state.sheet = Sheet.Share }
            Tool(Icon.More) { state.sheet = Sheet.More }
        }
        if (world.hasSeasons) SeasonTabs(state)
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.demo) Label("Demo", 13, Amber, FontWeight.Medium)
            Label(if (world.durationType == Duration.Endless) "${stats.logged} days"
                else "${stats.logged} / ${stats.total} days", 13, Stone)
            Spacer(Modifier.weight(1f))
            Label(world.category.name, 13, Stone)
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            IslandCanvas(world, Modifier.fillMaxSize(), map, state.biome, state.sky,
                highlight = target?.takeIf { it.tile.status == Status.Unlogged }) { i, tile ->
                state.select(world, i, inspect = tile)
            }
            val moved by remember(map) { derivedStateOf { map.moved } }
            if (moved) Tool(Icon.Reset, Modifier.align(Alignment.BottomEnd).padding(10.dp), Stone) { map.reset() }
            androidx.compose.animation.AnimatedVisibility(!map.touched && state.undo == null, Modifier.align(Alignment.BottomCenter).padding(bottom = 25.dp),
                exit = fadeOut()) { Label("Drag to pan · Pinch to zoom", 13, Stone) }
            state.undo?.let { checkIn ->
                Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
                    .background(Raised, radius).padding(start = 16.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
                    Label("Day ${checkIn.day} logged", 14)
                    TextButton({ state.undoCheckIn(checkIn) }, enabled = !state.busy) {
                        Label("Undo", 14, Amber, FontWeight.SemiBold)
                    }
                }
            }
        }
        val dock = remember { FocusRequester() }
        val glow = remember { Animatable(0f) }
        LaunchedEffect(state.dockRequest) {
            if (state.dockRequest == null) return@LaunchedEffect
            dock.requestFocus()
            glow.snapTo(.22f)
            glow.animateTo(0f, tween(1200))
            state.dockRequest = null
        }
        Column(Modifier.fillMaxWidth().focusRequester(dock).focusable()
            .background(lerp(Surface, Moss, glow.value), RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .padding(horizontal = 18.dp).padding(top = 19.dp, bottom = 22.dp)) {
            CheckInDock(state, target)
        }
    }
}

@Composable
private fun CheckInDock(state: HabitState, target: JournalEntry?) {
    val world = state.world
    val day = state.day
    if (state.demo && state.map.preview != null) {
        Label("Finish the previous island first.", 15, Stone)
        Spacer(Modifier.height(14.dp))
        Action("Return to ${world.island.seasonLabel}") { state.browseIsland(world.activeIslandIndex) }
        return
    }
    if (!state.demo) {
        val yesterday = world.entryOn(day.minus(1, DateTimeUnit.DAY))
        if (yesterday != null && yesterday.tile.status == Status.Unlogged) {
            val number = world.dayNumber(yesterday.island, yesterday.tile.index)
            TextButton({ state.select(world, yesterday.island, inspect = yesterday.tile.index) },
                modifier = Modifier.background(Raised, CircleShape)) {
                Label("Log yesterday (Day $number)", 13, Amber)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    if (target == null) {
        val start = checkNotNull(world.startDate)
        if (!state.demo && day < start) {
            Label("Day 1 · Unlocks $start", 16, Stone)
            return
        }
        Label("Island complete", 21, weight = FontWeight.Medium)
        Spacer(Modifier.height(16.dp))
        if (state.demo && state.unlocked(world, world.activeIslandIndex + 1)) {
            Action("Next island", primary = true) { state.browseIsland(world.activeIslandIndex + 1) }
        } else Action("Share card", primary = true) { state.sheet = Sheet.Share }
        return
    }
    val (section, tile) = target
    val number = world.dayNumber(section, tile.index)
    fun inspect(note: Boolean) = state.select(world, section, inspect = tile.index, focusNote = note)
    if (tile.status == Status.Unlogged) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label("Day $number", 21, Ink, FontWeight.SemiBold, serif = true)
                Label(tile.date.toString(), 13, Stone)
            }
            TextButton({ inspect(true) }) {
                Glyph(Icon.Edit, Stone, 17)
                Spacer(Modifier.width(7.dp))
                Label("Add note", 14, Stone)
            }
        }
        Spacer(Modifier.height(16.dp))
        StatusDock(null) { status -> state.log(tile.index, status, tile.note, section) }
    } else {
        Label("Logged today · ${tile.status.name}", 20, Ink, FontWeight.SemiBold, serif = true)
        val final = world.durationType != Duration.Endless && number == world.islands.size * world.island.tiles.size
        Label(if (final) "Final day" else "Next tile unlocks tomorrow", 13, Stone)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Action("Edit", Modifier.weight(1f)) { inspect(false) }
            Action("Note", Modifier.weight(1f)) { inspect(true) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Panels(state: HabitState, panel: Sheet) {
    val title = when (panel) {
        Sheet.New -> "New goal"
        Sheet.Edit -> "Edit goal"
        Sheet.Goals -> "Goals"
        Sheet.More -> "More"
        Sheet.Atlas -> "World atlas"
        Sheet.Settings -> "Settings"
        Sheet.Insights -> "Insights & journal"
        Sheet.Share -> "Share island"
        Sheet.Tile -> "Day ${state.world.activeIslandIndex * state.world.island.tiles.size + state.tile + 1}"
        Sheet.Import -> "Restore backup?"
    }
    val sheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Expanded, SheetValue.Hidden))
    ModalBottomSheet(onDismissRequest = state::dismiss, sheetState = sheetState,
        containerColor = Surface, scrimColor = Color.Black.copy(alpha = .54f), dragHandle = null) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 10.dp, bottom = 22.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Label(title, 23, weight = FontWeight.Medium, modifier = Modifier.weight(1f), serif = true)
                Tool(Icon.Close, color = Stone) { state.dismiss() }
            }
            state.message?.let {
                if (panel == Sheet.Share) Snackbar(containerColor = Raised, contentColor = Ink) { Label(it, 14) }
                else Label(it, 14, Amber, modifier = Modifier.padding(vertical = 6.dp))
            }
            Spacer(Modifier.height(12.dp))
            key(panel) {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (panel) {
                        Sheet.New -> NewGoal(state)
                        Sheet.Edit -> EditGoal(state)
                        Sheet.Goals -> {
                            state.goals.worlds.filterNot { it.archived }.forEach { goal ->
                                MenuRow(goal.title, detail = "${goal.category.name} · ${goal.durationType.label}",
                                    selected = state.world.id == goal.id) { state.select(goal) }
                            }
                            Action("New goal") { state.newGoalSheet() }
                        }
                        Sheet.More -> {
                            MenuRow("Edit goal", Icon.Edit) { state.edit(state.world) }
                            MenuRow("New goal", Icon.Plus) { state.newGoalSheet() }
                            MenuRow("World atlas", Icon.Atlas) { state.sheet = Sheet.Atlas }
                            MenuRow("Settings", Icon.Settings) { state.sheet = Sheet.Settings }
                            if (state.demo) Action("Leave demo") { state.toggleDemo() }
                        }
                        Sheet.Atlas -> Atlas(state)
                        Sheet.Tile -> Inspector(state)
                        Sheet.Settings -> Settings(state)
                        Sheet.Insights -> Journal(state)
                        Sheet.Share -> SharePanel(state)
                        Sheet.Import -> {
                            val count = state.pending!!.worlds.size
                            Label("This replaces all personal goals with $count from the backup.", 15, Stone)
                            Action("Replace goals", primary = true, enabled = !state.busy) { state.replace() }
                            Action("Cancel") { state.dismiss() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonTabs(state: HabitState) {
    val world = state.world
    val selected = state.map.preview ?: world.activeIslandIndex
    val scroll = rememberLazyListState()
    LaunchedEffect(selected) {
        if (scroll.layoutInfo.visibleItemsInfo.none { it.index == selected && it.offset >= 0 &&
                it.offset + it.size <= scroll.layoutInfo.viewportEndOffset }) {
            scroll.animateScrollToItem(selected)
        }
    }
    LazyRow(Modifier.fillMaxWidth(), state = scroll, contentPadding = PaddingValues(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        items(world.islands.size) { index ->
            val active = selected == index
            val label = if (world.durationType == Duration.Year) world.islands[index].seasonLabel else "Island ${index + 1}"
            Box(Modifier.heightIn(min = 44.dp).clip(radius).clickable(role = Role.Tab) { state.browseIsland(index) }
                .semantics {
                    this.selected = active
                    if (!state.unlocked(world, index)) stateDescription = "Preview only"
                }, Alignment.Center) {
                val biome = world.resolveIslandBiome(index, state.biome)
                Row(Modifier.background(if (active) Raised else Color.Transparent, radius)
                    .padding(horizontal = 9.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(6.dp).background(biome.palette.leaf, CircleShape))
                    Label(label, 13, if (active) Ink else Stone, FontWeight.Medium)
                }
            }
        }
    }
}
