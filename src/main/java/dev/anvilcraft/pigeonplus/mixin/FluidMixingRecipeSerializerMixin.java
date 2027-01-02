package dev.anvilcraft.pigeonplus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(targets = "dev.dubhe.anvilcraft.recipe.FluidMixingRecipe$Serializer")
public class FluidMixingRecipeSerializerMixin {
    // 配料下限为 2，物品和流体产物共用此校验方法但下限为 0。
    @ModifyVariable(method = "validateSize", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private static int pigeonplus$allowSingleFluidIngredient(int minimum) {
        return minimum == 2 ? 1 : minimum;
    }
}
