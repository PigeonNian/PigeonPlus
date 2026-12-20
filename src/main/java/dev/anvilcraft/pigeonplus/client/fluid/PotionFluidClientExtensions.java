package dev.anvilcraft.pigeonplus.client.fluid;

import net.minecraft.core.TypedInstance;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.fluid.FluidTintSource;

/** 药水的染色取决于当前流体栈携带的药水组件。 */
public final class PotionFluidClientExtensions implements FluidTintSource {
    private static final int FALLBACK_COLOR = 0xFF385DC6;

    @Override
    public int color(FluidState state) {
        return FALLBACK_COLOR;
    }

    @Override
    public <T extends TypedInstance<Fluid> & DataComponentGetter> int colorAsStack(T stack) {
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents == null) {
            return FALLBACK_COLOR;
        }
        return 0xFF000000 | contents.getColor();
    }
}
