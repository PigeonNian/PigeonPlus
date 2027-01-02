package dev.anvilcraft.pigeonplus.data.recipe;

import dev.anvilcraft.lib.v2.registrum.providers.generators.RegistrumRecipeProvider;
import dev.anvilcraft.lib.v2.util.predicate.BlockStatePredicate;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.dubhe.anvilcraft.recipe.multiblock.MultiblockConversionRecipe;

import java.util.Map;

public class AddonMultiblockConversionRecipeLoader {
    private AddonMultiblockConversionRecipeLoader() {
    }

    public static void init(RegistrumRecipeProvider provider) {
        save(provider, "large_fireworks_rocket",
            LargeFireworksRocketDisplayRecipe.INPUT_GRID, LargeFireworksRocketDisplayRecipe.OUTPUT_GRID,
            LargeFireworksRocketDisplayRecipe.INPUT_MAPPING, LargeFireworksRocketDisplayRecipe.OUTPUT_MAPPING);
        save(provider, "large_creamy_bread_roll",
            LargeCreamyBreadRollDisplayRecipe.INPUT_GRID, LargeCreamyBreadRollDisplayRecipe.OUTPUT_GRID,
            LargeCreamyBreadRollDisplayRecipe.INPUT_MAPPING, LargeCreamyBreadRollDisplayRecipe.OUTPUT_MAPPING);
        save(provider, "large_tnt",
            LargeTntDisplayRecipe.INPUT_GRID, LargeTntDisplayRecipe.OUTPUT_GRID,
            LargeTntDisplayRecipe.INPUT_MAPPING, LargeTntDisplayRecipe.OUTPUT_MAPPING);
    }

    private static void save(
        RegistrumRecipeProvider provider,
        String name,
        String[][] inputs,
        String[][] outputs,
        Map<Character, BlockStatePredicate.Builder> inputSymbols,
        Map<Character, BlockStatePredicate.Builder> outputSymbols
    ) {
        MultiblockConversionRecipe.Builder builder = MultiblockConversionRecipe.builder();
        for (String[] layer : inputs) {
            builder.inputLayer(layer);
        }
        for (String[] layer : outputs) {
            builder.outputLayer(layer);
        }
        inputSymbols.forEach(builder::inputSymbol);
        outputSymbols.forEach(builder::outputSymbol);
        builder.save(provider, AnvilCraftPigeonPlus.of("multiblock_conversion/" + name));
    }
}
