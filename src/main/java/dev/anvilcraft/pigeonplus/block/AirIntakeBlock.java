package dev.anvilcraft.pigeonplus.block;

import com.mojang.serialization.MapCodec;
import dev.anvilcraft.lib.v2.piston.IMoveableEntityBlock;
import dev.anvilcraft.pigeonplus.block.entity.AirIntakeBlockEntity;
import dev.anvilcraft.pigeonplus.block.entity.ModBlockEntities;
import dev.dubhe.anvilcraft.api.fluid.network.FluidNetworkManager;
import dev.dubhe.anvilcraft.api.hammer.IHammerChangeable;
import dev.dubhe.anvilcraft.api.hammer.IHammerRemovable;
import dev.dubhe.anvilcraft.block.better.BetterBaseEntityBlock;
import dev.dubhe.anvilcraft.block.state.Orientation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

public class AirIntakeBlock extends BetterBaseEntityBlock
    implements IHammerRemovable, IHammerChangeable, IMoveableEntityBlock {
    public static final MapCodec<AirIntakeBlock> CODEC = simpleCodec(AirIntakeBlock::new);
    public static final EnumProperty<Orientation> ORIENTATION =
        EnumProperty.create("orientation", Orientation.class);

    private static final AABB[] BASE_PARTS = {
        new AABB(2 / 16.0, 3 / 16.0, 2 / 16.0, 14 / 16.0, 15 / 16.0, 14 / 16.0),
        new AABB(3 / 16.0, 0 / 16.0, 3 / 16.0, 13 / 16.0, 3 / 16.0, 13 / 16.0),
        new AABB(5 / 16.0, 2 / 16.0, 1 / 16.0, 11 / 16.0, 7 / 16.0, 2 / 16.0),
    };
    private static final VoxelShape[] SHAPES = new VoxelShape[Orientation.values().length];

    static {
        for (Orientation orientation : Orientation.values()) {
            int[] rotation = getModelRotation(orientation);
            VoxelShape shape = Shapes.empty();
            for (AABB part : BASE_PARTS) {
                shape = Shapes.or(shape, Shapes.create(rotateBox(part, rotation[0], rotation[1])));
            }
            SHAPES[orientation.ordinal()] = shape;
        }
    }

    public AirIntakeBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
            .setValue(ORIENTATION, Orientation.UP_NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ORIENTATION);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(ORIENTATION).ordinal()];
    }

    @Override
    public VoxelShape getCollisionShape(
        BlockState state,
        BlockGetter level,
        BlockPos pos,
        CollisionContext context
    ) {
        return SHAPES[state.getValue(ORIENTATION).ordinal()];
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction lookDir = context.getNearestLookingDirection();
        Direction horizontalDir = context.getHorizontalDirection();
        Player player = context.getPlayer();
        boolean shiftDown = player != null && player.isShiftKeyDown();

        if (lookDir.getAxis() == Direction.Axis.Y) {
            if (!shiftDown) {
                lookDir = lookDir.getOpposite();
            }
        } else {
            if (!shiftDown) {
                horizontalDir = horizontalDir.getOpposite();
            }
        }

        Orientation orientation = switch (lookDir) {
            case UP -> switch (horizontalDir) {
                case SOUTH -> Orientation.UP_SOUTH;
                case WEST -> Orientation.UP_WEST;
                case EAST -> Orientation.UP_EAST;
                default -> Orientation.UP_NORTH;
            };
            case DOWN -> switch (horizontalDir) {
                case SOUTH -> Orientation.DOWN_SOUTH;
                case WEST -> Orientation.DOWN_WEST;
                case EAST -> Orientation.DOWN_EAST;
                default -> Orientation.DOWN_NORTH;
            };
            default -> switch (horizontalDir) {
                case SOUTH -> Orientation.SOUTH_UP;
                case WEST -> Orientation.WEST_UP;
                case EAST -> Orientation.EAST_UP;
                default -> Orientation.NORTH_UP;
            };
        };

        return this.defaultBlockState().setValue(ORIENTATION, orientation);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(ORIENTATION, state.getValue(ORIENTATION).rotate(rotation));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(ORIENTATION, state.getValue(ORIENTATION).mirror(mirror));
    }

    @Override
    public void setPlacedBy(
        Level level,
        BlockPos pos,
        BlockState state,
        @Nullable LivingEntity placer,
        ItemStack stack
    ) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            FluidNetworkManager.INSTANCE.addAdjacentContainers(level, pos);
            FluidNetworkManager.INSTANCE.markDirty(level);
        }
    }

    @Override
    public boolean change(Player player, BlockPos blockPos, Level level, ItemStack anvilHammer) {
        BlockState state = level.getBlockState(blockPos);
        level.setBlockAndUpdate(blockPos, state.setValue(ORIENTATION, state.getValue(ORIENTATION).opposite()));
        return true;
    }

    @Override
    public boolean checkBlockState(BlockState blockState) {
        return true;
    }

    @Nullable
    @Override
    public Property<?> getChangeableProperty(BlockState blockState) {
        return ORIENTATION;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide()) {
            if (oldState.is(this) && getPortDirection(oldState) != getPortDirection(state)) {
                level.invalidateCapabilities(pos);
            }
            FluidNetworkManager.INSTANCE.addAdjacentContainers(level, pos);
            FluidNetworkManager.INSTANCE.markDirty(level);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        FluidNetworkManager.INSTANCE.markDirty(level);
    }

    @Override
    public void neighborChanged(
        BlockState state,
        Level level,
        BlockPos pos,
        Block block,
        net.minecraft.world.level.redstone.@Nullable Orientation orientation,
        boolean isMoving
    ) {
        super.neighborChanged(state, level, pos, block, orientation, isMoving);
        if (level.isClientSide()) {
            return;
        }
        // 进气面正对的方块变了（被堵住或被挖开），网络里的气压结论也会变。
        FluidNetworkManager.INSTANCE.addAdjacentContainers(level, pos);
        FluidNetworkManager.INSTANCE.markDirty(level);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AirIntakeBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
        Level level, BlockState state, BlockEntityType<T> type
    ) {
        if (level.isClientSide()) {
            return null;
        }
        return createTickerHelper(type, ModBlockEntities.AIR_INTAKE.get(), AirIntakeBlockEntity::tick);
    }

    public static Direction getIntakeDirection(BlockState state) {
        return state.getValue(ORIENTATION).getDirection();
    }

    public static Direction getPortDirection(BlockState state) {
        return state.getValue(ORIENTATION).getDirection().getOpposite();
    }

    public static boolean isConnectableFace(BlockState state, Direction faceToNeighbor) {
        return faceToNeighbor == getPortDirection(state);
    }

    public static int[] getModelRotation(Orientation orientation) {
        return switch (orientation) {
            case UP_NORTH -> new int[] {0, 0};
            case UP_EAST -> new int[] {0, 90};
            case UP_SOUTH -> new int[] {0, 180};
            case UP_WEST -> new int[] {0, 270};
            case DOWN_NORTH -> new int[] {180, 180};
            case DOWN_EAST -> new int[] {180, 270};
            case DOWN_SOUTH -> new int[] {180, 0};
            case DOWN_WEST -> new int[] {180, 90};
            case NORTH_UP -> new int[] {270, 180};
            case EAST_UP -> new int[] {270, 270};
            case SOUTH_UP -> new int[] {270, 0};
            case WEST_UP -> new int[] {270, 90};
        };
    }

    private static AABB rotateBox(AABB box, int rotationX, int rotationY) {
        double[] min = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
        double[] max = {-Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE};
        for (double x : new double[] {box.minX, box.maxX}) {
            for (double y : new double[] {box.minY, box.maxY}) {
                for (double z : new double[] {box.minZ, box.maxZ}) {
                    double[] p = rotatePoint(x - 0.5, y - 0.5, z - 0.5, rotationX, rotationY);
                    for (int axis = 0; axis < 3; axis++) {
                        min[axis] = Math.min(min[axis], p[axis] + 0.5);
                        max[axis] = Math.max(max[axis], p[axis] + 0.5);
                    }
                }
            }
        }
        return new AABB(min[0], min[1], min[2], max[0], max[1], max[2]);
    }

    private static double[] rotatePoint(double x, double y, double z, int rotationX, int rotationY) {
        // 与 BlockModelRotation 一致：先绕 X，再绕 Y。
        switch (rotationX) {
            case 90 -> {
                double ny = z;
                double nz = -y;
                y = ny;
                z = nz;
            }
            case 180 -> {
                y = -y;
                z = -z;
            }
            case 270 -> {
                double ny = -z;
                double nz = y;
                y = ny;
                z = nz;
            }
            default -> {
            }
        }
        switch (rotationY) {
            case 90 -> {
                double nx = -z;
                double nz = x;
                x = nx;
                z = nz;
            }
            case 180 -> {
                x = -x;
                z = -z;
            }
            case 270 -> {
                double nx = z;
                double nz = -x;
                x = nx;
                z = nz;
            }
            default -> {
            }
        }
        return new double[] {x, y, z};
    }
}
