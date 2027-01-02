package dev.anvilcraft.pigeonplus.event;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.block.BlenderBlock;
import dev.anvilcraft.pigeonplus.block.ElectricBlenderBlock;
import dev.anvilcraft.pigeonplus.fluid.PotionFluidUtil;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.dubhe.anvilcraft.api.event.AnvilEvent;
import dev.dubhe.anvilcraft.block.entity.FishTankBlockEntity;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(AnvilCraftPigeonPlus.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BrewingGameTest {
    @GameTest(template = "stasis")
    public static void tankInvisibility(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 3, 2));
        level.setBlockAndUpdate(pos, ModBlocks.FISH_TANK.getDefaultState());
        if (!(level.getBlockEntity(pos) instanceof FishTankBlockEntity tank)) {
            helper.fail("鱼缸缺失");
            return;
        }
        var input = tank.getInputHandler();
        var fluids = tank.getFluidHandler();
        fluids.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        input.setStackInSlot(0, new ItemStack(Items.FERMENTED_SPIDER_EYE));
        input.setStackInSlot(1, new ItemStack(Items.GOLDEN_CARROT));
        Runnable brew = () -> FishTankBrewingEventListener.onAnvilLand(land(helper, pos, pos.below()));
        brew.run();
        helper.assertTrue(fluids.getFluidInTank(0).is(Fluids.WATER), "缺少下界疣时应等待补料");
        helper.assertTrue(input.getStackInSlot(0).is(Items.FERMENTED_SPIDER_EYE) && input.getStackInSlot(1).is(Items.GOLDEN_CARROT),
            "等待时应保留发酵蜘蛛眼和金胡萝卜");
        helper.startSequence()
            .thenExecuteAfter(1, () -> {
                input.setStackInSlot(2, new ItemStack(Items.NETHER_WART));
                brew.run();
                var result = PotionFluidUtil.getContents(fluids.getFluidInTank(0));
                helper.assertTrue(input.getStackInSlot(2).isEmpty() && new PotionContents(Potions.AWKWARD).equals(result),
                    "补入下界疣后应先酿出粗制药水");
            })
            .thenExecuteAfter(1, () -> {
                brew.run();
                var result = PotionFluidUtil.getContents(fluids.getFluidInTank(0));
                helper.assertTrue(input.getStackInSlot(1).isEmpty() && new PotionContents(Potions.NIGHT_VISION).equals(result),
                    "粗制药水应消耗金胡萝卜酿出夜视");
                helper.assertTrue(input.getStackInSlot(0).is(Items.FERMENTED_SPIDER_EYE), "酿出夜视前不应消耗发酵蜘蛛眼");
            })
            .thenExecuteAfter(1, () -> {
                input.setStackInSlot(1, new ItemStack(Items.GOLDEN_CARROT));
                brew.run();
                var result = PotionFluidUtil.getContents(fluids.getFluidInTank(0));
                helper.assertTrue(input.getStackInSlot(0).isEmpty() && input.getStackInSlot(1).is(Items.GOLDEN_CARROT)
                    && new PotionContents(Potions.INVISIBILITY).equals(result), "夜视转隐身应只消耗发酵蜘蛛眼");
            })
            .thenSucceed();
    }

    @GameTest(template = "stasis")
    public static void cauldronWeakness(GameTestHelper helper) {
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
        var input = pot.getInputHandler();
        var fluids = pot.getFluids();
        var nightVision = PotionFluidUtil.withContents(
            new FluidStack(AddonFluids.POTION.get(), 500), new PotionContents(Potions.NIGHT_VISION));
        fluids.setFluids(new ArrayList<>(List.of(new FluidStack(Fluids.WATER, 1000), nightVision)));
        input.setStackInSlot(0, new ItemStack(Items.FERMENTED_SPIDER_EYE, 3));
        Runnable brew = () -> LargeCauldronBrewingEventListener.onAnvilLand(land(helper, pos, pos.below(2)));
        brew.run();
        helper.assertTrue(input.getStackInSlot(0).getCount() == 2, "一次只能消耗一份发酵蜘蛛眼");
        var layers = fluids.copyFluids();
        helper.assertTrue(layers.stream().anyMatch(stack -> stack.is(Fluids.WATER) && stack.getAmount() == 1000),
            "水层不能抢先消耗发酵蜘蛛眼");
        var invisibility = new PotionContents(Potions.INVISIBILITY);
        helper.assertTrue(layers.stream().anyMatch(stack -> stack.getAmount() == 500
            && invisibility.equals(PotionFluidUtil.getContents(stack))), "应优先将夜视转成隐身");
        helper.runAfterDelay(1, () -> {
            input.setStackInSlot(1, new ItemStack(Items.STICK));
            brew.run();
            helper.assertTrue(input.getStackInSlot(0).getCount() == 1 && input.getStackInSlot(1).is(Items.STICK),
                "酿造虚弱只应消耗一份发酵蜘蛛眼");
            var weakness = new PotionContents(Potions.WEAKNESS);
            helper.assertTrue(fluids.copyFluids().stream().anyMatch(stack -> stack.getAmount() == 1000
                && weakness.equals(PotionFluidUtil.getContents(stack))), "杂物不应阻止剩余的水酿成虚弱药水");
            helper.succeed();
        });
    }

    private static AnvilEvent.OnLand land(GameTestHelper helper, BlockPos vessel, BlockPos blender) {
        var level = helper.getLevel();
        level.setBlockAndUpdate(blender, AddonBlocks.ELECTRIC_BLENDER.getDefaultState()
            .setValue(BlenderBlock.HEAD, BlenderBlock.BlenderHead.BLAZE)
            .setValue(BlenderBlock.WORKING, true)
            .setValue(ElectricBlenderBlock.HEATING, true));
        return new AnvilEvent.OnLand(level, vessel.above(), new FallingBlockEntity(EntityType.FALLING_BLOCK, level), 1);
    }
}
