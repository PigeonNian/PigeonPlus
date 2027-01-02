package dev.anvilcraft.pigeonplus.init;

import dev.anvilcraft.lib.v2.registrum.util.entry.ItemEntry;
import dev.anvilcraft.pigeonplus.data.AddonItemModelUtil;
import dev.dubhe.anvilcraft.util.registrater.ModelProviderUtil;
import net.minecraft.client.data.models.model.ItemModelUtils;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;

import static dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus.REGISTRUM;

public class AddonItems {
    static {
        REGISTRUM.defaultCreativeTab(AddonItemGroups.ADDON_ITEMS.getKey());
    }

    public static final ItemEntry<BucketItem> GASEOUS_BIOGAS_BUCKET = REGISTRUM.item(
            "gaseous_biogas_bucket",
            properties -> new BucketItem(AddonFluids.GASEOUS_BIOGAS.get(), properties)
        )
        .tag(Tags.Items.BUCKETS)
        .lang("Gaseous Biogas Bucket")
        .properties(properties -> properties.stacksTo(1).craftRemainder(Items.BUCKET))
        .model(ModelProviderUtil::bucketGassy)
        .register();

    public static final ItemEntry<BucketItem> LIQUEFIED_BIOGAS_BUCKET = REGISTRUM.item(
            "liquefied_biogas_bucket",
            properties -> new BucketItem(AddonFluids.LIQUEFIED_BIOGAS.get(), properties)
        )
        .tag(Tags.Items.BUCKETS)
        .lang("Liquefied Biogas Bucket")
        .properties(properties -> properties.stacksTo(1).craftRemainder(Items.BUCKET))
        .model(() -> (ctx, gen) -> AddonItemModelUtil.liquefiedGasBucket(gen, ctx.get(), AddonFluids.LIQUEFIED_BIOGAS_COLOR))
        .register();

    public static final ItemEntry<BucketItem> COMPRESSED_AIR_BUCKET = REGISTRUM.item(
            "compressed_air_bucket",
            properties -> new BucketItem(AddonFluids.COMPRESSED_AIR.get(), properties)
        )
        .tag(Tags.Items.BUCKETS)
        .lang("Compressed Air Bucket")
        .properties(properties -> properties.stacksTo(1).craftRemainder(Items.BUCKET))
        .model(ModelProviderUtil::bucketGassy)
        .register();

    public static final ItemEntry<BucketItem> MIXED_BIOMASS_BUCKET = REGISTRUM.item(
            "mixed_biomass_bucket",
            properties -> new BucketItem(AddonFluids.MIXED_BIOMASS.get(), properties)
        )
        .tag(Tags.Items.BUCKETS)
        .lang("Mixed Biomass Bucket")
        .properties(properties -> properties.stacksTo(1).craftRemainder(Items.BUCKET))
        .model(ModelProviderUtil::bucket)
        .register();

    public static final ItemEntry<BucketItem> LIQUID_OXYGEN_BUCKET = REGISTRUM.item(
            "liquid_oxygen_bucket",
            properties -> new BucketItem(AddonFluids.LIQUID_OXYGEN.get(), properties)
        )
        .tag(Tags.Items.BUCKETS)
        .lang("Liquid Oxygen Bucket")
        .properties(properties -> properties.stacksTo(1).craftRemainder(Items.BUCKET))
        .model(() -> (ctx, gen) -> AddonItemModelUtil.liquefiedGasBucket(gen, ctx.get(), AddonFluids.LIQUID_OXYGEN_COLOR))
        .register();

    public static final ItemEntry<BucketItem> LIQUID_HYDROGEN_BUCKET = REGISTRUM.item(
            "liquid_hydrogen_bucket",
            properties -> new BucketItem(AddonFluids.LIQUID_HYDROGEN.get(), properties)
        )
        .tag(Tags.Items.BUCKETS)
        .lang("Liquid Hydrogen Bucket")
        .properties(properties -> properties.stacksTo(1).craftRemainder(Items.BUCKET))
        .model(() -> (ctx, gen) -> AddonItemModelUtil.liquefiedGasBucket(gen, ctx.get(), AddonFluids.LIQUID_HYDROGEN_COLOR))
        .register();

    public static final ItemEntry<BucketItem> LIQUID_CHOCOLATE_BUCKET = REGISTRUM.item(
            "liquid_chocolate_bucket",
            properties -> new BucketItem(AddonFluids.LIQUID_CHOCOLATE.get(), properties)
        )
        .tag(Tags.Items.BUCKETS)
        .lang("Liquid Chocolate Bucket")
        .properties(properties -> properties.stacksTo(1).craftRemainder(Items.BUCKET))
        .model(() -> (ctx, gen) -> gen.itemModelOutput.accept(
            ctx.get(),
            ItemModelUtils.plainModel(ModelTemplates.FLAT_ITEM.create(
                ctx.get(), TextureMapping.layer0(new Material(ctx.getId().withPrefix("block/"))), gen.modelOutput))))
        .register();

    public static final ItemEntry<BucketItem> LIQUID_CHOCOLATE_WHITE_BUCKET = REGISTRUM.item(
            "liquid_chocolate_white_bucket",
            properties -> new BucketItem(AddonFluids.LIQUID_CHOCOLATE_WHITE.get(), properties)
        )
        .tag(Tags.Items.BUCKETS)
        .lang("White Liquid Chocolate Bucket")
        .properties(properties -> properties.stacksTo(1).craftRemainder(Items.BUCKET))
        .model(() -> (ctx, gen) -> gen.itemModelOutput.accept(
            ctx.get(),
            ItemModelUtils.plainModel(ModelTemplates.FLAT_ITEM.create(
                ctx.get(), TextureMapping.layer0(new Material(ctx.getId().withPrefix("block/"))), gen.modelOutput))))
        .register();

    public static final ItemEntry<BucketItem> LIQUID_CHOCOLATE_DARK_BUCKET = REGISTRUM.item(
            "liquid_chocolate_dark_bucket",
            properties -> new BucketItem(AddonFluids.LIQUID_CHOCOLATE_DARK.get(), properties)
        )
        .tag(Tags.Items.BUCKETS)
        .lang("Dark Liquid Chocolate Bucket")
        .properties(properties -> properties.stacksTo(1).craftRemainder(Items.BUCKET))
        .model(() -> (ctx, gen) -> gen.itemModelOutput.accept(
            ctx.get(),
            ItemModelUtils.plainModel(ModelTemplates.FLAT_ITEM.create(
                ctx.get(), TextureMapping.layer0(new Material(ctx.getId().withPrefix("block/"))), gen.modelOutput))))
        .register();

    public static final ItemEntry<Item> SPLASH_BOTTLE = REGISTRUM.item(
            "splash_bottle",
            Item::new
        )
        .lang("Splash Bottle")
        .properties(properties -> properties.stacksTo(64))
        .register();

    public static final ItemEntry<Item> LINGERING_BOTTLE = REGISTRUM.item(
            "lingering_bottle",
            Item::new
        )
        .lang("Lingering Bottle")
        .properties(properties -> properties.stacksTo(64))
        .register();

    public static void register() {
    }
}
