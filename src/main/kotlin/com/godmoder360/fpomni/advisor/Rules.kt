package com.godmoder360.fpomni.advisor

/** Pure rules, no Minecraft types. Names are Hypixel's; edit here if Fakepixel differs. */
enum class Activity(val title: String, val pets: List<String>, val armor: List<String>) {
    MINING("Mining",
        listOf("Scatha", "Silverfish", "Mithril Golem", "Armadillo", "Rock", "Bal", "Mole", "Snail", "Glacite Golem"),
        listOf("Sorrow", "Divan", "Glacite", "Mineral", "Armor of Yog")),
    FARMING("Farming",
        listOf("Elephant", "Rabbit", "Mooshroom Cow", "Bee", "Pig", "Hedgehog", "Slug", "Mosquito"),
        listOf("Squash", "Cropie", "Fermento", "Melon", "Farm Suit", "Farm Armor")),
    FISHING("Fishing",
        listOf("Flying Fish", "Dolphin", "Squid", "Megalodon", "Ammonite"),
        listOf("Angler", "Diver's", "Sponge", "Shark Scale", "Magma Lord")),
    FORAGING("Foraging", listOf("Monkey", "Ocelot"), emptyList()),
    COMBAT("Combat",
        listOf("Tiger", "Lion", "Griffin", "Ender Dragon", "Wolf", "Enderman", "Tarantula", "Zombie"),
        emptyList())
}

object Rules {
    /** What the held item is used for, by its display name. */
    fun activityOf(item: String, rodCast: Boolean): Activity? {
        fun any(vararg words: String) = words.any { item.contains(it, true) }
        return when {
            rodCast -> Activity.FISHING
            any("Pickaxe", "Drill", "Gauntlet", "Pickonimbus", "Stonk") -> Activity.MINING
            any(" Hoe", "Dicer", "Chopper", "Fungi Cutter", "Cactus Knife") -> Activity.FARMING
            any("Daedalus", "Axe of the Shredded", "Reaper") -> Activity.COMBAT
            any("Treecapitator", " Axe") -> Activity.FORAGING
            any("Sword", "Blade", "Bow", "Katana", "Falchion", "Cleaver", "Dagger", "Hyperion") -> Activity.COMBAT
            else -> null
        }
    }

    /** Only flags gear that clearly belongs to another activity. A null pet means not detected yet. */
    fun problems(activity: Activity, pet: String?, armor: List<String>): List<String> {
        val out = ArrayList<String>()
        if (pet != null) {
            if (pet.isEmpty()) out.add("No pet summoned")
            else {
                val other = Activity.values().firstOrNull { a -> a.pets.any { it.equals(pet, true) } }
                if (other != null && other != activity) out.add("$pet is a ${other.title} pet")
            }
        }
        for (other in Activity.values()) {
            if (other == activity) continue
            val count = armor.count { piece -> other.armor.any { piece.contains(it, true) } }
            if (count > 0) out.add("Wearing $count ${other.title} armor piece(s)")
        }
        return out
    }

    /** Fishing bosses and Inquisitors: swap to Magic Find before the kill. */
    val MF_BOSSES = listOf(
        "Yeti", "Reindrake", "Nutcracker", "Great White Shark", "Thunder", "Lord Jawbus",
        "Grim Reaper", "Phantom Fisher", "Water Hydra", "Sea Emperor", "Loch Emperor",
        "Plhlegblast", "Ragnarok", "Wiki Tiki", "Titanoboa", "Alligator", "Blue Ringed Octopus",
        "Fiery Scuttler", "Inquisitor"
    )

    private val HEALTH = Regex("([\\d.,]+)([kKMB]?)/([\\d.,]+)([kKMB]?)❤")

    fun boss(nametag: String): String? =
        if (!nametag.contains('❤')) null
        else MF_BOSSES.firstOrNull { Regex("\\b${Regex.escape(it)}\\b").containsMatchIn(nametag) }

    /** Remaining health from 0 to 1, or null if the tag does not show both numbers. */
    fun health(nametag: String): Double? {
        val m = HEALTH.find(nametag) ?: return null
        fun value(n: String, unit: String): Double? {
            val scale = when (unit.lowercase()) { "k" -> 1e3; "m" -> 1e6; "b" -> 1e9; else -> 1.0 }
            return n.replace(",", "").toDoubleOrNull()?.times(scale)
        }
        val now = value(m.groupValues[1], m.groupValues[2]) ?: return null
        val max = value(m.groupValues[3], m.groupValues[4]) ?: return null
        return if (max > 0) now / max else null
    }
}
