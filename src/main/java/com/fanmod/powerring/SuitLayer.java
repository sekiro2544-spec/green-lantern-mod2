package com.fanmod.powerring;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;

/** Облегающий костюм: собственная тонкая модель с текстурой, бегущее свечение, детали и перчатка с кольцом. */
public class SuitLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(PowerRingMod.MODID, "suit"), "main");

    public static LayerDefinition definition() {
        return LayerDefinition.create(HumanoidModel.createMesh(new CubeDeformation(0.35F), 0.0F), 64, 32);
    }

    private static final String[] VARIANTS = {"full", "legs", "boots"};
    private static final ResourceLocation[] BASE = new ResourceLocation[3];
    private static final ResourceLocation[][] GLOW = new ResourceLocation[3][8];

    static {
        for (int v = 0; v < 3; v++) {
            BASE[v] = new ResourceLocation(PowerRingMod.MODID, "textures/entity/suit/suit_" + VARIANTS[v] + ".png");
            for (int f = 0; f < 8; f++) {
                GLOW[v][f] = new ResourceLocation(PowerRingMod.MODID,
                        "textures/entity/suit/suit_" + VARIANTS[v] + "_g" + f + ".png");
            }
        }
    }

    private final HumanoidModel<AbstractClientPlayer> suit;

    public SuitLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                     HumanoidModel<AbstractClientPlayer> suit) {
        super(parent);
        this.suit = suit;
    }

    public static boolean wears(Player player, EquipmentSlot slot) {
        return player.getItemBySlot(slot).getItem() instanceof SuitItem;
    }

    private static final java.util.Map<java.util.UUID, Boolean> WAS_SUIT = new java.util.HashMap<>();
    private static final java.util.Map<java.util.UUID, Integer> SUIT_START = new java.util.HashMap<>();

    @Override
    public void render(PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                       float limbSwing, float limbSwingAmount, float partialTick, float age,
                       float headYaw, float headPitch) {
        Network.StateMessage st = ClientState.PLAYERS.get(player.getUUID());
        Draw.setCorps(st != null ? Corps.byIndex(st.corps()) : Corps.WILL);
        try {
            renderSuit(stack, buffers, light, player, partialTick);
        } finally {
            Draw.setCorps(Corps.WILL);
        }
    }

    private void renderSuit(PoseStack stack, MultiBufferSource buffers, int light, AbstractClientPlayer player,
                            float partialTick) {
        if (player.isInvisible()) return;
        Network.StateMessage state = ClientState.PLAYERS.get(player.getUUID());
        boolean ring = state != null && state.worn();
        boolean powered = ring && state.energy() > 0;
        float time = player.tickCount + partialTick;
        float pulse = 0.82F + 0.18F * Mth.sin(time * 0.15F);

        boolean suitOn = ring && state.suit();
        boolean wasOn = Boolean.TRUE.equals(WAS_SUIT.get(player.getUUID()));
        if (suitOn && !wasOn) SUIT_START.put(player.getUUID(), player.tickCount);
        WAS_SUIT.put(player.getUUID(), suitOn);
        float appear = 1.0F;
        Integer startTick = SUIT_START.get(player.getUUID());
        if (startTick != null) {
            appear = Mth.clamp((time - startTick) / 20.0F, 0.0F, 1.0F);
            if (appear >= 1.0F) SUIT_START.remove(player.getUUID());
        }
        boolean details = appear > 0.7F;
        Corps corps = Draw.corps();
        boolean head = suitOn || wears(player, EquipmentSlot.HEAD);
        boolean chest = suitOn || wears(player, EquipmentSlot.CHEST);
        boolean legs = suitOn || wears(player, EquipmentSlot.LEGS);
        boolean feet = suitOn || wears(player, EquipmentSlot.FEET);
        PlayerModel<AbstractClientPlayer> model = getParentModel();

        if (head || chest || legs || feet) {
            int variant = feet && !legs ? 2 : legs && !feet ? 1 : 0;
            model.copyPropertiesTo(suit);
            suit.setAllVisible(false);
            suit.head.visible = head;
            suit.body.visible = chest;
            suit.rightArm.visible = chest;
            suit.leftArm.visible = chest;
            suit.rightLeg.visible = legs || feet;
            suit.leftLeg.visible = legs || feet;
            RenderType type = appear < 1.0F ? RenderType.entityTranslucent(BASE[variant])
                    : RenderType.entityCutoutNoCull(BASE[variant]);
            suit.renderToBuffer(stack, buffers.getBuffer(type), light,
                    LivingEntityRenderer.getOverlayCoords(player, 0.0F), corps.mult[0], corps.mult[1],
                    corps.mult[2], appear);
            if (powered) {
                // Энергия бежит по линиям костюма: плавно смешиваем два соседних кадра
                float phase = time * 0.5F;
                int f0 = Math.floorMod((int) Math.floor(phase), 8);
                float t = phase - (float) Math.floor(phase);
                glow(stack, buffers, GLOW[variant][f0], (1.0F - t) * pulse * appear);
                glow(stack, buffers, GLOW[variant][(f0 + 1) & 7], t * pulse * appear);
                // Всплеск света при выстреле и в полёте
                ClientState.Fx cast = ClientState.CASTS.get(player.getUUID());
                float surge = cast == null ? 0.0F : Math.max(0.0F, 1.0F - (cast.age + partialTick) / 10.0F);
                if (ClientEvents.isFlying(player)) surge = Math.max(surge, (state.flags() & Abilities.FLAG_BOOST) != 0 ? 0.8F : 0.4F);
                if (surge > 0.02F) {
                    glow(stack, buffers, GLOW[variant][f0], (1.0F - t) * surge);
                    glow(stack, buffers, GLOW[variant][(f0 + 1) & 7], t * surge);
                }
            }
        }

        // Объёмные детали на частях тела
        if (head && details) {
            stack.pushPose();
            model.head.translateAndRotate(stack);
            parts(stack, buffers, light, SuitParts.HEAD, false, powered, pulse, false);
            stack.popPose();
        }
        if (chest && details) {
            stack.pushPose();
            model.body.translateAndRotate(stack);
            parts(stack, buffers, light, SuitParts.TORSO, false, powered, pulse, false);
            emblem(stack, buffers, light, powered, time);
            if (powered && ClientEvents.isFlying(player)) {
                plumes(stack, buffers, time, (state.flags() & Abilities.FLAG_BOOST) != 0);
            }
            stack.popPose();
            stack.pushPose();
            model.rightArm.translateAndRotate(stack);
            parts(stack, buffers, light, SuitParts.ARM, false, powered, pulse, false);
            stack.popPose();
            stack.pushPose();
            model.leftArm.translateAndRotate(stack);
            parts(stack, buffers, light, SuitParts.ARM, true, powered, pulse, false);
            stack.popPose();
        }
        if ((legs || feet) && details) {
            for (int side = 0; side < 2; side++) {
                stack.pushPose();
                (side == 0 ? model.rightLeg : model.leftLeg).translateAndRotate(stack);
                if (legs) parts(stack, buffers, light, SuitParts.LEG, false, powered, pulse, false);
                if (feet) parts(stack, buffers, light, SuitParts.BOOT, false, powered, pulse, false);
                stack.popPose();
            }
        }

        // Перчатки: правая это кулак с кольцом на среднем пальце, левая такая же без кольца
        if (ring) {
            stack.pushPose();
            model.rightArm.translateAndRotate(stack);
            hand(stack, buffers, light, powered, pulse, false, !chest, false);
            stack.popPose();
            stack.pushPose();
            model.leftArm.translateAndRotate(stack);
            hand(stack, buffers, light, powered, pulse, true, !chest, false);
            stack.popPose();
        }
    }

    private void glow(PoseStack stack, MultiBufferSource buffers, ResourceLocation texture, float alpha) {
        if (alpha <= 0.01F) return;
        int c = Draw.corps().glow;
        suit.renderToBuffer(stack, buffers.getBuffer(RenderType.eyes(texture)), Draw.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, (c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F, (c & 255) / 255.0F,
                Mth.clamp(alpha, 0.0F, 1.0F));
    }

    /** Кулак: на первом лице закрывает всю руку рукавом. */
    public static void firstPerson(PoseStack stack, MultiBufferSource buffers, int light, boolean powered,
                                   boolean left) {
        hand(stack, buffers, light, powered, 0.85F, left, false, true);
    }

    private static void hand(PoseStack stack, MultiBufferSource buffers, int light, boolean powered, float pulse,
                             boolean left, boolean forearm, boolean sleeve) {
        if (sleeve) parts(stack, buffers, light, SuitParts.SLEEVE, left, powered, pulse, false);
        if (forearm) parts(stack, buffers, light, SuitParts.FOREARM, left, powered, pulse, false);
        parts(stack, buffers, light, SuitParts.HAND, left, powered, pulse, !left);
    }

    private static void parts(PoseStack stack, MultiBufferSource buffers, int light, float[][] data,
                              boolean mirror, boolean powered, float pulse, boolean withRing) {
        for (float[] p : data) {
            int type = (int) p[7];
            boolean ringPart = (type & 2) != 0;
            if (ringPart && !withRing) continue;
            float x1 = mirror ? -p[3] : p[0];
            float x2 = mirror ? -p[0] : p[3];
            if ((type & 1) != 0) {
                lamp(stack, buffers, powered, pulse, x1, p[1], p[2], x2, p[4], p[5]);
            } else {
                Draw.solid(stack, buffers, light, x1 / 16, p[1] / 16, p[2] / 16, x2 / 16, p[4] / 16, p[5] / 16,
                        Draw.corps().armor((int) p[6]));
            }
        }
    }

    private static void lamp(PoseStack stack, MultiBufferSource buffers, boolean powered, float pulse,
                             float x1, float y1, float z1, float x2, float y2, float z2) {
        if (powered) {
            Draw.glow(stack, buffers, x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16, 0xC8FFD8, 255);
            float g = 0.35F;
            Draw.glow(stack, buffers, (x1 - g) / 16, (y1 - g) / 16, (z1 - g) / 16, (x2 + g) / 16, (y2 + g) / 16,
                    (z2 + g) / 16, 0x20F060, (int) (85 * pulse));
        } else {
            Draw.solid(stack, buffers, 0xF000F0, x1 / 16, y1 / 16, z1 / 16, x2 / 16, y2 / 16, z2 / 16,
                    Draw.corps().armor(0x2A4C36));
        }
    }

    /** Язычки энергии из сопел ранца в полёте. */
    private static void plumes(PoseStack stack, MultiBufferSource buffers, float time, boolean boost) {
        for (int side = -1; side <= 1; side += 2) {
            float flick = 0.8F + 0.2F * Mth.sin(time * 1.7F + side * 2.0F) + 0.1F * Mth.sin(time * 3.1F);
            float len = (boost ? 8.0F : 3.8F) * flick;
            float x = side * 1.8F;
            Draw.glow(stack, buffers, (x - 0.5F) / 16, 9.8F / 16, 2.9F / 16, (x + 0.5F) / 16, (9.8F + len) / 16,
                    3.7F / 16, 0xE8FFF0, 255);
            Draw.glow(stack, buffers, (x - 1.0F) / 16, 9.8F / 16, 2.4F / 16, (x + 1.0F) / 16,
                    (9.8F + len * 1.3F) / 16, 4.2F / 16, 0x20F060, boost ? 120 : 80);
        }
    }

    /** Маленькая объёмная эмблема на грудной плите: кольцо из огоньков и вращающийся ромб. */
    private void emblem(PoseStack stack, MultiBufferSource buffers, int light, boolean powered, float time) {
        float pulse = 0.78F + 0.22F * Mth.sin(time * 0.15F);
        float surface = -3.05F;
        float cy = 2.9F;
        stack.pushPose();
        stack.translate(0.0D, cy / 16.0D, surface / 16.0D);
        stack.scale(0.42F, 0.42F, 0.42F);
        stack.translate(0.0D, -cy / 16.0D, -surface / 16.0D);
        int metal = Draw.corps().armor(0x0B140F);
        Draw.solid(stack, buffers, light, -3.2F / 16, (cy - 3.8F) / 16, (surface - 0.7F) / 16, 3.2F / 16,
                (cy + 3.8F) / 16, (surface + 0.2F) / 16, metal);
        Draw.solid(stack, buffers, light, -3.8F / 16, (cy - 3.2F) / 16, (surface - 0.7F) / 16, 3.8F / 16,
                (cy + 3.2F) / 16, (surface + 0.2F) / 16, metal);
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            float x = (float) Math.cos(a) * 2.7F;
            float y = (float) Math.sin(a) * 2.7F;
            float on = powered ? 0.6F + 0.4F * Mth.sin(time * 0.2F - i * 0.52F) : 1.0F;
            lamp(stack, buffers, powered, pulse * on, x - 0.6F, cy + y - 0.6F, surface - 1.5F,
                    x + 0.6F, cy + y + 0.6F, surface - 0.7F);
        }
        stack.pushPose();
        stack.translate(0.0D, cy / 16.0D, (surface - 1.0F) / 16.0D);
        stack.mulPose(Axis.ZP.rotationDegrees(45.0F + time * 2.0F));
        lamp(stack, buffers, powered, pulse, -1.3F, -1.3F, -1.1F, 1.3F, 1.3F, 0.4F);
        stack.popPose();
        stack.popPose();
    }
}
