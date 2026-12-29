package com.ibfavas.habitisle

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val pill = RoundedCornerShape(50)

@Composable
internal fun LandingScreen(state: HabitState) {
    var preview by remember(state.biome) { mutableStateOf(state.biome) }
    var day by remember { mutableIntStateOf(23) }
    var auto by remember { mutableStateOf(true) }
    val example = remember { demoGoals().active!! }
    val cover = remember(day) {
        val tiles = example.island.tiles.map {
            when {
                it.index >= day -> it.copy(status = Status.Unlogged, note = "")
                it.status == Status.Unlogged -> it.copy(status = Status.Thriving)
                else -> it
            }
        }
        example.copy(islands = listOf(example.island.copy(tiles = tiles)))
    }
    LaunchedEffect(auto, state.sheet) {
        if (!auto || state.sheet != null) return@LaunchedEffect
        var direction = 1
        while (true) {
            delay(1550)
            if (day == 30) direction = -1
            if (day == 1) direction = 1
            day += direction
        }
    }
    val saved = state.goals.worlds.filterNot { it.archived }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sceneHeight = (maxHeight - if (saved.isEmpty()) 456.dp else 558.dp).coerceIn(260.dp, 505.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 18.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically) {
                HabitIsleWordmark(Modifier.weight(1f))
                Box(Modifier.heightIn(min = 48.dp).clip(pill).clickable(role = Role.Button) {
                    state.sheet = Sheet.Settings
                }, Alignment.Center) {
                    Label("Settings", 13, Ink, FontWeight.SemiBold,
                        Modifier.background(Color(0xff30291f), pill).padding(horizontal = 14.dp, vertical = 8.dp))
                }
            }
            IslandCanvas(cover, Modifier.fillMaxWidth().height(sceneHeight), biome = preview, sky = state.sky,
                onShowcaseTouch = { auto = false })
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                DaySlider(day) { auto = false; day = it }
                BiomeChoices(preview) {
                    auto = false
                    preview = it
                    state.preferences(biome = it)
                }
                Spacer(Modifier.height(16.dp))
                if (saved.isNotEmpty()) {
                    Label("Continue your islands", 16, Ink, FontWeight.SemiBold, serif = true)
                    Spacer(Modifier.height(8.dp))
                    val single = saved.size == 1
                    val scroll = if (single) Modifier else Modifier.horizontalScroll(rememberScrollState())
                    Row(Modifier.fillMaxWidth().then(scroll), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (goal in saved) key(goal.id) {
                            GoalCard(state, goal, if (single) Modifier.fillMaxWidth() else Modifier.width(195.dp))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Action("New goal", Modifier.weight(1.15f), primary = true) { state.newGoalSheet() }
                    Action("Try demo", Modifier.weight(1f)) { state.toggleDemo() }
                }
                Spacer(Modifier.height(19.dp))
                Label("Quick start", 14, Stone, FontWeight.Medium)
                Spacer(Modifier.height(7.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Preset.entries.forEach { preset ->
                        val days = preset.duration.cols * preset.duration.rows
                        Column(Modifier.weight(1f).heightIn(min = 62.dp).clip(radius).background(Surface)
                            .clickable(role = Role.Button) {
                                state.newGoalSheet(preset)
                            }
                            .padding(horizontal = 4.dp, vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Label(preset.title, 13, Ink, FontWeight.Medium)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Label("${days}d", 12, Stone)
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.heightIn(min = 48.dp).clickable { state.importFile() }, Alignment.Center) {
                        Label("Import backup", 13, Stone)
                    }
                    Spacer(Modifier.weight(1f))
                    Tool(Icon.Settings, color = Stone) { state.sheet = Sheet.Settings }
                }
            }
        }
    }
}

@Composable
private fun DaySlider(day: Int, onDay: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Label("Day $day", 17, Ink, FontWeight.SemiBold, Modifier.width(78.dp), serif = true)
        Canvas(Modifier.weight(1f).height(48.dp).semantics {
            contentDescription = "Preview day"
            progressBarRangeInfo = ProgressBarRangeInfo(day.toFloat(), 1f..30f, 28)
            setProgress { onDay(it.roundToInt().coerceIn(1,30)); true }
        }.onKeyEvent {
            if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
            when (it.key) {
                Key.DirectionRight -> onDay(minOf(30,day+1))
                Key.DirectionLeft -> onDay(maxOf(1,day-1))
                else -> return@onKeyEvent false
            }
            true
        }.focusable().pointerInput(Unit) {
            val inset = 9.dp.toPx()
            awaitEachGesture {
                val first = awaitFirstDown()
                fun choose(x: Float) {
                    onDay(1 + ((x-inset)/(size.width-2*inset).coerceAtLeast(1f)*29).roundToInt().coerceIn(0,29))
                }
                first.consume()
                choose(first.position.x)
                do {
                    val change = awaitPointerEvent().changes.first()
                    change.consume()
                    choose(change.position.x)
                } while (change.pressed)
            }
        }) {
            val inset = 9.dp.toPx()
            val bar = size.width - inset*2
            val thumb = Offset(inset + bar * (day-1)/29f, center.y)
            drawLine(Raised, Offset(inset,center.y), Offset(size.width-inset,center.y), 5.dp.toPx(), StrokeCap.Round)
            drawLine(Moss, Offset(inset,center.y), thumb, 5.dp.toPx(), StrokeCap.Round)
            drawCircle(Ink, 8.dp.toPx(), thumb)
        }
        Label("30",13,Stone,modifier = Modifier.padding(start = 10.dp))
    }
}

@Composable
internal fun BiomeChoices(selected: Biome, choose: (Biome) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Biome.entries.filterNot { it == Biome.SPRING_BLOSSOM }.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                pair.forEach { biome ->
                    val active = biome == selected
                    Row(Modifier.weight(1f).heightIn(min = 44.dp).clip(pill)
                        .background(if (active) biome.palette.leaf.copy(alpha = .24f) else Surface)
                        .clickable(role = Role.RadioButton) { choose(biome) }
                        .semantics { this.selected = active }
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Box(Modifier.size(10.dp).background(biome.palette.leaf, CircleShape))
                        Label(biome.label, 12, if (active) Ink else Color(0xffc0cbc6), FontWeight.Medium,
                            Modifier.weight(1f, fill = false))
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalCard(state: HabitState, goal: GoalWorld, modifier: Modifier) {
    val stats = remember(goal) { Insights(goal) }
    val logged = goal.loggedToday(state.day)
    val complete = goal.finished(state.day)
    val status = if (logged) "Logged today" else if (complete) "Complete" else "Due today"
    Column(modifier.clip(radius).background(Surface).clickable(role = Role.Button) { state.select(goal) }
        .padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label(goal.title, 14, weight = FontWeight.SemiBold, lines = 1)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(7.dp).background(if (logged || complete) Moss else Amber, CircleShape)
                        .semantics { contentDescription = status })
                    Label("${stats.logged} / ${stats.total} days", 12, Stone)
                }
            }
            Box(Modifier.size(48.dp).clip(radius).clickable(role = Role.Button) { state.edit(goal) }
                .semantics { contentDescription = "Edit goal, ${goal.title}" }, Alignment.Center) {
                Glyph(Icon.More, Stone, 19)
            }
        }
        Spacer(Modifier.height(3.dp))
        Box(Modifier.fillMaxWidth().padding(end = 8.dp).height(3.dp).clip(pill).background(Raised)) {
            Box(Modifier.fillMaxWidth(stats.logged.toFloat() / stats.total).fillMaxHeight().background(Moss))
        }
    }
}
