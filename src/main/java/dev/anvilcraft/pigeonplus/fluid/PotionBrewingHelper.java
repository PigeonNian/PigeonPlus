package dev.anvilcraft.pigeonplus.fluid;

import dev.anvilcraft.pigeonplus.init.AddonFluids;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.RecipePropertySet;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

public final class PotionBrewingHelper {
    private PotionBrewingHelper() {
    }

    // 原版酿造链条从水开始，而水里没有 POTION_CONTENTS，所以要把普通水视作「水药水」才能复用配方。
    public static @Nullable PotionContents resolveContents(FluidStack stored) {
        if (stored.getFluid() instanceof PotionFluid) {
            return PotionFluidUtil.getContents(stored);
        }
        if (stored.is(Fluids.WATER)) {
            return new PotionContents(Potions.WATER);
        }
        return null;
    }

    // 只降低虚弱产物的优先级，保留发酵蜘蛛眼将夜视转为隐身等配方的原有顺序。
    public static @Nullable Selection select(
        ServerLevel level, PotionContents contents, ResourceHandler<ItemResource> input
    ) {
        ItemStack potionItem = new ItemStack(Items.POTION);
        potionItem.set(DataComponents.POTION_CONTENTS, contents);
        int chosenSlot = -1;
        int chosenTier = Integer.MAX_VALUE;
        PotionContents chosenResult = null;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack ingredient = input.getResource(slot).toStack(input.getAmountAsInt(slot));
            if (ingredient.isEmpty()) {
                continue;
            }
            BrewingInput brewing = new BrewingInput(potionItem, ingredient);
            var recipe = level.getServer().getRecipeManager().getRecipeFor(RecipeType.BREWING, brewing, level);
            if (recipe.isEmpty()) {
                continue;
            }
            ItemStack brewed = recipe.get().value().assemble(brewing);
            if (!brewed.is(potionItem.getItem())) {
                // 容器配方（火药、龙息）只改变瓶子形态，流体层表示不了，跳过以免白白消耗材料。
                continue;
            }
            PotionContents result = brewed.get(DataComponents.POTION_CONTENTS);
            if (result == null || result.potion().isEmpty()) {
                continue;
            }
            // 结果与当前药水相同时说明该配方对本药水无效（药水已到该链条能到达的状态）。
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
        // 金胡萝卜等材料要等基底制好才能参与反应，不能只检查当前液体匹配的配方。
        if (chosenResult.is(Potions.WEAKNESS)) {
            var reagents = level.getServer().getRecipeManager().propertySet(RecipePropertySet.BREWING_REAGENTS);
            for (int slot = 0; slot < input.size(); slot++) {
                var item = input.getResource(slot);
                if (!item.is(Items.FERMENTED_SPIDER_EYE) && reagents.test(item)) {
                    return null;
                }
            }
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

    public static boolean brew(
        ResourceHandler<FluidResource> fluids,
        ResourceHandler<ItemResource> input,
        FluidStack stored,
        Selection selection,
        int amount
    ) {
        FluidStack product = PotionFluidUtil.withContents(new FluidStack(AddonFluids.POTION.get(), amount), selection.result());
        int slot = selection.slot();
        try (Transaction transaction = Transaction.openRoot()) {
            if (fluids.extract(FluidResource.of(stored), amount, transaction) != amount
                || fluids.insert(FluidResource.of(product), amount, transaction) != amount
                || input.extract(slot, input.getResource(slot), 1, transaction) != 1) {
                return false;
            }
            transaction.commit();
            return true;
        }
    }

    public static boolean tryMakeSoaked(
        ResourceHandler<FluidResource> fluids,
        ResourceHandler<ItemResource> input,
        ResourceHandler<ItemResource> output
    ) {
        List<FluidStack> available = PotionFluidUtil.allPotions(fluids);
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
                if (soak(fluids, stored, input, slot, need, output, soakable.soakedWith(contents))) {
                    return true;
                }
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
                if (soak(fluids, stored, input, slot, need, output, transformation.outputStack())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean soak(
        ResourceHandler<FluidResource> fluids,
        FluidStack stored,
        ResourceHandler<ItemResource> input,
        int slot,
        int need,
        ResourceHandler<ItemResource> output,
        ItemStack result
    ) {
        int cost = PotionSoakingRecipes.FLUID_COST;
        try (Transaction transaction = Transaction.openRoot()) {
            if (output.insert(ItemResource.of(result), result.getCount(), transaction) != result.getCount()
                || input.extract(slot, input.getResource(slot), need, transaction) != need
                || fluids.extract(FluidResource.of(stored), cost, transaction) != cost) {
                return false;
            }
            transaction.commit();
            return true;
        }
    }

    // 凑不够一次消耗量就不反应，否则会拿走几个却仍产出整份。
    private static int findSourceSlot(ResourceHandler<ItemResource> input, Predicate<ItemStack> matches, int need) {
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getResource(slot).toStack(input.getAmountAsInt(slot));
            if (stack.getCount() >= need && matches.test(stack)) {
                return slot;
            }
        }
        return -1;
    }
}
