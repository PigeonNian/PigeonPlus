package dev.anvilcraft.pigeonplus.event;

import dev.anvilcraft.pigeonplus.block.BlenderBlock;
import dev.anvilcraft.pigeonplus.block.ElectricBlenderBlock;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.dubhe.anvilcraft.api.fluid.LargeCauldronFluidHandler;
import dev.dubhe.anvilcraft.block.entity.BurningHeaterBlockEntity;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.block.power.consumer.HeaterBlock;
import dev.dubhe.anvilcraft.block.workstation.BurningHeaterBlock;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.List;

/** 同一铁砧事件可分别触发发酵和重整，两者独立记录最近一次检查。 */
enum CauldronReaction {
    FERMENTATION,
    REFORMING;

    private WeakReference<Level> lastLevel = new WeakReference<>(null);
    private @Nullable BlockPos lastPos;
    private long lastTick;

    @Nullable LargeCauldronBlockEntity findReadyCauldron(Level level, BlockPos anvilPos) {
        if (level.isClientSide()) {
            return null;
        }
        for (BlockPos pos : BlockPos.betweenClosed(anvilPos.offset(-1, -1, -1), anvilPos.offset(1, -1, 1))) {
            BlockState state = level.getBlockState(pos);
            if (!state.is(ModBlocks.LARGE_CAULDRON)) {
                continue;
            }
            LargeCauldronBlockEntity main = LargeCauldronBlockEntity.getMain(level, pos, state);
            if (main != null && main.isMainPart()) {
                BlockPos mainPos = main.getBlockPos();
                // 只检查扫描顺序中的第一口锅，同一刻的重复事件也不能改用相邻的锅。
                return !isDuplicate(level, mainPos) && hasEquipment(level, mainPos) ? main : null;
            }
        }
        return null;
    }

    private boolean isDuplicate(Level level, BlockPos pos) {
        long tick = level.getGameTime();
        if (lastLevel.refersTo(level) && pos.equals(lastPos) && tick == lastTick) {
            return true;
        }
        if (!lastLevel.refersTo(level)) {
            lastLevel = new WeakReference<>(level);
        }
        lastPos = pos;
        lastTick = tick;
        return false;
    }

    private static Iterable<BlockPos> equipmentPositions(BlockPos mainPos) {
        BlockPos center = mainPos.below(2);
        return BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1));
    }

    private boolean hasEquipment(Level level, BlockPos mainPos) {
        boolean stirring = false;
        boolean heated = false;
        boolean catalyst = this == FERMENTATION;
        for (BlockPos pos : equipmentPositions(mainPos)) {
            BlockState state = level.getBlockState(pos);
            boolean electric = state.is(AddonBlocks.ELECTRIC_BLENDER.get());
            stirring |= (state.is(AddonBlocks.BLENDER.get()) || electric) && state.getValue(BlenderBlock.WORKING);
            heated |= (state.getBlock() instanceof HeaterBlock heater && heater.isActive(state))
                || isLitHeater(state) || (electric && state.getValue(ElectricBlenderBlock.HEATING));
            if (this == REFORMING) {
                catalyst |= state.is(ModBlocks.MAGNET_BLOCK.get());
            }
            if (stirring && heated && catalyst) {
                return true;
            }
        }
        return false;
    }

    private static boolean isLitHeater(BlockState state) {
        return state.is(ModBlocks.BURNING_HEATER) && state.getValue(BurningHeaterBlock.LEVEL) == 2;
    }

    static void consumeFuel(Level level, BlockPos mainPos) {
        for (BlockPos pos : equipmentPositions(mainPos)) {
            if (isLitHeater(level.getBlockState(pos)) && level.getBlockEntity(pos) instanceof BurningHeaterBlockEntity heater) {
                heater.consumeBurnTime(BrewingBlender.FUEL_COST_TICKS);
                return;
            }
        }
    }

    private boolean matches(FluidStack stored, FluidStack input) {
        return this == FERMENTATION ? stored.is(input.getFluid()) : FluidResource.of(stored).matches(input);
    }

    boolean process(LargeCauldronFluidHandler fluids, List<FluidStack> inputs, FluidStack output) {
        List<FluidStack> current = fluids.copyFluids();
        int high = Integer.MAX_VALUE / output.getAmount();
        for (FluidStack input : inputs) {
            int available = 0;
            for (FluidStack stored : current) {
                if (!stored.isEmpty() && matches(stored, input)) {
                    available += stored.getAmount();
                }
            }
            high = Math.min(high, available / input.getAmount());
        }
        // 满锅可能只有耗尽某一层才能容纳新产物，先尝试最大批次。
        if (high > 0 && transfer(fluids, inputs, output, high, true)) {
            return true;
        }
        int low = 0;
        while (low < high) {
            int middle = low + (high - low + 1) / 2;
            if (transfer(fluids, inputs, output, middle, false)) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low > 0 && transfer(fluids, inputs, output, low, true);
    }

    private boolean transfer(
        LargeCauldronFluidHandler fluids, List<FluidStack> inputs, FluidStack output, int batches, boolean commit
    ) {
        try (Transaction transaction = Transaction.openRoot()) {
            for (FluidStack input : inputs) {
                int needed = input.getAmount() * batches;
                // 抽空一层后其余层会前移，使用快照按流体及组件提取。
                for (FluidStack stored : fluids.copyFluids()) {
                    if (!stored.isEmpty() && matches(stored, input)) {
                        needed -= fluids.extract(FluidResource.of(stored), needed, transaction);
                        if (needed == 0) {
                            break;
                        }
                    }
                }
                if (needed > 0) {
                    return false;
                }
            }
            int amount = output.getAmount() * batches;
            if (fluids.insert(FluidResource.of(output), amount, transaction) != amount) {
                return false;
            }
            if (commit) {
                transaction.commit();
            }
            return true;
        }
    }
}
