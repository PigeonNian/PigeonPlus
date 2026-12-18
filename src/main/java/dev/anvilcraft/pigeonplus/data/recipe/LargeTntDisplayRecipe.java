package dev.anvilcraft.pigeonplus.data.recipe;

import dev.anvilcraft.lib.v2.util.predicate.BlockStatePredicate;
import dev.anvilcraft.pigeonplus.block.LargeTntBlock;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.dubhe.anvilcraft.block.state.Cube3x3PartHalf;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.world.level.block.Blocks;

import java.util.LinkedHashMap;
import java.util.Map;

import static dev.dubhe.anvilcraft.block.state.Cube3x3PartHalf.*;

final class LargeTntDisplayRecipe {
    static final String[][] INPUT_GRID = {
        {"0A0", "A0A", "0A0"},
        {"A0A", "0A0", "A0A"},
        {"0A0", "A0A", "0A0"}
    };
    static final String[][] OUTPUT_GRID = {
        {"0AB", "CDE", "FGH"},
        {"IJK", "LMN", "OPQ"},
        {"RST", "UVW", "XYZ"}
    };
    static final Map<Character, BlockStatePredicate.Builder> INPUT_MAPPING = new LinkedHashMap<>();
    static final Map<Character, BlockStatePredicate.Builder> OUTPUT_MAPPING = new LinkedHashMap<>();

    static {
        INPUT_MAPPING.put('0', BlockStatePredicate.builder().of(ModBlocks.GUNPOWDER_BLOCK.get()));
        INPUT_MAPPING.put('A', BlockStatePredicate.builder().of(Blocks.SMOOTH_SANDSTONE));

        // 按结构层和行排列部件，避免依赖外部枚举的声明顺序。
        Cube3x3PartHalf[][] parts = {
            {BOTTOM_WN, BOTTOM_N, BOTTOM_EN, BOTTOM_W, BOTTOM_CENTER, BOTTOM_E, BOTTOM_WS, BOTTOM_S, BOTTOM_ES},
            {MID_WN, MID_N, MID_EN, MID_W, MID_CENTER, MID_E, MID_WS, MID_S, MID_ES},
            {TOP_WN, TOP_N, TOP_EN, TOP_W, TOP_CENTER, TOP_E, TOP_WS, TOP_S, TOP_ES}
        };
        for (int layer = 0; layer < OUTPUT_GRID.length; layer++) {
            String symbols = String.join("", OUTPUT_GRID[layer]);
            for (int i = 0; i < symbols.length(); i++) {
                OUTPUT_MAPPING.put(symbols.charAt(i), BlockStatePredicate.builder()
                    .of(AddonBlocks.LARGE_TNT.get()).with(LargeTntBlock.PART, parts[layer][i]));
            }
        }
    }

    private LargeTntDisplayRecipe() {
    }
}
