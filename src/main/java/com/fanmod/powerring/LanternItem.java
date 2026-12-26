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
    public final Corps corps;

    public LanternItem(Block block, Properties properties, Corps corps) {
        super(block, properties);
        this.corps = corps;
    }

    @Override
    protected net.minecraft.world.level.block.state.BlockState getPlacementState(
            net.minecraft.world.item.context.BlockPlaceContext context) {
        net.minecraft.world.level.block.state.BlockState state = super.getPlacementState(context);
        return state == null ? null : state.setValue(PowerLanternBlock.CORPS, corps.ordinal());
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
