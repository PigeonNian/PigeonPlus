package dev.anvilcraft.pigeonplus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.anvilcraft.lib.v2.config.ConfigManager;
import dev.anvilcraft.pigeonplus.AddonClientConfig;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.block.entity.BlenderBlockEntity;
import dev.anvilcraft.pigeonplus.block.entity.ElectricBlenderBlockEntity;
import dev.anvilcraft.pigeonplus.block.entity.ModBlockEntities;
import dev.anvilcraft.pigeonplus.client.fluid.PotionFluidClientExtensions;
import dev.anvilcraft.pigeonplus.client.hud.RocketPunchChargeHud;
import dev.anvilcraft.pigeonplus.client.hud.SkillCooldownHud;
import dev.anvilcraft.pigeonplus.client.hud.SlamDamageHud;
import dev.anvilcraft.pigeonplus.client.particle.NozzleImpactParticle;
import dev.anvilcraft.pigeonplus.client.particle.NozzleSteamParticle;
import dev.anvilcraft.pigeonplus.client.particle.RollingPlasmaParticle;
import dev.anvilcraft.pigeonplus.client.render.RocketPunchHandAnimation;
import dev.anvilcraft.pigeonplus.client.render.SlamHandAnimation;
import dev.anvilcraft.pigeonplus.client.render.SlamIndicatorRenderer;
import dev.anvilcraft.pigeonplus.client.render.UppercutHandAnimation;
import dev.anvilcraft.pigeonplus.client.renderer.NozzleExhaustRenderer;
import dev.anvilcraft.pigeonplus.client.renderer.block.AnvilPumpBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.client.renderer.block.BlenderBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.client.renderer.block.FeedSpreaderBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.client.renderer.block.LargeFireworksRocketBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.client.renderer.block.NozzleCauldronAttachment;
import dev.anvilcraft.pigeonplus.client.renderer.block.NozzleExhaustBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.client.renderer.block.StasisBeaconBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.client.renderer.entity.LargeFireworksRocketRenderer;
import dev.anvilcraft.pigeonplus.client.selection.AddonModelSelectionDenylist;
import dev.anvilcraft.pigeonplus.client.sound.NozzleSoundController;
import dev.anvilcraft.pigeonplus.client.sound.RocketPunchChargeSoundController;
import dev.anvilcraft.pigeonplus.client.tooltip.AddonItemTooltipManager;
import dev.anvilcraft.pigeonplus.client.tooltip.StasisBeaconTooltipProvider;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.anvilcraft.pigeonplus.init.AddonParticles;
import dev.anvilcraft.pigeonplus.util.DoomfistEnchantmentUtil;
import dev.anvilcraft.pigeonplus.util.SkillCooldowns;
import dev.dubhe.anvilcraft.api.tooltip.HudTooltipManager;
import dev.dubhe.anvilcraft.client.renderer.blockentity.LargeCauldronRenderHooks;
import dev.dubhe.anvilcraft.util.ModClientFluidTypeExtensionImpl;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.client.fluid.FluidTintSources;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

@Mod(value = AnvilCraftPigeonPlus.MOD_ID, dist = Dist.CLIENT)
public class AnvilCraftPigeonPlusClient {
    public static final AddonClientConfig CLIENT_CONFIG = ConfigManager.register(AnvilCraftPigeonPlus.MOD_ID, AddonClientConfig::new);

    public AnvilCraftPigeonPlusClient(IEventBus modBus, ModContainer container) {
        AddonCubeSelection.enableOwnNamespace();
        modBus.addListener(EventPriority.HIGHEST, this::onModifyBakingResult);
        modBus.addListener(this::onRegisterAdditionalModels);
        modBus.addListener(this::onRegisterRenderers);
        modBus.addListener(this::onClientSetup);
        modBus.addListener(this::onRegisterClientExtensions);
        modBus.addListener(this::onRegisterBlockColors);
        modBus.addListener(this::onRegisterFluidModels);
        modBus.addListener(this::onRegisterParticleProviders);
        modBus.addListener(EventPriority.LOWEST, this::onRegisterGuiLayers);
        NeoForge.EVENT_BUS.addListener(this::onItemTooltip);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onClientTickPre);
        NeoForge.EVENT_BUS.addListener(SlamIndicatorRenderer::extract);
        NeoForge.EVENT_BUS.addListener(this::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(this::onRenderHand);
        NeoForge.EVENT_BUS.addListener(this::onLoggingOut);
    }

    private void onClientTickPre(ClientTickEvent.Pre event) {
        SlamKeyHandler.handleInventoryKey();
    }

    private void onRenderLevelStage(RenderLevelStageEvent.AfterLevel event) {
        NozzleExhaustRenderer.finishFrame(event);
        SlamIndicatorRenderer.render(event);
    }

    private void onRenderHand(RenderHandEvent event) {
        float partialTick = event.getPartialTick();
        PoseStack poseStack = event.getPoseStack();
        InteractionHand hand = event.getHand();

        SlamHandAnimation.onRenderHand(poseStack, hand, partialTick);
        RocketPunchHandAnimation.onRenderHand(poseStack, hand, partialTick);
        UppercutHandAnimation.onRenderHand(poseStack, hand, partialTick, event.getEquipProgress());
    }

    private void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        SkillCooldowns.clearClient();
        RocketPunchAnimState.reset();
        UppercutClientState.reset();
    }

    private void onClientTick(ClientTickEvent.Post event) {
        NozzleSoundController.clientTick();
        RocketPunchClientState.clientTick();
        RocketPunchAnimState.clientTick();
        UppercutClientState.clientTick();
        SkillCooldowns.clientTick();
        RocketPunchChargeSoundController.clientTick();
        SeismicSlamClientState.clientTick();
        SeismicSlamClientState.tickSlamSwing();
    }

    private void onItemTooltip(ItemTooltipEvent event) {
        AddonItemTooltipManager.addTooltip(event.getItemStack(), event.getToolTip(), event.getFlags());
    }

    private void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        AddonModelSelectionDenylist.reload(Minecraft.getInstance().getResourceManager());
        AddonCubeSelection.registerDynamicModels();
    }

    private void onRegisterAdditionalModels(ModelEvent.RegisterStandalone event) {
        event.register(BlenderBlockEntityRenderer.IRON,
            SimpleUnbakedStandaloneModel.blockStateModel(AnvilCraftPigeonPlus.of("block/blender/blender_head")));
        event.register(BlenderBlockEntityRenderer.BLAZE,
            SimpleUnbakedStandaloneModel.blockStateModel(AnvilCraftPigeonPlus.of("block/blender/blender_head_blaze")));
        event.register(AnvilPumpBlockEntityRenderer.PISTON,
            SimpleUnbakedStandaloneModel.blockStateModel(AnvilCraftPigeonPlus.of("block/anvil_pump_pistion")));
        event.register(NozzleCauldronAttachment.TOP,
            SimpleUnbakedStandaloneModel.blockStateModel(AnvilCraftPigeonPlus.of("block/large_cauldron_top")));
        event.register(NozzleCauldronAttachment.BOTTOM,
            SimpleUnbakedStandaloneModel.blockStateModel(AnvilCraftPigeonPlus.of("block/large_cauldron_bottom")));
        event.register(FeedSpreaderBlockEntityRenderer.BUCKET_MODEL,
            SimpleUnbakedStandaloneModel.blockStateModel(AnvilCraftPigeonPlus.of("block/feed_spreader_bucket")));
        event.register(FeedSpreaderBlockEntityRenderer.PISTON_MODEL,
            SimpleUnbakedStandaloneModel.blockStateModel(AnvilCraftPigeonPlus.of("block/feed_spreader_piston")));
        event.register(LargeFireworksRocketRenderer.LIT_BOTTOM,
            SimpleUnbakedStandaloneModel.blockStateModel(AnvilCraftPigeonPlus.of("block/lit_large_fireworks_rocket_bottom")));
    }

    private void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.BLENDER.get(), BlenderBlockEntityRenderer<BlenderBlockEntity>::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ELECTRIC_BLENDER.get(), BlenderBlockEntityRenderer<ElectricBlenderBlockEntity>::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ANVIL_PUMP.get(), AnvilPumpBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.FEED_SPREADER.get(), FeedSpreaderBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STASIS_BEACON.get(), StasisBeaconBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.NOZZLE_EXHAUST.get(), NozzleExhaustBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.LARGE_FIREWORKS_ROCKET.get(), LargeFireworksRocketBlockEntityRenderer::new);
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            HudTooltipManager.INSTANCE.registerBlockEntityTooltip(new StasisBeaconTooltipProvider());
            LargeCauldronRenderHooks.register(new NozzleCauldronAttachment());
        });
    }

    private void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new ModClientFluidTypeExtensionImpl(0x6B8E3D, 24), AddonFluids.GASEOUS_BIOGAS_TYPE);
        event.registerFluidType(new ModClientFluidTypeExtensionImpl(0xD9F2FF, 48), AddonFluids.COMPRESSED_AIR_TYPE);
        event.registerFluidType(new ModClientFluidTypeExtensionImpl(0x6E5F2C, 20), AddonFluids.MIXED_BIOMASS_TYPE);
        event.registerFluidType(new ModClientFluidTypeExtensionImpl(AddonFluids.LIQUEFIED_BIOGAS_COLOR, 28), AddonFluids.LIQUEFIED_BIOGAS_TYPE);
        event.registerFluidType(new ModClientFluidTypeExtensionImpl(AddonFluids.LIQUID_OXYGEN_COLOR, 8), AddonFluids.LIQUID_OXYGEN_TYPE);
        event.registerFluidType(new ModClientFluidTypeExtensionImpl(AddonFluids.LIQUID_HYDROGEN_COLOR, 8), AddonFluids.LIQUID_HYDROGEN_TYPE);
    }

    private void onRegisterFluidModels(RegisterFluidModelsEvent event) {
        event.register(waterModel(FluidTintSources.constant(0xFF6B8E3D)), AddonFluids.GASEOUS_BIOGAS);
        event.register(waterModel(FluidTintSources.constant(0x66D9F2FF)), AddonFluids.COMPRESSED_AIR);
        event.register(waterModel(FluidTintSources.constant(0xFF6E5F2C)),
            AddonFluids.MIXED_BIOMASS, AddonFluids.MIXED_BIOMASS_FLOWING);
        event.register(waterModel(FluidTintSources.constant(ARGB.color(0xD0, AddonFluids.LIQUEFIED_BIOGAS_COLOR))),
            AddonFluids.LIQUEFIED_BIOGAS, AddonFluids.LIQUEFIED_BIOGAS_FLOWING);
        event.register(waterModel(FluidTintSources.constant(ARGB.color(0x70, AddonFluids.LIQUID_OXYGEN_COLOR))),
            AddonFluids.LIQUID_OXYGEN, AddonFluids.LIQUID_OXYGEN_FLOWING);
        event.register(waterModel(FluidTintSources.constant(ARGB.color(0x70, AddonFluids.LIQUID_HYDROGEN_COLOR))),
            AddonFluids.LIQUID_HYDROGEN, AddonFluids.LIQUID_HYDROGEN_FLOWING);
        event.register(waterModel(new PotionFluidClientExtensions()), AddonFluids.POTION);
        event.register(chocolateModel("liquid_chocolate"),
            AddonFluids.LIQUID_CHOCOLATE, AddonFluids.LIQUID_CHOCOLATE_FLOWING);
        event.register(chocolateModel("liquid_chocolate_dark"),
            AddonFluids.LIQUID_CHOCOLATE_DARK, AddonFluids.LIQUID_CHOCOLATE_DARK_FLOWING);
        event.register(chocolateModel("liquid_chocolate_white"),
            AddonFluids.LIQUID_CHOCOLATE_WHITE, AddonFluids.LIQUID_CHOCOLATE_WHITE_FLOWING);
    }

    private static FluidModel.Unbaked waterModel(FluidTintSource tint) {
        return new FluidModel.Unbaked(new Material(Identifier.withDefaultNamespace("block/water_still")),
            new Material(Identifier.withDefaultNamespace("block/water_flow")), null, tint);
    }

    private static FluidModel.Unbaked chocolateModel(String name) {
        return new FluidModel.Unbaked(new Material(AnvilCraftPigeonPlus.of("block/" + name)),
            new Material(AnvilCraftPigeonPlus.of("block/" + name + "_flow")), null, FluidTintSources.constant(-1));
    }

    private void onRegisterBlockColors(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(state -> 0xFF6E5F2C), AddonBlocks.MIXED_BIOMASS_CAULDRON.get());
    }

    private void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(AddonParticles.NOZZLE_IMPACT.get(), NozzleImpactParticle.Provider::new);
        event.registerSpriteSet(AddonParticles.NOZZLE_STEAM.get(), NozzleSteamParticle.Provider::new);
        event.registerSpriteSet(AddonParticles.ROLLING_PLASMA.get(), RollingPlasmaParticle.Provider::new);
        event.registerSpriteSet(AddonParticles.ROLLING_METHANE_PLASMA.get(), RollingPlasmaParticle.MethaneProvider::new);
        event.registerSpriteSet(AddonParticles.ROLLING_HYDROGEN_PLASMA.get(), RollingPlasmaParticle.HydrogenProvider::new);
    }

    private void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(AnvilCraftPigeonPlus.of("rocket_punch_charge"), RocketPunchChargeHud::render);
        event.registerAboveAll(AnvilCraftPigeonPlus.of("skill_cooldown"), SkillCooldownHud::render);
        event.registerAboveAll(AnvilCraftPigeonPlus.of("slam_damage"), SlamDamageHud::render);
        // 铁拳的蓄力时间与便携铁砧不同，两个进度条不能同时显示。
        event.wrapLayer(Identifier.fromNamespaceAndPath("anvilcraft", "anvil_hammer_use"), original -> (graphics, deltaTracker) -> {
            var player = Minecraft.getInstance().player;
            if (player == null || !player.isUsingItem() || !DoomfistEnchantmentUtil.isDoomfistHammer(player.getUseItem())) {
                original.render(graphics, deltaTracker);
            }
        });
    }
}
