package com.godmoder360.fpomni.dungeons

import com.godmoder360.fpomni.FakepixelOmni
import net.minecraft.util.BlockPos
import java.lang.reflect.Method

/**
 * Asks Aetheria which dungeon room you are in and how it is rotated, so a saved block can be
 * found again in any run. Reflection keeps Aetheria optional.
 */
object AetheriaRooms {
    /** [minX]..[maxX] and [minZ]..[maxZ] are the room's blocks, walls included. */
    class Room(val name: String, val minX: Int, val minZ: Int, val maxX: Int, val maxZ: Int) {
        fun contains(x: Int, z: Int) = x >= minX && x <= maxX && z >= minZ && z <= maxZ
    }

    private class Api(val current: Method, val toRoom: Method, val toWorld: Method)

    private val api: Api? by lazy {
        try {
            val c = Class.forName(
                "io.hamlook.aetheria.features.dungeons.rooms.DungeonRoomDetector", false, javaClass.classLoader
            )
            Api(
                c.getMethod("getCurrentRoom"),
                c.getMethod("actualToRelative", BlockPos::class.java),
                c.getMethod("relativeToActual", BlockPos::class.java)
            )
        } catch (e: Throwable) {
            FakepixelOmni.log.info("Aetheria room detection not found")
            null
        }
    }

    val present: Boolean get() = api != null

    fun current(): Room? = try {
        api?.current?.invoke(null)?.let { room ->
            val type = room.javaClass
            val origin = type.getField("origin").get(room) as BlockPos
            val width = type.getField("width").getInt(room)
            val depth = type.getField("height").getInt(room)
            Room(type.getField("name").get(room) as String, origin.x, origin.z, origin.x + width, origin.z + depth)
        }
    } catch (e: Throwable) {
        null
    }

    /** World position to the room's own coordinates; null until the rotation is known. */
    fun toRoom(pos: BlockPos): BlockPos? = convert(api?.toRoom, pos)

    fun toWorld(pos: BlockPos): BlockPos? = convert(api?.toWorld, pos)

    private fun convert(method: Method?, pos: BlockPos): BlockPos? = try {
        method?.invoke(null, pos) as? BlockPos
    } catch (e: Throwable) {
        null
    }
}
