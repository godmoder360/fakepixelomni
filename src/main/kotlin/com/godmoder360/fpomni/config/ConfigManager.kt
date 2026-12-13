package com.godmoder360.fpomni.config

import com.godmoder360.fpomni.FakepixelOmni
import com.godmoder360.fpomni.core.ModuleManager
import com.godmoder360.fpomni.hud.HudManager
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import java.io.File

/** Global settings and HUD layout (shared by all profiles). */
object ConfigManager {
    private lateinit var file: File
    val writer = AsyncWriter { f, e -> FakepixelOmni.log.error("Could not save $f", e) }

    fun init(configFile: File) {
        file = configFile
    }

    fun load() {
        val root = JsonStore.read(file)
        val modules = root.obj("modules")
        for (m in ModuleManager.modules) {
            val saved = modules.obj(m.id)
            m.allSettings.forEach { s -> saved.get(s.key)?.let { s.fromJson(it) } }
        }
        HudManager.load(root.obj("hud"))
    }

    fun save() {
        val modules = JsonObject()
        for (m in ModuleManager.modules) {
            val o = JsonObject()
            m.allSettings.forEach { o.add(it.key, it.toJson()) }
            modules.add(m.id, o)
        }
        val root = JsonObject()
        root.add("version", JsonPrimitive(1))
        root.add("modules", modules)
        root.add("hud", HudManager.save())
        writer.write(file, root)
    }
}

/** Child object, or an empty one if absent or of another type. */
fun JsonObject.obj(key: String): JsonObject {
    val e = get(key)
    return if (e != null && e.isJsonObject) e.asJsonObject else JsonObject()
}
