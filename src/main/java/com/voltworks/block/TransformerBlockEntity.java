package com.voltworks.block;

import com.voltworks.block.entity.VoltBlockEntity;
import com.voltworks.energy.VUStorage;
import com.voltworks.energy.VoltageTier;
import com.voltworks.registration.Registration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Transformer pool: a shared buffer whose faces are gated by the block
 * state (FACING + MODE). Side tier caps flow through IVUSideStorage so the
 * network sees LV on the secondary faces and MV on the primary face.
 */
public final class TransformerBlockEntity extends VoltBlockEntity {
    private static final int CAPACITY = 8_192;
    private final TransformerLogic logic;

    public TransformerBlockEntity(BlockPos pos, BlockState state) {
        super(Registration.TRANSFORMER_BLOCK_ENTITY.get(), pos, state,
                new VUStorage(CAPACITY, VoltageTier.MV, VoltageTier.MV, true, true));
        this.logic = new TransformerLogic(vuStorage);
    }

    private TransformerMode mode() {
        return getBlockState().getValue(TransformerBlock.MODE);
    }

    private boolean isPrimary(Direction side) {
        return side == getBlockState().getValue(TransformerBlock.FACING);
    }

    @Override
    protected boolean canReceiveFrom(Direction side) {
        return TransformerLogic.canReceive(mode(), isPrimary(side));
    }

    @Override
    protected boolean canExtractFrom(Direction side) {
        return TransformerLogic.canExtract(mode(), isPrimary(side));
    }

    @Override
    public VoltageTier getMaxInputTier(Direction side) {
        return TransformerLogic.inputCap(isPrimary(side));
    }

    @Override
    public VoltageTier getMaxOutputTier(Direction side) {
        return TransformerLogic.outputCap(isPrimary(side));
    }

    @Override
    public int receiveVU(Direction side, VoltageTier sourceTier, int maxReceive, boolean simulate) {
        return logic.receive(mode(), isPrimary(side), sourceTier, maxReceive, simulate);
    }

    @Override
    public int extractVU(Direction side, VoltageTier requestedTier, int maxExtract, boolean simulate) {
        return logic.extract(mode(), isPrimary(side), requestedTier, maxExtract, simulate);
    }

}
