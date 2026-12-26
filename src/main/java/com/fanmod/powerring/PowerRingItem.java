package com.fanmod.powerring;

import java.util.List;
import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

public class PowerRingItem extends Item {
    public static final int MAX_ENERGY = 5000;

    public static final DustParticleOptions GREEN =
            new DustParticleOptions(new Vector3f(0.1F, 1.0F, 0.25F), 1.0F);

    public final Corps corps;

    public PowerRingItem(Corps corps, Properties properties) {
        super(properties);
        this.corps = corps;
    }

    public static int getEnergy(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains("Energy") ? tag.getInt("Energy") : MAX_ENERGY;
    }

    public static void setEnergy(ItemStack stack, int value) {
        stack.getOrCreateTag().putInt("Energy", Mth.clamp(value, 0, MAX_ENERGY));
    }

    // ПКМ: надеть кольцо
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            if (RingData.isWearing(player)) {
                player.displayClientMessage(Component.translatable("message.powerring.already"), true);
                return InteractionResultHolder.fail(stack);
            }
            RingData.setRing(player, stack.copy());
            stack.setCount(0);
            level.playSound(null, player.blockPosition(), SoundEvents.BEACON_ACTIVATE,
                    SoundSource.PLAYERS, 1.0F, 1.6F);
            player.displayClientMessage(Component.translatable("message.powerring.equipped"), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * getEnergy(stack) / MAX_ENERGY);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return corps.glow;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(corps.key()).withStyle(net.minecraft.network.chat.Style.EMPTY
                .withColor(corps.glow)));
        tooltip.add(Component.translatable(corps.loreKey()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.powerring.energy", getEnergy(stack), MAX_ENERGY)
                .withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.powerring.help").withStyle(ChatFormatting.GRAY));
    }
}
