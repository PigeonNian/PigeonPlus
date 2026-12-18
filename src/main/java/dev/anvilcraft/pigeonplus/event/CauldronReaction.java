package dev.anvilcraft.pigeonplus.event;

import dev.anvilcraft.pigeonplus.block.BlenderBlock;
import dev.anvilcraft.pigeonplus.block.ElectricBlenderBlock;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.dubhe.anvilcraft.api.fluid.LargeCauldronFluidHandler;
import dev.dubhe.anvilcraft.block.BurningHeaterBlock;
import dev.dubhe.anvilcraft.block.HeaterBlock;
import dev.dubhe.anvilcraft.block.entity.BurningHeaterBlockEntity;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import dev.dubhe.anvilcraft.recipe.anvil.wrap.SuperHeatingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jspecify.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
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
            heated |= (state.is(ModBlocks.HEATER) && !state.getValue(HeaterBlock.OVERLOAD))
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
                heater.consumeBurnTime(SuperHeatingRecipe.ConsumeFuel.FUEL_COST_TICKS);
                return;
            }
        }
    }

    private boolean matches(FluidStack stored, FluidStack input) {
        return this == FERMENTATION ? stored.is(input.getFluid()) : FluidStack.isSameFluidSameComponents(stored, input);
    }

    boolean process(LargeCauldronFluidHandler fluids, List<FluidStack> inputs, FluidStack output) {
        List<FluidStack> current = fluids.copyFluids();
        int high = this == REFORMING ? Integer.MAX_VALUE / Math.max(1, output.getAmount()) : Integer.MAX_VALUE;
        for (FluidStack input : inputs) {
            int available = 0;
            for (FluidStack stored : current) {
                if (!stored.isEmpty() && matches(stored, input)) {
                    available += stored.getAmount();
                }
            }
            high = Math.min(high, available / input.getAmount());
        }
        int low = 0;
        while (low < high) {
            int middle = low + (high - low + 1) / 2;
            List<FluidStack> remaining = consume(current, inputs, middle);
            if (remaining != null && canFit(remaining, output, middle)) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        if (low == 0) {
            return false;
        }
        // 试装会修改模拟容器里的流体，实际扣料必须使用独立的副本。
        List<FluidStack> remaining = consume(current, inputs, low);
        if (remaining == null) {
            return false;
        }
        fluids.setFluids(remaining);
        fluids.fill(output.copyWithAmount(output.getAmount() * low), IFluidHandler.FluidAction.EXECUTE);
        return true;
    }

    private static boolean canFit(List<FluidStack> remaining, FluidStack output, int batches) {
        LargeCauldronFluidHandler simulated = new LargeCauldronFluidHandler(() -> {});
        simulated.setFluids(remaining);
        int amount = output.getAmount() * batches;
        return simulated.fill(output.copyWithAmount(amount), IFluidHandler.FluidAction.EXECUTE) == amount;
    }

    private @Nullable List<FluidStack> consume(List<FluidStack> current, List<FluidStack> inputs, int batches) {
        List<FluidStack> remaining = new ArrayList<>(current.size());
        for (FluidStack stored : current) {
            if (!stored.isEmpty()) {
                remaining.add(stored.copy());
            }
        }
        // 按配方顺序扣料，重复出现的输入只能使用前一项扣除后的余额。
        for (FluidStack input : inputs) {
            int needed = input.getAmount() * batches;
            for (FluidStack stored : remaining) {
                if (needed <= 0) {
                    break;
                }
                if (!stored.isEmpty() && matches(stored, input)) {
                    int taken = Math.min(stored.getAmount(), needed);
                    stored.shrink(taken);
                    needed -= taken;
                }
            }
            if (needed > 0) {
                return null;
            }
        }
        remaining.removeIf(FluidStack::isEmpty);
        return remaining;
    }
}
