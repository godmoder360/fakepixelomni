package com.godmoder360.fpomni.config

import com.godmoder360.fpomni.FakepixelOmni
import com.godmoder360.fpomni.core.Bus
import com.godmoder360.fpomni.core.ProfileChangedEvent
import com.google.gson.JsonObject
import java.io.File

/**
 * Tracker data, separated per IGN and SkyBlock profile: data/<ign>/<profile>/<section>.json
 * Use: `val data = ProfileStore.section("forge")`, edit it, then `ProfileStore.markDirty("forge")`.
 * Do not keep the object across a [ProfileChangedEvent].
 */
object ProfileStore {
    private lateinit var root: File
    var ign = "unknown"
        private set
    var profile = "default"
        private set
    private val cache = HashMap<String, JsonObject>()
    private val dirty = HashSet<String>()

    fun init(dir: File) {
        root = dir
    }

    fun safeName(raw: String): String =
        raw.lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '-' }.take(32).ifEmpty { "default" }

    fun switchTo(newIgn: String, newProfile: String) {
        val i = safeName(newIgn)
        val p = safeName(newProfile)
        if (i == ign && p == profile) return
        flush()
        cache.clear()
        ign = i
        profile = p
        FakepixelOmni.log.info("Profile data: $ign/$profile")
        Bus.post(ProfileChangedEvent(ign, profile))
    }

    private fun file(name: String) = File(root, "$ign/$profile/${safeName(name)}.json")

    fun section(name: String): JsonObject = cache.getOrPut(name) {
        ConfigManager.writer.drain() // a just-queued save of this file must land before reading it
        JsonStore.read(file(name))
    }

    fun markDirty(name: String) {
        dirty.add(name)
    }

    fun flush() {
        for (name in dirty) cache[name]?.let { ConfigManager.writer.write(file(name), it) }
        dirty.clear()
    }
}
