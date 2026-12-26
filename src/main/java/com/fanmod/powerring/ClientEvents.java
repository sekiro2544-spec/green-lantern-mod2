package com.fanmod.powerring;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderArmEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Клавиши, позы полёта и выстрелов. */
@Mod.EventBusSubscriber(modid = PowerRingMod.MODID, value = Dist.CLIENT)
public class ClientEvents {
    private static final float MAX_TILT = 80.0F;
    private static final Map<UUID, float[]> TILT = new HashMap<>();
    private static boolean holding;
    // Сколько тиков каждый игрок заряжает кольцо
    private static final Map<UUID, Integer> CHARGING = new HashMap<>();

    private static final HumanoidModel.ArmPose POSE =
            HumanoidModel.ArmPose.create("POWERRING", false, ClientEvents::pose);

    private static Network.StateMessage worn(Player player) {
        Network.StateMessage state = ClientState.PLAYERS.get(player.getUUID());
        return state != null && state.worn() ? state : null;
    }

    static boolean isFlying(Player player) {
        Network.StateMessage state = worn(player);
        if (state == null) return false;
        return player == Minecraft.getInstance().player ? player.getAbilities().flying : state.flying();
    }

    private static boolean isAiming(Player player) {
        Network.StateMessage state = worn(player);
        return state != null && (ClientState.CASTS.containsKey(player.getUUID()) || state.grabbed() >= 0
                || player.getMainHandItem().getItem() instanceof ConstructItems.Gun
                || player.getMainHandItem().getItem() instanceof ConstructItems.Bow
                || (state.flags() & (Abilities.FLAG_BEAM | Abilities.FLAG_SHIELD | Abilities.FLAG_CHARGE | Abilities.FLAG_CATCH)) != 0);
    }

    private static boolean has(Player player, int flag) {
        Network.StateMessage state = worn(player);
        return state != null && (state.flags() & flag) != 0;
    }

    private static float charge(Player player, float partial) {
        Integer age = CHARGING.get(player.getUUID());
        return age == null ? 0.0F : Mth.clamp((age + partial) / 10.0F, 0.0F, 1.0F);
    }

    private static void send(int action) {
        Network.CHANNEL.sendToServer(new Network.KeyMessage(action, 0, 0));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        while (ClientSetup.USE.consumeClick()) {
            send(Network.START);
            holding = true;
        }
        if (holding && !ClientSetup.USE.isDown()) {
            send(Network.STOP);
            holding = false;
        }
        while (ClientSetup.MENU.consumeClick()) {
            if (worn(mc.player) != null) mc.setScreen(new AbilityScreen());
        }
        while (ClientSetup.REMOVE.consumeClick()) send(Network.REMOVE);
        while (ClientSetup.SUIT.consumeClick()) {
            if (worn(mc.player) != null) send(Network.SUIT);
        }

        if (mc.isPaused()) return;
        ClientState.tick();
        ClientState.Fx shot = ClientState.CASTS.get(mc.player.getUUID());
        if (shot != null && shot.data.type() == Network.TRACER && shot.age == 1) {
            mc.player.setXRot(mc.player.getXRot() - 1.2F);
        }
        for (AbstractClientPlayer player : mc.level.players()) {
            if (has(player, Abilities.FLAG_CHARGE)) {
                CHARGING.merge(player.getUUID(), 1, Integer::sum);
            } else {
                CHARGING.remove(player.getUUID());
            }
            float[] tilt = TILT.computeIfAbsent(player.getUUID(), id -> new float[2]);
            double dx = player.getX() - player.xo;
            double dz = player.getZ() - player.zo;
            float goal = isFlying(player)
                    ? Math.min(MAX_TILT, (float) Math.sqrt(dx * dx + dz * dz) * 140.0F) : 0.0F;
            tilt[0] = tilt[1];
            tilt[1] += (goal - tilt[1]) * 0.25F;
        }
    }

    private static float tilt(UUID id, float partialTick) {
        float[] tilt = TILT.get(id);
        return tilt == null ? 0.0F : Mth.lerp(partialTick, tilt[0], tilt[1]);
    }

    private static void pose(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        if (!(entity instanceof Player player)) return;
        float partial = Minecraft.getInstance().getFrameTime();
        float tilt = tilt(player.getUUID(), partial);
        float amount = Mth.clamp(tilt / 50.0F, 0.0F, 1.0F);
        boolean flying = isFlying(player);
        ClientState.Fx cast = ClientState.CASTS.get(player.getUUID());
        int type = cast == null ? -1 : cast.data.type();
        float age = cast == null ? 0.0F : cast.age + partial;
        float pitch = (float) Math.toRadians(player.getViewXRot(partial));
        float forward = -Mth.HALF_PI + pitch - (float) Math.toRadians(tilt);

        if (arm == HumanoidArm.RIGHT) {
            if (flying) {
                model.rightArm.xRot = Mth.lerp(amount, 0.0F, -3.05F);
                model.rightArm.yRot = 0.0F;
                model.rightArm.zRot = Mth.lerp(amount, 0.35F, 0.0F);
                model.rightLeg.xRot = 0.05F;
                model.leftLeg.xRot = Mth.lerp(amount, 0.3F, 0.1F);
                model.head.xRot -= (float) Math.toRadians(tilt) * 0.8F;
            }
            if (has(player, Abilities.FLAG_CHARGE)) {
                float k = charge(player, partial);
                float push = Mth.sin((player.tickCount + partial) * 0.35F) * 0.04F;
                float xRot = -1.15F;
                float yRot = -0.6F;
                if (has(player, Abilities.FLAG_CHARGE_BLOCK)) {
                    // Рука тянется к фонарю на блоке
                    BlockPos lamp = BlockPos.of(worn(player).lamp());
                    Vec3 d = Vec3.atCenterOf(lamp).subtract(player.getPosition(partial).add(0, 1.35D, 0));
                    float down = (float) Math.atan2(-d.y, Math.sqrt(d.x * d.x + d.z * d.z));
                    float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
                    float body = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
                    xRot = -Mth.HALF_PI + down;
                    yRot = (float) Math.toRadians(Mth.clamp(Mth.wrapDegrees(yaw - body), -70.0F, 70.0F));
                } else {
                    model.leftArm.xRot = -1.1F * k;
                    model.leftArm.yRot = 0.5F * k;
                    model.leftArm.zRot = 0.0F;
                }
                model.rightArm.xRot = (xRot + push) * k;
                model.rightArm.yRot = yRot * k;
                model.rightArm.zRot = 0.0F;
            } else if (isAiming(player)) {
                model.rightArm.yRot = -0.05F;
                model.rightArm.zRot = 0.0F;
                if (type == Network.HAMMER) {
                    // Замах над головой и удар
                    float k = Mth.clamp(age / 10.0F, 0.0F, 1.0F);
                    model.rightArm.xRot = Mth.lerp(k * k * k, -3.1F, -0.7F);
                } else if (type == Network.NOVA) {
                    model.rightArm.xRot = 0.0F;
                    model.rightArm.zRot = 1.6F;
                } else {
                    float recoil = cast == null ? 0.0F : Math.max(0.0F, 1.0F - age / 5.0F);
                    model.rightArm.xRot = forward - recoil * 0.45F;
                }
            }
        } else {
            if (flying) {
                model.leftArm.xRot = 0.1F;
                model.leftArm.yRot = 0.0F;
                model.leftArm.zRot = Mth.lerp(amount, -0.35F, -0.1F);
                // На ускорении обе руки вперёд
                if (has(player, Abilities.FLAG_BOOST)) model.leftArm.xRot = -3.05F;
            }
            if (type == Network.NOVA) {
                model.leftArm.xRot = 0.0F;
                model.leftArm.zRot = -1.6F;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeRender(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        PoseStack stack = event.getPoseStack();
        stack.pushPose();
        // Шапка скина торчит из-под шлема
        if (SuitLayer.wears(player, EquipmentSlot.HEAD)) event.getRenderer().getModel().hat.visible = false;

        boolean flying = isFlying(player);
        if (!flying && !isAiming(player)) return;
        PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
        model.rightArmPose = POSE;
        ClientState.Fx cast = ClientState.CASTS.get(player.getUUID());
        boolean chargingInHand = has(player, Abilities.FLAG_CHARGE) && !has(player, Abilities.FLAG_CHARGE_BLOCK);
        if (flying || chargingInHand || cast != null && cast.data.type() == Network.NOVA) {
            model.leftArmPose = POSE;
        }
        if (!flying) return;

        float partial = event.getPartialTick();
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        float hover = Mth.sin((player.tickCount + partial) * 0.12F) * 0.06F;
        stack.translate(0.0D, 0.9D + hover, 0.0D);
        stack.mulPose(Axis.YP.rotationDegrees(-yaw));
        stack.mulPose(Axis.XP.rotationDegrees(tilt(player.getUUID(), partial)));
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.translate(0.0D, -0.9D, 0.0D);
    }

    @SubscribeEvent
    public static void afterRender(RenderPlayerEvent.Post event) {
        event.getPoseStack().popPose();
    }

    // Отдача руки от первого лица
    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !isAiming(mc.player)) return;
        float grip = charge(mc.player, event.getPartialTick());
        if (grip > 0.0F) {
            // Обе руки сходятся к центру экрана
            if (event.getHand() == InteractionHand.MAIN_HAND) {
                float push = Mth.sin((mc.player.tickCount + event.getPartialTick()) * 0.35F) * 0.015F;
                event.getPoseStack().translate(-0.32D * grip, 0.16D * grip + push, -0.2D * grip);
            } else {
                event.getPoseStack().translate(0.6D * grip, -0.04D * grip, 0.0D);
            }
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        ClientState.Fx cast = ClientState.CASTS.get(mc.player.getUUID());
        float age = cast == null ? 14.0F : cast.age + event.getPartialTick();
        float kick = Math.max(0.0F, 1.0F - age / 7.0F);
        PoseStack stack = event.getPoseStack();
        if (cast != null && cast.data.type() == Network.HAMMER) {
            float k = Mth.clamp(age / 10.0F, 0.0F, 1.0F);
            stack.translate(0.0D, 0.35D * (1.0F - k * k * k) - 0.1D, -0.2D * k);
        } else {
            stack.translate(-0.12D, 0.08D, -0.2D + kick * 0.25D);
        }
    }

    // Перчатка с кольцом от первого лица
    @SubscribeEvent
    public static void onArm(RenderArmEvent event) {
        AbstractClientPlayer player = event.getPlayer();
        Network.StateMessage state = worn(player);
        if (state == null) return;
        boolean left = event.getArm() == HumanoidArm.LEFT;
        PoseStack stack = event.getPoseStack();
        Draw.setCorps(Corps.byIndex(state.corps()));
        stack.pushPose();
        stack.translate((left ? 5.0F : -5.0F) / 16.0F, 2.0F / 16.0F, 0.0F);
        stack.mulPose(Axis.ZP.rotation(left ? -0.05F : 0.05F));
        SuitLayer.firstPerson(stack, event.getMultiBufferSource(), event.getPackedLight(), state.energy() > 0, left);
        stack.popPose();
        Draw.setCorps(Corps.WILL);
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientState.clear();
        TILT.clear();
        CHARGING.clear();
        holding = false;
    }
}
