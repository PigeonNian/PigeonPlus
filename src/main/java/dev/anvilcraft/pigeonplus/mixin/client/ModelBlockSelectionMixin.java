package dev.anvilcraft.pigeonplus.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.anvilcraft.lib.v2.cube.client.SelectionPart;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.client.AddonCubeSelection;
import dev.anvilcraft.pigeonplus.client.selection.AddonModelSelectionDenylist;
import dev.dubhe.anvilcraft.client.selection.ModelBlockSelection;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(ModelBlockSelection.class)
public class ModelBlockSelectionMixin {
    @ModifyExpressionValue(method = "highlight(Lnet/neoforged/neoforge/client/event/ExtractBlockOutlineRenderStateEvent;"
        + "Lnet/minecraft/world/level/block/state/BlockState;)Z", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/resources/Identifier;getNamespace()Ljava/lang/String;"))
    private static String pigeonplus$includeAddonOutline(String namespace, @Local(argsOnly = true) BlockState state) {
        if (AnvilCraftPigeonPlus.MOD_ID.equals(namespace) && !AddonModelSelectionDenylist.usesOriginalOutline(state.getBlock())) {
            return "anvilcraft";
        }
        return namespace;
    }

    // 大型烟花等方块需要原版拾取范围，但准星仍应显示整机模型轮廓。
    @ModifyExpressionValue(method = "highlight(Lnet/neoforged/neoforge/client/event/ExtractBlockOutlineRenderStateEvent;"
        + "Lnet/minecraft/world/level/block/state/BlockState;)Z", at = @At(value = "INVOKE",
        target = "Ldev/anvilcraft/lib/v2/cube/client/CubeSelection;isTargetExcluded(Lnet/minecraft/world/level/block/state/BlockState;)Z"))
    private static boolean pigeonplus$allowOutline(boolean excluded, @Local(argsOnly = true) BlockState state) {
        return excluded && !AddonModelSelectionDenylist.excludesPicking(state.getBlock());
    }

    @Inject(method = "dynamic", at = @At("HEAD"), cancellable = true)
    private static void pigeonplus$excludeRenderer(ClientLevel level, BlockPos pos, float partialTick,
                                                   CallbackInfoReturnable<List<SelectionPart>> cir) {
        if (AddonModelSelectionDenylist.excludesBlockEntity(level.getBlockState(pos).getBlock())) {
            cir.setReturnValue(List.of());
        }
    }

    @Inject(method = "submitOutline", at = @At("TAIL"))
    private static void pigeonplus$recordOutline(ExtractBlockOutlineRenderStateEvent event, BlockPos pos, Vec3 offset,
                                                  List<?> prepared, CallbackInfo ci) {
        if (!prepared.isEmpty() && AnvilCraftPigeonPlus.MOD_ID.equals(
            BuiltInRegistries.BLOCK.getKey(event.getBlockState().getBlock()).getNamespace())) {
            event.getLevelRenderState().setRenderData(AddonCubeSelection.SUBMITTED_OUTLINE, pos.immutable());
        }
    }
}
