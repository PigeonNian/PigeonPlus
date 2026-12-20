package dev.anvilcraft.pigeonplus.fluid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidStack;

public class PotionFluid extends Fluid {
    private static final String FLAVORED_KEY = "fluid.anvilcraft_pigeon_plus.potion.of";
    private static final String LONG_KEY = "fluid.anvilcraft_pigeon_plus.potion.long";
    private static final String STRONG_KEY = "fluid.anvilcraft_pigeon_plus.potion.strong";

    // PotionContents.getName 直接拼接 descriptionId 与注册名，所以结尾的点不能省。
    private static final String POTION_NAME_PREFIX = "item.minecraft.potion.effect.";

    public PotionFluid(Fluid.Properties properties) {
        super(properties);
    }

    @Override
    public Component getDescription(FluidStack stack) {
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        if (contents == null || contents.potion().isEmpty()) {
            return super.getDescription();
        }
        Component base = contents.getName(POTION_NAME_PREFIX);
        return Component.translatable(FLAVORED_KEY, variantPrefix(contents.potion().get()), base);
    }

    // 原版把变种的 Potion.name 设成基名，靠注册名前缀才能区分。
    private static Component variantPrefix(Holder<Potion> potion) {
        if (PotionVariants.isLong(potion)) {
            return Component.translatable(LONG_KEY);
        }
        if (PotionVariants.isStrong(potion)) {
            return Component.translatable(STRONG_KEY);
        }
        return Component.empty();
    }

    @Override
    protected boolean canBeReplacedWith(
        FluidState state,
        BlockGetter level,
        BlockPos pos,
        FluidState other,
        Direction direction
    ) {
        return false;
    }

    @Override
    protected Vec3 getFlow(BlockGetter level, BlockPos pos, FluidState state) {
        return Vec3.ZERO;
    }

    @Override
    public int getTickDelay(LevelReader level) {
        return 0;
    }

    @Override
    public float getHeight(FluidState state, BlockGetter level, BlockPos pos) {
        return 0.0F;
    }

    @Override
    public float getOwnHeight(FluidState state) {
        return 0.0F;
    }

    @Override
    protected BlockState createLegacyBlock(FluidState state) {
        return Blocks.AIR.defaultBlockState();
    }

    @Override
    public boolean isSource(FluidState state) {
        return true;
    }

    @Override
    public boolean isFalling(FluidState state) {
        return false;
    }

    @Override
    public int getAmount(FluidState state) {
        return 8;
    }

    @Override
    public VoxelShape getShape(FluidState state, BlockGetter level, BlockPos pos) {
        return Blocks.AIR.defaultBlockState().getShape(level, pos);
    }
}
