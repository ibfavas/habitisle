package com.ibfavas.habitisle

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.*
import kotlin.test.*

class NativeBridgeTest {
    private class Host : StorageAdapter, FileActions, ReminderScheduler {
        var json: String? = null
        var backup: String? = null
        val updates = mutableListOf<Goals>()
        override fun read() = json
        override fun write(json: String) { this.json = json }
        override fun sync(goals: Goals) {
            check(json == null || readGoals(checkNotNull(json)) == goals)
            updates += goals
        }
        override fun notificationsAllowed() = false
        override suspend fun requestPermission() = false
        override fun openNotificationSettings() = Unit
        override suspend fun openBackup() = backup
        override suspend fun saveBackup(json: String) = false
        override suspend fun saveCard(image: ImageBitmap, share: Boolean) = false
    }

    private suspend fun HabitState.settled() {
        withTimeout(5000) { while (busy) delay(1) }
        assertFalse(loadError)
    }

    @Test fun persistedChangesReachAndroidAndDeepLinksLeaveDemo() = runBlocking {
        val host = Host()
        val state = HabitState(host, host, this, reminders = host)
        state.load()
        val first = newGoal("Walk", Category.Fitness, Duration.Month)
        val second = newGoal("Read", Category.Focus, Duration.Month)
        state.create(first)
        state.settled()
        assertEquals(first, host.updates.last().active)
        state.reminder(true, 8, 15)
        state.settled()
        val enabled = host.updates.last().active!!
        assertTrue(enabled.reminderEnabled)
        assertEquals(15, enabled.reminderMinute)
        state.create(second)
        state.settled()
        state.toggleDemo()
        val count = host.updates.size
        state.log(state.world.island.next, Status.Rest, "")
        state.settled()
        assertEquals(count, host.updates.size)
        val request = CheckInRequest(first.id)
        state.openCheckIn(request)
        state.settled()
        assertFalse(state.demo)
        assertFalse(state.opening)
        assertSame(request, state.dockRequest)
        assertEquals(enabled, host.updates.last().active)
        state.log(0, Status.Thriving, "Trail")
        state.settled()
        assertTrue(host.updates.last().active!!.loggedToday(state.day))
        state.undoCheckIn(state.undo!!)
        state.settled()
        assertFalse(host.updates.last().active!!.loggedToday(state.day))
        host.backup = host.json
        state.manage(state.world.copy(archived = true))
        state.settled()
        assertEquals(second, host.updates.last().active)
        state.manage(second, delete = true)
        state.settled()
        assertNull(host.updates.last().active)
        state.importFile()
        state.settled()
        state.replace()
        state.settled()
        assertEquals(enabled, host.updates.last().active)
    }
}
