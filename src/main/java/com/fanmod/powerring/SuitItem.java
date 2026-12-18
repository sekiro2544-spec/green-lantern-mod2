package com.fanmod.powerring;

import java.util.function.Consumer;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Часть костюма. Не изнашивается. */
public class SuitItem extends ArmorItem {
    public SuitItem(ArmorItem.Type type) {
        super(SuitMaterial.INSTANCE, type, new Item.Properties());
    }

    @Override
    public <T extends LivingEntity> int damageItem(ItemStack stack, int amount, T entity, Consumer<T> onBroken) {
        return 0;
    }
}
