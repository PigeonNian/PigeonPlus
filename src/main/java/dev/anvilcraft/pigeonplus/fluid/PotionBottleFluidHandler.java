package dev.anvilcraft.pigeonplus.fluid;

import dev.anvilcraft.pigeonplus.init.AddonFluids;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ItemAccessResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

public class PotionBottleFluidHandler extends ItemAccessResourceHandler<FluidResource> {
    public static final int FLUID_PER_BOTTLE = 250;

    public PotionBottleFluidHandler(ItemAccess itemAccess) {
        super(itemAccess, 1);
    }

    @Override
    protected FluidResource getResourceFrom(ItemResource accessResource, int index) {
        var stack = accessResource.toStack();
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        if (!PotionBottleTypes.isFilledBottle(stack) || contents == null || contents.potion().isEmpty()) {
            return FluidResource.EMPTY;
        }
        if (contents.is(Potions.WATER)) {
            return FluidResource.of(Fluids.WATER);
        }
        return FluidResource.of(PotionFluidUtil.withContents(
            new FluidStack(AddonFluids.POTION.get(), FLUID_PER_BOTTLE), contents));
    }

    @Override
    protected int getAmountFrom(ItemResource accessResource, int index) {
        return this.getResourceFrom(accessResource, index).isEmpty() ? 0 : FLUID_PER_BOTTLE;
    }

    @Override
    protected ItemResource update(ItemResource accessResource, int index, FluidResource newResource, int newAmount) {
        if (newAmount == 0) {
            return ItemResource.of(PotionBottleTypes.emptyFor(accessResource.toStack()));
        }
        return ItemResource.EMPTY;
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return false;
    }

    @Override
    protected int getCapacity(int index, FluidResource resource) {
        return FLUID_PER_BOTTLE;
    }
}
