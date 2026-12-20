package dev.anvilcraft.pigeonplus.mixin;

import dev.anvilcraft.pigeonplus.init.AddonRecipeTypes;
import dev.anvilcraft.pigeonplus.recipe.GasLiquefactionRecipe;
import dev.anvilcraft.pigeonplus.util.GasLiquefactionTracker;
import dev.dubhe.anvilcraft.block.entity.LargeFluidTankBlockEntity;
import dev.dubhe.anvilcraft.recipe.sync.RecipesRecord;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Mixin(LargeFluidTankBlockEntity.class)
public abstract class LargeFluidTankBlockEntityMixin {
    @Unique
    private static final int PIGEONPLUS_GAS_INPUT_PER_TICK = 2000;

    @Unique
    private final GasLiquefactionTracker pigeonplus$liquefaction = new GasLiquefactionTracker();

    @Inject(method = "tick", at = @At("HEAD"))
    private void pigeonplus$liquefyGasInTank(CallbackInfo ci) {
        LargeFluidTankBlockEntity thiz = (LargeFluidTankBlockEntity) (Object) this;
        Level level = thiz.getLevel();
        if (level == null || level.isClientSide()) {
            return;
        }
        if (!thiz.isMainPart()) {
            return;
        }
        ResourceHandler<FluidResource> handler = thiz.getFluidHandler();

        List<GasLiquefactionRecipe> recipes = pigeonplus$findRecipes(level, handler);
        if (recipes.isEmpty()) {
            pigeonplus$liquefaction.clear();
            return;
        }
        Fluid gas = recipes.getFirst().input().getFluid();
        long totalCapacity = 0;
        long totalAmount = 0;
        long gasAmount = 0;
        for (int i = 0; i < handler.size(); i++) {
            FluidResource stored = handler.getResource(i);
            totalCapacity += handler.getCapacityAsLong(i, stored);
            long amount = handler.getAmountAsLong(i);
            totalAmount += amount;
            if (stored.getFluid() == gas) {
                gasAmount += amount;
            }
        }
        if (totalCapacity <= 0 || gasAmount <= 0 || totalAmount < totalCapacity) {
            pigeonplus$liquefaction.clear();
            return;
        }
        int inputAmount = (int) Math.min(PIGEONPLUS_GAS_INPUT_PER_TICK, gasAmount);
        pigeonplus$liquefaction.liquefy(handler, recipes, inputAmount);
    }

    @Unique
    private static List<GasLiquefactionRecipe> pigeonplus$findRecipes(Level level, ResourceHandler<FluidResource> handler) {
        Collection<RecipeHolder<GasLiquefactionRecipe>> candidates = RecipesRecord.getRecipes(level)
            .byType(AddonRecipeTypes.GAS_LIQUEFACTION_TYPE.get());
        List<GasLiquefactionRecipe> recipes = new ArrayList<>();
        for (int i = 0; i < handler.size(); i++) {
            FluidResource stack = handler.getResource(i);
            if (stack.isEmpty()) {
                continue;
            }
            for (var holder : candidates) {
                if (holder.value().input().getFluid() == stack.getFluid()) {
                    recipes.add(holder.value());
                }
            }
            if (!recipes.isEmpty()) {
                return recipes;
            }
        }
        return List.of();
    }
}
