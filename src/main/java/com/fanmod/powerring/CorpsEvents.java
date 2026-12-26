package com.fanmod.powerring;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Особенности Корпусов: что даёт кольцо, чем питается и что делает с целями. */
@Mod.EventBusSubscriber(modid = PowerRingMod.MODID)
public final class CorpsEvents {
    private static final int REVIVE_COST = 1500;
    private static final int REVIVE_COOLDOWN = 6000;

    private record Charm(Mob mob, long until) {
    }

    private static final List<Charm> CHARMED = new ArrayList<>();
    private static long ticks;

    private CorpsEvents() {
    }

    public static void addEnergy(ServerPlayer player, int amount) {
        if (amount > 0 && RingData.isWearing(player)) {
            RingData.setEnergy(player, RingData.getEnergy(player) + amount);
        }
    }

    /** Те, кого Корпус Сострадания лечит вместо удара. */
    public static boolean friendly(LivingEntity target) {
        return target instanceof Player || target instanceof TamableAnimal || target instanceof Animal
                || target instanceof AbstractVillager || target instanceof IronGolem;
    }

    /** Вызывается после каждого попадания способностью кольца. */
    public static void onHit(ServerPlayer owner, LivingEntity target, Corps corps) {
        switch (corps) {
            case FEAR -> {
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false));
                addEnergy(owner, 15);
            }
            case RAGE -> target.setSecondsOnFire(5);
            case LOVE -> {
                if (target instanceof Mob mob) CHARMED.add(new Charm(mob, ticks + 160));
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0, false, false));
            }
            case DEATH -> target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 0));
            default -> {
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        ticks++;
        CHARMED.removeIf(charm -> {
            if (charm.mob().isRemoved() || !charm.mob().isAlive() || charm.until() < ticks) return true;
            charm.mob().setTarget(null);
            return false;
        });
    }

    /** Раз в тик для носящего кольцо, вызывается из Abilities.tick. */
    public static void passive(ServerPlayer player, Corps corps) {
        if (corps == Corps.GREED && player.tickCount % 4 == 0) {
            AABB area = player.getBoundingBox().inflate(6.0D);
            for (ItemEntity item : player.serverLevel().getEntitiesOfClass(ItemEntity.class, area)) {
                if (item.hasPickUpDelay()) continue;
                Vec3 pull = player.position().add(0, 0.6D, 0).subtract(item.position());
                if (pull.lengthSqr() > 0.25D) item.setDeltaMovement(pull.normalize().scale(0.3D));
            }
        }
        if (player.tickCount % 20 != 0) return;
        int energy = RingData.getEnergy(player);
        switch (corps) {
            case HOPE -> {
                RingData.setEnergy(player, energy + 4);
                if (energy > PowerRingItem.MAX_ENERGY / 4) group(player, 8.0D, MobEffects.REGENERATION, 60, 0);
            }
            case COMPASSION -> {
                if (energy > 100) {
                    boolean healed = false;
                    for (Player other : nearby(player, 8.0D)) {
                        if (other.getHealth() < other.getMaxHealth()) {
                            other.heal(1.0F);
                            healed = true;
                        }
                    }
                    if (healed) RingData.setEnergy(player, energy - 10);
                }
            }
            case LOVE -> {
                if (energy > 100) group(player, 6.0D, MobEffects.DAMAGE_RESISTANCE, 60, 0);
            }
            case LIFE -> {
                if (energy > 200 && player.getHealth() < player.getMaxHealth()) {
                    player.heal(1.0F);
                    RingData.setEnergy(player, energy - 15);
                }
            }
            default -> {
            }
        }
    }

    private static List<Player> nearby(ServerPlayer player, double radius) {
        return player.serverLevel().getEntitiesOfClass(Player.class, player.getBoundingBox().inflate(radius),
                other -> other.isAlive() && !other.isSpectator());
    }

    private static void group(ServerPlayer player, double radius, net.minecraft.world.effect.MobEffect effect,
                              int duration, int amplifier) {
        for (Player other : nearby(player, radius)) {
            other.addEffect(new MobEffectInstance(effect, duration, amplifier, true, false));
        }
    }

    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && RingData.isWearing(player)
                && RingData.getCorps(player) == Corps.RAGE) {
            addEnergy(player, (int) (event.getAmount() * 12));
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim instanceof ServerPlayer player && RingData.isWearing(player)
                && RingData.getCorps(player) == Corps.LIFE) {
            long now = player.serverLevel().getGameTime();
            long ready = RingData.getRevive(player);
            if (now >= ready && RingData.getEnergy(player) >= REVIVE_COST) {
                event.setCanceled(true);
                player.setHealth(player.getMaxHealth() * 0.5F);
                player.removeAllEffects();
                RingData.setEnergy(player, RingData.getEnergy(player) - REVIVE_COST);
                RingData.setRevive(player, now + REVIVE_COOLDOWN);
                player.serverLevel().broadcastEntityEvent(player, (byte) 35);
                player.displayClientMessage(Component.translatable("message.powerring.revived"), true);
                return;
            }
        }
        if (event.getSource().getEntity() instanceof ServerPlayer killer && killer != victim
                && RingData.isWearing(killer)) {
            switch (RingData.getCorps(killer)) {
                case FEAR -> addEnergy(killer, 150);
                case RAGE -> addEnergy(killer, 100);
                case DEATH -> {
                    addEnergy(killer, 250);
                    killer.heal(4.0F);
                }
                case GREED -> killer.serverLevel().addFreshEntity(new ExperienceOrb(killer.serverLevel(),
                        victim.getX(), victim.getY(), victim.getZ(), 6));
                default -> addEnergy(killer, 30);
            }
        }
    }

    @SubscribeEvent
    public static void onPickup(PlayerEvent.ItemPickupEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && RingData.isWearing(player)
                && RingData.getCorps(player) == Corps.GREED) {
            addEnergy(player, 8);
        }
    }
}
