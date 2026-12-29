package com.ibfavas.habitisle

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.gestures.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.exp
import kotlin.math.pow

internal class MapState {
    var camera by mutableStateOf(Camera())
    var touched by mutableStateOf(false)
    var preview by mutableStateOf<Int?>(null)
    var viewport by mutableStateOf(Size.Zero)
    val moved get() = camera.pan.getDistanceSquared() > 1f || kotlin.math.abs(camera.zoom - 1f) > .001f
    var focus by mutableStateOf<Int?>(null)
    var pulse by mutableStateOf<Int?>(null)
    var motion: Job? = null
    fun panToIsland(from: GoalWorld, index: Int, scope: kotlinx.coroutines.CoroutineScope, open: Boolean) {
        motion?.cancel()
        touched = true
        val delta = Scene(from).center(index) * Viewport(viewport, from.island).scale
        preview = index.takeUnless { open }
        // An unlocked selection rebases the scene. Keep the current screen position until the flight starts.
        if (preview == null) camera = camera.copy(pan = camera.pan + delta * camera.zoom)
        val start = camera
        val target = if (preview == null) Offset.Zero else -delta
        motion = scope.launch {
            animate(0f, 1f, animationSpec = tween(540)) { t, _ ->
                camera = Camera(start.pan + (target - start.pan) * t, start.zoom + (1f - start.zoom) * t)
            }
            camera = Camera(target)
        }
    }

    fun reset() {
        preview = null
        motion?.cancel()
        focus = null
        camera = Camera()
        touched = true
    }
}

@Composable
internal fun IslandCanvas(world: GoalWorld, modifier: Modifier, map: MapState? = null,
                          biome: Biome = Biome.Forest, sky: SkyMode = SkyMode.Auto,
                          highlight: JournalEntry? = null,
                          onShowcaseTouch: (() -> Unit)? = null,
                          onTile: (Int, Int) -> Unit = { _, _ -> }) {
    val mode = remember(sky) { sky.resolved() }
    val art = remember(world, biome, sky) {
        IslandArt(Scene(world), world.resolveIslandBiome(world.activeIslandIndex, biome), sky)
    }
    val focusedIndex by remember(art, map) {
        derivedStateOf {
            if (sky == SkyMode.Auto && map != null) art.scene.focusedIsland(map.viewport, map.camera)
            else world.activeIslandIndex
        }
    }
    val palette = world.resolveIslandBiome(focusedIndex, biome).palette
    val type = art.scene.profile(focusedIndex).archetype
    val horizon = animateColorAsState(palette.ecologyHorizon(sky, mode, type), tween(680))
    val sea = animateColorAsState(palette.ecologySea(type), tween(680))
    val backdrop = remember { derivedStateOf { Backdrop(horizon.value, sea.value) } }
    val scope = rememberCoroutineScope()
    val onTap by rememberUpdatedState(onTile)
    val time = remember { mutableFloatStateOf(0f) }
    val wave = remember { mutableStateOf<Wave?>(null) }
    val focused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(focused, mode, map) {
        if (!focused) return@LaunchedEffect
        val start = withFrameNanos { it } - (time.floatValue * 1e9).toLong()
        while (true) {
            withFrameNanos { time.floatValue = (it - start) / 1_000_000_000f }
            // Camera gestures and wave animations independently invalidate the draw pass.
            if (wave.value == null && map?.motion?.isActive != true) delay(if (mode == SkyMode.Rain) 24 else 48)
        }
    }
    LaunchedEffect(map?.pulse) {
        wave.value = null
        val i = map?.pulse ?: return@LaunchedEffect
        animate(0f, 1f, animationSpec = tween(1600)) { t, _ -> wave.value = Wave(i,t) }
        wave.value = null
        map.pulse = null
    }
    val onTouch by rememberUpdatedState(onShowcaseTouch)
    val gestures = if (map == null) Modifier.pointerInput(Unit) {
        awaitEachGesture { awaitFirstDown(requireUnconsumed = false); onTouch?.invoke() }
    } else Modifier
        .pointerInput(art, map) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type == PointerEventType.Scroll) {
                        val change = event.changes.first()
                        map.motion?.cancel()
                        map.touched = true
                        val anchor = change.position - Viewport(size.toSize(), world.island).center
                        map.camera = map.camera.adjust(anchor, Offset.Zero, 1.15f.pow(-change.scrollDelta.y))
                        change.consume()
                    }
                }
            }
        }
        .pointerInput(art, map) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                map.touched = true
                map.motion?.cancel()
                val tracker = VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)
                val view = Viewport(size.toSize(), world.island)
                var dragging = false
                var multi = false
                do {
                    val event = awaitPointerEvent()
                    val first = event.changes.first()
                    if (event.changes.size > 1) multi = true
                    if (multi || (first.position - down.position).getDistance() > 8.dp.toPx()) dragging = true
                    if (dragging && first.pressed) {
                        val centroid = event.calculateCentroid(useCurrent = false)
                        if (centroid != Offset.Unspecified) {
                            map.camera = map.camera.adjust(centroid - view.center, event.calculatePan(), event.calculateZoom())
                        }
                        tracker.addPosition(first.uptimeMillis, first.position)
                        event.changes.forEach { it.consume() }
                    }
                } while (event.changes.any { it.pressed })
                if (!dragging) {
                    art.scene.hit(view.unproject(down.position, map.camera))?.let { (island, tile) -> onTap(island, tile) }
                } else if (!multi) {
                    val velocity = tracker.calculateVelocity()
                    map.motion = scope.launch {
                        var v = Offset(velocity.x, velocity.y)
                        var last = withFrameNanos { it }
                        while (v.getDistance() > 12f) {
                            val now = withFrameNanos { it }
                            val dt = ((now-last)/1e9f).coerceAtMost(.05f)
                            last = now
                            v *= exp(-6f*dt)
                            map.camera = map.camera.copy(pan = map.camera.pan + v*dt)
                        }
                    }
                }
            }
        }
    var viewport by remember { mutableStateOf<androidx.compose.ui.unit.IntSize?>(null) }
    LaunchedEffect(map?.focus, viewport) {
        val index = map?.focus ?: return@LaunchedEffect
        val view = Viewport(viewport?.toSize() ?: return@LaunchedEffect, world.island)
        map.motion?.cancel()
        map.touched = true
        val from = map.camera
        val target = -art.scene.land(world.activeIslandIndex)[index].p * (view.scale * 2.3f)
        map.motion = scope.launch {
            animate(0f, 1f, animationSpec = tween(520)) { t, _ ->
                map.camera = Camera(from.pan + (target - from.pan)*t, from.zoom + (2.3f - from.zoom)*t)
            }
        }
        map.focus = null
    }
    val size = viewport?.toSize() ?: Size.Zero
    SideEffect { map?.viewport = size }
    val layers = terrainImages(art.scene, map, size, biome, mode)
    Box(modifier.clipToBounds().then(gestures).onSizeChanged { viewport = it }
        .semantics { contentDescription = "${world.title}, ${world.island.seasonLabel}" }
        .drawBehind {
            art.draw(this, time.floatValue, map?.camera ?: Camera(), wave.value,
                highlight = highlight, layers = layers, backdrop = backdrop.value)
        })
}
