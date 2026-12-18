package com.fanmod.powerring;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PowerRingMod.MODID)
public class FlightHandler {
    private static final String FLAG = "powerring_flight";
    private static final int FLIGHT_COST_PER_SECOND = 2;
    private static final String BOOST = "powerring_boost";
    private static final int BOOST_COST_PER_SECOND = 8;
    private static final float BOOST_SPEED = 0.11F;
    private static final float NORMAL_SPEED = 0.05F;

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;

        Abilities.tick(player);
        if (player.tickCount % 2 == 0) Network.sync(player);

        CompoundTag data = player.getPersistentData();
        boolean powered = RingData.isWearing(player) && RingData.getEnergy(player) > 0;
        if (powered && player.isUnderWater()) player.setAirSupply(player.getMaxAirSupply());

        net.minecraft.world.entity.player.Abilities abilities = player.getAbilities();

        // Ускорение: бег (Ctrl) во время полёта
        boolean boost = Abilities.protects(player) && abilities.flying && player.isSprinting();
        if (boost != data.getBoolean(BOOST)) {
            data.putBoolean(BOOST, boost);
            abilities.setFlyingSpeed(boost ? BOOST_SPEED : NORMAL_SPEED);
            player.onUpdateAbilities();
            if (boost) {
                Vec3 at = player.position().add(0, 1.0D, 0);
                Network.effect(player, Network.SONIC, at, at.add(player.getLookAngle().scale(5.0D)), 12);
                player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.FIREWORK_ROCKET_LAUNCH,
                        SoundSource.PLAYERS, 1.0F, 0.6F);
            }
        }
        if (boost && !abilities.instabuild && player.tickCount % 20 == 0) {
            RingData.setEnergy(player, RingData.getEnergy(player) - BOOST_COST_PER_SECOND);
        }
        if (player.isCreative() || player.isSpectator()) {
            data.remove(FLAG);
            return;
        }

        if (powered) {
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                data.putBoolean(FLAG, true);
                player.onUpdateAbilities();
            }
            if (abilities.flying && data.getBoolean(FLAG)) {
                player.fallDistance = 0;
                if (player.tickCount % 20 == 0) {
                    RingData.setEnergy(player, RingData.getEnergy(player) - FLIGHT_COST_PER_SECOND);
                }
            }
        } else if (data.getBoolean(FLAG)) {
            boolean wasFlying = abilities.flying;
            abilities.mayfly = false;
            abilities.flying = false;
            data.remove(FLAG);
            player.onUpdateAbilities();
            if (wasFlying) player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0));
        }
    }

    // Щит блокирует удары спереди, купол со всех сторон
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Vec3 from = event.getSource().getSourcePosition();
        if (Abilities.protects(player) && isRanged(event.getSource(), player)) {
            event.setCanceled(true);
            Abilities.blocked(player, from != null ? from : player.position().add(0, 2.0D, 0));
            return;
        }
        if (from == null) return;
        Abilities.Session s = Abilities.session(player);
        boolean dome = s.domeUntil > player.serverLevel().getGameTime();
        boolean front = s.shield
                && from.subtract(player.position()).normalize().dot(player.getLookAngle()) > 0.3D;
        if (dome || front) event.setCanceled(true);
    }

    // Стрелы, взрывы, магия и любые удары издалека
    private static boolean isRanged(DamageSource source, ServerPlayer player) {
        Entity attacker = source.getEntity();
        Entity direct = source.getDirectEntity();
        if (attacker == player) return false;
        return source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(DamageTypeTags.IS_LIGHTNING) || source.is(DamageTypes.SONIC_BOOM)
                || attacker != null && direct != null && attacker != direct
                || attacker != null && attacker.distanceTo(player) > 5.0F;
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (event.getSource().getEntity() instanceof Player player
                && event.getSource().getDirectEntity() == player
                && player.getMainHandItem().getItem() instanceof ConstructItems.Sword) {
            event.setAmount(Ability.SWORD.damage());
        }
    }

    // Конструкции нельзя выбросить
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof ItemEntity item
                && item.getItem().getItem() instanceof ConstructItems.Construct) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && RingData.getEnergy(player) > 0) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Network.sendConfig(player);
        if (player.getPersistentData().getBoolean(FLAG) && !player.onGround()) {
            player.getAbilities().mayfly = true;
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Abilities.forget(event.getEntity().getUUID());
    }
}
