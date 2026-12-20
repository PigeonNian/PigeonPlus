package dev.anvilcraft.pigeonplus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.anvilcraft.pigeonplus.fluid.PotionBottleTypes;
import dev.anvilcraft.pigeonplus.fluid.PotionFluidUtil;
import dev.dubhe.anvilcraft.api.fluid.FluidHandlerWrapper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FluidHandlerWrapper.class)
public class FluidHandlerWrapperMixin {
    @ModifyExpressionValue(
        method = "drainToItem",
        at = @At(value = "FIELD", target = "Lnet/minecraft/world/item/Items;GLASS_BOTTLE:Lnet/minecraft/world/item/Item;")
    )
    private Item pigeonplus$acceptOwnBottles(Item original, @Local(argsOnly = true) ItemStack container) {
        return PotionBottleTypes.isEmptyBottle(container) ? container.getItem() : original;
    }

    @Inject(method = "determineFilledContainer", at = @At("HEAD"), cancellable = true)
    private static void pigeonplus$determinePotionBottle(
        FluidStack drained,
        ItemStack emptyContainer,
        CallbackInfoReturnable<ItemStack> cir
    ) {
        Item filled = PotionBottleTypes.filledFor(emptyContainer);
        if (filled == null) {
            return;
        }
        PotionContents contents = drained.is(Fluids.WATER) ? new PotionContents(Potions.WATER) : PotionFluidUtil.getContents(drained);
        if (contents == null || contents.potion().isEmpty()) {
            return;
        }
        ItemStack potion = new ItemStack(filled);
        potion.set(DataComponents.POTION_CONTENTS, contents);
        cir.setReturnValue(potion);
    }
}
