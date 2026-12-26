package com.fanmod.powerring;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Носитель кольца с тёмной стороны спектра: враг со своими приёмами. */
public class SpectrumEnemy extends Monster {
    private Corps corps = Corps.FEAR;

    public SpectrumEnemy(EntityType<? extends SpectrumEnemy> type, Level level, Corps corps) {
        super(type, level);
        this.corps = corps;
        this.xpReward = 12;
    }

    public Corps corps() {
        return corps;
    }

    public static AttributeSupplier.Builder attributes(Corps corps) {
        double health = switch (corps) {
            case DEATH -> 44.0D;
            case RAGE -> 36.0D;
            case GREED -> 26.0D;
            default -> 30.0D;
        };
        double speed = switch (corps) {
            case RAGE -> 0.32D;
            case GREED -> 0.30D;
            default -> 0.26D;
        };
        double damage = switch (corps) {
            case RAGE -> 7.0D;
            case DEATH -> 6.0D;
            default -> 4.0D;
        };
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ATTACK_DAMAGE, damage)
                .add(Attributes.FOLLOW_RANGE, 28.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.2D);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new BoltGoal(this));
        goalSelector.addGoal(3, new MeleeAttackGoal(this, 1.1D, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 10.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Что враг делает с тем, кого задел. */
    private void afflict(LivingEntity victim, boolean ranged) {
        switch (corps) {
            case FEAR -> {
                victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
                victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0));
            }
            case RAGE -> victim.setSecondsOnFire(4);
            case GREED -> {
                victim.addEffect(new MobEffectInstance(MobEffects.HUNGER, 200, 1));
                if (victim instanceof Player player) player.giveExperiencePoints(-4);
            }
            case DEATH -> victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 0));
            case LOVE -> {
                Vec3 pull = position().subtract(victim.position()).normalize().scale(0.7D).add(0, 0.2D, 0);
                victim.setDeltaMovement(pull);
                victim.hurtMarked = true;
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0));
                if (!ranged) heal(3.0F);
            }
            default -> {
            }
        }
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) afflict(living, false);
        return hit;
    }

    private void shoot(LivingEntity target) {
        Vec3 from = getEyePosition().add(0, -0.2D, 0);
        Vec3 to = target.getBoundingBox().getCenter();
        int travel = Math.max(1, (int) (from.distanceTo(to) / 2.5D));
        Network.effectFrom(this, corps, Network.BOLT, from, to, travel);
        level().playSound(null, blockPosition(), ModSounds.SHOT.get(), SoundSource.HOSTILE, 1.0F, 0.8F);
        target.hurt(damageSources().mobAttack(this), corps == Corps.DEATH ? 5.0F : 3.0F);
        afflict(target, true);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!level().isClientSide && corps == Corps.RAGE) {
            level().explode(this, getX(), getY() + 1.0D, getZ(), 1.6F, Level.ExplosionInteraction.NONE);
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);
        if (random.nextFloat() < 0.08F + 0.03F * looting) {
            spawnAtLocation(new ItemStack(PowerRingMod.RINGS.get(corps).get()));
        }
        if (corps == Corps.GREED) {
            spawnAtLocation(new ItemStack(Items.GOLD_INGOT, 1 + random.nextInt(3)));
            if (random.nextInt(3) == 0) spawnAtLocation(new ItemStack(Items.EMERALD));
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level().isClientSide && tickCount % 2 == 0) {
            int glow = corps.glow;
            level().addParticle(new DustParticleOptions(new Vector3f((glow >> 16 & 255) / 255.0F,
                            (glow >> 8 & 255) / 255.0F, (glow & 255) / 255.0F), 1.0F),
                    getX() + (random.nextDouble() - 0.5D) * 0.7D, getY() + random.nextDouble() * 1.9D,
                    getZ() + (random.nextDouble() - 0.5D) * 0.7D, 0.0D, 0.02D, 0.0D);
        }
    }

    /** Энергетический выстрел издалека, раз в несколько секунд. */
    private static class BoltGoal extends Goal {
        private final SpectrumEnemy mob;
        private int cooldown = 40;

        BoltGoal(SpectrumEnemy mob) {
            this.mob = mob;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mob.getTarget();
            if (target == null || !target.isAlive()) return false;
            double distance = mob.distanceToSqr(target);
            return distance > 16.0D && distance < 400.0D && mob.hasLineOfSight(target);
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target == null) return;
            mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (--cooldown > 0) return;
            cooldown = mob.corps == Corps.RAGE ? 90 : 55;
            mob.shoot(target);
        }
    }
}
