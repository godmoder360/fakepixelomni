package com.godmoder360.fpomni.config

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive

/** A persisted, GUI-editable value. Bad input from disk is clamped or ignored. */
sealed class Setting<T : Any>(val key: String, val name: String, val description: String, val default: T) {
    private var current: T = default
    var value: T
        get() = current
        set(v) {
            current = sanitize(v)
        }

    protected open fun sanitize(v: T): T = v
    abstract fun toJson(): JsonElement
    protected abstract fun parse(json: JsonElement): T?

    fun fromJson(json: JsonElement) {
        val parsed = try {
            parse(json)
        } catch (e: RuntimeException) {
            null
        }
        if (parsed != null) value = parsed
    }

    fun reset() {
        value = default
    }
}

class Toggle(key: String, name: String, description: String, default: Boolean) :
    Setting<Boolean>(key, name, description, default) {
    override fun toJson(): JsonElement = JsonPrimitive(value)
    override fun parse(json: JsonElement): Boolean? =
        if (json.asJsonPrimitive.isBoolean) json.asBoolean else null
}

class Slider(
    key: String, name: String, description: String, default: Double,
    val min: Double, val max: Double, val step: Double = 1.0
) : Setting<Double>(key, name, description, default) {
    override fun sanitize(v: Double): Double {
        if (v.isNaN()) return default
        val snapped = min + Math.round((v - min) / step) * step
        return snapped.coerceIn(min, max)
    }

    override fun toJson(): JsonElement = JsonPrimitive(value)
    override fun parse(json: JsonElement): Double = json.asDouble
}

/** ARGB colour. */
class ColorSetting(key: String, name: String, description: String, default: Int) :
    Setting<Int>(key, name, description, default) {
    override fun toJson(): JsonElement = JsonPrimitive(String.format("#%08X", value))
    override fun parse(json: JsonElement): Int? {
        val hex = json.asString.removePrefix("#")
        return if (hex.length == 8) java.lang.Long.parseLong(hex, 16).toInt() else null
    }
}

/** LWJGL key code; 0 means unbound. */
class Keybind(key: String, name: String, description: String, default: Int) :
    Setting<Int>(key, name, description, default) {
    override fun toJson(): JsonElement = JsonPrimitive(value)
    override fun parse(json: JsonElement): Int? = json.asInt.takeIf { it in 0..255 }
}

class Choice(key: String, name: String, description: String, val options: List<String>, default: String = options.first()) :
    Setting<String>(key, name, description, default) {
    override fun sanitize(v: String) = if (v in options) v else default
    override fun toJson(): JsonElement = JsonPrimitive(value)
    override fun parse(json: JsonElement): String = json.asString
    fun cycle(by: Int = 1) {
        value = options[Math.floorMod(options.indexOf(value) + by, options.size)]
    }
}
