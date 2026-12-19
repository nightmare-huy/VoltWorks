package com.voltworks.block;

import com.voltworks.item.WrenchItem;
import com.voltworks.machine.MachineBlockEntity;
import com.voltworks.machine.MachineType;
import com.voltworks.menu.MachineMenu;
import com.voltworks.registration.Registration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

/** Base machine block; multiblock controllers and hatches subclass it to
 * install their own block entities. */
public class MachineBlock extends BaseEntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private final MachineType machineType;

    public MachineBlock(MachineType machineType, Properties properties) {
        super(properties);
        this.machineType = machineType;
        registerDefaultState(stateDefinition.any()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(LIT, false));
    }

    public MachineType getMachineType() {
        return machineType;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, LIT);
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
                context.getHorizontalDirection().getOpposite()).setValue(LIT, false);
    }

    @Override
    public BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(
                state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MachineBlockEntity(pos, state);
    }

    /** GameTest diagnostics: how often the ticker was resolved for this block. */
    public int tickerQueries;

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        tickerQueries++;
        if (level.isClientSide) {
            return null;
        }
        if (machineType.isMultiblock()) {
            return createTickerHelper(type, Registration.MULTIBLOCK_CONTROLLER_BLOCK_ENTITY.get(),
                    MachineBlockEntity::tick);
        }
        if (machineType.isHatch()) {
            return createTickerHelper(type, Registration.MULTIBLOCK_HATCH_BLOCK_ENTITY.get(),
                    MachineBlockEntity::tick);
        }
        return createTickerHelper(type, Registration.MACHINE_BLOCK_ENTITY.get(),
                MachineBlockEntity::tick);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (player.getItemInHand(hand).getItem() instanceof WrenchItem wrench) {
            return wrench.useOn(new UseOnContext(level, player, hand, player.getItemInHand(hand), hit));
        }
        if (level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
            // Water buckets refill the boiler instead of placing a source.
            if (machine.getTankCount() > 0 && player.getItemInHand(hand).is(net.minecraft.world.item.Items.WATER_BUCKET)) {
                if (!level.isClientSide && machine.fillWater(1_000) == 1_000
                        && !player.getAbilities().instabuild) {
                    player.setItemInHand(hand, new ItemStack(net.minecraft.world.item.Items.BUCKET));
                }
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
                NetworkHooks.openScreen(serverPlayer,
                        new SimpleMenuProvider((id, inventory, ignored) -> new MachineMenu(id, inventory, machine),
                                machine.getDisplayName()), pos);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof MachineBlockEntity machine) {
                machine.dropContents(level, pos);
            }
            level.removeBlockEntity(pos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

}
