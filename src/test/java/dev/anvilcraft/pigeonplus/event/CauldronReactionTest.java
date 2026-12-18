package dev.anvilcraft.pigeonplus.event;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.fluid.PotionFluidUtil;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.dubhe.anvilcraft.api.fluid.LargeCauldronFluidHandler;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/** 在游戏注册表可用后，以真实容器验证配方结算。 */
@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID)
public final class CauldronReactionTest {
    @SubscribeEvent
    public static void verify(GatherDataEvent event) {
        if (!CauldronReactionTest.class.desiredAssertionStatus()) {
            throw new IllegalStateException("回归检查需要启用 Java 断言");
        }
        repeatedInputsShareStock();
        capacityLimitsProduction();
        componentsDistinguishReformingInputs();
        potionLayersKeepFirstStack();
        AnvilCraftPigeonPlus.LOGGER.info("CauldronReactionTest 通过");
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
