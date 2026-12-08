package dev.anvilcraft.pigeonplus.block.entity;

import dev.anvilcraft.pigeonplus.block.AirIntakeBlock;
import dev.anvilcraft.pigeonplus.util.AirIntakeFluidHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class AirIntakeBlockEntity extends BlockEntity {
    private final AirIntakeFluidHandler fluidHandler = new AirIntakeFluidHandler(this);

    public AirIntakeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public AirIntakeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIR_INTAKE.get(), pos, state);
    }

    public AirIntakeFluidHandler getFluidHandler() {
        return this.fluidHandler;
    }

    public Direction intakeDirection() {
        return AirIntakeBlock.getIntakeDirection(this.getBlockState());
    }

    public Direction portDirection() {
        return AirIntakeBlock.getPortDirection(this.getBlockState());
    }

    public boolean isWorking() {
        return this.fluidHandler.canIntake();
    }
}
