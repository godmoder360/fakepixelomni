package com.godmoder360.fpomni.hud

import com.godmoder360.fpomni.config.ColorSetting
import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.config.Toggle
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.data.Numbers
import com.godmoder360.fpomni.extras.Parsers
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.Resets
import com.godmoder360.fpomni.core.SecondEvent
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.core.Text
import com.google.gson.JsonPrimitive

/** Session and per-profile playtime. Also exercises the whole HUD and save pipeline. */
object SessionHudModule : Module("session_hud", "Session Info", Category.GENERAL, "Session time, profile playtime and location") {
    private val accent = setting(ColorSetting("color", "Label colour", "Colour of the labels", 0xFF55FFFF.toInt()))
    private val showLocation = setting(Toggle("location", "Show location", "Show the current area", true))
    private val skyblockOnly = setting(Toggle("skyblock_only", "SkyBlock only", "Hide outside SkyBlock", true))

    private val showPurse = setting(Toggle("purse", "Show purse change", "Coins gained or lost this session", true))
    private val showDeaths = setting(Toggle("deaths", "Show deaths", "Times you died this session", true))

    private var sessionSeconds = 0L
    private var deaths = 0
    private var startPurse: Double? = null
    private var purseProfile = ""

    override fun register() {
        Resets.register("session") {
            sessionSeconds = 0
            deaths = 0
            startPurse = null
        }
        on<SecondEvent> {
            if (!SkyBlockState.inSkyBlock) return@on
            sessionSeconds++
            SkyBlockState.purse()?.let {
                // Another profile has another purse, so start counting again.
                if (startPurse == null || purseProfile != ProfileStore.profile) {
                    startPurse = it
                    purseProfile = ProfileStore.profile
                }
            }
            val data = ProfileStore.section("playtime")
            val total = (data.get("seconds")?.asLong ?: 0L) + 1
            data.add("seconds", JsonPrimitive(total))
            ProfileStore.markDirty("playtime")
            if (total % 30 == 0L) ProfileStore.flush()
        }

        on<ChatLineEvent> { e -> if (!e.actionBar && Parsers.isOwnDeath(e.plain)) deaths++ }

        HudManager.add(object : HudElement("session", "Session Info", 0.01f, 0.02f) {
            private fun rows(): List<Pair<String, String>> {
                val total = ProfileStore.section("playtime").get("seconds")?.asLong ?: 0L
                val rows = mutableListOf(
                    "Session" to Text.duration(sessionSeconds),
                    "Profile" to "${ProfileStore.profile} (${Text.duration(total)})"
                )
                if (showLocation.value) rows.add("Area" to SkyBlockState.location.ifEmpty { "-" })
                val now = SkyBlockState.purse()
                val start = startPurse
                if (showPurse.value && now != null && start != null) {
                    val change = now - start
                    rows.add("Purse" to (if (change < 0) "-" else "+") + Numbers.coins(Math.abs(change)))
                }
                if (showDeaths.value && deaths > 0) rows.add("Deaths" to deaths.toString())
                return rows
            }

            override fun enabled() = SessionHudModule.enabled.value
            override fun visible() = !skyblockOnly.value || SkyBlockState.inSkyBlock
            override fun width(editing: Boolean) = 14 + rows().maxOf { Render.width("${it.first}: ${it.second}") }
            override fun height(editing: Boolean) = 10 * rows().size

            override fun draw(editing: Boolean) {
                Render.icon("clock", 0, 0, 10)
                rows().forEachIndexed { i, (label, value) ->
                    Render.text("$label:", 14, i * 10 + 1, accent.value)
                    Render.text(value, 14 + Render.width("$label: "), i * 10 + 1)
                }
            }
        })
    }
}
