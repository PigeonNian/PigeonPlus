package dev.anvilcraft.pigeonplus.integration.jei.recipe;

import dev.anvilcraft.pigeonplus.fluid.PotionFluidUtil;
import dev.anvilcraft.pigeonplus.fluid.PotionSoakingRecipes;
import dev.anvilcraft.pigeonplus.fluid.PotionVariants;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.dubhe.anvilcraft.integration.jei.util.JeiRecipeUtil;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.BrewingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class PotionBrewingJeiRecipes {
    private PotionBrewingJeiRecipes() {
    }

    /**
     * @param amount 展示用的流体容量，小锅传 1000、大锅传 8000
     */
    public static List<PotionBrewingJeiRecipe> build(int amount) {
        Map<Item, ReagentGroup> groups = new LinkedHashMap<>();
        forEachMix((reagent, input, result) -> {
            ReagentGroup group = groups.computeIfAbsent(reagent.getItem(), key -> new ReagentGroup(reagent));
            group.inputs.add(inputFluidOf(new PotionContents(input), amount));
            group.outputs.add(toFluid(result, amount));
            group.results.add(result.potion().orElseThrow());
        });

        List<PotionBrewingJeiRecipe> recipes = new ArrayList<>();
        List<PotionBrewingJeiRecipe> conversions = new ArrayList<>();
        List<PotionBrewingJeiRecipe> enhancements = new ArrayList<>();
        for (ReagentGroup group : groups.values()) {
            // 多种输入得到同一产物时，JEI 无法按索引联动轮播，必须逐条展示。
            if (hasDuplicateResults(group.results)) {
                for (int i = 0; i < group.inputs.size(); i++) {
                    conversions.add(new PotionBrewingJeiRecipe(
                        group.reagent, List.of(group.inputs.get(i)), List.of(group.outputs.get(i))
                    ));
                }
                continue;
            }
            var recipe = new PotionBrewingJeiRecipe(group.reagent, group.inputs, group.outputs);
            if (isEnhancementReagent(group.results, group.inputs)) {
                enhancements.add(recipe);
            } else {
                recipes.add(recipe);
            }
        }
        recipes.addAll(conversions);
        recipes.addAll(enhancements);
        return recipes;
    }

    private static final class ReagentGroup {
        private final ItemStack reagent;
        private final List<FluidStack> inputs = new ArrayList<>();
        private final List<FluidStack> outputs = new ArrayList<>();
        private final List<Holder<Potion>> results = new ArrayList<>();

        private ReagentGroup(ItemStack reagent) {
            this.reagent = reagent;
        }
    }

    @FunctionalInterface
    private interface MixConsumer {
        void accept(ItemStack reagent, Holder<Potion> input, PotionContents result);
    }

    private static void forEachMix(MixConsumer consumer) {
        List<BrewingRecipe> brewing = JeiRecipeUtil.getRecipesFromType(RecipeType.BREWING);
        List<ItemStack> reagents = brewing.stream()
            .flatMap(recipe -> {
                var ingredient = recipe.getReagent().ingredient();
                var custom = ingredient.getCustomIngredient();
                return custom == null ? ingredient.getValues().stream() : custom.items();
            })
            .distinct()
            .map(ItemStack::new)
            .toList();
        BuiltInRegistries.POTION.listElements().forEach(potion -> {
            ItemStack potionStack = potionItem(new PotionContents(potion));
            for (ItemStack reagent : reagents) {
                BrewingInput input = new BrewingInput(potionStack, reagent);
                var match = brewing.stream().filter(recipe -> recipe.matches(input)).findFirst();
                if (match.isEmpty()) {
                    continue;
                }
                ItemStack mixed = match.get().assemble(input);
                // 流体配方无法表示只改变瓶子形态的结果。
                if (!mixed.is(Items.POTION)) {
                    continue;
                }
                PotionContents result = mixed.get(DataComponents.POTION_CONTENTS);
                if (result == null || result.potion().isEmpty()) {
                    continue;
                }
                if (result.is(potion) || result.is(Potions.MUNDANE) || result.is(Potions.THICK)) {
                    continue;
                }
                consumer.accept(reagent, potion, result);
            }
        });
    }

    private static boolean isEnhancementReagent(List<Holder<Potion>> results, List<FluidStack> inputs) {
        if (results.isEmpty()) {
            return false;
        }
        for (int i = 0; i < results.size(); i++) {
            Holder<Potion> result = results.get(i);
            if (!PotionVariants.isEnhanced(result)) {
                return false;
            }
            if (!PotionVariants.basePath(result).equals(potionPathOf(inputs.get(i)))) {
                return false;
            }
        }
        return true;
    }

    private static String potionPathOf(FluidStack fluid) {
        PotionContents contents = PotionFluidUtil.getContents(fluid);
        if (contents == null || contents.potion().isEmpty()) {
            return "";
        }
        return PotionVariants.basePath(contents.potion().get());
    }

    // FluidStack 按对象身份比较，使用药水路径才能识别重复产物。
    private static boolean hasDuplicateResults(List<Holder<Potion>> outputs) {
        Set<String> seen = new HashSet<>();
        for (Holder<Potion> output : outputs) {
            if (!seen.add(PotionVariants.path(output))) {
                return true;
            }
        }
        return false;
    }

    private static FluidStack toFluid(PotionContents contents, int amount) {
        return PotionFluidUtil.withContents(new FluidStack(AddonFluids.POTION.get(), amount), contents);
    }

    /**
     * 把这些流体对应的药水物品取出来，供 JEI 的物品查询登记为不可见成分。
     */
    public static List<ItemStack> potionItemsOf(List<FluidStack> fluids) {
        List<ItemStack> items = new ArrayList<>();
        for (FluidStack fluid : fluids) {
            items.add(potionItemOf(fluid));
        }
        return items;
    }

    private static ItemStack potionItemOf(FluidStack fluid) {
        if (fluid.is(Fluids.WATER)) {
            // 水在物品层就是「水瓶」，这样查水瓶也能找到酿造链的起点。
            return potionItem(new PotionContents(Potions.WATER));
        }
        return potionItem(PotionFluidUtil.getContents(fluid));
    }

    private static ItemStack potionItem(@Nullable PotionContents contents) {
        ItemStack item = new ItemStack(Items.POTION);
        item.set(DataComponents.POTION_CONTENTS, contents);
        return item;
    }

    /**
     * 泡药：把可浸泡的物品放进药水里，注入对应的药水效果。
     */
    public static List<PotionSoakingJeiRecipe> buildSoaking(int amount) {
        Map<String, PotionContents> reachable = new LinkedHashMap<>();
        forEachMix((reagent, input, result) ->
            reachable.putIfAbsent(PotionVariants.path(result.potion().orElseThrow()), result)
        );
        // 水本身也算一种浸泡液，它是整条链的起点。
        reachable.putIfAbsent("water", new PotionContents(Potions.WATER));
        List<PotionSoakingJeiRecipe> recipes = new ArrayList<>();
        for (PotionSoakingRecipes.Soakable soakable : PotionSoakingRecipes.all()) {
            List<FluidStack> potions = new ArrayList<>();
            List<ItemStack> results = new ArrayList<>();
            reachable.forEach((path, contents) -> {
                potions.add(inputFluidOf(contents, amount));
                results.add(soakable.soakedWith(contents));
            });
            recipes.add(new PotionSoakingJeiRecipe(soakable.blank(), potions, results));
        }

        for (PotionSoakingRecipes.Transformation transformation : PotionSoakingRecipes.transformations()) {
            List<FluidStack> potions = new ArrayList<>();
            reachable.forEach((path, contents) -> {
                if (transformation.acceptsPotion(contents)) {
                    potions.add(inputFluidOf(contents, amount));
                }
            });
            if (!potions.isEmpty()) {
                recipes.add(new PotionSoakingJeiRecipe(
                    transformation.inputStack(),
                    potions,
                    List.of(transformation.outputStack())
                ));
            }
        }
        return recipes;
    }

    private static FluidStack inputFluidOf(PotionContents contents, int amount) {
        if (contents.potion().isPresent() && contents.potion().get().is(Potions.WATER)) {
            return new FluidStack(Fluids.WATER, amount);
        }
        return toFluid(contents, amount);
    }
}
