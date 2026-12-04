package com.compofelice.cosmica.game.services

import com.compofelice.cosmica.game.model.GameState
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Port of `Services/Persistence.swift`: the whole `GameState` as one JSON file. Writes go to a
 * temp file and are renamed over the save, so a crash mid-write never corrupts it.
 * Pass `context.filesDir` (or any directory) as [dir].
 */
open class Persistence(dir: File, filename: String = defaultFilename) {
    val file: File = File(dir, filename)

    companion object {
        const val defaultFilename: String = "cosmica.save.json"
    }

    /** The saved state, or a fresh one when there is no save or it can't be read. */
    open fun load(): GameState {
        return try {
            if (!file.exists()) return GameState()
            GameState.fromJson(file.readText(Charsets.UTF_8))
        } catch (e: Exception) {
            GameState()
        }
    }

    /** Raw JSON of the save on disk, or null. Useful for cloud backup / debugging. */
    fun loadText(): String? = try {
        if (file.exists()) file.readText(Charsets.UTF_8) else null
    } catch (e: IOException) {
        null
    }

    @Throws(IOException::class)
    open fun save(state: GameState) {
        val text = state.toJson()
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(text, Charsets.UTF_8)
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    @Throws(IOException::class)
    open fun reset() {
        if (file.exists() && !file.delete()) throw IOException("Could not delete ${file.path}")
    }
}
