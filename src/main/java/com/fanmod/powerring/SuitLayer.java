package com.fanmod.powerring;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;

/** Объёмное кольцо на правой руке. Светится только камень. */
public class SuitLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public SuitLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float age,
                       float headYaw, float headPitch) {
        Network.StateMessage state = ClientState.PLAYERS.get(player.getUUID());
        if (state == null || !state.worn() || player.isInvisible()) return;
        stack.pushPose();
        getParentModel().rightArm.translateAndRotate(stack);
        drawRing(stack, buffers, light, player, state.energy() > 0);
        stack.popPose();
    }

    private static void box(PoseStack stack, MultiBufferSource buffers, int light,
                            float x1, float y1, float z1, float x2, float y2, float z2, int color) {
        Draw.solid(stack, buffers, light, x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16, color);
    }

    private static void finger(PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                               float x1, float y1, float z1, float x2, float y2, float z2) {
        Draw.skin(stack, buffers, light, player.getSkinTextureLocation(),
                x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16);
    }

    /** Кисть с пальцами и кольцо на указательном. Координаты в пикселях от плеча. */
    public static void drawRing(PoseStack stack, MultiBufferSource buffers, int light,
                                AbstractClientPlayer player, boolean powered) {
        float x = "slim".equals(player.getModelName()) ? -2.0F : -3.0F;
        float fx1 = x + 0.2F;
        float fx2 = x + 1.7F;
        float fz1 = -1.9F;
        float fz2 = -0.4F;
        // Вытянутый указательный палец, остальные согнуты
        finger(stack, buffers, light, player, fx1, 10.0F, fz1, fx2, 13.4F, fz2);
        finger(stack, buffers, light, player, fx1, 10.0F, -0.25F, 0.2F, 11.0F, 0.45F);
        finger(stack, buffers, light, player, fx1, 10.0F, 0.6F, 0.2F, 10.9F, 1.25F);
        finger(stack, buffers, light, player, fx1, 10.0F, 1.4F, 0.2F, 10.7F, 1.95F);
        finger(stack, buffers, light, player, 0.2F, 9.2F, -2.5F, 1.1F, 11.4F, -1.5F);

        int band = 0x1F8F4A;
        int rim = 0x4FCB78;
        // Ободок вокруг пальца
        box(stack, buffers, light, fx1 - 0.3F, 11.1F, fz1 - 0.3F, fx1, 12.1F, fz2 + 0.3F, band);
        box(stack, buffers, light, fx2, 11.1F, fz1 - 0.3F, fx2 + 0.3F, 12.1F, fz2 + 0.3F, band);
        box(stack, buffers, light, fx1, 11.1F, fz1 - 0.3F, fx2, 12.1F, fz1, band);
        box(stack, buffers, light, fx1, 11.1F, fz2, fx2, 12.1F, fz2 + 0.3F, band);
        // Оправа и камень
        box(stack, buffers, light, fx1 - 0.7F, 10.8F, fz1 - 0.1F, fx1 - 0.3F, 12.4F, fz2 + 0.1F, rim);
        box(stack, buffers, powered ? Draw.FULL_BRIGHT : light,
                fx1 - 1.1F, 11.1F, fz1 + 0.25F, fx1 - 0.7F, 12.1F, fz2 - 0.25F, powered ? 0xB8FFC8 : 0x406048);
        if (powered) {
            Draw.glow(stack, buffers, (fx1 - 1.4F) / 16, 10.8F / 16, (fz1 - 0.1F) / 16,
                    (fx1 - 0.6F) / 16, 12.4F / 16, (fz2 + 0.1F) / 16, 0x20F060, 80);
        }
    }
}
