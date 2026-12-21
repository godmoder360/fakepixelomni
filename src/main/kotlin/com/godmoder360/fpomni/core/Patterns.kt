package com.godmoder360.fpomni.core

import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive
import java.util.regex.Pattern

/**
 * Every server text format the features depend on. config/fpomni/patterns.json replaces any of
 * them, so a format that differs on Fakepixel can be fixed without rebuilding the mod.
 */
object Patterns {
    val defaults: Map<String, String> = linkedMapOf(
        "title.partyfinder" to "^Party Finder$",
        "title.forge" to "^(?:The )?Forge$",
        "title.hotm" to "^Heart of the Mountain$",
        "title.profile" to "^(\\w{1,16})'s (?:SkyBlock )?Profile$",
        "dungeon.tab" to "^(?:\\[\\d+] )?(?:\\[[^\\]]+] )?(\\w{1,16})[^(]*\\((Healer|Mage|Berserk|Archer|Tank|DEAD)(?: ([IVXLC]+|\\d+))?\\)",
        "dungeon.sidebar" to "^\\[([HMBAT])] (\\w{1,16})\\s+.*?(?:([\\d,]+)❤|(DEAD))",
        "finder.member" to "^\\s*(\\w{1,16}): (Healer|Mage|Berserk|Archer|Tank) \\((\\d+)\\)",
        "finder.cata" to "(?:Requires Catacombs Level|Dungeon Level Required:?) (\\d+)",
        "finder.classreq" to "Class Level Required:? (\\d+)",
        "join.finder" to "^Party Finder > (\\w{1,16}) joined the dungeon group! \\((\\w+) Level (\\d+)\\)",
        "join.party" to "^(?:\\[[^\\]]+] )?(\\w{1,16}) joined the party\\.$",
        "blessing" to "Blessing of (Power|Wisdom|Life|Stone|Time)(?: ([IVXLC]+|\\d+))?",
        "slayer.boss" to "^(Revenant Horror|Tarantula Broodfather|Sven Packmaster|Voidgloom Seraph|Inferno Demonlord|Riftstalker Bloodfiend) (I{1,3}|IV|V)$",
        "slayer.progress" to "^\\(?([\\d,.]+[kKmM]?)/([\\d,.]+[kKmM]?)\\)? (?:Combat XP|Kills)",
        "slayer.drop" to "^(?:VERY |CRAZY |PRAY TO RNGESUS |INSANE )?(?:RARE )?DROP! +\\(?(.+?)\\)?(?: \\(\\+.*)?$",
        "slayer.rng" to "RNG(?:esus)? Meter:? *([\\d.]+)%",
        "combat.xp" to "\\+([\\d,.]+) Combat \\(([^)]+)\\)",
        "skill.xp" to "\\+([\\d,.]+) (Combat|Mining|Farming|Foraging|Fishing|Enchanting|Alchemy|Taming|Carpentry|Runecrafting|Social) \\((?:([\\d,.]+)/[\\d,.]+|[^)]*)\\)",
        "bestiary.levelup" to "BESTIARY\\s+(.+?)\\s+(?:[IVXLC]+|\\d+)➜([IVXLC]+|\\d+)",
        "nucleus.placed" to "^✦ You placed the (Jade|Amber|Amethyst|Sapphire|Topaz) Crystal!",
        "nucleus.npc" to "(?i)^\\[NPC].*you found .* the (Jade|Amber|Amethyst|Sapphire|Topaz) Crystal",
        "crimson.task" to "^([✖✔]) (.+?)(?: x(\\d+))?$",
        "crimson.challenge" to "^Challenge: (Force|Stamina|Mastery|Discipline|Swiftness|Control|Tenacity)"
    )

    private var overrides: Map<String, String> = emptyMap()
    private val cache = HashMap<String, Regex>()

    /** Reads overrides. Returns the keys that were rejected. */
    fun load(json: JsonObject): List<String> {
        val good = HashMap<String, String>()
        val bad = ArrayList<String>()
        for ((key, value) in json.entrySet()) {
            val default = defaults[key]
            if (default == null || !value.isJsonPrimitive || !usable(value.asString, default)) {
                if (!key.startsWith("_")) bad.add(key)
                continue
            }
            if (value.asString != default) good[key] = value.asString
        }
        overrides = good
        cache.clear()
        return bad
    }

    /** A replacement must compile and keep the groups the code reads. */
    private fun usable(candidate: String, default: String): Boolean = try {
        Pattern.compile(candidate).matcher("").groupCount() >= Pattern.compile(default).matcher("").groupCount()
    } catch (e: RuntimeException) {
        false
    }

    operator fun get(key: String): Regex = cache.getOrPut(key) { Regex(overrides[key] ?: defaults.getValue(key)) }

    fun export(): JsonObject {
        val o = JsonObject()
        defaults.keys.forEach { o.add(it, JsonPrimitive(overrides[it] ?: defaults.getValue(it))) }
        return o
    }
}
