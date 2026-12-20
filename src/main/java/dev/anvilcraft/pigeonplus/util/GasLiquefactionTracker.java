package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.recipe.GasLiquefactionRecipe;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 每个主罐独立保留尚不足一次液化的气体量，产物全部写入后才更新余量。 */
public final class GasLiquefactionTracker {
    private Map<GasLiquefactionRecipe, Integer> progress = Map.of();

    public void clear() {
        progress = Map.of();
    }

    public void liquefy(ResourceHandler<FluidResource> handler, List<GasLiquefactionRecipe> recipes, int inputAmount) {
        Map<GasLiquefactionRecipe, Integer> next = new HashMap<>();
        try (Transaction transaction = Transaction.openRoot()) {
            FluidResource source = FluidResource.of(recipes.getFirst().input());
            int drained = handler.extract(source, inputAmount, transaction);
            if (drained <= 0) {
                return;
            }
            // 抽取时已经腾出了空间。再次抽气会使最后一层气体耗尽后无法写入液体。
            for (GasLiquefactionRecipe recipe : recipes) {
                int ratio = recipe.ratio();
                if (ratio <= 0) {
                    return;
                }
                long total = (long) progress.getOrDefault(recipe, 0) + drained;
                int amount = (int) (total / ratio);
                if (amount > 0 && handler.insert(FluidResource.of(recipe.output()), amount, transaction) != amount) {
                    return;
                }
                int remainder = (int) (total % ratio);
                if (remainder > 0) {
                    next.put(recipe, remainder);
                }
            }
            transaction.commit();
        }
        progress = next;
    }
}
