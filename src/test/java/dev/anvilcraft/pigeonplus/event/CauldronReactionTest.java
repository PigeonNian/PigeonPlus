package dev.anvilcraft.pigeonplus.event;

import dev.anvilcraft.pigeonplus.fluid.PotionFluidUtil;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.dubhe.anvilcraft.api.fluid.LargeCauldronFluidHandler;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/** 在游戏注册表可用后，以真实容器验证配方结算。 */
public final class CauldronReactionTest {
    public static void verify(GameTestHelper helper) {
        if (!CauldronReactionTest.class.desiredAssertionStatus()) {
            throw new IllegalStateException("回归检查需要启用 Java 断言");
        }
        repeatedInputsShareStock();
        capacityLimitsProduction();
        componentsDistinguishReformingInputs();
        potionLayersKeepFirstStack();
        helper.succeed();
    }

    public static void bottleLayers(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(2, 2, 2));
        var block = ModBlocks.LARGE_CAULDRON.get();
        var state = block.getStateDefinition().getPossibleStates().stream().filter(block::isMainPart).findFirst().orElseThrow();
        level.setBlockAndUpdate(pos, state);
        block.setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
        if (!(level.getBlockEntity(pos) instanceof LargeCauldronBlockEntity pot)) {
            helper.fail("大锅主方块缺失");
            return;
        }
        var healing = new PotionContents(Potions.HEALING);
        var poison = new PotionContents(Potions.POISON);
        var top = PotionFluidUtil.withContents(new FluidStack(AddonFluids.POTION.get(), 250), healing);
        var bottom = PotionFluidUtil.withContents(new FluidStack(AddonFluids.POTION.get(), 250), poison);
        var bottle = new ItemStack(Items.GLASS_BOTTLE);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos.above()), Direction.UP, pos, false);
        pot.getFluids().setFluids(new ArrayList<>(List.of(bottom, top.copyWithAmount(249))));
        var shortLayer = PotionBottleFillEventListener.withdrawPotion(level, pos, Direction.UP, hit, bottle);
        helper.assertTrue(shortLayer == null && pot.getFluids().getTotalAmount() == 499, "顶层不足一瓶时不能扣除任一层");
        pot.getFluids().setFluids(new ArrayList<>(List.of(bottom, top)));
        var filled = PotionBottleFillEventListener.withdrawPotion(level, pos, Direction.UP, hit, bottle);
        helper.assertTrue(filled != null && healing.equals(filled.get(DataComponents.POTION_CONTENTS)), "顶面应取治疗药水");
        var lower = PotionBottleFillEventListener.withdrawPotion(level, pos, Direction.DOWN, null, bottle);
        helper.assertTrue(lower != null && poison.equals(lower.get(DataComponents.POTION_CONTENTS)), "下方发射器应取剩余的剧毒药水");
        helper.assertTrue(pot.getFluids().getTotalAmount() == 0, "装瓶后大锅应为空");
        helper.succeed();
    }

    private static LargeCauldronFluidHandler vessel(FluidStack... layers) {
        var fluids = new LargeCauldronFluidHandler(() -> {});
        fluids.setFluids(new ArrayList<>(List.of(layers)));
        return fluids;
    }

    private static void repeatedInputsShareStock() {
        var fluids = vessel(new FluidStack(Fluids.WATER, 140), new FluidStack(Fluids.WATER, 310));
        var input = new FluidStack(Fluids.WATER, 100);
        var product = new FluidStack(Fluids.LAVA, 50);
        boolean converted = CauldronReaction.REFORMING.process(fluids, List.of(input, input), product);
        assert converted;
        assert fluids.getTotalAmount() == 150;
        assert fluids.copyFluids().stream().anyMatch(stack -> stack.is(Fluids.WATER) && stack.getAmount() == 50);
        assert fluids.copyFluids().stream().anyMatch(stack -> stack.is(Fluids.LAVA) && stack.getAmount() == 100);
    }

    private static void capacityLimitsProduction() {
        var fluids = vessel(new FluidStack(Fluids.WATER, 500));
        var input = new FluidStack(Fluids.WATER, 100);
        var product = new FluidStack(Fluids.LAVA, Integer.MAX_VALUE);
        boolean converted = CauldronReaction.REFORMING.process(fluids, List.of(input), product);
        assert !converted;
        assert fluids.getTotalAmount() == 500;
        assert fluids.copyFluids().getFirst().is(Fluids.WATER);
    }

    private static void componentsDistinguishReformingInputs() {
        var water = new FluidStack(Fluids.WATER, 240);
        water.set(DataComponents.CUSTOM_NAME, Component.literal("example"));
        var fluids = vessel(water);
        var inputs = List.of(new FluidStack(Fluids.WATER, 100));
        var product = new FluidStack(Fluids.LAVA, 50);
        boolean reformed = CauldronReaction.REFORMING.process(fluids, inputs, product);
        assert !reformed && fluids.getTotalAmount() == 240;
        boolean fermented = CauldronReaction.FERMENTATION.process(fluids, inputs, product);
        assert fermented && fluids.getTotalAmount() == 140;
        assert fluids.copyFluids().stream().anyMatch(stack -> stack.getAmount() == 40
            && FluidStack.isSameFluidSameComponents(stack, water));
    }

    private static void potionLayersKeepFirstStack() {
        var healing = new PotionContents(Potions.HEALING);
        var poison = new PotionContents(Potions.POISON);
        var first = PotionFluidUtil.withContents(new FluidStack(AddonFluids.POTION.get(), 120), healing);
        var second = PotionFluidUtil.withContents(new FluidStack(AddonFluids.POTION.get(), 190), poison);
        var fluids = vessel(first, new FluidStack(Fluids.WATER, 40), second, first.copyWithAmount(50));

        var potions = PotionFluidUtil.allPotions(fluids);
        assert potions.size() == 2;
        assert healing.equals(PotionFluidUtil.getContents(potions.getFirst()));
        assert poison.equals(PotionFluidUtil.getContents(potions.getLast()));
        assert potions.getFirst().getAmount() == first.getAmount();
        int before = fluids.getTotalAmount();
        potions.getFirst().shrink(1);
        assert fluids.getTotalAmount() == before;
    }
}
