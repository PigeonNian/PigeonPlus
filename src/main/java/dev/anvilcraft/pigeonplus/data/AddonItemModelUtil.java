package dev.anvilcraft.pigeonplus.data;

import dev.anvilcraft.lib.v2.registrum.providers.generators.RegistrumItemModelGenerator;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.renderer.item.ClientItem;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public final class AddonItemModelUtil {
    public static void oversizedItem(RegistrumItemModelGenerator generator, Item item, Identifier model) {
        generator.itemModelOutput.accept(
            item, ItemModelUtils.plainModel(model), new ClientItem.Properties(true, true, 1f));
    }

    // 桶身和液面共用物品图集，避免世界流体的半透明材质影响桶身和手持时的图层顺序。
    public static void liquefiedGasBucket(RegistrumItemModelGenerator generator, BucketItem bucket, int color) {
        Identifier model = generator.generateLayeredItem(bucket, TextureMapping.getItemTexture(Items.BUCKET),
            new Material(AnvilCraftPigeonPlus.of("item/liquefied_gas")));
        generator.itemModelOutput.accept(bucket,
            ItemModelUtils.tintedModel(model, ItemModelGenerators.BLANK_LAYER, ItemModelUtils.constantTint(color)));
    }

    private AddonItemModelUtil() {
    }
}
