package dev.anvilcraft.pigeonplus.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "dev.dubhe.anvilcraft.client.selection.ModelSelectionBakery")
public class ModelSelectionBakeryMixin {
    @ModifyExpressionValue(method = "bake", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/resources/Identifier;getNamespace()Ljava/lang/String;"))
    private String pigeonplus$includeAddonModels(String namespace) {
        return AnvilCraftPigeonPlus.MOD_ID.equals(namespace) ? "anvilcraft" : namespace;
    }
}
