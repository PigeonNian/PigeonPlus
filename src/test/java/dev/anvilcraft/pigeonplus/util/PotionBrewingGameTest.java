package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.block.BlenderBlock;
import dev.anvilcraft.pigeonplus.block.ElectricBlenderBlock;
import dev.anvilcraft.pigeonplus.event.FishTankBrewingEventListener;
import dev.anvilcraft.pigeonplus.event.LargeCauldronBrewingEventListener;
import dev.anvilcraft.pigeonplus.fluid.PotionFluidUtil;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.dubhe.anvilcraft.api.event.AnvilEvent;
import dev.dubhe.anvilcraft.block.entity.FishTankBlockEntity;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.ArrayList;
import java.util.List;

final class PotionBrewingGameTest {
    static void fishTank(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 3, 2));
        level.setBlockAndUpdate(pos, ModBlocks.FISH_TANK.getDefaultState());
        if (!(level.getBlockEntity(pos) instanceof FishTankBlockEntity tank)) {
            helper.fail("鱼缸缺失");
            return;
        }
        var input = tank.getInputHandler();
        var fluids = tank.getFluidHandler();
        fluids.set(FluidResource.of(Fluids.WATER), 1000);
        input.set(0, ItemResource.of(Items.FERMENTED_SPIDER_EYE), 1);
        input.set(1, ItemResource.of(Items.GOLDEN_CARROT), 1);
        Runnable brew = () -> FishTankBrewingEventListener.onAnvilLand(land(helper, pos, pos.below()));
        brew.run();
        helper.assertTrue(fluids.getStack().is(Fluids.WATER) && input.getAmountAsInt(0) == 1 && input.getAmountAsInt(1) == 1,
            "缺少下界疣时应保留水、发酵蜘蛛眼和金胡萝卜");
        helper.startSequence()
            .thenExecuteAfter(1, () -> {
                input.set(2, ItemResource.of(Items.NETHER_WART), 1);
                brew.run();
                helper.assertTrue(new PotionContents(Potions.AWKWARD).equals(PotionFluidUtil.getContents(fluids.getStack()))
                    && input.getAmountAsInt(2) == 0, "补入下界疣后应先酿造粗制药水");
            })
            .thenExecuteAfter(1, () -> {
                brew.run();
                helper.assertTrue(new PotionContents(Potions.NIGHT_VISION).equals(PotionFluidUtil.getContents(fluids.getStack()))
                    && input.getAmountAsInt(1) == 0 && input.getAmountAsInt(0) == 1, "应先消耗金胡萝卜酿造夜视");
            })
            .thenExecuteAfter(1, () -> {
                input.set(1, ItemResource.of(Items.GOLDEN_CARROT), 1);
                brew.run();
                helper.assertTrue(new PotionContents(Potions.INVISIBILITY).equals(PotionFluidUtil.getContents(fluids.getStack()))
                    && input.getAmountAsInt(0) == 0 && input.getAmountAsInt(1) == 1, "夜视转隐身应只消耗发酵蜘蛛眼");
            })
            .thenSucceed();
    }

    static void cauldron(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 3, 2));
        var block = ModBlocks.LARGE_CAULDRON.get();
        var state = block.getStateDefinition().getPossibleStates().stream().filter(block::isMainPart).findFirst().orElseThrow();
        level.setBlockAndUpdate(pos, state);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        if (!(level.getBlockEntity(pos) instanceof LargeCauldronBlockEntity pot)) {
            helper.fail("大锅主方块缺失");
            return;
        }
        var fluids = pot.getFluids();
        var input = pot.getInputHandler();
        var nightVision = PotionFluidUtil.withContents(
            new FluidStack(AddonFluids.POTION.get(), 500), new PotionContents(Potions.NIGHT_VISION)
        );
        fluids.setFluids(new ArrayList<>(List.of(new FluidStack(Fluids.WATER, 1000), nightVision)));
        input.setStackInSlot(0, new ItemStack(Items.FERMENTED_SPIDER_EYE, 3));
        Runnable brew = () -> LargeCauldronBrewingEventListener.onAnvilLand(land(helper, pos, pos.below(2)));
        brew.run();
        var layers = fluids.copyFluids();
        helper.assertTrue(layers.stream().anyMatch(s -> s.is(Fluids.WATER) && s.getAmount() == 1000),
            "前面的水层不应抢先酿造虚弱");
        var invisibility = new PotionContents(Potions.INVISIBILITY);
        helper.assertTrue(layers.stream().anyMatch(s -> invisibility.equals(PotionFluidUtil.getContents(s))
            && s.getAmount() == 500) && input.getAmountAsInt(0) == 2, "应只消耗一份发酵蜘蛛眼转换夜视层");
        helper.runAfterDelay(1, () -> {
            input.setStackInSlot(1, new ItemStack(Items.STICK));
            brew.run();
            var weakness = new PotionContents(Potions.WEAKNESS);
            helper.assertTrue(fluids.copyFluids().stream().anyMatch(s -> weakness.equals(PotionFluidUtil.getContents(s))
                && s.getAmount() == 1000), "杂物不应阻止剩余发酵蜘蛛眼酿造虚弱");
            helper.assertTrue(input.getAmountAsInt(0) == 1 && input.getAmountAsInt(1) == 1,
                "酿造虚弱只应消耗一份发酵蜘蛛眼");
            helper.succeed();
        });
    }

    private static AnvilEvent.OnLand land(GameTestHelper helper, BlockPos pos, BlockPos blender) {
        var level = helper.getLevel();
        level.setBlockAndUpdate(blender, AddonBlocks.ELECTRIC_BLENDER.getDefaultState()
            .setValue(BlenderBlock.HEAD, BlenderBlock.BlenderHead.BLAZE)
            .setValue(BlenderBlock.WORKING, true).setValue(ElectricBlenderBlock.HEATING, true));
        var anvil = FallingBlockEntity.fall(level, pos.above(3), Blocks.ANVIL.defaultBlockState());
        anvil.discard();
        return new AnvilEvent.OnLand(level, pos.above(), anvil, 2);
    }
}
