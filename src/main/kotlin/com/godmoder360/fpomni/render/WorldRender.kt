package com.godmoder360.fpomni.render

import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.GlStateManager
import net.minecraft.client.renderer.RenderGlobal
import net.minecraft.entity.Entity
import net.minecraft.util.AxisAlignedBB
import org.lwjgl.opengl.GL11

/** Outlines and labels in the world, visible through walls. Call from RenderWorldLastEvent. */
object WorldRender {
    private fun lerp(last: Double, now: Double, partial: Float) = last + (now - last) * partial

    private fun viewer(): Entity? = Minecraft.getMinecraft().renderViewEntity

    fun box(box: AxisAlignedBB, argb: Int, partial: Float) {
        val v = viewer() ?: return
        GlStateManager.pushMatrix()
        GlStateManager.translate(
            -lerp(v.lastTickPosX, v.posX, partial),
            -lerp(v.lastTickPosY, v.posY, partial),
            -lerp(v.lastTickPosZ, v.posZ, partial)
        )
        GlStateManager.disableTexture2D()
        GlStateManager.disableDepth()
        GlStateManager.disableLighting()
        GlStateManager.enableBlend()
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0)
        GL11.glLineWidth(2.5f)
        GlStateManager.color(
            (argb shr 16 and 255) / 255f, (argb shr 8 and 255) / 255f,
            (argb and 255) / 255f, (argb ushr 24) / 255f
        )
        RenderGlobal.drawSelectionBoundingBox(box)
        GlStateManager.color(1f, 1f, 1f, 1f)
        GL11.glLineWidth(1f)
        GlStateManager.disableBlend()
        GlStateManager.enableDepth()
        GlStateManager.enableTexture2D()
        GlStateManager.popMatrix()
    }

    fun line(x1: Double, y1: Double, z1: Double, x2: Double, y2: Double, z2: Double, argb: Int, partial: Float) {
        val v = viewer() ?: return
        GlStateManager.pushMatrix()
        GlStateManager.translate(
            -lerp(v.lastTickPosX, v.posX, partial),
            -lerp(v.lastTickPosY, v.posY, partial),
            -lerp(v.lastTickPosZ, v.posZ, partial)
        )
        GlStateManager.disableTexture2D()
        GlStateManager.disableDepth()
        GlStateManager.disableLighting()
        GL11.glLineWidth(3f)
        GlStateManager.color((argb shr 16 and 255) / 255f, (argb shr 8 and 255) / 255f, (argb and 255) / 255f, 1f)
        val tessellator = net.minecraft.client.renderer.Tessellator.getInstance()
        val buffer = tessellator.worldRenderer
        buffer.begin(GL11.GL_LINES, net.minecraft.client.renderer.vertex.DefaultVertexFormats.POSITION)
        buffer.pos(x1, y1, z1).endVertex()
        buffer.pos(x2, y2, z2).endVertex()
        tessellator.draw()
        GlStateManager.color(1f, 1f, 1f, 1f)
        GL11.glLineWidth(1f)
        GlStateManager.enableDepth()
        GlStateManager.enableTexture2D()
        GlStateManager.popMatrix()
    }

    /** Text facing the camera; grows with distance so it stays readable. */
    fun label(text: String, x: Double, y: Double, z: Double, partial: Float) {
        val mc = Minecraft.getMinecraft()
        val v = viewer() ?: return
        val dx = x - lerp(v.lastTickPosX, v.posX, partial)
        val dy = y - lerp(v.lastTickPosY, v.posY, partial)
        val dz = z - lerp(v.lastTickPosZ, v.posZ, partial)
        val distance = Math.sqrt(dx * dx + dy * dy + dz * dz)
        val scale = (0.0266 * Math.max(1.0, distance / 8.0)).toFloat()
        val manager = mc.renderManager
        val font = mc.fontRendererObj
        GlStateManager.pushMatrix()
        GlStateManager.translate(dx, dy, dz)
        GlStateManager.rotate(-manager.playerViewY, 0f, 1f, 0f)
        GlStateManager.rotate(manager.playerViewX, 1f, 0f, 0f)
        GlStateManager.scale(-scale, -scale, scale)
        GlStateManager.disableLighting()
        GlStateManager.disableDepth()
        GlStateManager.enableBlend()
        font.drawStringWithShadow(text, -font.getStringWidth(text) / 2f, 0f, -1)
        GlStateManager.enableDepth()
        GlStateManager.popMatrix()
    }
}
