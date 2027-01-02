package dev.anvilcraft.pigeonplus.init;

import dev.anvilcraft.lib.v2.registrum.util.entry.BlockEntry;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.block.AddonLiquidCauldronBlock;
import dev.anvilcraft.pigeonplus.block.AirIntakeBlock;
import dev.anvilcraft.pigeonplus.block.AnvilPumpBlock;
import dev.anvilcraft.pigeonplus.block.BlenderBlock;
import dev.anvilcraft.pigeonplus.block.ElectricBlenderBlock;
import dev.anvilcraft.pigeonplus.block.FeedSpreaderBlock;
import dev.anvilcraft.pigeonplus.block.FilledCookiePillarBlock;
import dev.anvilcraft.pigeonplus.block.LargeCreamyBreadRollBlock;
import dev.anvilcraft.pigeonplus.block.LargeFireworksRocketBlock;
import dev.anvilcraft.pigeonplus.block.LargeTntBlock;
import dev.anvilcraft.pigeonplus.block.MixedBiomassCauldronBlock;
import dev.anvilcraft.pigeonplus.block.NozzleBlock;
import dev.anvilcraft.pigeonplus.block.NozzleLightBlock;
import dev.anvilcraft.pigeonplus.block.PigeonAnvilBlock;
import dev.anvilcraft.pigeonplus.block.RocketLaunchPadBlock;
import dev.anvilcraft.pigeonplus.block.RocketTankBlock;
import dev.anvilcraft.pigeonplus.block.StasisBeaconBlock;
import dev.anvilcraft.pigeonplus.block.state.LargeCreamyBreadRollPart;
import dev.anvilcraft.pigeonplus.block.state.LargeFireworksRocketPart;
import dev.dubhe.anvilcraft.block.item.FlexibleMultiPartBlockItem;
import dev.dubhe.anvilcraft.block.item.SimpleMultiPartBlockItem;
import dev.dubhe.anvilcraft.block.multipart.FlexibleMultiPartBlock;
import dev.dubhe.anvilcraft.block.multipart.SimpleMultiPartBlock;
import dev.dubhe.anvilcraft.block.state.Cube3x3PartHalf;
import dev.dubhe.anvilcraft.block.state.DirectionCube3x3PartHalf;
import dev.dubhe.anvilcraft.init.block.ModBlocks;
import dev.dubhe.anvilcraft.init.block.ModBlockTags;
import net.minecraft.core.Direction;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.registries.DeferredHolder;

import static dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus.REGISTRUM;

public class AddonBlocks {
    /** 纸块的顶/底面贴图。 */
    private static final ResourceLocation PAPER_BLOCK_END =
        AnvilCraftPigeonPlus.of("block/paper_block");
    /** 纸块的侧面贴图。 */
    private static final ResourceLocation PAPER_BLOCK_SIDE =
        AnvilCraftPigeonPlus.of("block/paper_block_side");

    static {
        REGISTRUM.defaultCreativeTab(AddonItemGroups.ADDON_ITEMS.getKey());
    }

    public static final BlockEntry<PigeonAnvilBlock> PIGEON_ANVIL = REGISTRUM
        .block("pigeon_anvil", PigeonAnvilBlock::new)
        .initialProperties(() -> Blocks.ANVIL)
        .properties(properties -> properties.noOcclusion().sound(SoundType.WOOL))
        .blockstate((ctx, provider) -> provider.getVariantBuilder(ctx.getEntry()).forAllStates(state ->
            ConfiguredModel.builder()
                .modelFile(provider.models().getExistingFile(ResourceLocation.fromNamespaceAndPath(
                    AnvilCraftPigeonPlus.MOD_ID,
                    "block/pigeon_anvil"
                )))
                .rotationY(anvilRotationY(state.getValue(PigeonAnvilBlock.FACING)))
                .build()))
        .item(BlockItem::new)
        .model((ctx, prov) -> prov.withExistingParent(ctx.getName(),
            ResourceLocation.fromNamespaceAndPath(AnvilCraftPigeonPlus.MOD_ID, "block/pigeon_anvil")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE, BlockTags.ANVIL)
        .register();

    private static final ResourceLocation BLENDER_BASE =
        AnvilCraftPigeonPlus.of("block/blender/pneumatic_blender");
    private static final ResourceLocation BLENDER_BASE_ACTIVE =
        AnvilCraftPigeonPlus.of("block/blender/pneumatic_blender_active");
    private static final ResourceLocation ELECTRIC_BLENDER_BASE =
        AnvilCraftPigeonPlus.of("block/blender/electric_blender");
    private static final ResourceLocation ELECTRIC_BLENDER_BASE_ACTIVE =
        AnvilCraftPigeonPlus.of("block/blender/electric_blender_active");

    public static final BlockEntry<BlenderBlock> BLENDER = REGISTRUM
        .block("blender", BlenderBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .blockstate((ctx, prov) -> prov.getVariantBuilder(ctx.getEntry()).forAllStates(state ->
            ConfiguredModel.builder()
                .modelFile(prov.models().getExistingFile(
                    state.getValue(BlenderBlock.WORKING) ? BLENDER_BASE_ACTIVE : BLENDER_BASE))
                .rotationY(rotationY(state.getValue(BlenderBlock.FACING)))
                .build()))
        .lang("Air Blender")
        .item(BlockItem::new)
        .model((ctx, prov) -> prov.withExistingParent(ctx.getName(), BLENDER_BASE))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<ElectricBlenderBlock> ELECTRIC_BLENDER = REGISTRUM
        .block("electric_blender", ElectricBlenderBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .blockstate((ctx, prov) -> prov.getVariantBuilder(ctx.getEntry()).forAllStates(state ->
            ConfiguredModel.builder()
                .modelFile(prov.models().getExistingFile(
                    state.getValue(BlenderBlock.WORKING) || state.getValue(ElectricBlenderBlock.HEATING)
                        ? ELECTRIC_BLENDER_BASE_ACTIVE
                        : ELECTRIC_BLENDER_BASE))
                .rotationY(rotationY(state.getValue(BlenderBlock.FACING)))
                .build()))
        .item(BlockItem::new)
        .model((ctx, prov) -> prov.withExistingParent(ctx.getName(), ELECTRIC_BLENDER_BASE))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<AnvilPumpBlock> ANVIL_PUMP = REGISTRUM
        .block("anvil_pump", AnvilPumpBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(properties -> properties.noOcclusion().sound(SoundType.METAL))
        .blockstate((ctx, provider) -> provider.getVariantBuilder(ctx.getEntry()).forAllStates(state -> ConfiguredModel.builder()
            .modelFile(provider.models().getExistingFile(ResourceLocation.fromNamespaceAndPath(
                AnvilCraftPigeonPlus.MOD_ID,
                "block/anvil_pump"
            )))
            .rotationY(pumpRotationY(state.getValue(AnvilPumpBlock.FACING)))
            .build()))
        .item(BlockItem::new)
        .model((ctx, prov) -> prov.withExistingParent(ctx.getName(),
            ResourceLocation.fromNamespaceAndPath(AnvilCraftPigeonPlus.MOD_ID, "block/anvil_pump_full")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<AirIntakeBlock> AIR_INTAKE = REGISTRUM
        .block("air_intake", AirIntakeBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(properties -> properties.noOcclusion().sound(SoundType.METAL))
        .blockstate((ctx, provider) -> provider.getVariantBuilder(ctx.getEntry()).forAllStates(state -> {
            int[] rotation = AirIntakeBlock.getModelRotation(state.getValue(AirIntakeBlock.ORIENTATION));
            return ConfiguredModel.builder()
                .modelFile(provider.models().getExistingFile(ResourceLocation.fromNamespaceAndPath(
                    AnvilCraftPigeonPlus.MOD_ID,
                    "block/air_intake"
                )))
                .rotationX(rotation[0])
                .rotationY(rotation[1])
                .build();
        }))
        .item(BlockItem::new)
        .model((ctx, prov) -> prov.withExistingParent(ctx.getName(),
                ResourceLocation.fromNamespaceAndPath(AnvilCraftPigeonPlus.MOD_ID, "block/air_intake"))
            .transforms()
            .transform(ItemDisplayContext.THIRD_PERSON_RIGHT_HAND).rotation(0, 45, 0).translation(0, -1.5F, 0).scale(0.35F).end()
            .transform(ItemDisplayContext.THIRD_PERSON_LEFT_HAND).rotation(0, 45, 0).translation(0, -1.5F, 0).scale(0.35F).end()
            .transform(ItemDisplayContext.FIRST_PERSON_RIGHT_HAND).rotation(0, 25, 0).translation(0, 1.6F, 0).scale(0.35F).end()
            .transform(ItemDisplayContext.FIRST_PERSON_LEFT_HAND).rotation(0, 25, 0).translation(0, 1.6F, 0).scale(0.35F).end()
            .transform(ItemDisplayContext.HEAD).translation(0, 8.8F, 0).scale(0.5F).end()
            .transform(ItemDisplayContext.GUI).rotation(30, 225, 0).scale(0.625F).end()
            .transform(ItemDisplayContext.GROUND).translation(0, 3, 0).scale(0.25F).end()
            .transform(ItemDisplayContext.FIXED).rotation(90, 0, 0).scale(0.5F).end()
            .end())
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<FeedSpreaderBlock> FEED_SPREADER = REGISTRUM
        .block("feed_spreader", FeedSpreaderBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(properties -> properties.noOcclusion().sound(SoundType.METAL))
        .blockstate((ctx, provider) -> provider.simpleBlock(
            ctx.getEntry(),
            provider.models().getExistingFile(ResourceLocation.fromNamespaceAndPath(
                AnvilCraftPigeonPlus.MOD_ID,
                "block/feed_spreader_bottom"
            ))
        ))
        .item(BlockItem::new)
        .model((ctx, prov) -> prov.withExistingParent(ctx.getName(),
            ResourceLocation.fromNamespaceAndPath(AnvilCraftPigeonPlus.MOD_ID, "block/feed_spreader_full")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<RocketLaunchPadBlock> ROCKET_LAUNCH_PAD = REGISTRUM
        .block("rocket_launch_pad", RocketLaunchPadBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(p -> p.noOcclusion().pushReaction(PushReaction.BLOCK))
        .blockstate((ctx, provider) -> provider.simpleBlock(ctx.getEntry(),
            provider.models().getExistingFile(AnvilCraftPigeonPlus.of("block/rocket_launch_pad"))))
        .simpleItem()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<Block> ROCKET_LANDING_LEG = REGISTRUM
        .block("rocket_landing_leg", Block::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(p -> p.noOcclusion().pushReaction(PushReaction.BLOCK))
        .blockstate((ctx, provider) -> provider.simpleBlock(ctx.getEntry(),
            provider.models().getExistingFile(AnvilCraftPigeonPlus.of("block/rocket_landing_leg"))))
        .simpleItem()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<Block> ROCKET_CONTROLLER = REGISTRUM
        .block("rocket_controller", Block::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(p -> p.noOcclusion().pushReaction(PushReaction.BLOCK))
        .blockstate((ctx, provider) -> provider.simpleBlock(ctx.getEntry(),
            provider.models().getExistingFile(AnvilCraftPigeonPlus.of("block/rocket_controller"))))
        .simpleItem()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<RocketTankBlock> ROCKET_TANK = REGISTRUM
        .block("rocket_tank", RocketTankBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(p -> p.noOcclusion().pushReaction(PushReaction.BLOCK).isViewBlocking((state, level, pos) -> false))
        .blockstate((ctx, provider) -> provider.getVariantBuilder(ctx.getEntry()).forAllStates(state ->
            ConfiguredModel.builder().modelFile(provider.models().getExistingFile(AnvilCraftPigeonPlus.of(
                state.getValue(RocketTankBlock.PART) == Cube3x3PartHalf.MID_CENTER ? "block/rocket_tank" : "block/nozzle_part"
            ))).build()))
        .loot(SimpleMultiPartBlock::loot)
        .item(SimpleMultiPartBlockItem<Cube3x3PartHalf>::new)
        .model((ctx, prov) -> prov.withExistingParent(ctx.getName(), AnvilCraftPigeonPlus.of("block/rocket_tank")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<NozzleBlock> NOZZLE = REGISTRUM
        .block("nozzle", NozzleBlock::new)
        .initialProperties(() -> Blocks.IRON_BLOCK)
        .properties(properties -> properties
            .noOcclusion()
            .sound(SoundType.METAL)
            .forceSolidOn()
            .explosionResistance(1200.0F))
        .blockstate((ctx, provider) -> provider.getVariantBuilder(ctx.getEntry()).forAllStates(state ->
            ConfiguredModel.builder()
                .modelFile(provider.models().getExistingFile(ResourceLocation.fromNamespaceAndPath(
                    AnvilCraftPigeonPlus.MOD_ID,
                    state.getValue(NozzleBlock.PART) == DirectionCube3x3PartHalf.MID_CENTER
                        ? "block/nozzle"
                        : "block/nozzle_part"
                )))
                .rotationX(nozzleRotationX(state.getValue(NozzleBlock.FACING)))
                .rotationY(rotationY(state.getValue(NozzleBlock.FACING)))
                .build()))
        .loot(FlexibleMultiPartBlock::loot)
        .item(FlexibleMultiPartBlockItem<DirectionCube3x3PartHalf, DirectionProperty, Direction>::new)
            .model((ctx, prov) -> prov.withExistingParent(ctx.getName(),
                ResourceLocation.fromNamespaceAndPath(AnvilCraftPigeonPlus.MOD_ID, "block/nozzle")))
            .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    // 空区段不会存储标记为空气的方块，因此仅复用空气的空形状和不可见渲染。
    public static final BlockEntry<NozzleLightBlock> NOZZLE_LIGHT = REGISTRUM
        .block("nozzle_light", NozzleLightBlock::new)
        .properties(properties -> properties
            .replaceable()
            .noCollission()
            .noOcclusion()
            .noLootTable()
            .pushReaction(PushReaction.DESTROY)
            .lightLevel(state -> LightEngine.MAX_LEVEL))
        .tag(BlockTags.REPLACEABLE)
        .blockstate((ctx, provider) -> provider.simpleBlock(ctx.getEntry(),
            provider.models().getExistingFile(ResourceLocation.withDefaultNamespace("block/air"))))
        .register();

    public static final BlockEntry<StasisBeaconBlock> STASIS_BEACON = REGISTRUM
        .block("stasis_beacon", StasisBeaconBlock::new)
        .initialProperties(() -> Blocks.BEACON)
        .properties(properties -> properties.isValidSpawn(Blocks::never))
        .blockstate((ctx, provider) -> provider.getVariantBuilder(ctx.getEntry()).forAllStates(state ->
            ConfiguredModel.builder()
                .modelFile(provider.models().getExistingFile(ResourceLocation.fromNamespaceAndPath(
                    AnvilCraftPigeonPlus.MOD_ID,
                    "block/stasis_beacon"
                )))
                .build()))
        .item(BlockItem::new)
            .model((ctx, prov) -> prov.withExistingParent(ctx.getName(),
                ResourceLocation.fromNamespaceAndPath(AnvilCraftPigeonPlus.MOD_ID, "block/stasis_beacon")))
            .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<MixedBiomassCauldronBlock> MIXED_BIOMASS_CAULDRON = REGISTRUM
        .block("mixed_biomass_cauldron", MixedBiomassCauldronBlock::new)
        .initialProperties(() -> Blocks.CAULDRON)
        .blockstate((ctx, prov) -> prov.getVariantBuilder(ctx.getEntry()).forAllStates(state ->
            ConfiguredModel.builder()
                .modelFile(prov.models().getExistingFile(ResourceLocation.fromNamespaceAndPath(
                    AnvilCraftPigeonPlus.MOD_ID,
                    "block/mixed_biomass_cauldron_%s".formatted(
                        state.getValue(MixedBiomassCauldronBlock.LEVEL) == 4
                            ? "full"
                            : "level" + state.getValue(MixedBiomassCauldronBlock.LEVEL)
                    )
                )))
                .build()))
        .loot((tables, block) -> tables.dropOther(block, Items.CAULDRON))
        .tag(BlockTags.MINEABLE_WITH_PICKAXE, BlockTags.CAULDRONS)
        .onRegister(block -> Item.BY_BLOCK.put(block, Items.CAULDRON))
        .register();

    public static final BlockEntry<AddonLiquidCauldronBlock> LIQUID_CHOCOLATE_CAULDRON = liquidCauldron(
        "liquid_chocolate",
        AddonInteractionMap.LIQUID_CHOCOLATE
    );

    public static final BlockEntry<AddonLiquidCauldronBlock> LIQUID_CHOCOLATE_DARK_CAULDRON = liquidCauldron(
        "liquid_chocolate_dark",
        AddonInteractionMap.LIQUID_CHOCOLATE_DARK
    );

    public static final BlockEntry<AddonLiquidCauldronBlock> LIQUID_CHOCOLATE_WHITE_CAULDRON = liquidCauldron(
        "liquid_chocolate_white",
        AddonInteractionMap.LIQUID_CHOCOLATE_WHITE
    );

    private static BlockEntry<AddonLiquidCauldronBlock> liquidCauldron(
        String name,
        CauldronInteraction.InteractionMap interactions
    ) {
        return REGISTRUM
            .block(name + "_cauldron", properties -> new AddonLiquidCauldronBlock(properties, interactions))
            .initialProperties(() -> Blocks.CAULDRON)
            .blockstate((ctx, prov) -> prov.getVariantBuilder(ctx.getEntry()).forAllStates(state ->
                ConfiguredModel.builder()
                    .modelFile(prov.models().getExistingFile(ResourceLocation.fromNamespaceAndPath(
                        AnvilCraftPigeonPlus.MOD_ID,
                        "block/%s_cauldron_%s".formatted(
                            name,
                            state.getValue(AddonLiquidCauldronBlock.LEVEL) == 4
                                ? "full"
                                : "level" + state.getValue(AddonLiquidCauldronBlock.LEVEL)
                        )
                    )))
                    .build()))
            .loot((tables, block) -> tables.dropOther(block, Items.CAULDRON))
            .tag(BlockTags.MINEABLE_WITH_PICKAXE, BlockTags.CAULDRONS)
            .onRegister(block -> Item.BY_BLOCK.put(block, Items.CAULDRON))
            .register();
    }

    public static final BlockEntry<FilledCookiePillarBlock> CHOCOLATE_COOKIE_PILLAR =
        filledCookiePillar("chocolate_cookie_pillar", AddonFluids.LIQUID_CHOCOLATE);

    public static final BlockEntry<FilledCookiePillarBlock> DARK_CHOCOLATE_COOKIE_PILLAR =
        filledCookiePillar("dark_chocolate_cookie_pillar", AddonFluids.LIQUID_CHOCOLATE_DARK);

    public static final BlockEntry<FilledCookiePillarBlock> WHITE_CHOCOLATE_COOKIE_PILLAR =
        filledCookiePillar("white_chocolate_cookie_pillar", AddonFluids.LIQUID_CHOCOLATE_WHITE);

    private static BlockEntry<FilledCookiePillarBlock> filledCookiePillar(
        String name,
        DeferredHolder<Fluid, BaseFlowingFluid.Source> fluid
    ) {
        return REGISTRUM
            .block(name, properties -> new FilledCookiePillarBlock(properties, fluid.get()))
            .properties(properties -> properties
                .mapColor(MapColor.NETHER)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .strength(0.4F)
                .sound(SoundType.NETHERRACK))
            .blockstate((ctx, prov) -> {
                var model = prov.models().getExistingFile(AnvilCraftPigeonPlus.of("block/" + name));
                prov.getVariantBuilder(ctx.getEntry()).forAllStates(state -> {
                    Direction.Axis axis = state.getValue(FilledCookiePillarBlock.AXIS);
                    return ConfiguredModel.builder()
                        .modelFile(model)
                        .rotationX(axis == Direction.Axis.Y ? 0 : 90)
                        .rotationY(axis == Direction.Axis.X ? 90 : 0)
                        .build();
                });
            })
            .lang(chocolateLangName(name))
            .loot((tables, block) -> tables.dropOther(block, ModBlocks.COOKIE_PILLAR.get()))
            .tag(BlockTags.MINEABLE_WITH_PICKAXE)
            .register();
    }

    private static String chocolateLangName(String name) {
        return switch (name) {
            case "dark_chocolate_cookie_pillar" -> "Dark Chocolate Sandwich Cookie Pillar";
            case "white_chocolate_cookie_pillar" -> "White Chocolate Sandwich Cookie Pillar";
            default -> "Chocolate Sandwich Cookie Pillar";
        };
    }

    public static final BlockEntry<LargeFireworksRocketBlock> LARGE_FIREWORKS_ROCKET = REGISTRUM
        .block("large_fireworks_rocket", LargeFireworksRocketBlock::new)
        .initialProperties(() -> Blocks.WHITE_WOOL)
        .properties(properties -> properties
            .sound(SoundType.WOOL)
            .noOcclusion()
            .isViewBlocking((state, level, pos) -> false))
        .blockstate((ctx, provider) -> provider.getVariantBuilder(ctx.getEntry()).forAllStates(state ->
            ConfiguredModel.builder()
                .modelFile(provider.models().getExistingFile(AnvilCraftPigeonPlus.of(
                    "block/large_fireworks_rocket_" + state.getValue(LargeFireworksRocketBlock.PART).getModelName())))
                .rotationY(rotationY(state.getValue(LargeFireworksRocketBlock.FACING)))
                .build()))
        .loot(SimpleMultiPartBlock::loot)
        .item(SimpleMultiPartBlockItem<LargeFireworksRocketPart>::new)
        .model((ctx, prov) -> prov.withExistingParent(
            ctx.getName(), AnvilCraftPigeonPlus.of("item/large_fireworks_rocket_model")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<LargeTntBlock> LARGE_TNT = REGISTRUM
        .block("large_tnt", LargeTntBlock::new)
        .lang("Large TNT")
        .initialProperties(() -> Blocks.TNT)
        .properties(properties -> properties
            .noOcclusion()
            // 多部件方块被活塞推走任何一件都会让整块结构判成不完整而直接崩掉，故彻底禁止推动
            .pushReaction(PushReaction.BLOCK)
            .isViewBlocking((state, level, pos) -> false))
        .blockstate((ctx, provider) -> provider.getVariantBuilder(ctx.getEntry()).forAllStates(state ->
            ConfiguredModel.builder()
                .modelFile(provider.models().getExistingFile(AnvilCraftPigeonPlus.of(
                    "block/" + LargeTntBlock.getModelName(state))))
                .build()))
        .loot(SimpleMultiPartBlock::loot)
        .item(SimpleMultiPartBlockItem<Cube3x3PartHalf>::new)
        .model((ctx, prov) -> prov.withExistingParent(
            ctx.getName(), AnvilCraftPigeonPlus.of("block/large_tnt")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE)
        .register();

    public static final BlockEntry<LargeCreamyBreadRollBlock> LARGE_CREAMY_BREAD_ROLL = REGISTRUM
        .block("large_creamy_bread_roll", LargeCreamyBreadRollBlock::new)
        .initialProperties(() -> Blocks.WHITE_WOOL)
        .properties(properties -> properties
            .sound(SoundType.WOOL)
            .noOcclusion()
            // 多部件方块被活塞推走任何一件都会让整块结构判成不完整而直接崩掉，故彻底禁止推动
            .pushReaction(PushReaction.BLOCK)
            .isViewBlocking((state, level, pos) -> false))
        .blockstate((ctx, provider) -> provider.getVariantBuilder(ctx.getEntry()).forAllStates(state ->
            ConfiguredModel.builder()
                .modelFile(provider.models().getExistingFile(AnvilCraftPigeonPlus.of(
                    "block/" + LargeCreamyBreadRollBlock.getModelName(state))))
                .rotationX(breadRollRotationX(state.getValue(LargeCreamyBreadRollBlock.FACING)))
                .rotationY(rotationY(state.getValue(LargeCreamyBreadRollBlock.FACING)))
                .build()))
        .loot(FlexibleMultiPartBlock::loot)
        .item(FlexibleMultiPartBlockItem<LargeCreamyBreadRollPart, DirectionProperty, Direction>::new)
        .model((ctx, prov) -> prov.withExistingParent(
            ctx.getName(), AnvilCraftPigeonPlus.of("block/large_creamy_bread_roll")))
        .build()
        .tag(BlockTags.MINEABLE_WITH_PICKAXE, ModBlockTags.ANVIL_HAMMER_DENYLIST)
        .register();

    public static final BlockEntry<Block> PAPER_BLOCK = REGISTRUM
        .block("paper_block", Block::new)
        .initialProperties(() -> Blocks.WHITE_WOOL)
        .blockstate((ctx, provider) -> provider.simpleBlock(
            ctx.getEntry(),
            provider.models().getExistingFile(AnvilCraftPigeonPlus.of("block/paper_block"))))
        .item(BlockItem::new)
        .model((ctx, prov) -> prov.withExistingParent(
            ctx.getName(), AnvilCraftPigeonPlus.of("block/paper_block")))
        .build()
        .tag(BlockTags.WOOL)
        .register();

    public static final BlockEntry<StairBlock> PAPER_BLOCK_STAIRS = REGISTRUM
        .block("paper_block_stairs", properties ->
            new StairBlock(PAPER_BLOCK.get().defaultBlockState(), properties))
        .initialProperties(() -> Blocks.WHITE_WOOL)
        .blockstate((ctx, provider) -> provider.stairsBlock(
            ctx.getEntry(), PAPER_BLOCK_SIDE, PAPER_BLOCK_END, PAPER_BLOCK_END))
        .item(BlockItem::new)
        .model((ctx, prov) -> prov.withExistingParent(
            ctx.getName(), AnvilCraftPigeonPlus.of("block/paper_block_stairs")))
        .build()
        .tag(BlockTags.WOOL)
        .register();

    public static final BlockEntry<SlabBlock> PAPER_BLOCK_SLAB = REGISTRUM
        .block("paper_block_slab", SlabBlock::new)
        .initialProperties(() -> Blocks.WHITE_WOOL)
        .blockstate((ctx, provider) -> provider.slabBlock(
            ctx.getEntry(),
            AnvilCraftPigeonPlus.of("block/paper_block"),
            PAPER_BLOCK_SIDE, PAPER_BLOCK_END, PAPER_BLOCK_END))
        .loot((tables, block) -> tables.add(block, tables.createSlabItemTable(block)))
        .item(BlockItem::new)
        .model((ctx, prov) -> prov.withExistingParent(
            ctx.getName(), AnvilCraftPigeonPlus.of("block/paper_block_slab")))
        .build()
        .tag(BlockTags.WOOL)
        .register();

    public static void register() {
    }

    private static int rotationY(Direction direction) {
        return switch (direction) {
            case EAST -> 90;
            case SOUTH -> 180;
            case WEST -> 270;
            default -> 0;
        };
    }

    private static int pumpRotationY(Direction direction) {
        return switch (direction) {
            case WEST -> 90;
            case NORTH -> 180;
            case EAST -> 270;
            default -> 0;
        };
    }

    private static int anvilRotationY(Direction direction) {
        return switch (direction) {
            case EAST -> 270;
            case SOUTH -> 0;
            case WEST -> 90;
            default -> 180;
        };
    }

    private static int breadRollRotationX(Direction direction) {
        return switch (direction) {
            case UP -> 90;
            case DOWN -> 270;
            default -> 0;
        };
    }

    private static int nozzleRotationX(Direction direction) {
        return switch (direction) {
            case DOWN -> 180;
            case UP -> 0;
            default -> 90;
        };
    }
}
