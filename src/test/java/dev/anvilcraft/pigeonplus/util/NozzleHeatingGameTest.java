package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.dubhe.anvilcraft.api.heat.HeatRecorder;
import dev.dubhe.anvilcraft.api.heat.HeatTier;
import dev.dubhe.anvilcraft.api.heat.collector.HeatCollectorManager;
import dev.dubhe.anvilcraft.api.power.PowerGrid;
import dev.dubhe.anvilcraft.block.entity.HeatCollectorBlockEntity;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/** 在手册的实物布局中核对钨壁温度、遮挡和集热器输出。 */
@GameTestHolder(AnvilCraftPigeonPlus.MOD_ID)
@PrefixGameTestTemplate(false)
public final class NozzleHeatingGameTest {
    @GameTest(template = "nozzle_heating", timeoutTicks = 140)
    public static void heat(GameTestHelper helper) {
        var level = helper.getLevel();
        // 1.21.1 的测试原点在结构底面下方一格，锅中心位于结构的第二层。
        BlockPos pot = helper.absolutePos(new BlockPos(4, 2, 4));
        if (!(level.getBlockEntity(pot) instanceof LargeCauldronBlockEntity cauldron)) {
            helper.fail("手册结构缺少大型炼药锅");
            return;
        }
        cauldron.getFluids().setFluids(new ArrayList<>(List.of(
            new FluidStack(AddonFluids.LIQUID_HYDROGEN.get(), 8000),
            new FluidStack(AddonFluids.LIQUID_OXYGEN.get(), 4000)
        )));
        cauldron.setIgnited(true);
        BlockPos outlet = pot.above(NozzleExhaustUtil.JET_OUTLET_OFFSET_Y);
        BlockPos obstacle = outlet.above(8);
        BlockPos behind = obstacle.above().east(2);
        BlockPos beyond = outlet.above(NozzleExhaustUtil.HEAT_LENGTH).east(2);
        // 电网先读取上一轮收集的热量，等加热和集热各完成一次再检查。
        int interval = PowerGrid.gridInterval() + 1;
        helper.runAfterDelay(2 * interval, () -> {
            checkOutput(helper, outlet);
            checkTemperatures(helper, outlet);
            level.setBlockAndUpdate(obstacle, ModBlocks.TUNGSTEN_BLOCK.getDefaultState());
            level.setBlockAndUpdate(behind, ModBlocks.TUNGSTEN_BLOCK.getDefaultState());
        });
        helper.runAfterDelay(3 * interval, () -> {
            helper.assertTrue(level.getBlockState(obstacle).is(ModBlocks.GLOWING_TUNGSTEN_BLOCK), "撞击面应按距离升温");
            helper.assertTrue(level.getBlockState(behind).is(ModBlocks.TUNGSTEN_BLOCK), "遮挡后方不应升温");
            level.setBlockAndUpdate(obstacle, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(outlet.above(NozzleExhaustUtil.HEAT_LENGTH - 1), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(beyond, ModBlocks.TUNGSTEN_BLOCK.getDefaultState());
        });
        helper.runAfterDelay(4 * interval, () -> {
            helper.assertTrue(level.getBlockState(behind).is(ModBlocks.GLOWING_TUNGSTEN_BLOCK), "移走障碍应恢复加热");
            helper.assertTrue(level.getBlockState(beyond).is(ModBlocks.TUNGSTEN_BLOCK), "尾焰末端外不应升温");
            BlockPos nozzle = pot.above(NozzleExhaustUtil.NOZZLE_MAIN_OFFSET_Y);
            level.setBlockAndUpdate(nozzle.east(2), Blocks.REDSTONE_BLOCK.defaultBlockState());
            level.setBlockAndUpdate(behind, ModBlocks.TUNGSTEN_BLOCK.getDefaultState());
        });
        helper.runAfterDelay(5 * interval, () -> {
            helper.assertTrue(level.getBlockState(behind).is(ModBlocks.TUNGSTEN_BLOCK), "红石停机后不应继续加热");
            helper.succeed();
        });
    }

    private static void checkTemperatures(GameTestHelper helper, BlockPos outlet) {
        var level = helper.getLevel();
        HeatTier previousInner = HeatTier.INCANDESCENT;
        HeatTier previousOuter = HeatTier.INCANDESCENT;
        for (int i = 0; i < NozzleExhaustUtil.HEAT_LENGTH; i++) {
            BlockPos inner = outlet.above(i).east(2);
            BlockPos outer = inner.east();
            HeatTier inside = HeatRecorder.getTier(level, inner, level.getBlockState(inner)).orElseThrow();
            HeatTier outside = HeatRecorder.getTier(level, outer, level.getBlockState(outer)).orElseThrow();
            helper.assertTrue(inside.compareTo(previousInner) <= 0, "内壁沿喷射方向升温 " + inner);
            helper.assertTrue(outside.compareTo(previousOuter) <= 0, "外壁沿喷射方向升温 " + outer);
            helper.assertTrue(outside.compareTo(inside) < 0, "外壁应比内壁冷 " + outer);
            previousInner = inside;
            previousOuter = outside;
        }
        helper.assertTrue(level.getBlockState(outlet.east(2)).is(ModBlocks.INCANDESCENT_TUNGSTEN_BLOCK), "喷口内壁应为白炽");
        helper.assertTrue(previousInner == HeatTier.REDHOT && previousOuter == HeatTier.HEATED, "末端内外壁应分别为红热和高温");
    }

    private static void checkOutput(GameTestHelper helper, BlockPos outlet) {
        var level = helper.getLevel();
        int heat = 0;
        int output = 0;
        for (BlockPos pos : BlockPos.betweenClosed(outlet.offset(-4, 0, -4), outlet.offset(4, 22, 4))) {
            var state = level.getBlockState(pos);
            if (level.getBlockEntity(pos) instanceof HeatCollectorBlockEntity collector) {
                helper.assertTrue(collector.isWorking(), "集热范围重叠 " + pos);
                output += collector.getOutputPower();
            } else if (state.is(ModBlocks.TUNGSTEN_BLOCK)) {
                helper.fail("钨块未受热 " + pos);
            } else {
                heat += HeatCollectorManager.getEntry(state).map(entry -> entry.accepts(state)).orElse(0);
            }
        }
        AnvilCraftPigeonPlus.LOGGER.info("喷管钨块总功率 {} kW，集热器合计输出 {} kW", heat, output);
        helper.assertTrue(heat > 0 && output == heat, "手册布局应收集全部热量");
    }
}
