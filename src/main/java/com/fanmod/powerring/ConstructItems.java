package com.fanmod.powerring;

import java.util.function.Consumer;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.Level;

/** Инструменты и оружие из энергии. Существуют, только пока в руке. */
public final class ConstructItems {
    public interface Construct {
    }

    private static void keepOrVanish(ItemStack stack, Level level, Entity entity) {
        if (level.isClientSide || !(entity instanceof Player player)) return;
        boolean powered = RingData.isWearing(player)
                && (player.getAbilities().instabuild || RingData.getEnergy(player) > 0);
        if (player.getMainHandItem() != stack || !powered) stack.setCount(0);
    }

    // Вместо износа тратится энергия кольца
    private static int drain(LivingEntity entity, Ability ability) {
        if (entity instanceof Player player && !player.level().isClientSide) {
            RingData.setEnergy(player, RingData.getEnergy(player) - ability.cost());
        }
        return 0;
    }

    public static class Sword extends SwordItem implements Construct {
        public Sword() {
            super(Tiers.DIAMOND, 6, -2.2F, new Item.Properties());
        }

        @Override
        public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
            keepOrVanish(stack, level, entity);
        }

        @Override
        public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, T entity, Consumer<T> onBroken) {
            return drain(entity, Ability.SWORD);
        }
    }

    /** Энергетическая винтовка: ПКМ стреляет, зажатая кнопка даёт очередь. */
    public static class Gun extends Item implements Construct {
        public Gun() {
            super(new Item.Properties().stacksTo(1));
        }

        @Override
        public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
            keepOrVanish(stack, level, entity);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer server) Abilities.fireGun(server);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    /** Энергетический лук: ПКМ выпускает стрелу, пробивающую всех на линии. */
    public static class Bow extends Item implements Construct {
        public Bow() {
            super(new Item.Properties().stacksTo(1));
        }

        @Override
        public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
            keepOrVanish(stack, level, entity);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer server) Abilities.fireBow(server);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
    }

    public static class Pickaxe extends PickaxeItem implements Construct {
        public Pickaxe() {
            super(Tiers.NETHERITE, 1, -2.6F, new Item.Properties());
        }

        @Override
        public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
            keepOrVanish(stack, level, entity);
        }

        @Override
        public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, T entity, Consumer<T> onBroken) {
            return drain(entity, Ability.PICKAXE);
        }
    }

    public static class Axe extends AxeItem implements Construct {
        public Axe() {
            super(Tiers.NETHERITE, 5.0F, -3.0F, new Item.Properties());
        }

        @Override
        public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
            keepOrVanish(stack, level, entity);
        }

        @Override
        public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, T entity, Consumer<T> onBroken) {
            return drain(entity, Ability.AXE);
        }
    }

    public static class Shovel extends ShovelItem implements Construct {
        public Shovel() {
            super(Tiers.NETHERITE, 1.5F, -3.0F, new Item.Properties());
        }

        @Override
        public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
            keepOrVanish(stack, level, entity);
        }

        @Override
        public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, T entity, Consumer<T> onBroken) {
            return drain(entity, Ability.SHOVEL);
        }
    }
}
