package com.ibfavas.habitisle

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.*
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.layout.*
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val goalId = stringPreferencesKey("goalId")
private val goalTitle = stringPreferencesKey("goalTitle")
private val progressLabel = stringPreferencesKey("progressLabel")
private val seasonOrCategory = stringPreferencesKey("seasonOrCategory")
private val loggedToday = booleanPreferencesKey("loggedToday")
private val revision = longPreferencesKey("revision")
private val complete = booleanPreferencesKey("complete")

private val compact = DpSize(140.dp, 140.dp)
private val wide = DpSize(250.dp, 140.dp)
private val twilight = Color(0xff0e1319)
private val ink = Color(0xffeef1ee)
private val sage = Color(0xffb4bfb9)
private val moss = Color(0xff79c98c)
private val amber = Color(0xffe5a952)
private val Context.snapshotFile get() = AtomicFile(File(filesDir, "widget_active_island.png"))

// An existing Glance session recomposes without re-entering provideGlance.
private data class Frame(val revision: Long, val bitmap: Bitmap?)
private val liveFrame = mutableStateOf<Frame?>(null)

private fun Context.writeSnapshot(goals: Goals, goal: GoalWorld): Bitmap {
    val biome = goals.selectedBiome
    val sky = goals.skyMode
    val bitmap = widgetSnapshot(goal, biome, sky).asAndroidBitmap().copy(Bitmap.Config.RGB_565, false)
    val file = snapshotFile
    val output = file.startWrite()
    try {
        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
        file.finishWrite(output)
    } catch (e: Exception) {
        file.failWrite(output)
        throw e
    }
    return bitmap
}

internal suspend fun Context.publishWidget(goals: Goals) {
    val day = goals.effectiveDate(BuildConfig.DEBUG)
    val goal = goals.active?.let { active ->
        val updated = active.advanceTo(day)
        if (updated.islands == active.islands) active else updated
    }
    val update = maxOf(System.currentTimeMillis(), (liveFrame.value?.revision ?: 0L) + 1)
    val bitmap = try {
        if (goal != null) writeSnapshot(goals, goal) else null
    } catch (e: Exception) {
        Log.e("HabitIsle", "Widget snapshot unavailable", e)
        null
    }
    if (bitmap == null) snapshotFile.delete()
    liveFrame.value = Frame(update, bitmap)
    val stats = goal?.let(::Insights)
    val ids = GlanceAppWidgetManager(this).getGlanceIds(HabitIsleWidget::class.java)
    for (id in ids) {
        updateAppWidgetState(this, id) { prefs ->
            prefs.clear()
            prefs[revision] = update
            if (goal != null && stats != null) {
                prefs[goalId] = goal.id
                prefs[goalTitle] = goal.title
                prefs[progressLabel] = if (goal.durationType == Duration.Endless) "${stats.logged} days"
                    else "${stats.logged} / ${stats.total} days"
                prefs[seasonOrCategory] = if (goal.durationType == Duration.Year || goal.durationType == Duration.Endless)
                    goal.island.seasonLabel else goal.category.name
                prefs[loggedToday] = goal.loggedToday(day)
                prefs[complete] = goal.finished(day)
            }
        }
    }
    HabitIsleWidget().updateAll(this)
    if (ids.isNotEmpty()) scheduleMidnight()
}

class HabitIsleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HabitIsleWidget()
}

class HabitIsleWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(compact, wide))
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        // A widget may be added after the most recent app save, with no per-ID preferences yet.
        val initial = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        if (initial[revision] == null) context.calendarChanged()
        val bitmap = withContext(Dispatchers.IO) {
            // Only this app writes the 420px PNG. Decode once for both RemoteViews.
            try {
                context.snapshotFile.openRead().use { input ->
                    val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.RGB_565 }
                    val decoded = BitmapFactory.decodeStream(input, null, options) ?: return@use null
                    if (decoded.width > 420 || decoded.height > 420) null
                    else if (decoded.config == Bitmap.Config.RGB_565) decoded
                    else decoded.copy(Bitmap.Config.RGB_565, false)
                }
            } catch (_: java.io.IOException) { null }
        }
        provideContent {
            val data = currentState<Preferences>()
            val live = liveFrame.value
            val picture = when {
                data[revision] == initial[revision] -> bitmap
                live != null && live.revision == data[revision] -> live.bitmap
                else -> null
            }
            val open = actionStartActivity(context.checkInIntent(data[goalId]))
            Box(GlanceModifier.fillMaxSize().background(twilight).cornerRadius(20.dp).clickable(open),
                contentAlignment = Alignment.Center) {
                if (picture == null || data[goalId] == null) {
                    Caption("Open HabitIsle", 14, ink)
                } else if (LocalSize.current.width >= wide.width) {
                    WideCard(data, picture)
                } else CompactCard(data, picture)
            }
        }
    }
}

@Composable
private fun Caption(value: String, size: Int, color: Color, bold: Boolean = false) {
    Text(value, maxLines = 1, style = TextStyle(color = ColorProvider(color), fontSize = size.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal))
}

@Composable
private fun CompactCard(data: Preferences, picture: Bitmap) {
    val logged = data[loggedToday] == true
    Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
        Image(ImageProvider(picture), null, GlanceModifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Image(ImageProvider(R.drawable.widget_scrim), null, GlanceModifier.fillMaxWidth().height(74.dp),
            contentScale = ContentScale.FillBounds)
        Column(GlanceModifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp)) {
            Caption(data[goalTitle].orEmpty(), 14, ink, true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(GlanceModifier.size(7.dp).cornerRadius(4.dp).background(if (logged) moss else amber)) {}
                Spacer(GlanceModifier.width(5.dp))
                Caption(data[progressLabel].orEmpty().removeSuffix(" days").replace(" ", ""), 12, sage)
            }
        }
    }
}

@Composable
private fun WideCard(data: Preferences, picture: Bitmap) {
    val logged = data[loggedToday] == true
    Row(GlanceModifier.fillMaxSize().padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(ImageProvider(picture), null, GlanceModifier.defaultWeight().fillMaxHeight().cornerRadius(14.dp),
            contentScale = ContentScale.Fit)
        Spacer(GlanceModifier.width(10.dp))
        Column(GlanceModifier.defaultWeight()) {
            Caption(data[goalTitle].orEmpty(), 15, ink, true)
            Spacer(GlanceModifier.height(4.dp))
            Caption(data[progressLabel].orEmpty(), 12, sage)
            Caption(data[seasonOrCategory].orEmpty(), 12, sage)
            Spacer(GlanceModifier.height(9.dp))
            Box(GlanceModifier.background(if (logged) Color(0xff243d30) else Color(0xff352d22))
                .cornerRadius(16.dp).padding(horizontal = 10.dp, vertical = 5.dp)) {
                Caption(when {
                    logged -> "Logged ✓"
                    data[complete] == true -> "Complete"
                    else -> "Log today"
                }, 12, if (logged) moss else amber, true)
            }
        }
    }
}
