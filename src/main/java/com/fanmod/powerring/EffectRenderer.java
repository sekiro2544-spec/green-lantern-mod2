package com.fanmod.powerring;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Все эффекты способностей: лучи, снаряды, кулак, молот, щиты. */
@Mod.EventBusSubscriber(modid = PowerRingMod.MODID, value = Dist.CLIENT)
public class EffectRenderer {
    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        float partial = event.getPartialTick();
        PoseStack stack = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Vec3 camera = event.getCamera().getPosition();
        stack.pushPose();
        stack.translate(-camera.x, -camera.y, -camera.z);

        for (ClientState.Fx fx : ClientState.EFFECTS) {
            Draw.setCorps(Corps.byIndex(fx.data.corps()));
            effect(stack, buffers, fx, partial);
        }
        for (AbstractClientPlayer player : mc.level.players()) {
            Network.StateMessage state = ClientState.PLAYERS.get(player.getUUID());
            if (state != null && state.worn()) {
                Draw.setCorps(Corps.byIndex(state.corps()));
                continuous(stack, buffers, player, state, partial);
            }
        }
        Draw.setCorps(Corps.WILL);

        stack.popPose();
        buffers.endBatch(RenderType.lightning());
    }

    private static Vec3 ringPos(AbstractClientPlayer player, float partial) {
        Vec3 look = player.getViewVector(partial);
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        Minecraft mc = Minecraft.getInstance();
        boolean firstPerson = player == mc.player && mc.options.getCameraType().isFirstPerson();
        if (firstPerson) {
            Vec3 down = right.cross(look).normalize().scale(-0.22D);
            return player.getEyePosition(partial).add(look.scale(0.7D)).add(right.scale(0.34D)).add(down);
        }
        return player.getPosition(partial).add(0, 1.35D, 0).add(right.scale(0.38D)).add(look.scale(0.7D));
    }

    private static void continuous(PoseStack stack, MultiBufferSource buffers, AbstractClientPlayer player,
                                   Network.StateMessage state, float partial) {
        float time = player.tickCount + partial;
        flightFx(stack, buffers, player, state, partial, time);
        if ((state.flags() & Abilities.FLAG_CATCH) != 0) {
            Vec3 body = player.getPosition(partial).add(0, 1.2D, 0);
            circle(stack, buffers, body, 1.8D, time * 0.12F, 0.02F, 200);
            circle(stack, buffers, body.add(0, 0.25D, 0), 1.5D, -time * 0.09F, 0.012F, 130);
            circle(stack, buffers, body.add(0, -0.25D, 0), 1.5D, time * 0.09F, 0.012F, 130);
        }
        if ((state.flags() & Abilities.FLAG_CHARGE) != 0) charging(stack, buffers, player, state, partial, time);
        if ((state.flags() & Abilities.FLAG_BOOST) != 0) streaks(stack, buffers, player, partial, time);
        if ((state.flags() & Abilities.FLAG_BEAM) != 0) beam(stack, buffers, player, partial, time);
        if ((state.flags() & Abilities.FLAG_SHIELD) != 0) shield(stack, buffers, player, partial, time);
        if ((state.flags() & Abilities.FLAG_DOME) != 0) {
            dome(stack, buffers, player.getPosition(partial).add(0, 1.0D, 0), time);
        }
        if (state.grabbed() >= 0) {
            Entity target = player.level().getEntity(state.grabbed());
            if (target != null) {
                Vec3 center = target.getPosition(partial).add(0, target.getBbHeight() / 2.0D, 0);
                Draw.line(stack, buffers, ringPos(player, partial), center, 0.025F, 0x80FFA0, 220);
                float r = Math.max(target.getBbWidth(), target.getBbHeight() / 2.0F) * 0.8F + 0.2F;
                for (int i = -1; i <= 1; i++) {
                    circle(stack, buffers, center.add(0, i * r * 0.6D, 0), r, time * 0.15F * (i == 0 ? -1 : 1),
                            0.025F, 200);
                }
            }
        }
    }

    private static final java.util.Map<java.util.UUID, Boolean> WAS_FLYING = new java.util.HashMap<>();
    private static final java.util.Map<java.util.UUID, Integer> TAKEOFF = new java.util.HashMap<>();

    /** Аура и шлейф в полёте, кольца при взлёте и вспышка кольца при выстреле. */
    private static void flightFx(PoseStack stack, MultiBufferSource buffers, AbstractClientPlayer player,
                                 Network.StateMessage state, float partial, float time) {
        if (state.energy() <= 0) return;
        boolean flying = ClientEvents.isFlying(player);
        boolean was = Boolean.TRUE.equals(WAS_FLYING.get(player.getUUID()));
        if (flying && !was) TAKEOFF.put(player.getUUID(), player.tickCount);
        WAS_FLYING.put(player.getUUID(), flying);

        Integer start = TAKEOFF.get(player.getUUID());
        if (start != null) {
            float age = player.tickCount + partial - start;
            if (age > 16.0F) {
                TAKEOFF.remove(player.getUUID());
            } else {
                float k = age / 16.0F;
                Vec3 feet = player.getPosition(partial).add(0, 0.1D, 0);
                circle(stack, buffers, feet, 0.4D + k * 3.2D, k * 2.0F, 0.07F, (int) (240 * (1.0F - k)));
                circle(stack, buffers, feet.add(0, 0.25D, 0), 0.3D + k * 2.2D, -k * 3.0F, 0.04F,
                        (int) (200 * (1.0F - k)));
            }
        }

        if (flying) {
            Vec3 base = player.getPosition(partial);
            for (int strand = 0; strand < 2; strand++) {
                Vec3 previous = null;
                for (int i = 0; i <= 14; i++) {
                    float y = i / 14.0F * 1.9F;
                    float angle = strand * Mth.PI + y * 3.2F - time * 0.35F;
                    Vec3 point = base.add(Mth.cos(angle) * 0.55D, y, Mth.sin(angle) * 0.55D);
                    if (previous != null) Draw.line(stack, buffers, previous, point, 0.012F, 0x60FF98, 150);
                    previous = point;
                }
            }
            Vec3 velocity = new Vec3(player.getX() - player.xo, player.getY() - player.yo,
                    player.getZ() - player.zo);
            double speed = velocity.length();
            if (speed > 0.05D) {
                Vec3 dir = velocity.normalize().scale(-1.0D);
                Vec3 center = base.add(0, 1.0D, 0);
                Vec3 side = dir.cross(new Vec3(0, 1, 0));
                side = side.lengthSqr() < 1.0E-4D ? new Vec3(1, 0, 0) : side.normalize();
                Vec3 up = side.cross(dir).normalize();
                for (int i = 0; i < 6; i++) {
                    float a = i * 1.047F + time * 0.05F;
                    Vec3 off = side.scale(Mth.cos(a) * 0.3D).add(up.scale(Mth.sin(a) * 0.3D));
                    double len = 1.0D + Math.min(4.0D, speed * 8.0D);
                    Draw.line(stack, buffers, center.add(off), center.add(off).add(dir.scale(len)), 0.015F,
                            0x50FF88, 130);
                }
            }
        }

        ClientState.Fx cast = ClientState.CASTS.get(player.getUUID());
        if (cast != null && cast.age < 6) {
            float k = 1.0F - (cast.age + partial) / 6.0F;
            Vec3 ring = ringPos(player, partial);
            stack.pushPose();
            stack.translate(ring.x, ring.y, ring.z);
            stack.mulPose(Axis.YP.rotationDegrees(time * 30.0F));
            Draw.energy(stack, buffers, 0, 0, 0, 0.1F * k + 0.02F, 0.1F * k + 0.02F, 0.1F * k + 0.02F, 230);
            stack.popPose();
        }
    }

    // Потоки энергии из фонаря в кольцо
    private static void charging(PoseStack stack, MultiBufferSource buffers, AbstractClientPlayer player,
                                 Network.StateMessage state, float partial, float time) {
        Vec3 lamp;
        if ((state.flags() & Abilities.FLAG_CHARGE_BLOCK) != 0) {
            lamp = Vec3.atCenterOf(BlockPos.of(state.lamp()));
        } else {
            Vec3 look = player.getViewVector(partial);
            Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
            lamp = player.getEyePosition(partial).add(look.scale(0.75D)).add(right.scale(-0.12D))
                    .add(0, -0.38D, 0);
        }
        Vec3 hand = ringPos(player, partial);
        Vec3 offset = hand.subtract(lamp);
        Vec3 ring = lamp.add(offset.normalize().scale(Math.min(offset.length(), 0.55D)));
        Vec3 path = ring.subtract(lamp);
        float length = (float) path.length();
        float progress = state.energy() / (float) PowerRingItem.MAX_ENERGY;

        stack.pushPose();
        stack.translate(lamp.x, lamp.y, lamp.z);
        Draw.face(stack, path);
        for (int strand = 0; strand < 3; strand++) {
            Vec3 previous = null;
            for (int i = 0; i <= 12; i++) {
                float p = i / 12.0F;
                float angle = strand * 2.094F + p * 7.0F - time * 0.5F;
                float wide = Mth.sin(p * Mth.PI) * 0.11F;
                Vec3 point = new Vec3(Mth.cos(angle) * wide, Mth.sin(angle) * wide, p * length);
                if (previous != null) Draw.line(stack, buffers, previous, point, 0.008F, 0x80FFA8, 210);
                previous = point;
            }
        }
        for (int i = 0; i < 4; i++) {
            float p = (time * 0.06F + i * 0.25F) % 1.0F;
            Draw.energy(stack, buffers, 0, 0, p * length, 0.025F, 0.025F, 0.025F, 230);
        }
        stack.popPose();

        float pulse = 0.03F + 0.015F * Mth.sin(time * 0.8F) + progress * 0.03F;
        stack.pushPose();
        stack.translate(ring.x, ring.y, ring.z);
        Draw.energy(stack, buffers, 0, 0, 0, pulse, pulse, pulse, 150);
        stack.popPose();
        for (int i = 0; i < 3; i++) {
            float p = (time * 0.04F + i / 3.0F) % 1.0F;
            circle(stack, buffers, lamp.add(0, p * 0.7D - 0.3D, 0), 0.2D + (1.0F - p) * 0.3D,
                    time * 0.1F, 0.008F, (int) (200 * (1.0F - p)));
        }
    }

    // Полосы ветра на ускорении
    private static void streaks(PoseStack stack, MultiBufferSource buffers, AbstractClientPlayer player,
                                float partial, float time) {
        Vec3 velocity = new Vec3(player.getX() - player.xo, player.getY() - player.yo, player.getZ() - player.zo);
        if (velocity.lengthSqr() < 0.04D) return;
        Vec3 dir = velocity.normalize();
        stack.pushPose();
        Vec3 center = player.getPosition(partial).add(0, 1.0D, 0);
        stack.translate(center.x, center.y, center.z);
        Draw.face(stack, dir);
        for (int i = 0; i < 12; i++) {
            float angle = i * 2.39996F;
            float radius = 0.9F + (i % 3) * 0.35F;
            float phase = (time * 0.13F + i * 0.37F) % 1.0F;
            float z = 2.0F - phase * 5.0F;
            float x = Mth.cos(angle) * radius;
            float y = Mth.sin(angle) * radius;
            Draw.glow(stack, buffers, x - 0.012F, y - 0.012F, z - 1.1F, x + 0.012F, y + 0.012F, z, 0x60FF98,
                    (int) (190 * Mth.sin(phase * Mth.PI)));
        }
        stack.popPose();
    }

    private static void beam(PoseStack stack, MultiBufferSource buffers, AbstractClientPlayer player,
                             float partial, float time) {
        Vec3 eye = player.getEyePosition(partial);
        Vec3 look = player.getViewVector(partial);
        Vec3 end = eye.add(look.scale(32.0D));
        BlockHitResult block = player.level().clip(new ClipContext(eye, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
        AABB area = player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end, area,
                e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator());
        if (hit != null) end = eye.add(look.scale(eye.distanceTo(hit.getEntity().getBoundingBox().getCenter())));

        Vec3 start = ringPos(player, partial);
        Vec3 path = end.subtract(start);
        float length = (float) path.length();
        float pulse = 1.0F + Mth.sin(time * 1.7F) * 0.2F;

        stack.pushPose();
        stack.translate(start.x, start.y, start.z);
        Draw.face(stack, path);
        float a = 0.022F * pulse;
        Draw.glow(stack, buffers, -a, -a, 0, a, a, length, 0xD0FFE0, 255);
        a = 0.055F * pulse;
        Draw.glow(stack, buffers, -a, -a, 0, a, a, length, 0x20F060, 120);
        a = 0.11F * pulse;
        Draw.glow(stack, buffers, -a, -a, 0, a, a, length, 0x10C040, 45);
        // Спираль вокруг луча
        for (float z = 0.3F; z < length; z += 0.35F) {
            float angle = z * 2.5F - time * 0.9F;
            float x = Mth.cos(angle) * 0.16F;
            float y = Mth.sin(angle) * 0.16F;
            Draw.glow(stack, buffers, x - 0.02F, y - 0.02F, z, x + 0.02F, y + 0.02F, z + 0.12F, 0x60FF90, 180);
        }
        stack.popPose();
        burstShape(stack, buffers, end, (time % 6.0F) / 6.0F, 0.6F);
    }

    // Щит из светящихся сот перед игроком
    private static void shield(PoseStack stack, MultiBufferSource buffers, AbstractClientPlayer player,
                               float partial, float time) {
        Vec3 look = player.getViewVector(partial);
        Vec3 center = player.getEyePosition(partial).add(look.scale(1.4D)).add(0, -0.3D, 0);
        stack.pushPose();
        stack.translate(center.x, center.y, center.z);
        Draw.face(stack, look);
        float size = 0.17F;
        for (int row = -4; row <= 4; row++) {
            for (int col = -4; col <= 4; col++) {
                float x = (col + (row & 1) * 0.5F) * size * 2.0F;
                float y = row * size * 1.75F;
                float dist = Mth.sqrt(x * x + y * y);
                if (dist > 1.15F) continue;
                float z = -dist * dist * 0.18F;
                int wave = 45 + (int) (35 * Mth.sin(time * 0.35F - dist * 5.0F));
                stack.pushPose();
                stack.translate(x, y, z);
                for (int side = 0; side < 6; side++) {
                    stack.pushPose();
                    stack.mulPose(Axis.ZP.rotationDegrees(side * 60.0F));
                    Draw.glow(stack, buffers, size * 0.82F, -size * 0.52F, -0.008F,
                            size * 0.94F, size * 0.52F, 0.008F, 0x40FF80, wave + 90);
                    stack.popPose();
                }
                Draw.glow(stack, buffers, -size * 0.7F, -size * 0.6F, -0.003F, size * 0.7F, size * 0.6F, 0.003F,
                        0x18C050, wave);
                stack.popPose();
            }
        }
        stack.popPose();
    }

    private static void circle(PoseStack stack, MultiBufferSource buffers, Vec3 center, double radius,
                               double turn, float width, int alpha) {
        Vec3 previous = null;
        for (int i = 0; i <= 20; i++) {
            double a = Math.PI * 2 * i / 20 + turn;
            Vec3 point = center.add(Math.cos(a) * radius, 0, Math.sin(a) * radius);
            if (previous != null) Draw.line(stack, buffers, previous, point, width, 0x30F070, alpha);
            previous = point;
        }
    }

    private static void dome(PoseStack stack, MultiBufferSource buffers, Vec3 center, float time) {
        double radius = 2.0D;
        for (int i = -3; i <= 3; i++) {
            double lat = i * Math.PI / 8;
            circle(stack, buffers, center.add(0, Math.sin(lat) * radius, 0), Math.cos(lat) * radius,
                    time * 0.04F, 0.018F, 150);
        }
        for (int m = 0; m < 8; m++) {
            double a = Math.PI * 2 * m / 8 - time * 0.04F;
            Vec3 previous = null;
            for (int i = -6; i <= 6; i++) {
                double lat = i * Math.PI / 12;
                Vec3 point = center.add(Math.cos(lat) * Math.cos(a) * radius, Math.sin(lat) * radius,
                        Math.cos(lat) * Math.sin(a) * radius);
                if (previous != null) Draw.line(stack, buffers, previous, point, 0.012F, 0x20D060, 110);
                previous = point;
            }
        }
    }

    /** Клетка из светящихся прутьев вокруг цели: растёт снизу вверх и гаснет перед концом. */
    private static void cage(PoseStack stack, MultiBufferSource buffers, Vec3 center, Vec3 size, float age,
                             int life) {
        float grow = Mth.clamp(age / 8.0F, 0.0F, 1.0F);
        float fade = Mth.clamp((life - age) / 12.0F, 0.0F, 1.0F);
        int alpha = (int) (230 * fade * (0.75F + 0.25F * Mth.sin(age * 0.4F)));
        double hx = size.x / 2.0D + 0.3D;
        double hz = size.z / 2.0D + 0.3D;
        double hy = size.y / 2.0D + 0.15D;
        double bottom = center.y - hy;
        double height = hy * 2.0D * grow;
        int xs = Math.max(2, (int) Math.ceil(hx * 2.0D / 0.4D));
        int zs = Math.max(2, (int) Math.ceil(hz * 2.0D / 0.4D));
        for (int i = 0; i <= xs; i++) {
            double x = center.x - hx + hx * 2.0D * i / xs;
            for (double z : new double[] {center.z - hz, center.z + hz}) {
                Draw.glow(stack, buffers, (float) x - 0.015F, (float) bottom, (float) z - 0.015F,
                        (float) x + 0.015F, (float) (bottom + height), (float) z + 0.015F, 0x70FF9A, alpha);
            }
        }
        for (int i = 1; i < zs; i++) {
            double z = center.z - hz + hz * 2.0D * i / zs;
            for (double x : new double[] {center.x - hx, center.x + hx}) {
                Draw.glow(stack, buffers, (float) x - 0.015F, (float) bottom, (float) z - 0.015F,
                        (float) x + 0.015F, (float) (bottom + height), (float) z + 0.015F, 0x70FF9A, alpha);
            }
        }
        for (double y : new double[] {bottom + 0.02D, bottom + height, center.y}) {
            if (y > bottom + height + 0.001D) continue;
            Draw.glow(stack, buffers, (float) (center.x - hx), (float) y - 0.02F, (float) (center.z - hz),
                    (float) (center.x + hx), (float) y + 0.02F, (float) (center.z + hz), 0x20E060, alpha / 4);
        }
    }

    private static void burstShape(PoseStack stack, MultiBufferSource buffers, Vec3 at, float t, float size) {
        for (int i = 0; i < 14; i++) {
            double y = 1.0D - 2.0D * (i + 0.5D) / 14;
            double r = Math.sqrt(1.0D - y * y);
            double a = i * 2.39996D;
            Vec3 dir = new Vec3(Math.cos(a) * r, y, Math.sin(a) * r);
            Vec3 from = at.add(dir.scale(t * size * 1.3D));
            Draw.line(stack, buffers, from, from.add(dir.scale((1.0F - t) * size * 0.5D)), 0.022F,
                    0x50FF80, (int) (230 * (1.0F - t)));
        }
    }

    private static void effect(PoseStack stack, MultiBufferSource buffers, ClientState.Fx fx, float partial) {
        Network.EffectMessage m = fx.data;
        float t = Mth.clamp((fx.age + partial) / m.life(), 0.0F, 1.0F);
        Vec3 from = new Vec3(m.x1(), m.y1(), m.z1());
        Vec3 to = new Vec3(m.x2(), m.y2(), m.z2());

        if (m.type() == Network.BOLT) {
            Vec3 path = to.subtract(from);
            Vec3 head = from.add(path.scale(t));
            Vec3 tail = from.add(path.scale(Math.max(0.0D, t - 1.8D / Math.max(1.0D, path.length()))));
            Draw.line(stack, buffers, tail, head, 0.035F, 0xE0FFE8, 255);
            Draw.line(stack, buffers, tail, head, 0.11F, 0x20E060, 110);
            stack.pushPose();
            stack.translate(head.x, head.y, head.z);
            stack.mulPose(Axis.YP.rotationDegrees((fx.age + partial) * 40.0F));
            stack.mulPose(Axis.XP.rotationDegrees(45.0F));
            Draw.energy(stack, buffers, 0, 0, 0, 0.1F, 0.1F, 0.1F, 220);
            stack.popPose();
        } else if (m.type() == Network.BURST) {
            burstShape(stack, buffers, to, t, 1.2F);
        } else if (m.type() == Network.FIST) {
            Vec3 at = from.add(to.subtract(from).scale(t));
            int alpha = t > 0.8F ? (int) (210 * (1.0F - t) * 5) : 210;
            stack.pushPose();
            stack.translate(at.x, at.y, at.z);
            Draw.face(stack, to.subtract(from));
            float s = 0.4F + Math.min(1.0F, t * 3.0F) * 0.8F;
            stack.scale(s, s, s);
            fist(stack, buffers, alpha);
            stack.popPose();
            Draw.line(stack, buffers, from, at, 0.09F, 0x20E060, alpha / 2);
        } else if (m.type() == Network.HAMMER) {
            hammer(stack, buffers, from, to, fx.age + partial);
        } else if (m.type() == Network.NOVA) {
            double radius = 0.5D + t * 5.5D;
            int alpha = (int) (240 * (1.0F - t));
            circle(stack, buffers, from.add(0, 0.15D, 0), radius, t, 0.09F, alpha);
            circle(stack, buffers, from.add(0, 0.6D, 0), radius * 0.85D, -t, 0.04F, alpha);
            circle(stack, buffers, from.add(0, 1.2D, 0), radius * 0.6D, t * 2, 0.025F, alpha);
        } else if (m.type() == Network.TRACER) {
            Vec3 path = to.subtract(from);
            double length = Math.max(0.5D, path.length());
            double headAt = Math.min(1.0D, t * 3.0D);
            double tailAt = Math.max(0.0D, headAt - 7.0D / length);
            int alpha = (int) (255 * (1.0F - t));
            Vec3 head = from.add(path.scale(headAt));
            Vec3 tail = from.add(path.scale(tailAt));
            Draw.line(stack, buffers, tail, head, 0.018F, 0xE8FFEE, alpha);
            Draw.line(stack, buffers, tail, head, 0.055F, 0x20E060, alpha / 2);
            if (t < 0.45F) {
                float flash = 0.16F * (1.0F - t * 2.2F);
                stack.pushPose();
                stack.translate(from.x, from.y, from.z);
                Draw.energy(stack, buffers, 0, 0, 0, flash, flash, flash, 230);
                stack.popPose();
            }
            if (t > 0.3F) burstShape(stack, buffers, to, (t - 0.3F) / 0.7F, 0.5F);
        } else if (m.type() == Network.ARROW) {
            Vec3 path = to.subtract(from);
            double length = Math.max(0.5D, path.length());
            double headAt = Math.min(1.0D, t * 2.4D);
            double tailAt = Math.max(0.0D, headAt - 12.0D / length);
            int alpha = (int) (255 * (1.0F - t * t));
            Vec3 head = from.add(path.scale(headAt));
            Vec3 tail = from.add(path.scale(tailAt));
            Draw.line(stack, buffers, tail, head, 0.03F, 0xF0FFF4, alpha);
            Draw.line(stack, buffers, tail, head, 0.1F, 0x20E060, alpha / 2);
            Draw.line(stack, buffers, tail, head, 0.2F, 0x10A040, alpha / 5);
            stack.pushPose();
            stack.translate(head.x, head.y, head.z);
            Draw.face(stack, path);
            Draw.energy(stack, buffers, 0, 0, 0.0F, 0.07F, 0.07F, 0.22F, alpha);
            stack.popPose();
            if (headAt >= 1.0D) burstShape(stack, buffers, to, Mth.clamp((t - 0.42F) / 0.58F, 0.0F, 1.0F), 1.1F);
        } else if (m.type() == Network.CAGE) {
            cage(stack, buffers, from, to, fx.age + partial, m.life());
        } else if (m.type() == Network.SUITUP) {
            for (int k = 0; k < 3; k++) {
                float tt = Mth.clamp(t * 1.3F - k * 0.15F, 0.0F, 1.0F);
                if (tt <= 0.0F || tt >= 1.0F) continue;
                double y = from.y + tt * 2.2D;
                circle(stack, buffers, new Vec3(from.x, y, from.z), 0.95D - 0.3D * Math.sin(tt * Math.PI),
                        tt * 6.0F, 0.04F, (int) (230 * (1.0F - tt)));
            }
            burstShape(stack, buffers, from.add(0, 1.0D, 0), t, 1.6F);
        } else if (m.type() == Network.FLASH) {
            // Сота защитного поля там, откуда прилетело
            Vec3 toward = to.subtract(from);
            if (toward.lengthSqr() < 0.01D) return;
            Vec3 at = from.add(toward.normalize().scale(Math.min(toward.length(), 1.2D)));
            stack.pushPose();
            stack.translate(at.x, at.y, at.z);
            Draw.face(stack, toward);
            float size = 0.3F + t * 0.35F;
            for (int side = 0; side < 6; side++) {
                stack.pushPose();
                stack.mulPose(Axis.ZP.rotationDegrees(side * 60.0F));
                Draw.glow(stack, buffers, size * 0.84F, -size * 0.55F, -0.01F, size, size * 0.55F, 0.01F,
                        0x50FF90, (int) (240 * (1.0F - t)));
                Draw.glow(stack, buffers, 0, -size * 0.45F, -0.004F, size * 0.8F, size * 0.45F, 0.004F,
                        0x18C050, (int) (70 * (1.0F - t)));
                stack.popPose();
            }
            stack.popPose();
        } else if (m.type() == Network.CHARGED) {
            burstShape(stack, buffers, to, t, 1.6F);
            for (int i = 0; i < 3; i++) {
                circle(stack, buffers, to.add(0, (t * 1.6D - 0.8D) + i * 0.3D, 0), 0.7D, t * 5, 0.02F,
                        (int) (230 * (1.0F - t)));
            }
        } else if (m.type() == Network.DASH || m.type() == Network.SONIC) {
            Vec3 path = to.subtract(from);
            for (int i = 0; i < 6; i++) {
                float p = (i / 6.0F + t) % 1.0F;
                Vec3 at = from.add(path.scale(p));
                stack.pushPose();
                stack.translate(at.x, at.y, at.z);
                Draw.face(stack, path);
                for (int side = 0; side < 8; side++) {
                    stack.pushPose();
                    stack.mulPose(Axis.ZP.rotationDegrees(side * 45.0F));
                    Draw.glow(stack, buffers, 0.4F, -0.17F, -0.02F, 0.45F, 0.17F, 0.02F, 0x40FF80,
                            (int) (200 * (1.0F - t)));
                    stack.popPose();
                }
                stack.popPose();
            }
        } else if (m.type() == Network.SUMMON) {
            for (int i = 0; i < 3; i++) {
                circle(stack, buffers, from.add(0, (t - 0.5D) * 0.6D + i * 0.15D, 0), 0.35D * (1.0F - t) + 0.1D,
                        t * 6, 0.012F, (int) (230 * (1.0F - t)));
            }
        }
    }

    private static void fist(PoseStack stack, MultiBufferSource buffers, int alpha) {
        // Ладонь и запястье
        Draw.energy(stack, buffers, 0, 0, 0, 0.48F, 0.4F, 0.3F, alpha * 2 / 3);
        Draw.energy(stack, buffers, 0, 0, -0.55F, 0.3F, 0.3F, 0.22F, alpha / 2);
        // Четыре согнутых пальца
        for (int i = 0; i < 4; i++) {
            float x = -0.36F + i * 0.24F;
            Draw.energy(stack, buffers, x, 0.2F, 0.45F, 0.09F, 0.16F, 0.16F, alpha);
            Draw.energy(stack, buffers, x, -0.16F, 0.42F, 0.09F, 0.14F, 0.12F, alpha * 3 / 4);
        }
        // Большой палец
        Draw.energy(stack, buffers, 0.52F, -0.18F, 0.2F, 0.12F, 0.15F, 0.3F, alpha);
    }

    private static void hammer(PoseStack stack, MultiBufferSource buffers, Vec3 owner, Vec3 target, float age) {
        Vec3 flat = new Vec3(target.x - owner.x, 0, target.z - owner.z);
        Vec3 dir = flat.lengthSqr() < 0.01D ? new Vec3(0, 0, 1) : flat.normalize();
        float reach = 4.0F;
        Vec3 pivot = target.subtract(dir.scale(reach)).add(0, 0.5D, 0);
        float swing = Mth.clamp(age / 10.0F, 0.0F, 1.0F);
        float angle = -25.0F + 115.0F * swing * swing * swing;
        int alpha = age > 16.0F ? (int) (220 * Math.max(0.0F, (22.0F - age) / 6.0F)) : 220;

        stack.pushPose();
        stack.translate(pivot.x, pivot.y, pivot.z);
        Draw.face(stack, dir);
        stack.mulPose(Axis.XP.rotationDegrees(angle));
        Draw.energy(stack, buffers, 0, reach / 2, 0, 0.12F, reach / 2, 0.12F, alpha);
        Draw.energy(stack, buffers, 0, reach, 0, 0.75F, 0.55F, 0.55F, alpha * 2 / 3);
        Draw.energy(stack, buffers, 0, reach, 0.68F, 0.85F, 0.65F, 0.14F, alpha);
        Draw.energy(stack, buffers, 0, reach, -0.68F, 0.85F, 0.65F, 0.14F, alpha);
        Draw.energy(stack, buffers, 0, 0, 0, 0.2F, 0.2F, 0.2F, alpha);
        stack.popPose();
    }
}
