package dev.anvilcraft.pigeonplus.block.entity;

import dev.anvilcraft.pigeonplus.block.RocketTankBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jspecify.annotations.Nullable;

/** 火箭通用储箱的方块实体，所有多方块部件都把管网访问转到中心部件。 */
public final class RocketTankBlockEntity extends BlockEntity {
    public static final int CAPACITY = 32_000;

    private final FluidTank tank = new FluidTank(CAPACITY) {
        @Override
        protected void onContentsChanged() {
            RocketTankBlockEntity.this.onTankChanged();
        }
    };

    public RocketTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ROCKET_TANK.get(), pos, state);
    }

    public FluidTank tank() {
        return this.tank;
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

    public static @Nullable IFluidHandler getFluidHandler(RocketTankBlockEntity entity, @Nullable Direction side) {
        RocketTankBlockEntity main = entity.level == null ? null : getMain(entity.level, entity.worldPosition);
        return main == null ? null : main.tank;
    }

    public void setFluid(FluidStack stack) {
        this.tank.setFluid(stack.copy());
        this.onTankChanged();
    }

    private void onTankChanged() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        CompoundTag tankTag = new CompoundTag();
        this.tank.writeToNBT(registries, tankTag);
        tag.put("Tank", tankTag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Tank")) {
            this.tank.readFromNBT(registries, tag.getCompound("Tank"));
        }
    }
}
