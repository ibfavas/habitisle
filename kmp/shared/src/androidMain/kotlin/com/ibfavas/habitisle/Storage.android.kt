package com.ibfavas.habitisle

import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException

// AtomicFile needs external synchronization. The activity, widget and alarms use separate adapters.
private val calendarLock = Any()

actual fun fileStorage(directory: String): StorageAdapter = object : StorageAdapter {
    private val file = AtomicFile(File(directory, "goals.json"))
    override fun read() = synchronized(calendarLock) {
        try {
            file.readFully().decodeToString()
        } catch (e: FileNotFoundException) {
            if (file.baseFile.exists()) throw e
            null
        }
    }

    override fun write(json: String) = synchronized(calendarLock) {
        val stream = file.startWrite()
        try {
            stream.write(json.encodeToByteArray())
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }
}
