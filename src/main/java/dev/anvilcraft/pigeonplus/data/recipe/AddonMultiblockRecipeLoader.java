package dev.anvilcraft.pigeonplus.data.recipe;

import dev.anvilcraft.lib.v2.registrum.providers.generators.RegistrumRecipeProvider;
import dev.anvilcraft.lib.v2.util.predicate.BlockStatePredicate;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.dubhe.anvilcraft.recipe.multiblock.MultiblockBuilder;
import dev.dubhe.anvilcraft.recipe.multiblock.MultiblockRecipe;

import java.util.Map;

public class AddonMultiblockRecipeLoader {
    private AddonMultiblockRecipeLoader() {
    }

    public static void init(RegistrumRecipeProvider provider) {
        save(provider, "large_fireworks_rocket", MultiblockRecipe.builder(AddonBlocks.LARGE_FIREWORKS_ROCKET, 1),
            LargeFireworksRocketDisplayRecipe.INPUT_GRID, LargeFireworksRocketDisplayRecipe.INPUT_MAPPING);
        save(provider, "large_creamy_bread_roll", MultiblockRecipe.builder(AddonBlocks.LARGE_CREAMY_BREAD_ROLL, 3),
            LargeCreamyBreadRollDisplayRecipe.INPUT_GRID, LargeCreamyBreadRollDisplayRecipe.INPUT_MAPPING);
        save(provider, "large_tnt", MultiblockRecipe.builder(AddonBlocks.LARGE_TNT, 1),
            LargeTntDisplayRecipe.INPUT_GRID, LargeTntDisplayRecipe.INPUT_MAPPING);
    }

    private static void save(
        RegistrumRecipeProvider provider,
        String name,
        MultiblockBuilder builder,
        String[][] inputs,
        Map<Character, BlockStatePredicate.Builder> symbols
    ) {
        for (String[] layer : inputs) {
            builder.layer(layer);
        }
        symbols.forEach(builder::symbol);
        builder.save(provider, AnvilCraftPigeonPlus.of("multiblock/" + name));
    }
}
