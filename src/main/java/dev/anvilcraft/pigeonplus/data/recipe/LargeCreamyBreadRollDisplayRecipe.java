package dev.anvilcraft.pigeonplus.data.recipe;

import dev.anvilcraft.lib.v2.util.predicate.BlockStatePredicate;
import dev.anvilcraft.pigeonplus.block.LargeCreamyBreadRollBlock;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.world.level.block.Block;

import java.util.LinkedHashMap;
import java.util.Map;

final class LargeCreamyBreadRollDisplayRecipe {
    static final String[][] INPUT_GRID = {
        {"000", "0AA", "000"},
        {"000", "0AA", "000"},
        {"000", "0AA", "000"}
    };

    static final String[][] OUTPUT_GRID = {
        {"0AB", "CDE", "FGH"},
        {"IJK", "LMN", "OPQ"},
        {"RST", "UVW", "XYZ"}
    };

    static final Map<Character, BlockStatePredicate.Builder> INPUT_MAPPING = new LinkedHashMap<>();
    static final Map<Character, BlockStatePredicate.Builder> OUTPUT_MAPPING = new LinkedHashMap<>();

    static {
        INPUT_MAPPING.put('0', BlockStatePredicate.builder().of(ModBlocks.CAKE_BASE_BLOCK.get()));
        INPUT_MAPPING.put('A', BlockStatePredicate.builder().of(ModBlocks.CREAM_BLOCK.get()));

        Block roll = AddonBlocks.LARGE_CREAMY_BREAD_ROLL.get();
        // 每层复用相同的九个局部部件，前后连接取决于所在层。
        for (int layer = 0; layer < OUTPUT_GRID.length; layer++) {
            String[] rows = OUTPUT_GRID[layer];
            for (int y = 0; y < rows.length; y++) {
                for (int x = 0; x < rows[y].length(); x++) {
                    put(rows[y].charAt(x), roll, layer < OUTPUT_GRID.length - 1, layer > 0, "x" + x + "_y" + y + "_z0");
                }
            }
        }
    }

    private LargeCreamyBreadRollDisplayRecipe() {
    }

    private static void put(char symbol, Block block, boolean back, boolean front, String part) {
        OUTPUT_MAPPING.put(symbol, BlockStatePredicate.builder()
            .of(block)
            .with(LargeCreamyBreadRollBlock.CONNECTED_BACK, Boolean.toString(back))
            .with(LargeCreamyBreadRollBlock.CONNECTED_FRONT, Boolean.toString(front))
            .with(LargeCreamyBreadRollBlock.FACING, "down")
            .with(LargeCreamyBreadRollBlock.PART, part));
    }
}
