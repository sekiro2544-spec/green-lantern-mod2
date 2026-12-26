package com.fanmod.powerring;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import org.joml.Vector3f;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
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

    public static final net.minecraft.world.level.block.state.properties.IntegerProperty CORPS =
            net.minecraft.world.level.block.state.properties.IntegerProperty.create("corps", 0, 8);

    public PowerLanternBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CORPS, 0));
    }

    @Override
    protected void createBlockStateDefinition(
            net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CORPS);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 0.5D;
        double z = pos.getZ() + 0.5D;
        if (random.nextInt(3) == 0) {
            int glow = Corps.byIndex(state.getValue(CORPS)).glow;
            level.addParticle(new DustParticleOptions(new Vector3f((glow >> 16 & 255) / 255.0F,
                    (glow >> 8 & 255) / 255.0F, (glow & 255) / 255.0F), 1.1F),
                    x + (random.nextDouble() - 0.5D) * 0.5D, y + 0.1D + random.nextDouble() * 0.4D,
                    z + (random.nextDouble() - 0.5D) * 0.5D, 0.0D, 0.04D, 0.0D);
        }
        if (random.nextInt(10) == 0) {
            level.addParticle(ParticleTypes.END_ROD, x + (random.nextDouble() - 0.5D) * 0.3D, y + 0.9D,
                    z + (random.nextDouble() - 0.5D) * 0.3D, 0.0D, 0.03D, 0.0D);
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        boolean holding = held.getItem() instanceof PowerRingItem;
        boolean worn = RingData.wears(player);
        if (!holding && !worn) return InteractionResult.PASS;

        Corps lamp = Corps.byIndex(state.getValue(CORPS));
        Corps mine = holding ? ((PowerRingItem) held.getItem()).corps : RingData.getCorps(player);
        if (mine != lamp) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.powerring.wrong_lantern"), true);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (player instanceof ServerPlayer server) {
            if (holding) {
                // Ненадетое кольцо заряжается сразу
                PowerRingItem.setEnergy(held, PowerRingItem.MAX_ENERGY);
                Network.effect(server, Network.CHARGED, Vec3.atCenterOf(pos), Vec3.atCenterOf(pos), 14);
                level.playSound(null, pos, ModSounds.CHARGE.get(), SoundSource.BLOCKS, 1.0F, 1.2F);
                player.displayClientMessage(Component.translatable("message.powerring.charged"), true);
            } else {
                Abilities.startCharge(server, pos);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
