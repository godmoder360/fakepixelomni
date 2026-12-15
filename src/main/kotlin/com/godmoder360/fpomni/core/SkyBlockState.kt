package com.godmoder360.fpomni.core

import com.godmoder360.fpomni.config.ProfileStore
import com.godmoder360.fpomni.data.Numbers
import com.godmoder360.fpomni.mixins.GuiPlayerTabOverlayAccessor
import net.minecraft.client.Minecraft
import net.minecraft.scoreboard.ScorePlayerTeam
import net.minecraftforge.event.world.WorldEvent

/**
 * Where the player is: SkyBlock or not, location and profile.
 * The text patterns follow Hypixel's formats; Fakepixel may differ, so check them in game
 * with `/fpomni debug`.
 */
object SkyBlockState {
    var inSkyBlock = false
        private set
    var location = ""
        private set
    var sidebar: List<String> = emptyList()
        private set
    var tabLines: List<String> = emptyList()
        private set
    var tabFooter = ""
        private set
    val profile: String get() = ProfileStore.profile

    private val PROFILE_PATTERNS = listOf(
        Regex("^Your profile was changed to: (\\w+)"),
        Regex("^You are playing on profile: (\\w+)"),
        Regex("^Profile: (\\w+)")
    )

    private val PURSE = Regex("^(?:Purse|Piggy): ([0-9,.]+[kKmMbB]?)")

    /** Coins shown on the sidebar, or null if it has no purse line. */
    fun purse(): Double? = sidebar.firstNotNullOfOrNull { PURSE.find(it.trim()) }
        ?.let { Numbers.parse(it.groupValues[1])?.toDouble() }

    fun register() {
        Bus.on<SecondEvent>("skyblock-state") { refresh() }
        Bus.on<WorldEvent.Load>("skyblock-state") {
            inSkyBlock = false
            location = ""
        }
        Bus.on<ChatLineEvent>("skyblock-state") { e -> if (!e.actionBar) readProfile(e.plain) }
    }

    private fun readProfile(line: String) {
        // Anchored at the start, so player chat ("Name: ...") cannot spoof it.
        val name = PROFILE_PATTERNS.firstNotNullOfOrNull { it.find(line.trim()) }?.groupValues?.get(1) ?: return
        ProfileStore.switchTo(Minecraft.getMinecraft().session.username, name)
    }

    /** The sidebar as it is right now; [sidebar] is only refreshed once a second. */
    fun readSidebar(): List<String> {
        val board = Minecraft.getMinecraft().theWorld?.scoreboard ?: return emptyList()
        val objective = board.getObjectiveInDisplaySlot(1) ?: return emptyList()
        return board.getSortedScores(objective)
            .filter { !it.playerName.startsWith("#") }
            .toList().takeLast(15).reversed()
            .map { Text.strip(ScorePlayerTeam.formatPlayerName(board.getPlayersTeam(it.playerName), it.playerName)) }
    }

    private fun refresh() {
        val mc = Minecraft.getMinecraft()
        val world = mc.theWorld ?: return
        val player = mc.thePlayer ?: return
        // Keeps data under the right account even before a profile line has been seen.
        ProfileStore.switchTo(mc.session.username, ProfileStore.profile)

        val board = world.scoreboard
        val objective = board.getObjectiveInDisplaySlot(1)
        val title = objective?.let { Text.strip(it.displayName) } ?: ""
        inSkyBlock = title.uppercase().contains("SKYBLOCK") || title.uppercase().contains("SKIBLOCK")
        sidebar = readSidebar()

        tabLines = player.sendQueue.playerInfoMap.mapNotNull { info ->
            info.displayName?.let { Text.strip(it.unformattedText).trim() }
        }
        val tab = mc.ingameGUI.tabList as GuiPlayerTabOverlayAccessor
        tabFooter = tab.`fpomni$getFooter`()?.let { Text.strip(it.unformattedText) } ?: ""

        if (!inSkyBlock) return
        location = sidebar.firstOrNull { it.contains('⏣') }
            ?.substringAfter('⏣')?.filter { it.code in 32..126 }?.trim() ?: ""
        tabLines.forEach { readProfile(it) }
    }
}
