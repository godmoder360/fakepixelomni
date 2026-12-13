package com.godmoder360.fpomni.inventory

import com.godmoder360.fpomni.FakepixelOmni

/**
 * Reads the text of Aetheria's inventory search bar, if that mod is installed. Reflection keeps
 * it optional: without Aetheria this returns null and `/fpomni find` still works.
 */
object AetheriaSearch {
    private val method by lazy {
        try {
            Class.forName("io.hamlook.aetheria.features.misc.SearchBar", false, javaClass.classLoader)
                .getMethod("getSearchText")
        } catch (e: Throwable) {
            FakepixelOmni.log.info("Aetheria search bar not found")
            null
        }
    }

    val present: Boolean get() = method != null

    fun text(): String? = try {
        method?.invoke(null) as? String
    } catch (e: Throwable) {
        null
    }
}
