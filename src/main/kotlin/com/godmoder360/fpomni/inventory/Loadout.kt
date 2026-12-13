package com.godmoder360.fpomni.inventory

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonPrimitive

/** What you are wearing right now; null means not seen yet. */
data class Gear(val pet: String?, val power: String?, val armor: List<String>?, val equipment: List<String>?)

/** A named checklist that applies on the listed islands. */
data class Loadout(
    val name: String,
    val islands: List<String>,
    val pet: String,
    val power: String,
    val armor: List<String>,
    val equipment: List<String>
) {
    fun appliesTo(location: String) = location.isNotEmpty() && islands.any { location.contains(it, ignoreCase = true) }

    fun problems(now: Gear): List<String> {
        val out = ArrayList<String>()
        fun single(label: String, want: String, have: String?) {
            if (want.isNotEmpty() && have != null && !have.contains(want, true)) {
                out.add("$label: need $want, have ${have.ifEmpty { "none" }}")
            }
        }
        fun set(label: String, want: List<String>, have: List<String>?) {
            if (have == null) return
            val missing = want.filter { w -> have.none { it.contains(w, true) } }
            if (missing.isNotEmpty()) out.add("$label missing: ${missing.joinToString()}")
        }
        single("Pet", pet, now.pet)
        single("Power", power, now.power)
        set("Armor", armor, now.armor)
        set("Equipment", equipment, now.equipment)
        return out
    }

    fun toJson(): JsonObject {
        fun array(l: List<String>) = JsonArray().also { a -> l.forEach { a.add(JsonPrimitive(it)) } }
        val o = JsonObject()
        o.add("islands", array(islands))
        o.add("pet", JsonPrimitive(pet))
        o.add("power", JsonPrimitive(power))
        o.add("armor", array(armor))
        o.add("equipment", array(equipment))
        return o
    }

    companion object {
        fun fromJson(name: String, o: JsonObject): Loadout {
            fun list(k: String) = o.get(k)?.takeIf { it.isJsonArray }?.asJsonArray?.map { it.asString } ?: emptyList()
            fun text(k: String) = o.get(k)?.asString ?: ""
            return Loadout(name, list("islands"), text("pet"), text("power"), list("armor"), list("equipment"))
        }
    }
}
