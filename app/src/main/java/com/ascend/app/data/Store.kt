package com.ascend.app.data

import android.content.Context
import kotlinx.serialization.json.Json
import java.io.File

/** Saves the whole game as one JSON file in the app's private storage. */
object Store {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        allowStructuredMapKeys = true
    }

    private fun file(ctx: Context) = File(ctx.filesDir, "ascend_state.json")

    @Synchronized
    fun load(ctx: Context): GameState {
        val f = file(ctx)
        if (!f.exists()) return GameState()
        return try {
            json.decodeFromString(GameState.serializer(), f.readText())
        } catch (e: Exception) {
            // Keep the unreadable file so progress is never silently thrown away.
            f.copyTo(File(ctx.filesDir, "ascend_state.broken.json"), overwrite = true)
            GameState()
        }
    }

    @Synchronized
    fun save(ctx: Context, state: GameState) {
        val f = file(ctx)
        val tmp = File(ctx.filesDir, "ascend_state.tmp")
        tmp.writeText(json.encodeToString(GameState.serializer(), state))
        if (!tmp.renameTo(f)) {
            f.writeText(tmp.readText())
            tmp.delete()
        }
    }

    fun export(state: GameState): String = json.encodeToString(GameState.serializer(), state)

    fun import(text: String): GameState? = try {
        json.decodeFromString(GameState.serializer(), text)
    } catch (e: Exception) {
        null
    }
}
