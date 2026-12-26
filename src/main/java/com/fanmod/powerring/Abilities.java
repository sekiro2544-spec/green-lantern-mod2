package com.fanmod.powerring;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PowerRingMod.MODID)
public final class Abilities {
    public static final int FLAG_BEAM = 1;
    public static final int FLAG_SHIELD = 2;
    public static final int FLAG_DOME = 4;
    public static final int FLAG_CHARGE = 8;
    public static final int FLAG_CHARGE_BLOCK = 16;
    public static final int FLAG_BOOST = 32;
    public static final int FLAG_CATCH = 64;
    public static final int CHARGE_TIME = 120;
    private static final int BLOCK_COST = 3;

    public static class Session {
        boolean beam;
        boolean shield;
        boolean catching;
        final List<UUID> caught = new ArrayList<>();
        long domeUntil;
        long readyAt;
        float drain;
        UUID grabbed;
        int grabbedId = -1;
        int ticks;
        int grabTicks;
        int charge;
        BlockPos lamp;
        ItemStack movedLamp;
        ItemStack movedOther;
        int movedSlot;
        long lastBlock;
        long gunReady;
    }

    private record Task(long time, Runnable action) {
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final List<Task> TASKS = new ArrayList<>();
    private static long serverTicks;

    public static Session session(ServerPlayer player) {
        return SESSIONS.computeIfAbsent(player.getUUID(), id -> new Session());
    }

    public static void forget(UUID player) {
        SESSIONS.remove(player);
    }

    private static void later(int delay, Runnable action) {
        TASKS.add(new Task(serverTicks + delay, action));
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        serverTicks++;
        List<Task> due = new ArrayList<>();
        TASKS.removeIf(task -> {
            if (task.time() > serverTicks) return false;
            due.add(task);
            return true;
        });
        due.forEach(task -> task.action().run());
    }

    private static boolean free(ServerPlayer player) {
        return player.getAbilities().instabuild;
    }

    private static int scaled(ServerPlayer player, int cost) {
        return Math.max(cost > 0 ? 1 : 0, Math.round(cost * RingData.getCorps(player).costMul));
    }

    private static boolean hasEnergy(ServerPlayer player, int cost) {
        int need = scaled(player, cost);
        return free(player) || RingData.getEnergy(player) >= need && RingData.getEnergy(player) > 0;
    }

    private static void spend(ServerPlayer player, int cost) {
        if (!free(player)) RingData.setEnergy(player, RingData.getEnergy(player) - scaled(player, cost));
    }

    private static void noEnergy(ServerPlayer player) {
        player.displayClientMessage(Component.translatable("message.powerring.no_energy"), true);
    }

    /** Клавиша нажата. */
    public static void start(ServerPlayer player) {
        if (!RingData.isWearing(player) || player.isSpectator()) return;
        Session s = session(player);
        if (s.charge > 0) return;
        if (s.grabbed != null) {
            if (player.isShiftKeyDown()) {
                s.grabbed = null;
                s.grabbedId = -1;
                sound(player, ModSounds.CATCH.get(), 0.8F);
            } else {
                throwTarget(player, s);
            }
            return;
        }
        Ability ability = RingData.getAbility(player);
        long now = player.serverLevel().getGameTime();
        if (now < s.readyAt) return;

        if (ability == Ability.SWORD || ability == Ability.PICKAXE || ability == Ability.AXE
                || ability == Ability.SHOVEL || ability == Ability.GUN || ability == Ability.BOW) {
            summon(player, ability);
            s.readyAt = now + ability.cooldown;
            return;
        }
        boolean held = ability == Ability.BEAM || ability == Ability.SHIELD || ability == Ability.CATCH;
        if (!hasEnergy(player, held ? 1 : ability.cost())) {
            noEnergy(player);
            return;
        }

        switch (ability) {
            case BEAM -> {
                s.beam = true;
                s.ticks = 0;
                sound(player, ModSounds.BEAM.get(), 1.0F);
                return;
            }
            case CATCH -> {
                s.catching = true;
                sound(player, ModSounds.CATCH.get(), 0.6F);
                return;
            }
            case SHIELD -> {
                s.shield = true;
                sound(player, ModSounds.SHIELD.get(), 1.1F);
                return;
            }
            case BLAST -> blast(player, player.getLookAngle());
            case BARRAGE -> barrage(player);
            case FIST -> fist(player);
            case HAMMER -> hammer(player);
            case NOVA -> nova(player);
            case DOME -> {
                s.domeUntil = now + 160;
                sound(player, ModSounds.SHIELD.get(), 0.7F);
            }
            case WALL -> {
                if (!wall(player)) return;
            }
            case GRAB -> {
                if (!grab(player, s)) return;
            }
            case DASH -> dash(player);
            case CAGE -> {
                if (!cage(player)) return;
            }
            default -> {
                return;
            }
        }
        spend(player, ability.cost());
        s.readyAt = now + ability.cooldown;
    }

    /** Клавиша отпущена. */
    public static void stop(ServerPlayer player) {
        Session s = session(player);
        s.beam = false;
        s.shield = false;
        s.catching = false;
        releaseCaught(player, s);
    }

    /** Каждый тик для каждого игрока. */
    public static void tick(ServerPlayer player) {
        Session s = session(player);
        if (!RingData.isWearing(player) || !player.isAlive()) {
            s.beam = false;
            s.shield = false;
            s.catching = false;
            s.caught.clear();
            s.domeUntil = 0;
            s.grabbed = null;
            s.grabbedId = -1;
            s.charge = 0;
            restoreHands(player, s);
            return;
        }
        s.ticks++;
        CorpsEvents.passive(player, RingData.getCorps(player));
        tickCharge(player, s);
        intercept(player, s);

        if (s.beam || s.shield || s.catching) {
            Ability ability = s.beam ? Ability.BEAM : s.shield ? Ability.SHIELD : Ability.CATCH;
            if (!hasEnergy(player, 1)) {
                s.beam = false;
                s.shield = false;
                s.catching = false;
                releaseCaught(player, s);
                noEnergy(player);
            } else {
                s.drain += ability.cost() * RingData.getCorps(player).costMul / 20.0F;
                int whole = (int) s.drain;
                s.drain -= whole;
                if (!free(player)) RingData.setEnergy(player, RingData.getEnergy(player) - whole);
            }
        }

        // Гул энергии, пока способность удерживается
        if (s.beam && s.ticks % 8 == 0) sound(player, ModSounds.BEAM.get(), 0.6F, 1.0F);
        if (s.shield && s.ticks % 16 == 0) sound(player, ModSounds.SHIELD.get(), 0.4F, 1.1F);
        tickCatch(player, s);

        // Урон луча раз в полсекунды
        if (s.beam && s.ticks % 10 == 1) {
            LivingEntity target = aimEntity(player, 32.0D, player.getLookAngle());
            if (target != null) hurt(player, target, Ability.BEAM.damage());
        }

        if (s.domeUntil > player.serverLevel().getGameTime() && s.ticks % 5 == 0) {
            for (LivingEntity mob : around(player, player.position(), 3.0D)) {
                if (mob instanceof net.minecraft.world.entity.monster.Enemy) {
                    mob.knockback(0.8D, player.getX() - mob.getX(), player.getZ() - mob.getZ());
                    mob.hurtMarked = true;
                }
            }
        }
        tickGrab(player, s);
    }

    /** lamp == null: фонарь в руке. */
    public static void startCharge(ServerPlayer player, BlockPos lamp) {
        if (!RingData.isWearing(player)) return;
        Session s = session(player);
        if (s.charge > 0) return;
        if (RingData.getEnergy(player) >= PowerRingItem.MAX_ENERGY) {
            player.displayClientMessage(Component.translatable("message.powerring.full"), true);
            return;
        }
        Corps lamp1 = lanternCorps(player, lamp);
        if (lamp1 != RingData.getCorps(player)) {
            player.displayClientMessage(Component.translatable("message.powerring.wrong_lantern"), true);
            return;
        }
        s.beam = false;
        s.shield = false;
        s.lamp = lamp;
        s.charge = CHARGE_TIME;
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        // Кольцо на правой руке, поэтому фонарь на время перекладывается в левую
        if (lamp == null && main.getItem() instanceof LanternItem && !(off.getItem() instanceof LanternItem)) {
            player.setItemInHand(InteractionHand.OFF_HAND, main);
            player.setItemInHand(InteractionHand.MAIN_HAND, off);
            s.movedLamp = main;
            s.movedOther = off;
            s.movedSlot = player.getInventory().selected;
        }
        sound(player, ModSounds.CHARGE.get(), 1.0F);
        Network.sync(player);
    }

    /** Цвет батареи: блок смотрит в состояние, фонарь в руке в предмет. */
    private static Corps lanternCorps(ServerPlayer player, BlockPos lamp) {
        if (lamp != null) {
            net.minecraft.world.level.block.state.BlockState state = player.serverLevel().getBlockState(lamp);
            return state.getBlock() instanceof PowerLanternBlock
                    ? Corps.byIndex(state.getValue(PowerLanternBlock.CORPS)) : Corps.WILL;
        }
        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        if (main.getItem() instanceof LanternItem item) return item.corps;
        if (off.getItem() instanceof LanternItem item) return item.corps;
        return Corps.WILL;
    }

    private static void restoreHands(ServerPlayer player, Session s) {
        if (s.movedLamp == null) return;
        ItemStack main = player.getMainHandItem();
        boolean sameOther = s.movedOther.isEmpty() ? main.isEmpty() : main == s.movedOther;
        if (sameOther && player.getOffhandItem() == s.movedLamp
                && player.getInventory().selected == s.movedSlot) {
            player.setItemInHand(InteractionHand.MAIN_HAND, s.movedLamp);
            player.setItemInHand(InteractionHand.OFF_HAND, s.movedOther);
        }
        s.movedLamp = null;
        s.movedOther = null;
    }

    private static void tickCharge(ServerPlayer player, Session s) {
        if (s.charge <= 0) return;
        boolean valid = s.lamp != null
                ? player.serverLevel().getBlockState(s.lamp).getBlock() == PowerRingMod.POWER_LANTERN.get()
                        && player.position().distanceTo(Vec3.atCenterOf(s.lamp)) < 5.0D
                : player.getOffhandItem().getItem() instanceof LanternItem
                        || player.getMainHandItem().getItem() instanceof LanternItem;
        if (!valid) {
            s.charge = 0;
            restoreHands(player, s);
            return;
        }
        RingData.setEnergy(player,
                RingData.getEnergy(player) + (PowerRingItem.MAX_ENERGY + CHARGE_TIME - 1) / CHARGE_TIME);
        if (s.charge % 40 == 0 && s.charge < CHARGE_TIME - 1) sound(player, ModSounds.CHARGE.get(), 0.8F, 1.0F + (CHARGE_TIME - s.charge) / 240.0F);
        if (s.charge % 20 == 0) sound(player, ModSounds.SHIELD.get(), 0.5F, 1.2F + (CHARGE_TIME - s.charge) / 120.0F);
        if (--s.charge == 0) {
            sound(player, ModSounds.CATCH.get(), 0.9F);
            Vec3 at = player.position().add(0, 1.0D, 0);
            Network.effect(player, Network.CHARGED, at, at, 16);
            player.displayClientMessage(Component.translatable("message.powerring.charged"), true);
            restoreHands(player, s);
        }
    }

    /** Выстрел из энергетической винтовки: мгновенное попадание с трассером. */
    public static void fireGun(ServerPlayer player) {
        if (!RingData.isWearing(player) || player.isSpectator()) return;
        Session s = session(player);
        long now = player.serverLevel().getGameTime();
        if (now < s.gunReady) return;
        Ability gun = Ability.GUN;
        if (!hasEnergy(player, gun.cost())) {
            noEnergy(player);
            return;
        }
        spend(player, gun.cost());
        s.gunReady = now + 3;
        Vec3 spread = new Vec3(player.getRandom().nextGaussian(), player.getRandom().nextGaussian(),
                player.getRandom().nextGaussian()).scale(0.006D);
        Vec3 look = player.getLookAngle().add(spread).normalize();
        LivingEntity target = aimEntity(player, 64.0D, look);
        Vec3 end = target != null ? target.getBoundingBox().getCenter() : aim(player, 64.0D, look);
        if (target != null) hurt(player, target, gun.damage());
        Network.effect(player, Network.TRACER, muzzle(player), end, 6);
        sound(player, ModSounds.GUN.get(), 0.9F, 0.95F + player.getRandom().nextFloat() * 0.1F);
    }

    /** Энергетический лук: стрела пробивает всех на линии. */
    public static void fireBow(ServerPlayer player) {
        if (!RingData.isWearing(player) || player.isSpectator()) return;
        Session s = session(player);
        long now = player.serverLevel().getGameTime();
        if (now < s.gunReady) return;
        Ability bow = Ability.BOW;
        if (!hasEnergy(player, bow.cost())) {
            noEnergy(player);
            return;
        }
        spend(player, bow.cost());
        s.gunReady = now + 14;
        Vec3 look = player.getLookAngle();
        Vec3 start = player.getEyePosition();
        Vec3 end = aim(player, 56.0D, look);
        AABB area = new AABB(start, end).inflate(1.0D);
        for (LivingEntity mob : player.serverLevel().getEntitiesOfClass(LivingEntity.class, area,
                m -> m != player && m.isAlive() && !m.isSpectator())) {
            var hit = mob.getBoundingBox().inflate(0.3D).clip(start, end);
            if (hit.isPresent()) {
                hurt(player, mob, bow.damage());
                mob.setDeltaMovement(mob.getDeltaMovement().add(look.scale(0.5D)));
                mob.hurtMarked = true;
            }
        }
        Network.effect(player, Network.ARROW, muzzle(player), end, 12);
        sound(player, ModSounds.SHOT.get(), 1.0F, 0.6F);
    }

    /** Клетка: цель обездвижена на 6 секунд. */
    private static boolean cage(ServerPlayer player) {
        LivingEntity target = aimEntity(player, 24.0D, player.getLookAngle());
        if (target == null) {
            player.displayClientMessage(Component.translatable("message.powerring.no_target"), true);
            return false;
        }
        int ticks = 120;
        AABB box = target.getBoundingBox();
        Network.effect(player, Network.CAGE, box.getCenter(),
                new Vec3(box.getXsize(), box.getYsize(), box.getZsize()), ticks);
        sound(player, ModSounds.SUMMON.get(), 1.0F, 0.8F);
        target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, ticks, 9, false, false));
        if (target instanceof net.minecraft.world.entity.Mob mob) {
            boolean had = mob.isNoAi();
            mob.setNoAi(true);
            later(ticks, () -> mob.setNoAi(had));
        }
        return true;
    }

    public static boolean protects(ServerPlayer player) {
        return RingData.isWearing(player) && hasEnergy(player, 1);
    }

    /** Вспышка и расход энергии, когда поле отразило атаку. */
    public static void blocked(ServerPlayer player, Vec3 at) {
        Session s = session(player);
        long now = player.serverLevel().getGameTime();
        if (now - s.lastBlock < 5) return;
        s.lastBlock = now;
        spend(player, BLOCK_COST);
        Network.effect(player, Network.FLASH, player.position().add(0, 1.0D, 0), at, 8);
        sound(player, ModSounds.BLOCK.get(), 1.0F);
    }

    // Уничтожает летящие в игрока стрелы, шары и зелья
    private static void intercept(ServerPlayer player, Session s) {
        if (!protects(player)) return;
        Vec3 center = player.position().add(0, 1.0D, 0);
        List<Projectile> incoming = player.serverLevel().getEntitiesOfClass(Projectile.class,
                player.getBoundingBox().inflate(3.0D),
                p -> !(p.getOwner() instanceof Player)
                        && p.getDeltaMovement().lengthSqr() > 0.05D
                        && p.getDeltaMovement().dot(center.subtract(p.position())) > 0);
        for (Projectile projectile : incoming) {
            blocked(player, projectile.position());
            projectile.discard();
        }
    }

    private static void tickCatch(ServerPlayer player, Session s) {
        if (!s.catching && s.caught.isEmpty()) return;
        ServerLevel level = player.serverLevel();
        if (s.catching) {
            List<Projectile> flying = level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(7.0D),
                    p -> p.getOwner() != player && !s.caught.contains(p.getUUID())
                            && p.getDeltaMovement().lengthSqr() > 0.01D);
            for (Projectile projectile : flying) {
                if (s.caught.size() >= 12 || !hasEnergy(player, 5)) break;
                spend(player, 5);
                s.caught.add(projectile.getUUID());
                projectile.setNoGravity(true);
                Vec3 at = projectile.position();
                Network.effect(player, Network.FLASH, at, at.add(0, 1.0D, 0), 8);
            }
        }
        int index = 0;
        int count = s.caught.size();
        var iterator = s.caught.iterator();
        while (iterator.hasNext()) {
            Entity entity = level.getEntity(iterator.next());
            if (!(entity instanceof Projectile projectile) || !projectile.isAlive()) {
                iterator.remove();
                continue;
            }
            double angle = s.ticks * 0.12D + Math.PI * 2 * index / Math.max(1, count);
            projectile.setPos(player.position().add(Math.cos(angle) * 1.8D,
                    1.2D + Math.sin(s.ticks * 0.07D + index) * 0.2D, Math.sin(angle) * 1.8D));
            projectile.setDeltaMovement(Vec3.ZERO);
            projectile.hurtMarked = true;
            index++;
        }
    }

    /** Пойманные снаряды летят обратно туда, куда смотрит игрок. */
    private static void releaseCaught(ServerPlayer player, Session s) {
        if (s.caught.isEmpty()) return;
        Vec3 look = player.getLookAngle();
        for (UUID id : s.caught) {
            Entity entity = player.serverLevel().getEntity(id);
            if (entity instanceof Projectile projectile && projectile.isAlive()) {
                projectile.setOwner(player);
                projectile.setNoGravity(false);
                projectile.shoot(look.x, look.y, look.z, 2.6F, 0.0F);
                projectile.hurtMarked = true;
            }
        }
        s.caught.clear();
        sound(player, ModSounds.WHOOSH.get(), 1.2F);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float pitch) {
        sound(player, sound, 1.0F, pitch);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.serverLevel().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    private static Vec3 aim(ServerPlayer player, double range, Vec3 look) {
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(look.scale(range));
        BlockHitResult hit = player.serverLevel().clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
    }

    private static LivingEntity aimEntity(ServerPlayer player, double range, Vec3 look) {
        Vec3 start = player.getEyePosition();
        Vec3 end = aim(player, range, look);
        AABB area = player.getBoundingBox().expandTowards(end.subtract(start)).inflate(1.0D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.serverLevel(), player, start, end, area,
                entity -> entity instanceof LivingEntity && entity.isAlive() && !entity.isSpectator());
        return hit != null && hit.getEntity() instanceof LivingEntity living ? living : null;
    }

    private static List<LivingEntity> around(ServerPlayer player, Vec3 center, double radius) {
        AABB area = new AABB(center, center).inflate(radius);
        return player.serverLevel().getEntitiesOfClass(LivingEntity.class, area,
                mob -> mob != player && !(mob instanceof Player) && mob.isAlive());
    }

    private static void hurt(ServerPlayer player, LivingEntity target, float damage) {
        Corps corps = RingData.getCorps(player);
        if (corps == Corps.COMPASSION && CorpsEvents.friendly(target)) {
            target.heal(Math.max(2.0F, damage * 0.6F));
            return;
        }
        if (damage > 0) {
            target.hurt(player.serverLevel().damageSources().indirectMagic(player, player),
                    damage * corps.damageMul);
            CorpsEvents.onHit(player, target, corps);
        }
    }

    private static Vec3 muzzle(ServerPlayer player) {
        Vec3 look = player.getLookAngle();
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        return player.getEyePosition().add(look.scale(0.8D)).add(right.scale(0.35D)).add(0, -0.3D, 0);
    }

    private static void blast(ServerPlayer player, Vec3 look) {
        LivingEntity target = aimEntity(player, 32.0D, look);
        Vec3 start = muzzle(player);
        Vec3 end = target != null ? target.getBoundingBox().getCenter() : aim(player, 32.0D, look);
        int travel = Math.max(1, (int) (start.distanceTo(end) / 2.5D));
        Network.effect(player, Network.BOLT, start, end, travel);
        sound(player, ModSounds.SHOT.get(), 1.0F);
        float damage = RingData.getAbility(player).damage();
        later(travel, () -> {
            Network.effect(player, Network.BURST, end, end, 8);
            player.serverLevel().playSound(null, BlockPos.containing(end), ModSounds.IMPACT.get(),
                    SoundSource.PLAYERS, 0.5F, 1.8F);
            if (target != null && target.isAlive()) hurt(player, target, damage);
        });
    }

    private static void barrage(ServerPlayer player) {
        for (int i = 0; i < 6; i++) {
            later(i * 3 + 1, () -> {
                if (!player.isAlive()) return;
                Vec3 spread = new Vec3(player.getRandom().nextGaussian(), player.getRandom().nextGaussian(),
                        player.getRandom().nextGaussian()).scale(0.025D);
                blast(player, player.getLookAngle().add(spread).normalize());
            });
        }
    }

    // Огромный кулак летит вперёд
    private static void fist(ServerPlayer player) {
        Vec3 start = muzzle(player);
        Vec3 end = aim(player, 18.0D, player.getLookAngle());
        Network.effect(player, Network.FIST, start, end, 12);
        sound(player, ModSounds.WHOOSH.get(), 0.7F);
        float damage = Ability.FIST.damage();
        Vec3 look = player.getLookAngle();
        List<UUID> struck = new ArrayList<>();
        for (int t = 1; t <= 12; t++) {
            Vec3 point = start.add(end.subtract(start).scale(t / 12.0D));
            later(t, () -> {
                if (!player.isAlive()) return;
                for (LivingEntity mob : around(player, point, 1.4D)) {
                    if (struck.contains(mob.getUUID())) continue;
                    struck.add(mob.getUUID());
                    hurt(player, mob, damage);
                    mob.setDeltaMovement(look.scale(1.6D).add(0, 0.4D, 0));
                    mob.hurtMarked = true;
                }
            });
        }
    }

    private static void hammer(ServerPlayer player) {
        LivingEntity target = aimEntity(player, 24.0D, player.getLookAngle());
        Vec3 end = target != null ? target.position() : aim(player, 24.0D, player.getLookAngle());
        Network.effect(player, Network.HAMMER, player.position(), end, 22);
        sound(player, ModSounds.CHARGE.get(), 1.0F, 1.4F);
        float damage = Ability.HAMMER.damage();
        later(10, () -> {
            player.serverLevel().playSound(null, BlockPos.containing(end), ModSounds.IMPACT.get(),
                    SoundSource.PLAYERS, 1.4F, 0.7F);
            Network.effect(player, Network.NOVA, end, end, 10);
            for (LivingEntity mob : around(player, end, 3.5D)) {
                hurt(player, mob, damage);
                mob.setDeltaMovement(mob.getDeltaMovement().add(0, 0.6D, 0));
                mob.hurtMarked = true;
            }
        });
    }

    private static void nova(ServerPlayer player) {
        Vec3 center = player.position();
        Network.effect(player, Network.NOVA, center, center, 14);
        sound(player, ModSounds.IMPACT.get(), 1.5F, 0.6F);
        for (LivingEntity mob : around(player, center, 6.0D)) {
            hurt(player, mob, Ability.NOVA.damage());
            mob.knockback(1.8D, player.getX() - mob.getX(), player.getZ() - mob.getZ());
            mob.hurtMarked = true;
        }
    }

    private static boolean grab(ServerPlayer player, Session s) {
        LivingEntity target = aimEntity(player, 16.0D, player.getLookAngle());
        if (target == null || target instanceof Player || target.getMaxHealth() > 100.0F) return false;
        s.grabbed = target.getUUID();
        s.grabbedId = target.getId();
        s.grabTicks = 0;
        sound(player, ModSounds.CATCH.get(), 0.7F);
        return true;
    }

    private static void throwTarget(ServerPlayer player, Session s) {
        Entity entity = player.serverLevel().getEntity(s.grabbed);
        s.grabbed = null;
        s.grabbedId = -1;
        if (!(entity instanceof LivingEntity target)) return;
        hurt(player, target, Ability.GRAB.damage());
        target.setDeltaMovement(player.getLookAngle().scale(2.2D));
        target.hurtMarked = true;
        Network.effect(player, Network.BURST, target.position(), target.position(), 8);
        sound(player, ModSounds.WHOOSH.get(), 1.2F);
    }

    private static void tickGrab(ServerPlayer player, Session s) {
        if (s.grabbed == null) return;
        Entity entity = player.serverLevel().getEntity(s.grabbed);
        if (entity == null || !entity.isAlive() || !hasEnergy(player, 1)
                || entity.distanceTo(player) > 24.0F || ++s.grabTicks > 200) {
            s.grabbed = null;
            s.grabbedId = -1;
            return;
        }
        Vec3 goal = player.getEyePosition().add(player.getLookAngle().scale(5.0D))
                .add(0, -entity.getBbHeight() / 2, 0);
        entity.setDeltaMovement(goal.subtract(entity.position()).scale(0.4D));
        entity.hurtMarked = true;
        entity.fallDistance = 0;
        if (s.grabTicks % 10 == 0) spend(player, 3);
    }

    private static boolean wall(ServerPlayer player) {
        if (!player.mayBuild()) return false;
        ServerLevel level = player.serverLevel();
        Direction forward = player.getDirection();
        Direction side = forward.getClockWise();
        BlockPos center = player.blockPosition().relative(forward, 3);
        boolean placed = false;
        for (int w = -2; w <= 2; w++) {
            for (int h = 0; h < 3; h++) {
                BlockPos pos = center.relative(side, w).above(h);
                if (level.getBlockState(pos).isAir() && level.mayInteract(player, pos)) {
                    level.setBlockAndUpdate(pos, PowerRingMod.CONSTRUCT.get().defaultBlockState());
                    placed = true;
                }
            }
        }
        if (placed) sound(player, ModSounds.SUMMON.get(), 0.8F);
        return placed;
    }

    private static void dash(ServerPlayer player) {
        Vec3 from = player.position().add(0, 1.0D, 0);
        Network.effect(player, Network.DASH, from, from.add(player.getLookAngle().scale(8.0D)), 12);
        player.setDeltaMovement(player.getLookAngle().scale(2.5D));
        player.hurtMarked = true;
        sound(player, ModSounds.WHOOSH.get(), 1.0F);
    }

    private static void summon(ServerPlayer player, Ability ability) {
        Item item = switch (ability) {
            case SWORD -> PowerRingMod.SWORD.get();
            case PICKAXE -> PowerRingMod.PICKAXE.get();
            case AXE -> PowerRingMod.AXE.get();
            case GUN -> PowerRingMod.GUN.get();
            case BOW -> PowerRingMod.BOW.get();
            default -> PowerRingMod.SHOVEL.get();
        };
        ItemStack main = player.getMainHandItem();
        if (main.getItem() == item) {
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            return;
        }
        if (!main.isEmpty() && !(main.getItem() instanceof ConstructItems.Construct)) {
            player.displayClientMessage(Component.translatable("message.powerring.free_hand"), true);
            return;
        }
        if (!hasEnergy(player, 1)) {
            noEnergy(player);
            return;
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        Network.effect(player, Network.SUMMON, muzzle(player), muzzle(player), 8);
        sound(player, ModSounds.SUMMON.get(), 1.0F);
    }
}
