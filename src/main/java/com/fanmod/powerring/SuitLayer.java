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

    private static final int PLATE = 0x1D2F29;
    private static final int PLATE_LIGHT = 0x2B4B40;
    private static final int METAL = 0x0C1613;
    private static final int TRIM = 0x3E7360;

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
        PlayerModel<AbstractClientPlayer> model = getParentModel();

        // Свечение линий костюма поверх брони
        if (powered) {
            if (head || chest || feet) glow(stack, buffers, outer, GLOW_OUTER, head, chest, chest, feet, pulse);
            if (legs) glow(stack, buffers, inner, GLOW_INNER, false, true, false, true, pulse);
        }

        // Объёмные детали брони на частях тела
        if (head) {
            stack.pushPose();
            model.head.translateAndRotate(stack);
            helmet(stack, buffers, light, powered, pulse);
            stack.popPose();
        }
        if (chest) {
            stack.pushPose();
            model.body.translateAndRotate(stack);
            torso(stack, buffers, light, powered, pulse, time);
            stack.popPose();
            stack.pushPose();
            model.rightArm.translateAndRotate(stack);
            arm(stack, buffers, light, powered, pulse, true);
            stack.popPose();
            stack.pushPose();
            model.leftArm.translateAndRotate(stack);
            arm(stack, buffers, light, powered, pulse, false);
            stack.popPose();
        }
        if (legs || feet) {
            for (int side = 0; side < 2; side++) {
                stack.pushPose();
                (side == 0 ? model.rightLeg : model.leftLeg).translateAndRotate(stack);
                leg(stack, buffers, light, powered, pulse, legs, feet);
                stack.popPose();
            }
        }

        // Перчатка на левой руке и кулак с кольцом на правой
        stack.pushPose();
        model.leftArm.translateAndRotate(stack);
        box(stack, buffers, light, -0.8F + 0.2F, 3.4F, -2.4F, 3.5F, 10.4F, 2.4F, METAL);
        box(stack, buffers, light, -0.6F, 10.0F, -2.6F, 3.4F, 12.3F, 2.6F, METAL);
        stack.popPose();
        stack.pushPose();
        model.rightArm.translateAndRotate(stack);
        drawRing(stack, buffers, light, player, powered);
        stack.popPose();
    }

    /** Шлем: гребень, лобная плита, маска с визором, вентиляция и боковые обтекатели. */
    private static void helmet(PoseStack stack, MultiBufferSource buffers, int light, boolean powered, float pulse) {
        box(stack, buffers, light, -0.7F, -10.6F, -3.8F, 0.7F, -8.9F, 3.8F, PLATE_LIGHT);
        box(stack, buffers, light, -0.4F, -11.2F, -2.2F, 0.4F, -10.5F, 2.2F, TRIM);
        box(stack, buffers, light, -4.6F, -9.5F, -5.6F, 4.6F, -7.0F, -4.8F, PLATE);
        box(stack, buffers, light, -4.4F, -7.6F, -6.0F, 4.4F, -5.6F, -5.0F, PLATE);
        box(stack, buffers, light, -4.4F, -3.9F, -6.0F, 4.4F, -0.8F, -5.0F, PLATE);
        lamp(stack, buffers, powered, pulse, -3.6F, -5.5F, -5.7F, 3.6F, -4.0F, -5.3F);
        for (int i = -1; i <= 1; i++) {
            box(stack, buffers, light, i * 1.8F - 0.4F, -3.2F, -6.3F, i * 1.8F + 0.4F, -1.2F, -5.9F, METAL);
        }
        for (int side = -1; side <= 1; side += 2) {
            float x1 = side < 0 ? -6.2F : 5.2F;
            box(stack, buffers, light, x1, -7.0F, -2.6F, x1 + 1.0F, -1.2F, 2.6F, PLATE);
            lamp(stack, buffers, powered, pulse, side < 0 ? -6.4F : 6.2F, -4.6F, -0.6F,
                    side < 0 ? -6.2F : 6.4F, -3.4F, 0.6F);
        }
    }

    /** Торс: грудная плита, воротник, пресс, пояс с подсумками, ранец и маленькая эмблема. */
    private void torso(PoseStack stack, MultiBufferSource buffers, int light, boolean powered, float pulse,
                       float time) {
        box(stack, buffers, light, -4.2F, 0.2F, -4.4F, 4.2F, 7.4F, -3.1F, PLATE);
        box(stack, buffers, light, -3.4F, 0.8F, -4.9F, 3.4F, 6.6F, -4.4F, PLATE_LIGHT);
        for (int side = -1; side <= 1; side += 2) {
            float x1 = side < 0 ? -5.6F : 4.2F;
            box(stack, buffers, light, x1, 0.6F, -3.8F, x1 + 1.4F, 6.8F, -2.4F, PLATE);
        }
        box(stack, buffers, light, -3.8F, -1.9F, -4.0F, 3.8F, 0.3F, 4.0F, PLATE);
        box(stack, buffers, light, -3.0F, -2.3F, -3.2F, 3.0F, -1.9F, 3.2F, METAL);
        for (int i = 0; i < 3; i++) {
            box(stack, buffers, light, -3.7F, 7.8F + i * 1.5F, -3.8F, 3.7F, 8.9F + i * 1.5F, -3.1F,
                    i % 2 == 0 ? METAL : PLATE);
        }
        box(stack, buffers, light, -4.4F, 12.0F, -3.6F, 4.4F, 13.2F, 3.6F, METAL);
        box(stack, buffers, light, -3.8F, 10.9F, -4.3F, -2.0F, 12.6F, -3.5F, PLATE);
        box(stack, buffers, light, 2.0F, 10.9F, -4.3F, 3.8F, 12.6F, -3.5F, PLATE);
        // Ранец с вентиляцией и двумя выхлопами
        box(stack, buffers, light, -3.8F, 0.6F, 3.0F, 3.8F, 9.6F, 5.3F, PLATE);
        box(stack, buffers, light, -2.9F, 1.4F, 5.3F, 2.9F, 8.8F, 5.9F, METAL);
        lamp(stack, buffers, powered, pulse, -2.0F, 2.2F, 5.9F, 2.0F, 2.8F, 6.2F);
        lamp(stack, buffers, powered, pulse, -2.0F, 3.6F, 5.9F, 2.0F, 4.2F, 6.2F);
        for (int side = -1; side <= 1; side += 2) {
            float x = side * 2.6F;
            box(stack, buffers, light, x - 0.9F, 8.4F, 4.2F, x + 0.9F, 10.4F, 6.2F, METAL);
            lamp(stack, buffers, powered, pulse, x - 0.5F, 10.4F, 4.7F, x + 0.5F, 10.7F, 5.7F);
        }
        emblem(stack, buffers, light, powered, time);
    }

    private static void arm(PoseStack stack, MultiBufferSource buffers, int light, boolean powered, float pulse,
                            boolean right) {
        float c = right ? -1.0F : 1.0F;
        // Наплечник из трёх слоёв
        box(stack, buffers, light, c - 3.7F, -3.5F, -3.7F, c + 3.7F, -0.3F, 3.7F, PLATE);
        box(stack, buffers, light, c - 3.1F, -4.5F, -3.1F, c + 3.1F, -3.5F, 3.1F, PLATE_LIGHT);
        box(stack, buffers, light, c - 2.3F, -5.1F, -2.3F, c + 2.3F, -4.5F, 2.3F, METAL);
        box(stack, buffers, light, c - 3.9F, -0.7F, -3.9F, c + 3.9F, 0.1F, 3.9F, METAL);
        float outer = right ? c - 3.9F : c + 3.7F;
        lamp(stack, buffers, powered, pulse, outer, -3.0F, -1.0F, outer + 0.2F, -1.8F, 1.0F);
        // Налокотник
        box(stack, buffers, light, c - 2.9F, 3.0F, -2.9F, c + 2.9F, 5.2F, 2.9F, PLATE);
        box(stack, buffers, light, c - 2.4F, 3.4F, -3.5F, c + 2.4F, 4.8F, -2.9F, PLATE_LIGHT);
        // Наруч с линией света
        box(stack, buffers, light, c - 2.8F, 6.0F, -2.8F, c + 2.8F, 9.6F, 2.8F, PLATE_LIGHT);
        lamp(stack, buffers, powered, pulse, c - 2.0F, 7.4F, -2.95F, c + 2.0F, 7.9F, -2.8F);
    }

    private static void leg(PoseStack stack, MultiBufferSource buffers, int light, boolean powered, float pulse,
                            boolean legs, boolean feet) {
        if (legs) {
            box(stack, buffers, light, -2.9F, 0.4F, -3.1F, 2.9F, 5.2F, 2.9F, PLATE);
            box(stack, buffers, light, -2.4F, 0.8F, -3.6F, 2.4F, 4.8F, -3.1F, PLATE_LIGHT);
            box(stack, buffers, light, -2.7F, 5.0F, -4.4F, 2.7F, 7.4F, -2.6F, PLATE_LIGHT);
            lamp(stack, buffers, powered, pulse, -1.0F, 5.7F, -4.7F, 1.0F, 6.3F, -4.4F);
            box(stack, buffers, light, -2.7F, 7.6F, -3.4F, 2.7F, 10.4F, -2.2F, PLATE);
            box(stack, buffers, light, -2.7F, 6.0F, 2.2F, 2.7F, 10.0F, 3.1F, METAL);
        }
        if (feet) {
            box(stack, buffers, light, -3.0F, 10.2F, -3.3F, 3.0F, 12.5F, 3.0F, METAL);
            box(stack, buffers, light, -2.7F, 10.9F, -4.8F, 2.7F, 12.5F, -3.3F, PLATE);
            box(stack, buffers, light, -2.7F, 10.6F, 3.0F, 2.7F, 12.5F, 3.8F, PLATE);
        }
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

    /** Небольшая объёмная эмблема на грудной плите: кольцо из сегментов, ромбовидное ядро и шипы. */
    private void emblem(PoseStack stack, MultiBufferSource buffers, int light, boolean powered, float time) {
        float pulse = 0.78F + 0.22F * Mth.sin(time * 0.15F);
        float surface = -4.9F;
        float cy = 3.6F;
        stack.pushPose();
        // Уменьшаем эмблему вдвое относительно её центра
        stack.translate(0.0D, cy / 16.0D, surface / 16.0D);
        stack.scale(0.5F, 0.5F, 0.5F);
        stack.translate(0.0D, -cy / 16.0D, -surface / 16.0D);

        int metal = 0x0B1B15;
        box(stack, buffers, light, -3.2F, cy - 3.8F, surface - 0.7F, 3.2F, cy + 3.8F, surface + 0.2F, metal);
        box(stack, buffers, light, -3.8F, cy - 3.2F, surface - 0.7F, 3.8F, cy + 3.2F, surface + 0.2F, metal);
        box(stack, buffers, light, -0.6F, cy - 4.8F, surface - 1.0F, 0.6F, cy - 3.6F, surface + 0.1F, 0x143A2A);
        box(stack, buffers, light, -0.6F, cy + 3.6F, surface - 1.0F, 0.6F, cy + 4.8F, surface + 0.1F, 0x143A2A);
        box(stack, buffers, light, -4.8F, cy - 0.6F, surface - 1.0F, -3.6F, cy + 0.6F, surface + 0.1F, 0x143A2A);
        box(stack, buffers, light, 3.6F, cy - 0.6F, surface - 1.0F, 4.8F, cy + 0.6F, surface + 0.1F, 0x143A2A);
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            float x = (float) Math.cos(a) * 2.7F;
            float y = (float) Math.sin(a) * 2.7F;
            lamp(stack, buffers, powered, pulse, x - 0.6F, cy + y - 0.6F, surface - 1.5F,
                    x + 0.6F, cy + y + 0.6F, surface - 0.7F);
        }
        stack.pushPose();
        stack.translate(0.0D, cy / 16.0D, (surface - 1.0F) / 16.0D);
        stack.mulPose(Axis.ZP.rotationDegrees(45.0F + Mth.sin(time * 0.05F) * 6.0F));
        lamp(stack, buffers, powered, pulse, -1.3F, -1.3F, -1.1F, 1.3F, 1.3F, 0.4F);
        stack.popPose();
        stack.popPose();
    }

    private static void box(PoseStack stack, MultiBufferSource buffers, int light,
                            float x1, float y1, float z1, float x2, float y2, float z2, int color) {
        Draw.solid(stack, buffers, light, x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16, color);
    }

    /** Рука в перчатке: сжатый кулак с кольцом на среднем пальце. Координаты в пикселях от плеча. */
    public static void drawRing(PoseStack stack, MultiBufferSource buffers, int light,
                                AbstractClientPlayer player, boolean powered) {
        float pulse = 0.85F;
        int glove = 0x0B1512;
        int knuckle = 0x16251F;
        int band = 0x1F8F4A;
        int rim = 0x4FCB78;
        // Рукав перчатки до локтя и обшлаг
        box(stack, buffers, light, -3.35F, 3.0F, -2.35F, 1.35F, 10.4F, 2.35F, glove);
        box(stack, buffers, light, -3.6F, 3.0F, -2.6F, 1.6F, 4.2F, 2.6F, knuckle);
        // Тыльная сторона кисти и ладонь
        box(stack, buffers, light, -3.1F, 10.0F, -2.5F, 1.1F, 12.4F, 2.5F, glove);
        // Четыре согнутых пальца, от указательного к мизинцу
        float[] fx = {0.1F, -0.9F, -1.9F, -2.9F};
        for (int i = 0; i < 4; i++) {
            float x = fx[i];
            box(stack, buffers, light, x - 0.05F, 10.2F, -3.6F, x + 0.95F, 11.4F, -2.3F, knuckle);
            box(stack, buffers, light, x - 0.05F, 11.4F, -3.6F, x + 0.95F, 12.6F, -2.8F, glove);
        }
        // Большой палец поверх согнутых
        box(stack, buffers, light, -0.2F, 11.3F, -3.9F, 1.4F, 12.3F, -2.7F, knuckle);
        // Кольцо на среднем пальце
        float rx = fx[1];
        box(stack, buffers, light, rx - 0.3F, 10.0F, -3.85F, rx + 1.2F, 11.7F, -2.2F, band);
        box(stack, buffers, light, rx - 0.45F, 10.0F, -3.95F, rx + 1.35F, 10.6F, -3.35F, rim);
        lamp(stack, buffers, powered, pulse, rx - 0.05F, 9.3F, -3.9F, rx + 0.95F, 10.3F, -2.9F);
    }
}
