package com.voltworks.block;

import com.voltworks.registration.Registration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class GelwoodSaplingBlock extends Block implements BonemealableBlock {
    public GelwoodSaplingBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getRawBrightness(pos, 0) >= 9 && random.nextInt(7) == 0) {
            grow(level, pos, random);
        }
    }

    private void grow(Level level, BlockPos pos, RandomSource random) {
        if (level.getBlockState(pos).getBlock() != this) {
            return;
        }
        int height = 4 + random.nextInt(3);
        for (int i = 0; i < height; i++) {
            BlockPos logPos = pos.above(i);
            if (level.getBlockState(logPos).canBeReplaced()) {
                level.setBlock(logPos, Registration.GELWOOD_LOG.get().defaultBlockState()
                        .setValue(BlockStateProperties.AXIS, Direction.Axis.Y), 3);
            }
        }
        BlockPos top = pos.above(height - 1);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int distance = Math.abs(dx) + Math.abs(dz);
                if (distance > 3 || (distance == 3 && random.nextBoolean())) {
                    continue;
                }
                BlockPos leavesPos = top.offset(dx, random.nextInt(3) - 1, dz);
                if (level.getBlockState(leavesPos).canBeReplaced()) {
                    level.setBlock(leavesPos, Registration.GELWOOD_LEAVES.get().defaultBlockState(), 3);
                }
            }
        }
        if (level.getBlockState(top.above()).canBeReplaced()) {
            level.setBlock(top.above(), Registration.GELWOOD_LEAVES.get().defaultBlockState(), 3);
        }
        if (level.getBlockState(pos).getBlock() == this) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(Blocks.DIRT)
                || level.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK)
                || level.getBlockState(pos.below()).is(Blocks.PODZOL)
                || level.getBlockState(pos.below()).is(Blocks.MYCELIUM);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        if (!level.isClientSide) {
            level.scheduleTick(pos, this, 1);
        }
    }

    @Override
    public void tick(BlockState state, net.minecraft.server.level.ServerLevel level, BlockPos pos,
                     net.minecraft.util.RandomSource random) {
        if (!state.canSurvive(level, pos)) {
            level.destroyBlock(pos, true);
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, boolean isClient) {
        return true;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        grow(level, pos, random);
    }
}
