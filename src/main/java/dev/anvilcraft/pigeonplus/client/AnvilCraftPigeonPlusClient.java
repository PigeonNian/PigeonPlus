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
import dev.anvilcraft.pigeonplus.client.particle.NozzleParticleGroup;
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
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleResources;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.client.fluid.FluidTintSources;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;
import java.util.Objects;

@Mod(value = AnvilCraftPigeonPlus.MOD_ID, dist = Dist.CLIENT)
public class AnvilCraftPigeonPlusClient {
    public static final AddonClientConfig CLIENT_CONFIG = ConfigManager.register(AnvilCraftPigeonPlus.MOD_ID, AddonClientConfig::new);

    public AnvilCraftPigeonPlusClient(IEventBus modBus, ModContainer container) {
        // 方块实例在注册结束后才可用，排除规则必须赶在模型烘焙之前加载。
        AddonCubeSelection.enableOwnNamespace();
        // HIGHEST：必须早于 cube 模块在同一事件里的 LOWEST 烘焙，否则黑名单这一轮不生效。
        modBus.addListener(EventPriority.HIGHEST, this::onModifyBakingResult);
        modBus.addListener(this::onRegisterAdditionalModels);
        modBus.addListener(this::onRegisterBER);
        modBus.addListener(this::onClientSetup);
        modBus.addListener(this::onRegisterClientExtensions);
        modBus.addListener(this::onRegisterBlockColors);
        modBus.addListener(this::onRegisterFluidModels);
        modBus.addListener(this::onRegisterParticleProviders);
        modBus.addListener(NozzleParticleGroup::register);
        modBus.addListener(EventPriority.LOWEST, this::onRegisterHudLayers);
        NeoForge.EVENT_BUS.addListener(this::onItemTooltip);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onClientTickPre);
        NeoForge.EVENT_BUS.addListener(SlamIndicatorRenderer::extract);
        NeoForge.EVENT_BUS.addListener(this::onRenderLevelStage);
        NeoForge.EVENT_BUS.addListener(this::onRenderHand);
        NeoForge.EVENT_BUS.addListener(this::onLoggingOut);
    }

    /**
     * 客户端 tick 前置：处理需要赶在 {@code handleKeybinds} 之前完成的按键拦截。
     *
     * <p>{@code Minecraft#tick()} 的顺序是
     * {@code ClientHooks.fireClientTickPre()} → {@code handleKeybinds()}，
     * 所以在这里消费 E 键能有效阻止原版打开物品栏。
     */
    private void onClientTickPre(ClientTickEvent.Pre event) {
        SlamKeyHandler.handleInventoryKey();
    }

    private void onRenderLevelStage(RenderLevelStageEvent.AfterLevel event) {
        NozzleParticleGroup.drawBeforeFlames(event);
        NozzleExhaustRenderer.finishFrame(event);
        SlamIndicatorRenderer.render(event);
    }

    /**
     * 第一人称手部动画。
     *
     * <p>该事件在绘制手持物<strong>之前</strong>触发且带 PoseStack，
     * 所以在这里改位姿即可作用于随后绘制的手。
     *
     * <p>{@code equipProgress} 只透传给上勾拳：它用枢轴补偿（绕握把转），
     * 需要该值还原原版的手部基准平移；裂地重拳与火箭重拳的角度是按旧枢轴调定的，
     * 换枢轴会让那些数值的观感全变，故不传。
     *
     * <p>三个技能各管一段，靠技能互斥（{@code SkillGate}）保证不会同时生效。
     */
    private void onRenderHand(RenderHandEvent event) {
        float partialTick = event.getPartialTick();
        PoseStack poseStack = event.getPoseStack();
        InteractionHand hand = event.getHand();

        SlamHandAnimation.onRenderHand(poseStack, hand, partialTick);
        RocketPunchHandAnimation.onRenderHand(poseStack, hand, partialTick);
        UppercutHandAnimation.onRenderHand(poseStack, hand, partialTick, event.getEquipProgress());
    }

    /**
     * 断开连接时清空技能冷却镜像。
     *
     * <p>冷却表是静态的，不清会在切换到另一个服务器后残留上一个服务器的冷却时间。
     */
    private void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        SkillCooldowns.clearClient();
        // 命中/挥击动作是静态计时，不清会在切换世界后残留、闪一下
        RocketPunchAnimState.reset();
        UppercutClientState.reset();
    }

    private void onClientTick(ClientTickEvent.Post event) {
        NozzleSoundController.clientTick();
        RocketPunchClientState.clientTick();
        // 递减命中动作计时（命中是一瞬间的事件，需要自己记时长才能播完）
        RocketPunchAnimState.clientTick();
        UppercutClientState.clientTick();
        // 递减统一的技能冷却镜像（HUD 读它，与服务端放行判断同源）
        SkillCooldowns.clientTick();
        // 校准蓄力音效实例（自然播完 / 换维度后清理引用）
        RocketPunchChargeSoundController.clientTick();
        // 裂地重拳：检测落地并请求结算
        SeismicSlamClientState.clientTick();
        // 递减下砸动作计时（结算后仍要继续播完，故独立于 clientTick）
        SeismicSlamClientState.tickSlamSwing();
    }

    private void onItemTooltip(ItemTooltipEvent event) {
        AddonItemTooltipManager.addTooltip(event.getItemStack(), event.getToolTip(), event.getFlags());
    }

    /**
     * 模型烘焙前登记精确拾取黑名单。
     *
     * <p>放在这里而不是模组构造期，是因为黑名单需要方块实例，
     * 而构造期方块尚未注册（会抛 {@code unbound value}）。
     * 用 HIGHEST 优先级确保早于 cube 模块在同一事件里的 LOWEST 烘焙。
     */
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

    private void onRegisterBER(RegisterEvent event) {
        event.register(ClientRegistries.BLOCK_ENTITY_RENDERER, registry -> {
            renderer(registry, ModBlockEntities.BLENDER.get(), BlenderBlockEntityRenderer<BlenderBlockEntity>::new);
            renderer(registry, ModBlockEntities.ELECTRIC_BLENDER.get(), BlenderBlockEntityRenderer<ElectricBlenderBlockEntity>::new);
            renderer(registry, ModBlockEntities.ANVIL_PUMP.get(), AnvilPumpBlockEntityRenderer::new);
            renderer(registry, ModBlockEntities.FEED_SPREADER.get(), FeedSpreaderBlockEntityRenderer::new);
            renderer(registry, ModBlockEntities.STASIS_BEACON.get(), StasisBeaconBlockEntityRenderer::new);
            renderer(registry, ModBlockEntities.NOZZLE_EXHAUST.get(), NozzleExhaustBlockEntityRenderer::new);
            renderer(registry, ModBlockEntities.LARGE_FIREWORKS_ROCKET.get(), LargeFireworksRocketBlockEntityRenderer::new);
        });
    }

    private static <T extends BlockEntity, S extends BlockEntityRenderState> void renderer(
        RegisterEvent.RegisterHelper<BlockEntityRendererProvider<?, ?>> registry,
        BlockEntityType<T> type,
        BlockEntityRendererProvider<T, S> provider
    ) {
        registry.register(Objects.requireNonNull(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type)), provider);
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            HudTooltipManager.INSTANCE.registerBlockEntityTooltip(new StasisBeaconTooltipProvider());
            LargeCauldronRenderHooks.register(new NozzleCauldronAttachment());
        });
    }

    private void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerFluid(new ModClientFluidTypeExtensionImpl(0x6B8E3D, 24), AddonFluids.GASEOUS_BIOGAS);
        event.registerFluid(new ModClientFluidTypeExtensionImpl(0xD9F2FF, 48), AddonFluids.COMPRESSED_AIR);
        event.registerFluid(new ModClientFluidTypeExtensionImpl(0x6E5F2C, 20), AddonFluids.MIXED_BIOMASS);
        event.registerFluid(new ModClientFluidTypeExtensionImpl(AddonFluids.LIQUEFIED_BIOGAS_COLOR, 28), AddonFluids.LIQUEFIED_BIOGAS);
        event.registerFluid(new ModClientFluidTypeExtensionImpl(AddonFluids.LIQUID_OXYGEN_COLOR, 8), AddonFluids.LIQUID_OXYGEN);
        event.registerFluid(new ModClientFluidTypeExtensionImpl(AddonFluids.LIQUID_HYDROGEN_COLOR, 8), AddonFluids.LIQUID_HYDROGEN);
    }

    private void onRegisterFluidModels(RegisterFluidModelsEvent event) {
        event.register(AddonFluids.GASEOUS_BIOGAS, waterModel(FluidTintSources.constant(0xFF6B8E3D)));
        event.register(AddonFluids.COMPRESSED_AIR, waterModel(FluidTintSources.constant(0x66D9F2FF)));
        event.register(AddonFluids.MIXED_BIOMASS, waterModel(FluidTintSources.constant(0xFF6E5F2C)));
        event.register(AddonFluids.LIQUEFIED_BIOGAS,
            waterModel(FluidTintSources.constant(ARGB.color(0xD0, AddonFluids.LIQUEFIED_BIOGAS_COLOR))));
        event.register(AddonFluids.LIQUID_OXYGEN,
            waterModel(FluidTintSources.constant(ARGB.color(0x70, AddonFluids.LIQUID_OXYGEN_COLOR))));
        event.register(AddonFluids.LIQUID_HYDROGEN,
            waterModel(FluidTintSources.constant(ARGB.color(0x70, AddonFluids.LIQUID_HYDROGEN_COLOR))));
        event.register(AddonFluids.POTION, waterModel(new PotionFluidClientExtensions()));
        event.register(AddonFluids.LIQUID_CHOCOLATE, chocolateModel("liquid_chocolate"));
        event.register(AddonFluids.LIQUID_CHOCOLATE_DARK, chocolateModel("liquid_chocolate_dark"));
        event.register(AddonFluids.LIQUID_CHOCOLATE_WHITE, chocolateModel("liquid_chocolate_white"));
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

    private void onRegisterParticleProviders(RegisterEvent event) {
        event.register(ClientRegistries.PARTICLE_PROVIDER, registry -> {
            sprite(registry, AddonParticles.NOZZLE_IMPACT.get(), NozzleImpactParticle.Provider::new);
            sprite(registry, AddonParticles.NOZZLE_STEAM.get(), NozzleSteamParticle.Provider::new);
            sprite(registry, AddonParticles.ROLLING_PLASMA.get(), RollingPlasmaParticle.Provider::new);
            sprite(registry, AddonParticles.ROLLING_METHANE_PLASMA.get(), RollingPlasmaParticle.MethaneProvider::new);
            sprite(registry, AddonParticles.ROLLING_HYDROGEN_PLASMA.get(), RollingPlasmaParticle.HydrogenProvider::new);
        });
    }

    private static <T extends ParticleOptions> void sprite(
        RegisterEvent.RegisterHelper<ParticleProvider<?>> registry, ParticleType<T> type, ParticleResources.SpriteParticleRegistration<T> factory
    ) {
        registry.register(Objects.requireNonNull(BuiltInRegistries.PARTICLE_TYPE.getKey(type)),
            ParticleResources.instantiateSpriteParticleRegistration(type, factory));
    }

    private void onRegisterHudLayers(RegisterHudLayersEvent event) {
        event.registerAboveAll(AnvilCraftPigeonPlus.of("rocket_punch_charge"), RocketPunchChargeHud::render);
        event.registerAboveAll(AnvilCraftPigeonPlus.of("skill_cooldown"), SkillCooldownHud::render);
        event.registerAboveAll(AnvilCraftPigeonPlus.of("slam_damage"), SlamDamageHud::render);
        // 铁拳的蓄力时间与便携铁砧不同，两个进度条不能同时显示。
        event.wrapLayer(Identifier.fromNamespaceAndPath("anvilcraft", "anvil_hammer_use"), original -> graphics -> {
            var player = Minecraft.getInstance().player;
            if (player == null || !player.isUsingItem() || !DoomfistEnchantmentUtil.isDoomfistHammer(player.getUseItem())) {
                original.render(graphics);
            }
        });
    }
}
