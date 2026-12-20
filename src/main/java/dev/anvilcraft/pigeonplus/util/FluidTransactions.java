package dev.anvilcraft.pigeonplus.util;

import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** 单次流体转移使用独立事务，只有实际转移了流体才提交。 */
public final class FluidTransactions {
    private FluidTransactions() {
    }

    public static int extract(
        ResourceHandler<FluidResource> handler,
        int index,
        FluidResource resource,
        int amount
    ) {
        if (amount <= 0 || resource.isEmpty()) {
            return 0;
        }
        try (Transaction transaction = Transaction.openRoot()) {
            int extracted = handler.extract(index, resource, amount, transaction);
            if (extracted > 0) {
                transaction.commit();
            }
            return extracted;
        }
    }

    public static int insert(
        ResourceHandler<FluidResource> handler,
        int index,
        FluidResource resource,
        int amount
    ) {
        if (amount <= 0 || resource.isEmpty()) {
            return 0;
        }
        try (Transaction transaction = Transaction.openRoot()) {
            int inserted = handler.insert(index, resource, amount, transaction);
            if (inserted > 0) {
                transaction.commit();
            }
            return inserted;
        }
    }
}
