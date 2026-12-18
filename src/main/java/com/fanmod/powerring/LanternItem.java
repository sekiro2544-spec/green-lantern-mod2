package com.fanmod.powerring;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Фонарь: ПКМ заряжает кольцо, Shift+ПКМ по блоку ставит фонарь. */
public class LanternItem extends BlockItem {
    public LanternItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player != null && !player.isShiftKeyDown() && RingData.wears(player)) return InteractionResult.PASS;
        return super.useOn(context);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!RingData.wears(player)) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer server) Abilities.startCharge(server, null);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
