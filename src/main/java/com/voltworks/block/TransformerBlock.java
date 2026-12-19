package com.voltworks.block;

import com.voltworks.item.WrenchItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * LV/MV transformer. FACING is the MV-rated primary face:
 * step-down accepts MV there and emits LV on the other five faces,
 * step-up does the reverse. The wrench aims the primary face at the
 * clicked side; sneak+wrench toggles the mode. No GUI by design.
 */
public final class TransformerBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final EnumProperty<TransformerMode> MODE = EnumProperty.create("mode", TransformerMode.class);

    public TransformerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.UP)
                .setValue(MODE, TransformerMode.STEP_DOWN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MODE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TransformerBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(stack.getItem() instanceof WrenchItem)) {
            // No menu: the transformer is configured, not operated.
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            if (player.isShiftKeyDown()) {
                TransformerMode mode = state.getValue(MODE).next();
                level.setBlock(pos, state.setValue(MODE, mode), 3);
                display(player, Component.translatable(mode == TransformerMode.STEP_DOWN
                        ? "message.voltworks.transformer_down" : "message.voltworks.transformer_up"));
            } else {
                Direction face = hit.getDirection();
                level.setBlock(pos, state.setValue(FACING, face), 3);
                display(player, Component.translatable("message.voltworks.transformer_moved", face.getName()));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void display(Player player, Component message) {
        if (player instanceof ServerPlayer server) {
            // GameTest mock players have no network connection.
            if (server.connection != null) {
                server.displayClientMessage(message, true);
            }
        } else {
            player.displayClientMessage(message, true);
        }
    }
}
