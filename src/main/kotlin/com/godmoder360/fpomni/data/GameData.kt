package com.godmoder360.fpomni.data

import com.godmoder360.fpomni.FakepixelOmni
import com.godmoder360.fpomni.config.ConfigManager
import com.godmoder360.fpomni.config.JsonStore
import com.godmoder360.fpomni.core.Bus
import com.godmoder360.fpomni.core.SecondEvent
import java.io.File

/** Shared item database and price book. */
object GameData {
    val items = ItemDatabase { path -> GameData::class.java.getResourceAsStream("/assets/fpomni/$path") }
    lateinit var prices: PriceBook
        private set
    lateinit var configDir: File
        private set
    private val priceFile get() = File(configDir, "prices.json")

    fun init(dir: File) {
        configDir = dir
        val npc = items.json("data/npc_prices.json")?.entrySet()
            ?.filter { !it.key.startsWith("_") }?.associate { it.key to it.value.asDouble } ?: emptyMap()
        prices = PriceBook(JsonStore.read(priceFile), npc)
        Thread({
            try {
                val start = System.currentTimeMillis()
                items.load()
                FakepixelOmni.log.info("Loaded ${items.all().size} items in ${System.currentTimeMillis() - start} ms")
            } catch (e: Exception) {
                FakepixelOmni.log.error("Could not load item data", e)
            }
        }, "fpomni-data").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()

        Bus.on<SecondEvent>("prices") { save() }
    }

    fun save() {
        if (!prices.dirty) return
        prices.dirty = false
        ConfigManager.writer.write(priceFile, prices.data)
    }
}
