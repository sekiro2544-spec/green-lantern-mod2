package com.fanmod.powerring;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/** Свечение костюма-брони, объёмная эмблема на груди и кольцо на пальце. */
public class SuitLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation SUIT =
            new ResourceLocation(PowerRingMod.MODID, "textures/entity/suit.png");
    private static final ResourceLocation GLOW_OUTER =
            new ResourceLocation(PowerRingMod.MODID, "textures/models/armor/power_suit_glow_1.png");
    private static final ResourceLocation GLOW_INNER =
            new ResourceLocation(PowerRingMod.MODID, "textures/models/armor/power_suit_glow_2.png");

    private final HumanoidModel<AbstractClientPlayer> outer;
    private final HumanoidModel<AbstractClientPlayer> inner;

    public SuitLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                     HumanoidModel<AbstractClientPlayer> outer, HumanoidModel<AbstractClientPlayer> inner) {
        super(parent);
        this.outer = outer;
        this.inner = inner;
    }

    private static boolean wears(Player player, EquipmentSlot slot) {
        return player.getItemBySlot(slot).getItem() instanceof SuitItem;
    }

    @Override
    public void render(PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float age,
                       float headYaw, float headPitch) {
        Network.StateMessage state = ClientState.PLAYERS.get(player.getUUID());
        if (state == null || !state.worn() || player.isInvisible()) return;
        boolean powered = state.energy() > 0;
        float time = player.tickCount + partialTick;
        float pulse = 0.78F + 0.22F * Mth.sin(time * 0.15F);

        boolean head = wears(player, EquipmentSlot.HEAD);
        boolean chest = wears(player, EquipmentSlot.CHEST);
        boolean legs = wears(player, EquipmentSlot.LEGS);
        boolean feet = wears(player, EquipmentSlot.FEET);

        // Свечение линий костюма поверх брони
        if (powered) {
            if (head || chest || feet) glow(stack, buffers, outer, GLOW_OUTER, head, chest, chest, feet, pulse);
            if (legs) glow(stack, buffers, inner, GLOW_INNER, false, true, false, true, pulse);
        }
        if (chest) emblem(stack, buffers, light, powered, time);

        stack.pushPose();
        getParentModel().rightArm.translateAndRotate(stack);
        drawRing(stack, buffers, light, player, powered);
        stack.popPose();
    }

    private void glow(PoseStack stack, MultiBufferSource buffers, HumanoidModel<AbstractClientPlayer> model,
                      ResourceLocation texture, boolean head, boolean body, boolean arms, boolean legs,
                      float pulse) {
        getParentModel().copyPropertiesTo(model);
        model.setAllVisible(false);
        model.head.visible = head;
        model.body.visible = body;
        model.rightArm.visible = arms;
        model.leftArm.visible = arms;
        model.rightLeg.visible = legs;
        model.leftLeg.visible = legs;
        model.renderToBuffer(stack, buffers.getBuffer(RenderType.eyes(texture)), Draw.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, pulse, pulse, pulse, 1.0F);
    }

    private static void lamp(PoseStack stack, MultiBufferSource buffers, boolean powered, float pulse,
                             float x1, float y1, float z1, float x2, float y2, float z2) {
        if (powered) {
            Draw.glow(stack, buffers, x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16, 0xC8FFD8, 255);
            float g = 0.45F;
            Draw.glow(stack, buffers, (x1 - g) / 16, (y1 - g) / 16, (z1 - g) / 16, (x2 + g) / 16, (y2 + g) / 16,
                    (z2 + g) / 16, 0x20F060, (int) (95 * pulse));
        } else {
            Draw.solid(stack, buffers, 0xF000F0, x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16, 0x1F5A3A);
        }
    }

    /** Объёмная эмблема костюма: плита, кольцо из сегментов, шипы и ромбовидное ядро. */
    private void emblem(PoseStack stack, MultiBufferSource buffers, int light, boolean powered, float time) {
        float pulse = 0.78F + 0.22F * Mth.sin(time * 0.15F);
        float surface = -3.0F;
        float cy = 4.0F;
        stack.pushPose();
        getParentModel().body.translateAndRotate(stack);

        // Тёмная плита-основание
        int metal = 0x0B1B15;
        box(stack, buffers, light, -3.2F, cy - 3.8F, surface - 0.7F, 3.2F, cy + 3.8F, surface + 0.2F, metal);
        box(stack, buffers, light, -3.8F, cy - 3.2F, surface - 0.7F, 3.8F, cy + 3.2F, surface + 0.2F, metal);
        // Шипы по сторонам света
        box(stack, buffers, light, -0.6F, cy - 4.8F, surface - 1.0F, 0.6F, cy - 3.6F, surface + 0.1F, 0x143A2A);
        box(stack, buffers, light, -0.6F, cy + 3.6F, surface - 1.0F, 0.6F, cy + 4.8F, surface + 0.1F, 0x143A2A);
        box(stack, buffers, light, -4.8F, cy - 0.6F, surface - 1.0F, -3.6F, cy + 0.6F, surface + 0.1F, 0x143A2A);
        box(stack, buffers, light, 3.6F, cy - 0.6F, surface - 1.0F, 4.8F, cy + 0.6F, surface + 0.1F, 0x143A2A);

        // Кольцо из 12 светящихся сегментов, выступает над плитой
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            float x = (float) Math.cos(a) * 2.7F;
            float y = (float) Math.sin(a) * 2.7F;
            lamp(stack, buffers, powered, pulse, x - 0.6F, cy + y - 0.6F, surface - 1.5F,
                    x + 0.6F, cy + y + 0.6F, surface - 0.7F);
        }
        // Ядро-ромб, чуть вращается качанием
        stack.pushPose();
        stack.translate(0.0D, cy / 16.0D, (surface - 1.0F) / 16.0D);
        stack.mulPose(Axis.ZP.rotationDegrees(45.0F + Mth.sin(time * 0.05F) * 6.0F));
        lamp(stack, buffers, powered, pulse, -1.3F, -1.3F, -1.1F, 1.3F, 1.3F, 0.4F);
        stack.popPose();
        // Огоньки на кончиках шипов
        lamp(stack, buffers, powered, pulse, -0.35F, cy - 4.9F, surface - 1.3F, 0.35F, cy - 4.3F, surface - 0.8F);
        lamp(stack, buffers, powered, pulse, -0.35F, cy + 4.3F, surface - 1.3F, 0.35F, cy + 4.9F, surface - 0.8F);
        lamp(stack, buffers, powered, pulse, -4.9F, cy - 0.35F, surface - 1.3F, -4.3F, cy + 0.35F, surface - 0.8F);
        lamp(stack, buffers, powered, pulse, 4.3F, cy - 0.35F, surface - 1.3F, 4.9F, cy + 0.35F, surface - 0.8F);
        stack.popPose();
    }

    private static void box(PoseStack stack, MultiBufferSource buffers, int light,
                            float x1, float y1, float z1, float x2, float y2, float z2, int color) {
        Draw.solid(stack, buffers, light, x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16, color);
    }

    private static void finger(PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                               float x1, float y1, float z1, float x2, float y2, float z2) {
        // Пальцы в перчатке костюма: берём тёмный пиксель его текстуры
        Draw.textured(stack, buffers, light, SUIT, 48.5F / 64.0F, 25.5F / 64.0F,
                x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16, 0xFFFFFF);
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
