package dev.anvilcraft.pigeonplus.data.recipe;

import dev.anvilcraft.lib.v2.registrum.providers.RegistrumRecipeProvider;
import dev.anvilcraft.lib.v2.util.predicate.BlockStatePredicate;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.block.LargeTntBlock;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.dubhe.anvilcraft.block.state.Cube3x3PartHalf;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import dev.dubhe.anvilcraft.recipe.multiblock.MultiblockConversionRecipe;
import net.minecraft.world.level.block.Blocks;

import java.util.Map;

public class AddonMultiblockConversionRecipeLoader {
    private AddonMultiblockConversionRecipeLoader() {
    }

    public static void init(RegistrumRecipeProvider provider) {
        AddonMultiblockConversionRecipeLoader.largeFireworksRocket(provider);
        AddonMultiblockConversionRecipeLoader.largeCreamyBreadRoll(provider);
        AddonMultiblockConversionRecipeLoader.largeTnt(provider);
    }

    private static void largeFireworksRocket(RegistrumRecipeProvider provider) {
        MultiblockConversionRecipe.Builder builder = MultiblockConversionRecipe.builder();
        for (String[] layer : LargeFireworksRocketDisplayRecipe.INPUT_GRID) {
            builder.inputLayer(layer);
        }
        for (String[] layer : LargeFireworksRocketDisplayRecipe.OUTPUT_GRID) {
            builder.outputLayer(layer);
        }
        for (Map.Entry<Character, BlockStatePredicate.Builder> entry
            : LargeFireworksRocketDisplayRecipe.INPUT_MAPPING.entrySet()) {
            builder.inputSymbol(entry.getKey(), entry.getValue());
        }
        for (Map.Entry<Character, BlockStatePredicate.Builder> entry
            : LargeFireworksRocketDisplayRecipe.OUTPUT_MAPPING.entrySet()) {
            builder.outputSymbol(entry.getKey(), entry.getValue());
        }
        builder.save(provider, AnvilCraftPigeonPlus.of("multiblock_conversion/large_fireworks_rocket"));
    }

    private static void largeCreamyBreadRoll(RegistrumRecipeProvider provider) {
        MultiblockConversionRecipe.Builder builder = MultiblockConversionRecipe.builder();
        for (String[] layer : LargeCreamyBreadRollDisplayRecipe.INPUT_GRID) {
            builder.inputLayer(layer);
        }
        for (String[] layer : LargeCreamyBreadRollDisplayRecipe.OUTPUT_GRID) {
            builder.outputLayer(layer);
        }
        for (Map.Entry<Character, BlockStatePredicate.Builder> entry
            : LargeCreamyBreadRollDisplayRecipe.INPUT_MAPPING.entrySet()) {
            builder.inputSymbol(entry.getKey(), entry.getValue());
        }
        for (Map.Entry<Character, BlockStatePredicate.Builder> entry
            : LargeCreamyBreadRollDisplayRecipe.OUTPUT_MAPPING.entrySet()) {
            builder.outputSymbol(entry.getKey(), entry.getValue());
        }
        builder.save(provider, AnvilCraftPigeonPlus.of("multiblock_conversion/large_creamy_bread_roll"));
    }

    private static void largeTnt(RegistrumRecipeProvider provider) {
        MultiblockConversionRecipe.Builder builder = MultiblockConversionRecipe.builder()
            .inputLayer("0A0", "A0A", "0A0")
            .inputLayer("A0A", "0A0", "A0A")
            .inputLayer("0A0", "A0A", "0A0")
            .outputLayer("0AB", "CDE", "FGH")
            .outputLayer("IJK", "LMN", "OPQ")
            .outputLayer("RST", "UVW", "XYZ")
            .inputSymbol('0', ModBlocks.GUNPOWDER_BLOCK.get())
            .inputSymbol('A', Blocks.SMOOTH_SANDSTONE)
            .outputSymbol('0', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.BOTTOM_WN))
            .outputSymbol('A', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.BOTTOM_N))
            .outputSymbol('B', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.BOTTOM_EN))
            .outputSymbol('C', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.BOTTOM_W))
            .outputSymbol('D', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.BOTTOM_CENTER))
            .outputSymbol('E', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.BOTTOM_E))
            .outputSymbol('F', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.BOTTOM_WS))
            .outputSymbol('G', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.BOTTOM_S))
            .outputSymbol('H', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.BOTTOM_ES))
            .outputSymbol('I', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.MID_WN))
            .outputSymbol('J', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.MID_N))
            .outputSymbol('K', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.MID_EN))
            .outputSymbol('L', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.MID_W))
            .outputSymbol('M', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.MID_CENTER))
            .outputSymbol('N', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.MID_E))
            .outputSymbol('O', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.MID_WS))
            .outputSymbol('P', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.MID_S))
            .outputSymbol('Q', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.MID_ES))
            .outputSymbol('R', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.TOP_WN))
            .outputSymbol('S', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.TOP_N))
            .outputSymbol('T', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.TOP_EN))
            .outputSymbol('U', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.TOP_W))
            .outputSymbol('V', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.TOP_CENTER))
            .outputSymbol('W', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.TOP_E))
            .outputSymbol('X', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.TOP_WS))
            .outputSymbol('Y', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.TOP_S))
            .outputSymbol('Z', BlockStatePredicate.builder().of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, Cube3x3PartHalf.TOP_ES));
        builder.save(provider, AnvilCraftPigeonPlus.of("multiblock_conversion/large_tnt"));
    }
}
