package com.voltworks.block;

import com.voltworks.energy.VUCapability;
import com.voltworks.energy.VoltageTier;
import com.voltworks.network.CableBlockEntity;
import com.voltworks.network.VoltNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Thin4x4-pixel wire with six independently connectable arms. Arms render
 * and conduct only towards a cable or a VUCapability neighbour; the wire
 * cutters sever individual sides (see {@link CableConnection}). The hitbox
 * is the union of the core and the active arms, so empty space around the
 * wire stays clickable.
 */
public final class CableBlock extends BaseEntityBlock {
    public static final EnumProperty<CableConnection> PROP_NORTH =
            EnumProperty.create("north", CableConnection.class);
    public static final EnumProperty<CableConnection> PROP_SOUTH =
            EnumProperty.create("south", CableConnection.class);
    public static final EnumProperty<CableConnection> PROP_EAST =
            EnumProperty.create("east", CableConnection.class);
    public static final EnumProperty<CableConnection> PROP_WEST =
            EnumProperty.create("west", CableConnection.class);
    public static final EnumProperty<CableConnection> PROP_UP =
            EnumProperty.create("up", CableConnection.class);
    public static final EnumProperty<CableConnection> PROP_DOWN =
            EnumProperty.create("down", CableConnection.class);

    /** Core wire: pixels 6..10 on every axis (4x4x4). */
    private static final VoxelShape CORE = Shapes.box(6, 6, 6, 10, 10, 10);
    private static final Map<Direction, VoxelShape> ARMS = Map.of(
            Direction.DOWN, Shapes.box(6, 0, 6, 10, 6, 10),
            Direction.UP, Shapes.box(6, 10, 6, 10, 16, 10),
            Direction.NORTH, Shapes.box(6, 6, 0, 10, 10, 6),
            Direction.SOUTH, Shapes.box(6, 6, 10, 10, 10, 16),
            Direction.WEST, Shapes.box(0, 6, 6, 6, 10, 10),
            Direction.EAST, Shapes.box(10, 6, 6, 16, 10, 10));
    /** Shape cache keyed by the bitmask of directions carrying an arm. */
    private static final Map<Integer, VoxelShape> SHAPE_CACHE = new HashMap<>();

    private final boolean insulated;
    /** Highest network tier this wire survives; below it the wire burns. */
    private final VoltageTier rating;

    public CableBlock(boolean insulated, Properties properties) {
        this(insulated, VoltageTier.LV, properties);
    }

    public CableBlock(boolean insulated, VoltageTier rating, Properties properties) {
        super(properties);
        this.insulated = insulated;
        this.rating = java.util.Objects.requireNonNull(rating, "rating");
        registerDefaultState(stateDefinition.any()
                .setValue(PROP_NORTH, CableConnection.NONE)
                .setValue(PROP_SOUTH, CableConnection.NONE)
                .setValue(PROP_EAST, CableConnection.NONE)
                .setValue(PROP_WEST, CableConnection.NONE)
                .setValue(PROP_UP, CableConnection.NONE)
                .setValue(PROP_DOWN, CableConnection.NONE));
    }

    public boolean isInsulated() {
        return insulated;
    }

    public VoltageTier getRating() {
        return rating;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PROP_NORTH, PROP_SOUTH, PROP_EAST, PROP_WEST, PROP_UP, PROP_DOWN);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CableBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        for (Direction direction : Direction.values()) {
            state = state.setValue(propertyFor(direction), initialConnection(context.getLevel(),
                    context.getClickedPos(), direction));
        }
        return state;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos currentPos, BlockPos neighborPos) {
        return withFreshArms(state, level, currentPos);
    }

    /**
     * Recomputes every face of a cable against its current neighbours.
     * Game tests (and any programmatic placement) skip
     * {@code getStateForPlacement}, and vanilla does not guarantee a shape
     * update for the block being placed itself — so both {@code onPlace} and
     * {@code neighborChanged} run this explicitly and push the result with a
     * client-only flag, which cannot re-dispatch neighbour updates.
     */
    private static BlockState withFreshArms(BlockState state, BlockGetter level, BlockPos pos) {
        BlockState result = state;
        for (Direction direction : Direction.values()) {
            EnumProperty<CableConnection> property = propertyFor(direction);
            CableConnection current = result.getValue(property);
            CableConnection updated;
            if (!canConnect(level, pos, direction)) {
                updated = CableConnection.NONE;
            } else {
                // Preserve a manual cut while the neighbour stays connectable.
                updated = current == CableConnection.DISABLED
                        ? CableConnection.DISABLED : CableConnection.CONNECTED;
            }
            if (updated != current) {
                result = result.setValue(property, updated);
            }
        }
        return result;
    }

    private static CableConnection initialConnection(BlockGetter level, BlockPos pos, Direction direction) {
        return canConnect(level, pos, direction) ? CableConnection.CONNECTED : CableConnection.NONE;
    }

    /** Whether a cable or a VU capability neighbour exists on that face. */
    public static boolean canConnect(BlockGetter level, BlockPos pos, Direction direction) {
        BlockPos next = pos.relative(direction);
        BlockState neighbor = level.getBlockState(next);
        if (neighbor.getBlock() instanceof CableBlock) {
            return true;
        }
        BlockEntity entity = level.getBlockEntity(next);
        return entity != null && entity.getCapability(VUCapability.VU_STORAGE,
                direction.getOpposite()).isPresent();
    }

    /**
     * Full link check used by the network: both cables must keep the facing
     * sides connected; a machine side only needs this cable's arm.
     */
    public static boolean conductsTowards(BlockGetter level, BlockPos pos, Direction direction) {
        BlockState self = level.getBlockState(pos);
        if (!(self.getBlock() instanceof CableBlock)
                || self.getValue(propertyFor(direction)) != CableConnection.CONNECTED) {
            return false;
        }
        BlockPos next = pos.relative(direction);
        BlockState neighbor = level.getBlockState(next);
        if (neighbor.getBlock() instanceof CableBlock) {
            return neighbor.getValue(propertyFor(direction.getOpposite())) == CableConnection.CONNECTED;
        }
        return canConnect(level, pos, direction);
    }

    /** Property object for a face. */
    public static EnumProperty<CableConnection> propertyFor(Direction direction) {
        return switch (direction) {
            case DOWN -> PROP_DOWN;
            case UP -> PROP_UP;
            case NORTH -> PROP_NORTH;
            case SOUTH -> PROP_SOUTH;
            case WEST -> PROP_WEST;
            case EAST -> PROP_EAST;
        };
    }

    /**
     * Wire cutters: sever or restore the link on one face. Cable-to-cable
     * links are toggled on both sides so parallel lines stay symmetric.
     *
     * @return whether a severable side was present and toggled
     */
    public static boolean toggleLink(Level level, BlockPos pos, Direction direction) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CableBlock)) {
            return false;
        }
        EnumProperty<CableConnection> property = propertyFor(direction);
        CableConnection flipped = state.getValue(property).toggleCut();
        if (flipped == state.getValue(property)) {
            return false;
        }
        level.setBlock(pos, state.setValue(property, flipped), 3);
        BlockPos next = pos.relative(direction);
        BlockState neighbor = level.getBlockState(next);
        if (neighbor.getBlock() instanceof CableBlock) {
            EnumProperty<CableConnection> opposite = propertyFor(direction.getOpposite());
            if (neighbor.getValue(opposite) != CableConnection.NONE) {
                level.setBlock(next, neighbor.setValue(opposite, flipped), 3);
            }
        }
        VoltNetworkManager.markDirty(level, pos);
        VoltNetworkManager.markDirty(level, next);
        return true;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level,
                               BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction direction : Direction.values()) {
            if (state.getValue(propertyFor(direction)).hasArm()) {
                mask |= 1 << direction.ordinal();
            }
        }
        return shapeForMask(mask);
    }

    static VoxelShape shapeForMask(int mask) {
        return SHAPE_CACHE.computeIfAbsent(mask, key -> {
            VoxelShape shape = CORE;
            for (Direction direction : Direction.values()) {
                if ((key & (1 << direction.ordinal())) != 0) {
                    shape = Shapes.or(shape, ARMS.get(direction));
                }
            }
            return shape.optimize();
        });
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        // Register the freshly placed cable immediately. onLoad can run while
        // the entity still reports a null level, and a silently skipped
        // registration leaves the network empty with no log line at all.
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CableBlockEntity cable) {
            VoltNetworkManager.register(cable);
            BlockState fresh = withFreshArms(state, level, pos);
            if (fresh != state) {
                level.setBlock(pos, fresh, Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
                                BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        if (!level.isClientSide) {
            VoltNetworkManager.markDirty(level, pos);
            BlockState fresh = withFreshArms(state, level, pos);
            if (fresh != state) {
                level.setBlock(pos, fresh, Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        if (!insulated && !level.isClientSide && entity instanceof LivingEntity living
                && level.getBlockEntity(pos) instanceof CableBlockEntity cable && cable.isEnergized()) {
            // A bare MV wire hits markedly harder than a bare LV one.
            float shock = 1.0F + 3.0F * (rating.ordinal() - VoltageTier.LV.ordinal());
            living.hurt(level.damageSources().generic(), shock);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof CableBlockEntity cable) {
                VoltNetworkManager.unregister(cable);
            }
            level.removeBlockEntity(pos);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
