package com.fanmod.powerring;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class PowerLanternBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

    public PowerLanternBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        boolean holding = held.getItem() instanceof PowerRingItem;
        boolean worn = RingData.wears(player);
        if (!holding && !worn) return InteractionResult.PASS;

        if (player instanceof ServerPlayer server) {
            if (holding) {
                // Ненадетое кольцо заряжается сразу
                PowerRingItem.setEnergy(held, PowerRingItem.MAX_ENERGY);
                Network.effect(server, Network.CHARGED, Vec3.atCenterOf(pos), Vec3.atCenterOf(pos), 14);
                level.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 1.2F);
                player.displayClientMessage(Component.translatable("message.powerring.charged"), true);
            } else {
                Abilities.startCharge(server, pos);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
