package dev.anvilcraft.pigeonplus.mixin;

import dev.anvilcraft.pigeonplus.init.AddonRecipeTypes;
import dev.anvilcraft.pigeonplus.recipe.GasLiquefactionRecipe;
import dev.anvilcraft.pigeonplus.util.GasLiquefactionTracker;
import dev.dubhe.anvilcraft.block.LargeFluidTankBlock;
import dev.dubhe.anvilcraft.block.entity.LargeFluidTankBlockEntity;
import dev.dubhe.anvilcraft.block.state.Cube3x3PartHalf;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

@Mixin(LargeFluidTankBlockEntity.class)
public abstract class LargeFluidTankBlockEntityMixin {
    @Unique
    private static final int PIGEONPLUS_GAS_INPUT_PER_TICK = 2000;

    @Inject(method = "tick", at = @At("HEAD"))
    private void pigeonplus$liquefyGasInTank(CallbackInfo ci) {
        LargeFluidTankBlockEntity thiz = (LargeFluidTankBlockEntity) (Object) this;
        Level level = thiz.getLevel();
        if (level == null || level.isClientSide()) {
            return;
        }
        if (!thiz.getBlockState().getValue(LargeFluidTankBlock.HALF).equals(Cube3x3PartHalf.MID_CENTER)) {
            return;
        }
        IFluidHandler handler = thiz.getFluidHandler();
        BlockPos pos = thiz.getBlockPos();

        List<GasLiquefactionRecipe> recipes = pigeonplus$findRecipes(level, handler);
        if (recipes.isEmpty()) {
            return;
        }
        Fluid gas = recipes.getFirst().input().getFluid();
        int totalCapacity = 0;
        int totalAmount = 0;
        int gasAmount = 0;
        for (int i = 0; i < handler.getTanks(); i++) {
            totalCapacity += handler.getTankCapacity(i);
            FluidStack stored = handler.getFluidInTank(i);
            int amount = stored.getAmount();
            totalAmount += amount;
            if (stored.getFluid().isSame(gas)) {
                gasAmount += amount;
            }
        }
        if (totalCapacity <= 0 || gasAmount <= 0 || totalAmount < totalCapacity) {
            GasLiquefactionTracker.clear(level, pos, gas);
            return;
        }
        int inputAmount = Math.min(PIGEONPLUS_GAS_INPUT_PER_TICK, gasAmount);
        FluidStack drained = handler.drain(new FluidStack(gas, inputAmount), IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty()) {
            return;
        }
        for (GasLiquefactionRecipe recipe : recipes) {
            int liquidAmount = GasLiquefactionTracker.addGasInput(
                level,
                pos,
                gas,
                recipe.output().getFluid(),
                drained.getAmount(),
                recipe.ratio()
            );
            if (liquidAmount > 0) {
                pigeonplus$replaceGasWithLiquid(handler, recipe, liquidAmount);
            }
        }
    }

    @Unique
    private static List<GasLiquefactionRecipe> pigeonplus$findRecipes(Level level, IFluidHandler handler) {
        var server = level.getServer();
        if (server == null) {
            return List.of();
        }
        List<RecipeHolder<GasLiquefactionRecipe>> candidates = null;
        List<GasLiquefactionRecipe> recipes = new ArrayList<>();
        for (int i = 0; i < handler.getTanks(); i++) {
            FluidStack stack = handler.getFluidInTank(i);
            if (stack.isEmpty()) {
                continue;
            }
            // 仅在本次扫描内复用配方列表，数据包重载后重新读取。
            if (candidates == null) {
                candidates = server.getRecipeManager().getAllRecipesFor(AddonRecipeTypes.GAS_LIQUEFACTION_TYPE.get());
            }
            for (var holder : candidates) {
                if (holder.value().input().getFluid().isSame(stack.getFluid())) {
                    recipes.add(holder.value());
                }
            }
            if (!recipes.isEmpty()) {
                return recipes;
            }
        }
        return List.of();
    }

    @Unique
    private static void pigeonplus$replaceGasWithLiquid(
        IFluidHandler handler,
        GasLiquefactionRecipe recipe,
        int liquidAmount
    ) {
        if (liquidAmount <= 0) {
            return;
        }
        FluidStack outputTemplate = recipe.output();
        FluidStack drainedGas = handler.drain(
            new FluidStack(recipe.input().getFluid(), liquidAmount),
            IFluidHandler.FluidAction.EXECUTE
        );
        int actualAmount = drainedGas.getAmount();
        if (actualAmount <= 0) {
            return;
        }
        int filled = handler.fill(outputTemplate.copyWithAmount(actualAmount), IFluidHandler.FluidAction.EXECUTE);
        if (filled < actualAmount) {
            handler.fill(drainedGas.copyWithAmount(actualAmount - filled), IFluidHandler.FluidAction.EXECUTE);
        }
    }
}