package dev.anvilcraft.pigeonplus.block;

import dev.anvilcraft.pigeonplus.init.AddonInteractionMap;
import dev.dubhe.anvilcraft.api.hammer.IHammerRemovable;
import dev.dubhe.anvilcraft.block.cauldron.Layered4LevelCauldronBlock;

public class MixedBiomassCauldronBlock extends Layered4LevelCauldronBlock implements IHammerRemovable {
    public MixedBiomassCauldronBlock(Properties properties) {
        super(properties, AddonInteractionMap.MIXED_BIOMASS);
    }
}
