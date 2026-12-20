package dev.anvilcraft.pigeonplus.block;

import com.mojang.serialization.MapCodec;
import dev.anvilcraft.pigeonplus.block.entity.RocketTankBlockEntity;
import dev.dubhe.anvilcraft.block.multipart.SimpleMultiPartBlock;
import dev.dubhe.anvilcraft.block.state.Cube3x3PartHalf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import org.jspecify.annotations.Nullable;

/** 可堆叠的 3×3×3 火箭储箱，底层中心部件保存单一流体。 */
public final class RocketTankBlock extends SimpleMultiPartBlock<Cube3x3PartHalf> implements net.minecraft.world.level.block.EntityBlock {
    public static final MapCodec<RocketTankBlock> CODEC = simpleCodec(RocketTankBlock::new);
    public static final EnumProperty<Cube3x3PartHalf> PART = EnumProperty.create("part", Cube3x3PartHalf.class);

    public RocketTankBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(PART, Cube3x3PartHalf.BOTTOM_CENTER));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    public Property<Cube3x3PartHalf> getPart() {
        return PART;
    }

    @Override
    public Cube3x3PartHalf[] getParts() {
        return Cube3x3PartHalf.values();
    }

    @Override
    public BlockState getModelHolderState(BlockState original) {
        return original.setValue(PART, Cube3x3PartHalf.MID_CENTER);
    }

    @Override
    public InteractionResult use(
        BlockState state, net.minecraft.world.level.Level level, BlockPos pos, Player player,
        InteractionHand hand, BlockHitResult hit
    ) {
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            RocketTankBlockEntity tank = RocketTankBlockEntity.getMain(server, pos);
            if (tank != null) {
                if (tank.tank().getFluid().isEmpty()) {
                    player.displayClientMessage(Component.translatable(
                        "message.anvilcraft_pigeon_plus.rocket_tank.empty", RocketTankBlockEntity.CAPACITY), true);
                } else {
                    player.displayClientMessage(Component.translatable(
                        "message.anvilcraft_pigeon_plus.rocket_tank.contents",
                        tank.tank().getFluid().getHoverName(), tank.tank().getFluidAmount(), RocketTankBlockEntity.CAPACITY), true);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RocketTankBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
        net.minecraft.world.level.Level level, BlockState state, BlockEntityType<T> type
    ) {
        return null;
    }
}
