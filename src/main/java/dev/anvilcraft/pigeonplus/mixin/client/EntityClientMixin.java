package dev.anvilcraft.pigeonplus.mixin.client;

import dev.anvilcraft.pigeonplus.client.renderer.block.StasisBeaconBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.util.StasisTimeFreezeManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityClientMixin {
    // 下落方块收到位置包时会直接改坐标，可能发生在客户端更新之后、渲染之前。
    @Inject(
        method = "moveOrInterpolateTo(Ljava/util/Optional;Ljava/util/Optional;Ljava/util/Optional;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void pigeonplus$holdFallingBlock(CallbackInfo ci) {
        if ((Object) this instanceof FallingBlockEntity falling && falling.level().isClientSide()
            && StasisTimeFreezeManager.isFrozen(falling)) {
            ci.cancel();
        }
    }

    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void pigeonplus$stasisEntityWhiteOutline(CallbackInfoReturnable<Integer> cir) {
        Entity entity = (Entity) (Object) this;
        if (StasisBeaconBlockEntityRenderer.hasStasisEffect(entity)) {
            cir.setReturnValue(0xFFFFFF);
        }
    }
}
