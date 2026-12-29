package com.ibfavas.habitisle

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.test.*

class SceneTest {
    @Test fun webSeed() {
        val rng = TileRandom("demo-walk", 0, 14)
        assertEquals(listOf(2284642541u, 1851365036u, 219233825u), List(3) { rng.next() })
    }

    @Test fun cameraAndInverse() {
        for (duration in Duration.entries) {
            val island = newGoal("Test", Category.Focus, duration).island
            val view = Viewport(Size(412f, 620f), island)
            val camera = Camera(Offset(41f, -61f), 1.7f)
            val anchor = Offset(100f, -42f)
            val zoomed = camera.adjust(anchor, Offset.Zero, 4f)
            assertEquals(4f, zoomed.zoom)
            val before = view.unproject(anchor + view.center, camera)
            val after = view.unproject(anchor + view.center, zoomed)
            assertTrue((before - after).getDistance() < .001f)
            for (i in island.tiles.indices) {
                val point = view.center + camera.pan + island.project(i) * (view.scale * camera.zoom)
                assertEquals(i, island.tileAt(view.unproject(point, camera)))
            }
            assertNull(island.tileAt(Offset(500f, 500f)))
        }
    }
}
