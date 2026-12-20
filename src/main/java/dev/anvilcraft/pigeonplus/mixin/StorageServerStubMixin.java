package dev.anvilcraft.pigeonplus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.anvilcraft.pigeonplus.fluid.PotionBottleTypes;
import dev.anvilcraft.pigeonplus.fluid.PotionFluidUtil;
import dev.dubhe.anvilcraft.rpc.StorageServerStub;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(StorageServerStub.class)
public class StorageServerStubMixin {
    @ModifyExpressionValue(
        method = "fillBucketFromStorage(Lnet/minecraft/server/level/ServerPlayer;"
            + "Ldev/dubhe/anvilcraft/rpc/StorageServerStub$StorageView;Lnet/neoforged/neoforge/fluids/FluidStack;"
            + "ZLnet/minecraft/world/inventory/AbstractContainerMenu;)"
            + "Ldev/dubhe/anvilcraft/rpc/StorageServerStub$FilledBucket;",
        at = @At(value = "FIELD", target = "Lnet/minecraft/world/item/Items;GLASS_BOTTLE:Lnet/minecraft/world/item/Item;")
    )
    private static Item pigeonplus$bottleFromCarried(Item original, @Local(argsOnly = true) AbstractContainerMenu menu) {
        ItemStack carried = menu.getCarried();
        return PotionBottleTypes.isEmptyBottle(carried) ? carried.getItem() : original;
    }

    @ModifyExpressionValue(
        method = "takeFluidBucketsIntoInventory",
        at = @At(value = "FIELD", target = "Lnet/minecraft/world/item/Items;GLASS_BOTTLE:Lnet/minecraft/world/item/Item;")
    )
    private static Item pigeonplus$bottleFromCarriedBatch(Item original, @Local(argsOnly = true) ServerPlayer player) {
        ItemStack carried = player.inventoryMenu.getCarried();
        return PotionBottleTypes.isEmptyBottle(carried) ? carried.getItem() : original;
    }

    @ModifyExpressionValue(
        method = "fillBucketFromStorage(Lnet/minecraft/server/level/ServerPlayer;"
            + "Ldev/dubhe/anvilcraft/rpc/StorageServerStub$StorageView;Lnet/neoforged/neoforge/fluids/FluidStack;"
            + "ZLnet/minecraft/world/inventory/AbstractContainerMenu;Z)"
            + "Ldev/dubhe/anvilcraft/rpc/StorageServerStub$FilledBucket;",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/item/Item;getDefaultInstance()Lnet/minecraft/world/item/ItemStack;"
        )
    )
    private static ItemStack pigeonplus$preferPotionBottle(
        ItemStack original,
        @Local(argsOnly = true) ServerPlayer player,
        @Local(argsOnly = true) AbstractContainerMenu menu,
        @Local(argsOnly = true) FluidStack fluid
    ) {
        if (original.isEmpty()) {
            return original;
        }
        // 水与药水都能装进本模组的空瓶：水出喷溅水瓶/滞留水瓶，药水出对应药水。
        if (!PotionFluidUtil.isPotion(fluid) && !fluid.is(Fluids.WATER)) {
            return original;
        }
        ItemStack carried = menu.getCarried();
        if (PotionBottleTypes.isEmptyBottle(carried)) {
            return carried.copyWithCount(1);
        }
        Inventory inventory = player.getInventory();
        ItemStack alternative = ItemStack.EMPTY;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.is(Items.GLASS_BOTTLE)) {
                return original;
            }
            if (alternative.isEmpty() && PotionBottleTypes.isEmptyBottle(stack)) {
                alternative = stack.copyWithCount(1);
            }
        }
        return alternative.isEmpty() ? original : alternative;
    }
}
