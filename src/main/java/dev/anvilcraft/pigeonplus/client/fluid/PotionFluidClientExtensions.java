package dev.anvilcraft.pigeonplus.client.fluid;

import dev.anvilcraft.pigeonplus.fluid.PotionFluidUtil;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.fluids.FluidStack;

/** 药水的染色取决于当前流体栈携带的药水组件。 */
public final class PotionFluidClientExtensions implements FluidTintSource {
    private static final int FALLBACK_COLOR = 0xFF385DC6;

    @Override
    public int color(FluidState state) {
        return FALLBACK_COLOR;
    }

    @Override
    public int colorAsStack(FluidStack stack) {
        PotionContents contents = PotionFluidUtil.getContents(stack);
        if (contents == null) {
            return FALLBACK_COLOR;
        }
        return 0xFF000000 | contents.getColor();
    }
}
