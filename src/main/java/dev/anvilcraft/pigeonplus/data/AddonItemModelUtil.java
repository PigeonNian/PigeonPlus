package dev.anvilcraft.pigeonplus.data;

import dev.anvilcraft.lib.v2.registrum.providers.generators.RegistrumItemModelGenerator;
import dev.dubhe.anvilcraft.AnvilCraft;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.model.item.DynamicFluidContainerModel;

import java.util.Optional;

public final class AddonItemModelUtil {
    public static void oversizedItem(RegistrumItemModelGenerator generator, Item item, Identifier model) {
        generator.itemModelOutput.accept(
            item, ItemModelUtils.plainModel(model), new ClientItem.Properties(true, true, 1f));
    }

    // 桶内液体使用实色，世界中的液面仍按流体模型的透明度绘制。
    public static void opaqueBucket(RegistrumItemModelGenerator generator, BucketItem bucket) {
        var textures = new DynamicFluidContainerModel.Textures(
            Optional.empty(),
            Optional.of(new Material(AnvilCraft.of("block/bucket"), true)),
            Optional.of(new Material(ModelLocationUtils.decorateItemModelLocation("neoforge:mask/bucket_fluid_drip"))),
            Optional.empty()
        );
        generator.itemModelOutput.accept(bucket,
            new DynamicFluidContainerModel.Unbaked(textures, bucket.getContent(), false, true, true, true));
    }

    private AddonItemModelUtil() {
    }
}
