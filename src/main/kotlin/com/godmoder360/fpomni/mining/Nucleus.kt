package com.godmoder360.fpomni.mining

/** Crystal Nucleus progress from chat and the tab list. */
class Nucleus {
    enum class State(val label: String) { MISSING("§cNot found"), FOUND("§eFound"), PLACED("§aPlaced") }

    private val states = LinkedHashMap<String, State>()
    private var expectName = 0

    init {
        reset()
    }

    fun reset() {
        for (c in CRYSTALS) states[c] = State.MISSING
    }

    fun get(crystal: String) = states[crystal] ?: State.MISSING

    fun chat(line: String) {
        val text = line.trim()
        if (text.startsWith("CRYSTAL NUCLEUS LOOT BUNDLE")) return reset()
        PLACED.find(text)?.let { states[it.groupValues[1]] = State.PLACED; return }
        NPC.find(text)?.let { found(it.groupValues[1]); return }
        if (text.startsWith("✦ CRYSTAL FOUND")) {
            expectName = 4
            return
        }
        if (expectName > 0) {
            expectName--
            NAME.matchEntire(text)?.let {
                found(it.groupValues[1])
                expectName = 0
            }
        }
    }

    /** The tab widget is authoritative: "Jade: ✖ Not Found". */
    fun tab(line: String) {
        val m = TAB.find(line.trim()) ?: return
        val status = m.groupValues[2]
        states[m.groupValues[1]] = when {
            status.contains("Placed") -> State.PLACED
            status.contains("Not Found") -> State.MISSING
            else -> State.FOUND
        }
    }

    private fun found(crystal: String) {
        if (get(crystal) == State.MISSING) states[crystal] = State.FOUND
    }

    companion object {
        val CRYSTALS = listOf("Jade", "Amber", "Amethyst", "Sapphire", "Topaz")
        private val ANY = "(Jade|Amber|Amethyst|Sapphire|Topaz)"
        private val PLACED get() = com.godmoder360.fpomni.core.Patterns["nucleus.placed"]
        private val NPC get() = com.godmoder360.fpomni.core.Patterns["nucleus.npc"]
        private val NAME = Regex("$ANY Crystal")
        private val TAB = Regex("^$ANY: (.+)$")

        /** Items each crystal's area asks you to collect. */
        val NEEDED = mapOf(
            "Jade" to listOf("Scavenged Diamond Axe", "Scavenged Emerald Hammer", "Scavenged Golden Hammer", "Scavenged Lapis Sword"),
            "Sapphire" to listOf("Control Switch", "Electron Transmitter", "FTX 3070", "Robotron Reflector", "Superlite Motor", "Synthetic Heart"),
            "Amethyst" to listOf("Jungle Key"),
            "Amber" to emptyList(),
            "Topaz" to emptyList()
        )

        /** Item ids, in case the server names a part differently. */
        private val IDS = mapOf(
            "Scavenged Diamond Axe" to "DWARVEN_DIAMOND_AXE", "Scavenged Emerald Hammer" to "DWARVEN_EMERALD_HAMMER",
            "Scavenged Golden Hammer" to "DWARVEN_GOLD_HAMMER", "Scavenged Lapis Sword" to "DWARVEN_LAPIS_SWORD",
            "Control Switch" to "CONTROL_SWITCH", "Electron Transmitter" to "ELECTRON_TRANSMITTER", "FTX 3070" to "FTX_3070",
            "Robotron Reflector" to "ROBOTRON_REFLECTOR", "Superlite Motor" to "SUPERLITE_MOTOR",
            "Synthetic Heart" to "SYNTHETIC_HEART", "Jungle Key" to "JUNGLE_KEY"
        )

        fun missingItems(crystal: String, inventory: Collection<String>): List<String> =
            NEEDED[crystal].orEmpty().filter { need ->
                val id = IDS[need]
                inventory.none { it.contains(need, true) || it == id }
            }
    }
}
