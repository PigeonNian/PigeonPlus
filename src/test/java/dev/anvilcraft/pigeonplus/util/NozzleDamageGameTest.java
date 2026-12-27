package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.block.NozzleBlock;
import dev.anvilcraft.pigeonplus.block.entity.NozzleExhaustBlockEntity;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** 在同一次伤害结算中对比处于方块阴影内和两侧的实体。 */
@GameTestHolder(AnvilCraftPigeonPlus.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NozzleDamageGameTest {
    @GameTest(template = "stasis")
    public static void blockedCenter(GameTestHelper helper) {
        var level = helper.getLevel();
        // 在伤害结算刻放置设备并立即驱动喷管，避免生物在检查前自行走动。
        helper.runAfterDelay(10 - level.getGameTime() % 10, () -> {
            BlockPos pot = helper.absolutePos(new BlockPos(2, 1, 2));
            var cauldronBlock = ModBlocks.LARGE_CAULDRON.get();
            var cauldronState = cauldronBlock.getStateDefinition().getPossibleStates().stream()
                .filter(cauldronBlock::isMainPart).findFirst().orElseThrow();
            level.setBlockAndUpdate(pot, cauldronState);
            cauldronBlock.setPlacedBy(level, pot, cauldronState, null, ItemStack.EMPTY);
            if (!(level.getBlockEntity(pot) instanceof LargeCauldronBlockEntity cauldron)) {
                helper.fail("大锅主方块缺失");
                return;
            }
            cauldron.getFluids().setFluids(new ArrayList<>(List.of(
                new FluidStack(AddonFluids.LIQUID_HYDROGEN.get(), 4000),
                new FluidStack(AddonFluids.LIQUID_OXYGEN.get(), 2000))));
            cauldron.setIgnited(true);
            BlockPos nozzle = pot.above(NozzleExhaustUtil.NOZZLE_MAIN_OFFSET_Y);
            var block = AddonBlocks.NOZZLE.get();
            var state = block.getStateDefinition().getPossibleStates().stream().filter(block::isMainPart)
                .findFirst().orElseThrow().setValue(NozzleBlock.FACING, Direction.UP);
            level.setBlockAndUpdate(nozzle, state);
            block.setPlacedBy(level, nozzle, state, null, ItemStack.EMPTY);
            if (!(level.getBlockEntity(nozzle) instanceof NozzleExhaustBlockEntity exhaust)) {
                helper.fail("喷管主方块缺失");
                return;
            }
            helper.setBlock(2, 7, 2, Blocks.STONE);
            var center = helper.spawn(EntityType.VILLAGER, 2.5f, 8, 2.5f);
            var side = helper.spawn(EntityType.VILLAGER, 1.5f, 8, 2.5f);
            var edge = helper.spawn(EntityType.VILLAGER, 2.75f, 8, 2.5f);
            NozzleExhaustBlockEntity.tick(level, nozzle, state, exhaust);
            helper.assertTrue(center.getHealth() == center.getMaxHealth() && !center.isOnFire(), "方块后方应免受喷流伤害");
            helper.assertTrue(side.getHealth() < side.getMaxHealth() && side.isOnFire(), "侧面通道内的实体应受到伤害并着火");
            helper.assertTrue(edge.getHealth() == side.getHealth() && edge.isOnFire(), "露出边缘的实体应同样受击");
            // 在非伤害、非耗料刻连续驱动喷管，排除实体自身运动和受击的影响。
            helper.runAfterDelay(1, () -> {
                helper.setBlock(2, 7, 2, Blocks.AIR);
                Runnable tick = () -> NozzleExhaustBlockEntity.tick(level, nozzle, state, exhaust);
                int startup = NozzleExhaustBlockEntity.VISUAL_PARTICLE_DELAY_TICKS
                    + NozzleExhaustBlockEntity.FLAME_GROWTH_TICKS;
                for (int cycle = 0; cycle < 2; cycle++) {
                    cauldron.setIgnited(false);
                    tick.run();
                    cauldron.setIgnited(true);
                    double initial = center.getDeltaMovement().y;
                    for (int i = 0; i < startup; i++) {
                        tick.run();
                        helper.assertTrue(center.getDeltaMovement().y == initial, "喷焰完全展开前产生了推力");
                    }
                    tick.run();
                    double pushed = center.getDeltaMovement().y;
                    helper.assertTrue(pushed > initial, "喷焰完全展开后未产生推力");
                    tick.run();
                    helper.assertTrue(center.getDeltaMovement().y > pushed, "持续喷射时推力中断");
                }
                helper.succeed();
            });
        });
    }
}
