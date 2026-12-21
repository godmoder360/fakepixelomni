package com.godmoder360.fpomni.extras

import com.godmoder360.fpomni.config.Slider
import com.godmoder360.fpomni.core.Category
import com.godmoder360.fpomni.core.ChatLineEvent
import com.godmoder360.fpomni.core.Commands
import com.godmoder360.fpomni.core.Module
import com.godmoder360.fpomni.core.SkyBlockState
import com.godmoder360.fpomni.render.WorldRender
import net.minecraft.client.Minecraft
import net.minecraft.util.AxisAlignedBB
import net.minecraftforge.client.event.RenderWorldLastEvent
import net.minecraftforge.event.world.WorldEvent

object DeathMarkerModule : Module("death_marker", "Death Marker", Category.GENERAL, "Marks where you died so you can go back for your things") {
    private val minutes = setting(Slider("minutes", "Keep for (min)", "How long the marker stays", 10.0, 1.0, 60.0, 1.0))

    private class Spot(val x: Double, val y: Double, val z: Double, val until: Long)

    private var spot: Spot? = null

    override fun register() {
        on<ChatLineEvent> { e ->
            if (e.actionBar || !SkyBlockState.inSkyBlock || !Parsers.isOwnDeath(e.plain)) return@on
            val p = Minecraft.getMinecraft().thePlayer ?: return@on
            spot = Spot(p.posX, p.posY, p.posZ, System.currentTimeMillis() + (minutes.value * 60_000).toLong())
        }
        on<RenderWorldLastEvent> { e ->
            val s = spot ?: return@on
            val p = Minecraft.getMinecraft().thePlayer ?: return@on
            val dx = s.x - p.posX
            val dy = s.y - p.posY
            val dz = s.z - p.posZ
            val distance = Math.sqrt(dx * dx + dy * dy + dz * dz)
            // Close enough counts as arrived.
            if (System.currentTimeMillis() > s.until || distance < 3) {
                spot = null
                return@on
            }
            val box = AxisAlignedBB(s.x - 0.4, s.y, s.z - 0.4, s.x + 0.4, s.y + 1.8, s.z + 0.4)
            WorldRender.box(box, 0xFFFF5555.toInt(), e.partialTicks)
            WorldRender.label("§cYou died here §f${distance.toInt()}m", s.x, s.y + 2.3, s.z, e.partialTicks)
        }
        on<WorldEvent.Load> { spot = null }
        Commands.register("death", "/fpomni death [clear] - where you last died") { args, reply ->
            val s = spot
            if (args.firstOrNull() == "clear") {
                spot = null
                reply("Cleared")
            } else if (s == null) reply("No death marked")
            else reply("You died at ${Math.floor(s.x).toInt()}, ${Math.floor(s.y).toInt()}, ${Math.floor(s.z).toInt()}")
        }
    }
}
