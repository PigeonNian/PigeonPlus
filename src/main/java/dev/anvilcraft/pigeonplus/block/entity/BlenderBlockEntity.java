package dev.anvilcraft.pigeonplus.block.entity;

import dev.anvilcraft.pigeonplus.block.BlenderBlock;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.anvilcraft.pigeonplus.util.FluidTransactions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

public class BlenderBlockEntity extends BlockEntity {
    private static final int AIR_CAPACITY = 1000;
    private static final int AIR_CONSUME_PER_TICK = 20;

    private final FluidStacksResourceHandler compressedAirTank = new FluidStacksResourceHandler(1, AIR_CAPACITY) {
        @Override
        public boolean isValid(int index, FluidResource resource) {
            return resource.getFluid() == AddonFluids.COMPRESSED_AIR.get();
        }

        @Override
        protected void onContentsChanged(int index, FluidStack stack) {
            BlenderBlockEntity.this.onAirChanged();
        }
    };
    private final ResourceHandler<FluidResource> inputHandler = new DelegatingResourceHandler<>(this.compressedAirTank) {
        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }
    };

    public BlenderBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public BlenderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BLENDER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BlenderBlockEntity blockEntity) {
        if (blockEntity.hasHead() && blockEntity.compressedAirTank.getAmountAsLong(0) > 0) {
            blockEntity.setWorking(true);
            FluidResource air = blockEntity.compressedAirTank.getResource(0);
            FluidTransactions.extract(blockEntity.compressedAirTank, 0, air, AIR_CONSUME_PER_TICK);
        } else {
            blockEntity.setWorking(false);
        }
    }

    public boolean hasHead() {
        BlockState state = this.getBlockState();
        return state.hasProperty(BlenderBlock.HEAD) && state.getValue(BlenderBlock.HEAD) != BlenderBlock.BlenderHead.NONE;
    }

    @Nullable
    public ResourceHandler<FluidResource> getFluidHandler(@Nullable Direction side) {
        if (side == null || side == this.getBlockState().getValue(BlenderBlock.FACING).getOpposite()) {
            return this.inputHandler;
        }
        return null;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        this.compressedAirTank.serialize(output.child("CompressedAir"));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.compressedAirTank.deserialize(input.childOrEmpty("CompressedAir"));
    }

    private void onAirChanged() {
        this.setChanged();
        this.setWorking(this.hasHead() && this.compressedAirTank.getAmountAsLong(0) > 0);
    }

    private void setWorking(boolean working) {
        if (this.level == null || this.level.isClientSide()) {
            return;
        }

        BlockState state = this.getBlockState();
        if (state.hasProperty(BlenderBlock.WORKING) && state.getValue(BlenderBlock.WORKING) != working) {
            this.level.setBlock(this.worldPosition, state.setValue(BlenderBlock.WORKING, working), Block.UPDATE_CLIENTS);
        }
    }
}
