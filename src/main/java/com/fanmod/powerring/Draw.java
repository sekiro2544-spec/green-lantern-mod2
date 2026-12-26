package com.fanmod.powerring;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Рисование кубиков: непрозрачных и светящихся. */
public final class Draw {
    public static final int FULL_BRIGHT = 15728880;
    private static final ResourceLocation WHITE =
            new ResourceLocation(PowerRingMod.MODID, "textures/entity/white.png");

    // Углы: бит 0 это X, бит 1 это Y, бит 2 это Z
    private static final int[][] FACES = {
            {0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};
    private static final float[][] NORMALS = {
            {0, 0, -1}, {0, 0, 1}, {0, -1, 0}, {0, 1, 0}, {-1, 0, 0}, {1, 0, 0}};

    private static Corps tint = Corps.WILL;

    /** Все светящиеся детали ниже рисуются в цвете этого Корпуса. */
    public static void setCorps(Corps corps) {
        tint = corps == null ? Corps.WILL : corps;
    }

    public static Corps corps() {
        return tint;
    }

    public static void glow(PoseStack stack, MultiBufferSource buffers,
                            float x1, float y1, float z1, float x2, float y2, float z2,
                            int rgb, int alpha) {
        rgb = tint.recolor(rgb);
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        Matrix4f m = stack.last().pose();
        for (int[] face : FACES) {
            for (int i = 0; i < 4; i++) point(out, m, face[i], x1, y1, z1, x2, y2, z2, rgb, alpha);
            for (int i = 3; i >= 0; i--) point(out, m, face[i], x1, y1, z1, x2, y2, z2, rgb, alpha);
        }
    }

    private static void point(VertexConsumer out, Matrix4f m, int c,
                              float x1, float y1, float z1, float x2, float y2, float z2,
                              int rgb, int alpha) {
        out.vertex(m, (c & 1) == 0 ? x1 : x2, (c & 2) == 0 ? y1 : y2, (c & 4) == 0 ? z1 : z2)
                .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, Math.max(0, Math.min(255, alpha)))
                .endVertex();
    }

    public static void solid(PoseStack stack, MultiBufferSource buffers, int light,
                             float x1, float y1, float z1, float x2, float y2, float z2, int rgb) {
        textured(stack, buffers, light, WHITE, 0.5F, 0.5F, x1, y1, z1, x2, y2, z2, rgb);
    }

    public static void textured(PoseStack stack, MultiBufferSource buffers, int light, ResourceLocation texture,
                                 float u, float v, float x1, float y1, float z1, float x2, float y2, float z2,
                                 int rgb) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        Matrix4f m = stack.last().pose();
        Matrix3f n = stack.last().normal();
        for (int f = 0; f < FACES.length; f++) {
            for (int c : FACES[f]) {
                out.vertex(m, (c & 1) == 0 ? x1 : x2, (c & 2) == 0 ? y1 : y2, (c & 4) == 0 ? z1 : z2)
                        .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255)
                        .uv(u, v)
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(light)
                        .normal(n, NORMALS[f][0], NORMALS[f][1], NORMALS[f][2])
                        .endVertex();
            }
        }
    }

    /** Кубик цвета кожи игрока: берёт точку с ладони его скина. */
    public static void skin(PoseStack stack, MultiBufferSource buffers, int light, ResourceLocation texture,
                            float x1, float y1, float z1, float x2, float y2, float z2) {
        textured(stack, buffers, light, texture, 48.5F / 64.0F, 17.5F / 64.0F,
                x1, y1, z1, x2, y2, z2, 0xFFFFFF);
    }

    /** Светящийся кубик с яркой серединой. */
    public static void energy(PoseStack stack, MultiBufferSource buffers,
                              float x, float y, float z, float hx, float hy, float hz, int alpha) {
        glow(stack, buffers, x - hx, y - hy, z - hz, x + hx, y + hy, z + hz, 0x20E060, alpha);
        float g = 0.04F;
        glow(stack, buffers, x - hx - g, y - hy - g, z - hz - g, x + hx + g, y + hy + g, z + hz + g,
                0x10A040, alpha / 3);
    }

    /** Поворачивает стек так, чтобы ось Z смотрела по направлению. */
    public static void face(PoseStack stack, Vec3 direction) {
        Vec3 d = direction.normalize();
        stack.mulPose(Axis.YP.rotation((float) Math.atan2(d.x, d.z)));
        stack.mulPose(Axis.XP.rotation((float) -Math.asin(Math.max(-1.0D, Math.min(1.0D, d.y)))));
    }

    /** Отрезок-луч между двумя точками. */
    public static void line(PoseStack stack, MultiBufferSource buffers, Vec3 from, Vec3 to,
                            float width, int rgb, int alpha) {
        Vec3 d = to.subtract(from);
        if (d.lengthSqr() < 1.0E-6D) return;
        stack.pushPose();
        stack.translate(from.x, from.y, from.z);
        face(stack, d);
        glow(stack, buffers, -width, -width, 0, width, width, (float) d.length(), rgb, alpha);
        stack.popPose();
    }
}
