package dev.anvilcraft.pigeonplus.block;

import dev.dubhe.anvilcraft.api.hammer.IHammerRemovable;
import dev.dubhe.anvilcraft.block.cauldron.Layered4LevelCauldronBlock;
import net.minecraft.core.cauldron.CauldronInteraction;

public class AddonLiquidCauldronBlock extends Layered4LevelCauldronBlock implements IHammerRemovable {
    public AddonLiquidCauldronBlock(Properties properties, CauldronInteraction.Dispatcher interactions) {
        super(properties, interactions);
    }
}
