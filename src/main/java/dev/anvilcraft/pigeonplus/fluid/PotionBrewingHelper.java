package dev.anvilcraft.pigeonplus.fluid;

import dev.dubhe.anvilcraft.api.fluid.LargeCauldronFluidHandler;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

public final class PotionBrewingHelper {
    private PotionBrewingHelper() {
    }

    // 原版酿造链条从水开始，而水里没有 POTION_CONTENTS，所以要把普通水视作「水药水」才能复用配方。
    public static PotionContents resolveContents(FluidStack stored) {
        if (stored.getFluid() instanceof PotionFluid) {
            return PotionFluidUtil.getContents(stored);
        }
        if (stored.is(Fluids.WATER)) {
            return new PotionContents(Potions.WATER);
        }
        return null;
    }

    // 只降低虚弱产物的优先级，保留发酵蜘蛛眼将夜视转为隐身等配方的原有顺序。
    public static @Nullable Selection select(PotionBrewing brewing, PotionContents contents, IItemHandler input) {
        ItemStack potionItem = new ItemStack(Items.POTION);
        potionItem.set(DataComponents.POTION_CONTENTS, contents);
        int chosenSlot = -1;
        int chosenTier = Integer.MAX_VALUE;
        PotionContents chosenResult = null;
        for (int slot = 0; slot < input.getSlots(); slot++) {
            ItemStack ingredient = input.getStackInSlot(slot);
            if (ingredient.isEmpty()) {
                continue;
            }
            // hasMix 和 mix 的药水、材料参数顺序相反。
            if (!brewing.hasMix(potionItem, ingredient)) {
                continue;
            }
            ItemStack brewed = brewing.mix(ingredient, potionItem);
            if (!brewed.is(potionItem.getItem())) {
                // 容器配方（火药、龙息）只改变瓶子形态，流体层表示不了，跳过以免白白消耗材料。
                continue;
            }
            PotionContents result = brewed.get(DataComponents.POTION_CONTENTS);
            if (result == null || result.potion().isEmpty()) {
                continue;
            }
            // 药水已经到达这条配方链的终点时，继续消耗材料不会改变效果。
            if (contents.potion().isPresent() && result.potion().get().is(contents.potion().get())) {
                continue;
            }
            int tier = brewTier(ingredient, result.potion().get());
            if (tier < 0 || tier >= chosenTier) {
                continue;
            }
            chosenTier = tier;
            chosenSlot = slot;
            chosenResult = result;
        }
        if (chosenResult == null) {
            return null;
        }
        // 金胡萝卜等材料在水中还没有有效配方，也要为它们保留发酵蜘蛛眼。
        if (chosenResult.is(Potions.WEAKNESS) && findSourceSlot(input,
            stack -> !stack.is(Items.FERMENTED_SPIDER_EYE) && brewing.isIngredient(stack), 1) >= 0) {
            return null;
        }
        return new Selection(chosenSlot, chosenResult);
    }

    private static int brewTier(ItemStack ingredient, Holder<Potion> result) {
        if (result.is(Potions.MUNDANE) || result.is(Potions.THICK)) {
            return -1;
        }
        if (result.is(Potions.WEAKNESS)) {
            return 3;
        }
        if (ingredient.is(Items.NETHER_WART)) {
            return 0;
        }
        return PotionVariants.isEnhanced(result) ? 2 : 1;
    }

    public record Selection(int slot, PotionContents result) {
    }

    // 固液反应：可浸泡的物品 + 1B 药水 -> 同数量的、带该效果的物品。
    // 数量不变，只是被注入效果。具体有哪些可浸泡物品见 PotionSoakingRecipes。
    // 产出走物品输出槽，所以流体侧只需给「消耗哪个罐多少」。
    public static boolean tryMakeSoaked(
        LargeCauldronFluidHandler fluids,
        IItemHandler input,
        IItemHandler output
    ) {
        return tryMakeSoaked(fluids.copyFluids(), input, output,
            (stack, action) -> fluids.drainStoredFluid(stack, action));
    }

    // 鱼缸只有一个储罐。
    public static boolean tryMakeSoaked(IFluidHandler fluids, IItemHandler input, IItemHandler output) {
        return tryMakeSoaked(List.of(fluids.getFluidInTank(0)), input, output,
            (stack, action) -> fluids.drain(stack.getAmount(), action));
    }

    private static boolean tryMakeSoaked(
        List<FluidStack> available,
        IItemHandler input,
        IItemHandler output,
        Drainer drainer
    ) {
        // 效果注入：任意药水都行，物品本身换成带该效果的同类物品。
        for (PotionSoakingRecipes.Soakable soakable : PotionSoakingRecipes.all()) {
            int need = soakable.count();
            int slot = findSourceSlot(input, soakable::matches, need);
            if (slot < 0) {
                continue;
            }
            for (FluidStack stored : available) {
                if (stored.getAmount() < PotionSoakingRecipes.FLUID_COST) {
                    continue;
                }
                // 只认药水流体：普通水不算「药水」，否则一池水会不断变成药片。
                PotionContents contents = PotionFluidUtil.getContents(stored);
                if (contents == null) {
                    continue;
                }
                ItemStack soaked = soakable.soakedWith(contents);
                // 先模拟产出槽放不放得下，放不下就整单不做，避免药水与材料被吞。
                if (!ItemHandlerHelper.insertItemStacked(output, soaked, true).isEmpty()) {
                    continue;
                }
                ItemHandlerHelper.insertItemStacked(output, soaked, false);
                drainer.drain(
                    stored.copyWithAmount(PotionSoakingRecipes.FLUID_COST),
                    IFluidHandler.FluidAction.EXECUTE
                );
                input.extractItem(slot, need, false);
                return true;
            }
        }
        // 转化：只认指定效果的药水，物品换成另一种东西（与其它模组联动）。
        for (PotionSoakingRecipes.Transformation transformation : PotionSoakingRecipes.transformations()) {
            int need = transformation.count();
            int slot = findSourceSlot(input, transformation::matches, need);
            if (slot < 0) {
                continue;
            }
            for (FluidStack stored : available) {
                if (stored.getAmount() < PotionSoakingRecipes.FLUID_COST) {
                    continue;
                }
                PotionContents contents = PotionFluidUtil.getContents(stored);
                if (contents == null || !transformation.acceptsPotion(contents)) {
                    continue;
                }
                ItemStack result = transformation.outputStack();
                if (!ItemHandlerHelper.insertItemStacked(output, result, true).isEmpty()) {
                    continue;
                }
                ItemHandlerHelper.insertItemStacked(output, result, false);
                drainer.drain(
                    stored.copyWithAmount(PotionSoakingRecipes.FLUID_COST),
                    IFluidHandler.FluidAction.EXECUTE
                );
                input.extractItem(slot, need, false);
                return true;
            }
        }
        return false;
    }

    // 凑不够一次消耗量就不反应，否则会拿走几个却仍产出整份。
    private static int findSourceSlot(IItemHandler input, Predicate<ItemStack> matches, int need) {
        for (int slot = 0; slot < input.getSlots(); slot++) {
            ItemStack stack = input.getStackInSlot(slot);
            if (stack.getCount() >= need && matches.test(stack)) {
                return slot;
            }
        }
        return -1;
    }

    @FunctionalInterface
    private interface Drainer {
        void drain(FluidStack stack, IFluidHandler.FluidAction action);
    }
}
