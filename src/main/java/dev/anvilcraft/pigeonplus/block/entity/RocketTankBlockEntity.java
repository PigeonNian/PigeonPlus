package dev.anvilcraft.pigeonplus.block.entity;

import dev.anvilcraft.pigeonplus.block.RocketTankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import org.jspecify.annotations.Nullable;

/** 火箭通用储箱的方块实体，所有多方块部件都把管网访问转到中心部件。 */
public final class RocketTankBlockEntity extends BlockEntity {
    public static final int CAPACITY = 32_000;

    private final FluidStacksResourceHandler tank = new FluidStacksResourceHandler(1, CAPACITY) {
        @Override
        protected void onContentsChanged(int index, FluidStack previousContents) {
            RocketTankBlockEntity.this.onTankChanged();
        }
    };

    public RocketTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ROCKET_TANK.get(), pos, state);
    }

    public FluidStacksResourceHandler tank() {
        return this.tank;
    }

    public FluidStack fluidStack() {
        FluidResource resource = this.tank.getResource(0);
        int amount = this.tank.getAmountAsInt(0);
        return resource.isEmpty() || amount <= 0 ? FluidStack.EMPTY : resource.toStack(amount);
    }

    public static @Nullable RocketTankBlockEntity getMain(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof RocketTankBlock block)) {
            return null;
        }
        // 模型位于中层，流体由多方块的底层主部件保存。
        BlockPos mainPos = block.getMainPartPos(pos, state);
        if (level.getBlockEntity(mainPos) instanceof RocketTankBlockEntity main && block.isMainPart(main.getBlockState())) {
            return main;
        }
        return null;
    }

    public static @Nullable ResourceHandler<FluidResource> getFluidHandler(
        RocketTankBlockEntity entity,
        @Nullable Direction side
    ) {
        RocketTankBlockEntity main = entity.level == null ? null : getMain(entity.level, entity.worldPosition);
        return main == null ? null : main.tank;
    }

    public void setFluid(FluidStack stack) {
        if (stack.isEmpty()) {
            this.tank.set(0, FluidResource.EMPTY, 0);
        } else {
            this.tank.set(0, FluidResource.of(stack), Math.min(stack.getAmount(), CAPACITY));
        }
        this.onTankChanged();
    }

    private void onTankChanged() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.tank.serialize(output.child("Tank"));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.tank.deserialize(input.childOrEmpty("Tank"));
    }
}
