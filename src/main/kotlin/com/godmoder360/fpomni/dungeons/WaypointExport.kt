package com.godmoder360.fpomni.dungeons

import com.godmoder360.fpomni.config.ConfigManager
import com.godmoder360.fpomni.config.JsonStore
import com.godmoder360.fpomni.data.GameData
import java.io.File

/** TEMPORARY: copies every waypoint file into one folder so it can be sent for bundling. */
object WaypointExport {
    val folder get() = File(GameData.configDir, "waypoint_export")

    fun run() {
        ConfigManager.writer.drain()
        for (name in listOf("dungeonbreaker.json", "dungeonbreaker_names.json", "dungeonbreaker_paths.json")) {
            val file = File(GameData.configDir, name)
            if (file.exists()) ConfigManager.writer.write(File(folder, name), JsonStore.read(file))
        }
    }
}
