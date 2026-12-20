package dev.anvilcraft.pigeonplus.fluid;

import net.minecraft.world.level.material.Fluid;

/** 沼气和压缩空气沿用本体气体的容器行为，排水口仅逸散这两种气体。 */
public class GasFluid extends dev.dubhe.anvilcraft.fluid.GasFluid {
    public GasFluid(Fluid.Properties properties) {
        super(properties.canDrown(false));
    }
}
