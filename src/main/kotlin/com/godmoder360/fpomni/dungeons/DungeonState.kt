package com.godmoder360.fpomni.dungeons

import com.godmoder360.fpomni.core.Bus
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import net.minecraftforge.event.world.WorldEvent

/** Whether a run is in progress and who is in it. */
object DungeonState {
    class Mate(val name: String) {
        var cls = ""
        var level = 0
        var health: Long? = null
        var maxHealth = 1L
        var dead = false
    }

    var inDungeon = false
        private set
    private val mates = LinkedHashMap<String, Mate>()
    val party: Collection<Mate> get() = mates.values

    fun register() {
        Bus.on<WorldEvent.Load>("dungeon-state") {
            inDungeon = false
            mates.clear()
        }
        Bus.on<SecondEvent>("dungeon-state") { update(SkyBlockState.location, SkyBlockState.tabLines, SkyBlockState.sidebar) }
    }

    fun update(location: String, tab: List<String>, sidebar: List<String>) {
        // Not the Dungeon Hub: that location does not name the Catacombs.
        inDungeon = location.contains("The Catacombs") || location.contains("Master Mode")
        if (!inDungeon) {
            mates.clear()
            return
        }
        for (line in tab) {
            val entry = DungeonParse.tab(line) ?: continue
            val mate = mates.getOrPut(entry.name) { Mate(entry.name) }
            entry.cls?.let {
                mate.cls = it
                mate.level = entry.level
            }
            mate.dead = entry.dead
        }
        for (line in sidebar) {
            val entry = DungeonParse.sidebar(line) ?: continue
            // The sidebar cuts long names short.
            val mate = mates.values.firstOrNull { it.name.startsWith(entry.name) }
                ?: mates.getOrPut(entry.name) { Mate(entry.name) }
            mate.cls = entry.cls
            mate.health = entry.health
            mate.dead = entry.dead
            entry.health?.let { if (it > mate.maxHealth) mate.maxHealth = it }
        }
    }
}
