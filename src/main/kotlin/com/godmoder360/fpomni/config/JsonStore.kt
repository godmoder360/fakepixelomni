package com.godmoder360.fpomni.config

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Crash-safe JSON files. Only Gson 2.2.4 calls, which is what 1.8.9 ships. */
object JsonStore {
    private val gson = GsonBuilder().setPrettyPrinting().create()

    fun render(json: JsonObject): String = gson.toJson(json)

    /** Writes to a temp file, keeps the previous version as .bak, then swaps. */
    fun write(file: File, text: String) {
        file.absoluteFile.parentFile.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeText(text, Charsets.UTF_8)
        if (file.exists()) Files.copy(file.toPath(), File(file.path + ".bak").toPath(), StandardCopyOption.REPLACE_EXISTING)
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (e: IOException) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /** Falls back to the backup; a damaged file is set aside, not overwritten. */
    fun read(file: File): JsonObject {
        parse(file)?.let { return it }
        if (file.exists()) {
            Files.move(file.toPath(), File(file.path + ".corrupt").toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        return parse(File(file.path + ".bak")) ?: JsonObject()
    }

    private fun parse(file: File): JsonObject? {
        if (!file.isFile) return null
        return try {
            val element = JsonParser().parse(file.readText(Charsets.UTF_8))
            if (element.isJsonObject) element.asJsonObject else null
        } catch (e: Exception) {
            null
        }
    }
}

/** One background thread so saving never stalls a frame. */
class AsyncWriter(private val onError: (File, Exception) -> Unit) {
    private val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "fpomni-io").apply { isDaemon = true } }

    /** The JSON is turned into text on the caller's thread, so later edits cannot race the write. */
    fun write(file: File, json: JsonObject) {
        val text = JsonStore.render(json)
        val job = Runnable {
            try {
                JsonStore.write(file, text)
            } catch (e: Exception) {
                onError(file, e)
            }
        }
        if (executor.isShutdown) job.run() else executor.execute(job)
    }

    /** Waits until queued writes are on disk. */
    fun drain() {
        if (!executor.isShutdown) executor.submit(Runnable { }).get(5, TimeUnit.SECONDS)
    }

    fun close() {
        executor.shutdown()
        executor.awaitTermination(5, TimeUnit.SECONDS)
    }
}
