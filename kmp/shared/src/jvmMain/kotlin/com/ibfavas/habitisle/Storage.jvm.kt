package com.ibfavas.habitisle

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.SYNC
import java.nio.file.StandardOpenOption.WRITE

actual fun fileStorage(directory: String): StorageAdapter = object : StorageAdapter {
    private val path = Path.of(directory, "goals.json")
    override fun read() = if (Files.notExists(path)) null else Files.readString(path)
    override fun write(json: String) {
        Files.createDirectories(path.parent)
        val tmp = Files.createTempFile(path.parent, "goals-", ".tmp")
        try {
            Files.writeString(tmp, json, WRITE, SYNC)
            Files.move(tmp, path, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(tmp)
        }
    }
}
