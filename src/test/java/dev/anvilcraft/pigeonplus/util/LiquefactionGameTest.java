package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.dubhe.anvilcraft.block.entity.LargeFluidTankBlockEntity;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import dev.dubhe.anvilcraft.init.block.ModFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/** 气层被一次抽空时，液化产物仍须写回原罐。 */
final class LiquefactionGameTest {
    static void lastGasLayer(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var block = ModBlocks.LARGE_FLUID_TANK.get();
        var state = block.getStateDefinition().getPossibleStates().stream().filter(block::isMainPart).findFirst().orElseThrow();
        level.setBlockAndUpdate(pos, state);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        if (!(level.getBlockEntity(pos) instanceof LargeFluidTankBlockEntity tank)) {
            helper.fail("大型储罐主方块缺失");
            return;
        }
        var handler = tank.getFluidHandler();
        int water = LargeFluidTankBlockEntity.BASE_CAPACITY - 2000;
        try (var tx = Transaction.openRoot()) {
            helper.assertTrue(handler.insert(FluidResource.of(Fluids.WATER), water, tx) == water, "注水失败");
            helper.assertTrue(handler.insert(FluidResource.of(ModFluids.OXYGEN.get()), 2000, tx) == 2000, "充氧失败");
            tx.commit();
        }
        tank.tick();
        var layers = tank.getStoredFluids();
        helper.assertTrue(layers.stream().anyMatch(stack -> stack.is(AddonFluids.LIQUID_OXYGEN.get()) && stack.getAmount() > 0),
            "最后一层氧气被抽空后没有生成液氧");
        helper.assertTrue(layers.stream().anyMatch(stack -> stack.is(Fluids.WATER) && stack.getAmount() == water),
            "液化不应消耗其他液层");
        helper.succeed();
    }
}
