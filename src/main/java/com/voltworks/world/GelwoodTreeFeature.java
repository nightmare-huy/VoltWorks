package com.voltworks.world;

import com.voltworks.registration.Registration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

public final class GelwoodTreeFeature extends Feature<NoneFeatureConfiguration> {
    public GelwoodTreeFeature(com.mojang.serialization.Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        RandomSource random = context.random();
        int height = 5 + random.nextInt(3);
        for (int i = 0; i < height; i++) {
            BlockPos pos = origin.above(i);
            if (level.getBlockState(pos).canBeReplaced()) {
                BlockState log = Registration.GELWOOD_LOG.get().defaultBlockState()
                        .setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
                level.setBlock(pos, log, 3);
            }
        }
        BlockPos top = origin.above(height - 1);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (Math.abs(dx) + Math.abs(dz) > 3) {
                    continue;
                }
                BlockPos pos = top.offset(dx, random.nextInt(3) - 1, dz);
                if (level.getBlockState(pos).canBeReplaced()) {
                    level.setBlock(pos, Registration.GELWOOD_LEAVES.get().defaultBlockState(), 3);
                }
            }
        }
        if (level.getBlockState(top.above()).canBeReplaced()) {
            level.setBlock(top.above(), Registration.GELWOOD_LEAVES.get().defaultBlockState(), 3);
        }
        return true;
    }
}
