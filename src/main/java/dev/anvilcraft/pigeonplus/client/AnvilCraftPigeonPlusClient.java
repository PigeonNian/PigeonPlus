package dev.anvilcraft.pigeonplus.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.anvilcraft.pigeonplus.AddonClientConfig;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.lib.v2.config.ConfigManager;
import dev.anvilcraft.pigeonplus.block.entity.BlenderBlockEntity;
import dev.anvilcraft.pigeonplus.block.entity.ElectricBlenderBlockEntity;
import dev.anvilcraft.pigeonplus.block.entity.ModBlockEntities;
import dev.anvilcraft.pigeonplus.client.hud.RocketPunchChargeHud;
import dev.anvilcraft.pigeonplus.client.hud.SkillCooldownHud;
import dev.anvilcraft.pigeonplus.client.hud.SlamDamageHud;
import dev.anvilcraft.pigeonplus.client.render.RocketPunchHandAnimation;
import dev.anvilcraft.pigeonplus.client.render.SlamHandAnimation;
import dev.anvilcraft.pigeonplus.client.render.SlamIndicatorRenderer;
import dev.anvilcraft.pigeonplus.client.render.UppercutHandAnimation;
import dev.anvilcraft.pigeonplus.client.particle.NozzleImpactParticle;
import dev.anvilcraft.pigeonplus.client.particle.NozzleSteamParticle;
import dev.anvilcraft.pigeonplus.client.particle.RollingPlasmaParticle;
import dev.anvilcraft.pigeonplus.client.renderer.NozzleExhaustRenderer;
import dev.anvilcraft.pigeonplus.client.renderer.block.AnvilPumpBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.client.renderer.block.BlenderBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.client.renderer.block.FeedSpreaderBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.client.fluid.PotionFluidClientExtensions;
import dev.anvilcraft.pigeonplus.client.renderer.block.NozzleExhaustBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.client.renderer.block.LargeFireworksRocketBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.client.renderer.block.StasisBeaconBlockEntityRenderer;
import dev.anvilcraft.pigeonplus.client.selection.AddonModelBlockSelection;
import dev.anvilcraft.pigeonplus.client.selection.AddonModelSelectionDenylist;
import dev.anvilcraft.pigeonplus.client.sound.NozzleSoundController;import dev.anvilcraft.pigeonplus.client.sound.RocketPunchChargeSoundController;
import dev.anvilcraft.pigeonplus.client.tooltip.AddonItemTooltipManager;
import dev.anvilcraft.pigeonplus.client.tooltip.StasisBeaconTooltipProvider;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.anvilcraft.pigeonplus.init.AddonItems;
import dev.anvilcraft.pigeonplus.init.AddonParticles;
import dev.anvilcraft.pigeonplus.util.DoomfistEnchantmentUtil;
import dev.anvilcraft.pigeonplus.util.SkillCooldowns;
import dev.dubhe.anvilcraft.util.ModClientFluidTypeExtensionImpl;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.model.DynamicFluidContainerModel;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import dev.dubhe.anvilcraft.api.tooltip.HudTooltipManager;

@Mod(value = AnvilCraftPigeonPlus.MOD_ID, dist = Dist.CLIENT)
public class AnvilCraftPigeonPlusClient {
    public static final AddonClientConfig CLIENT_CONFIG = ConfigManager.register(AnvilCraftPigeonPlus.MOD_ID, AddonClientConfig::new);

    public AnvilCraftPigeonPlusClient(IEventBus modBus, ModContainer container) {
        // 必须早于 ModelEvent.ModifyBakingResult：anvillib 的 cube 模块在该事件里
        // 烘焙 ModelSelections 快照，登记晚了本轮就没有本模组的模型几何，
        // 精确拾取与准星描边都要等下次资源重载才生效。
        // 这里只登记命名空间——它只用字符串，构造期调用安全；
        // 需要方块实例的黑名单必须等注册完成，见 onModifyBakingResult。
        AddonCubeSelection.enableOwnNamespace();
        // HIGHEST：必须早于 cube 模块在同一事件里的 LOWEST 烘焙，否则黑名单这一轮不生效。
        modBus.addListener(EventPriority.HIGHEST, this::onModifyBakingResult);
        modBus.addListener(AddonModelBlockSelection::reload);
        modBus.addListener(this::onRegisterAdditionalModels);
        modBus.addListener(this::onRegisterBER);
        modBus.addListener(NozzleExhaustRenderer::registerShader);
        modBus.addListener(this::onClientSetup);
        modBus.addListener(this::onRegisterClientExtensions);
        modBus.addListener(this::onRegisterBlockColors);
        modBus.addListener(this::onRegisterItemColors);
        modBus.addListener(this::onRegisterParticleProviders);
        modBus.addListener(this::onRegisterGuiLayers);
        NeoForge.EVENT_BUS.addListener(this::onItemTooltip);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onClientTickPre);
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

    /**
     * 在世界中绘制指向性裂地重拳的地面扇形指示器。
     *
     * <p>用 {@code AFTER_LEVEL} 阶段：此时世界已经画完、深度缓冲可用，
     * 画在贴地的位置才不会被地形遮挡或穿插。
     */
    private void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        NozzleExhaustRenderer.finishFrame(event.getModelViewMatrix());
        SlamIndicatorRenderer.render(
            event.getPoseStack(),
            event.getModelViewMatrix(),
            event.getCamera().getPosition()
        );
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
        AddonItemTooltipManager.addTooltip(event.getItemStack(), event.getToolTip());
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
        AddonCubeSelection.excludeFromPrecisePicking();
    }

    private void onRegisterAdditionalModels(ModelEvent.RegisterAdditional event) {
        ResourceLocation blenderHead = ResourceLocation.fromNamespaceAndPath(
            AnvilCraftPigeonPlus.MOD_ID, "block/blender/blender_head");
        ResourceLocation blenderHeadBlaze = ResourceLocation.fromNamespaceAndPath(
            AnvilCraftPigeonPlus.MOD_ID, "block/blender/blender_head_blaze");
        ResourceLocation anvilPumpPiston = ResourceLocation.fromNamespaceAndPath(
            AnvilCraftPigeonPlus.MOD_ID, "block/anvil_pump_pistion");
        ResourceLocation largeCauldronTop = ResourceLocation.fromNamespaceAndPath(
            AnvilCraftPigeonPlus.MOD_ID, "block/large_cauldron_top");
        ResourceLocation largeCauldronBottom = ResourceLocation.fromNamespaceAndPath(
            AnvilCraftPigeonPlus.MOD_ID, "block/large_cauldron_bottom");
        ResourceLocation feedSpreaderBucket = ResourceLocation.fromNamespaceAndPath(
            AnvilCraftPigeonPlus.MOD_ID, "block/feed_spreader_bucket");
        ResourceLocation feedSpreaderPiston = ResourceLocation.fromNamespaceAndPath(
            AnvilCraftPigeonPlus.MOD_ID, "block/feed_spreader_piston");
        // 点燃后实体用的底段模型。它不是任何方块状态的模型，所以要单独登记，
        // 否则实体渲染器取不到、箭体下半段会消失。
        ResourceLocation litLargeFireworksRocketBottom = ResourceLocation.fromNamespaceAndPath(
            AnvilCraftPigeonPlus.MOD_ID, "block/lit_large_fireworks_rocket_bottom");
        event.register(new ModelResourceLocation(blenderHead, "standalone"));
        event.register(new ModelResourceLocation(blenderHeadBlaze, "standalone"));
        event.register(new ModelResourceLocation(anvilPumpPiston, "standalone"));
        event.register(new ModelResourceLocation(largeCauldronTop, "standalone"));
        event.register(new ModelResourceLocation(largeCauldronBottom, "standalone"));
        event.register(new ModelResourceLocation(feedSpreaderBucket, "standalone"));
        event.register(new ModelResourceLocation(feedSpreaderPiston, "standalone"));
        event.register(ModelResourceLocation.standalone(litLargeFireworksRocketBottom));
    }

    private void onRegisterBER(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.BLENDER.get(), BlenderBlockEntityRenderer<BlenderBlockEntity>::new);
        event.registerBlockEntityRenderer(
            ModBlockEntities.ELECTRIC_BLENDER.get(), BlenderBlockEntityRenderer<ElectricBlenderBlockEntity>::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ANVIL_PUMP.get(), AnvilPumpBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.FEED_SPREADER.get(), FeedSpreaderBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STASIS_BEACON.get(), StasisBeaconBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.NOZZLE_EXHAUST.get(), NozzleExhaustBlockEntityRenderer::new);
        event.registerBlockEntityRenderer(
            ModBlockEntities.LARGE_FIREWORKS_ROCKET.get(), LargeFireworksRocketBlockEntityRenderer::new);
    }

    private void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            HudTooltipManager.INSTANCE.registerBlockEntityTooltip(new StasisBeaconTooltipProvider());
            ItemBlockRenderTypes.setRenderLayer(AddonFluids.LIQUEFIED_BIOGAS.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(AddonFluids.LIQUEFIED_BIOGAS_FLOWING.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(AddonFluids.LIQUID_OXYGEN.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(AddonFluids.LIQUID_OXYGEN_FLOWING.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(AddonFluids.LIQUID_HYDROGEN.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(AddonFluids.LIQUID_HYDROGEN_FLOWING.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(AddonFluids.LIQUID_CHOCOLATE.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(AddonFluids.LIQUID_CHOCOLATE_FLOWING.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(AddonFluids.LIQUID_CHOCOLATE_DARK.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(AddonFluids.LIQUID_CHOCOLATE_DARK_FLOWING.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(AddonFluids.LIQUID_CHOCOLATE_WHITE.get(), RenderType.translucent());
            ItemBlockRenderTypes.setRenderLayer(AddonFluids.LIQUID_CHOCOLATE_WHITE_FLOWING.get(), RenderType.translucent());
        });
    }

    private void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerFluidType(
            new ModClientFluidTypeExtensionImpl(
                ResourceLocation.withDefaultNamespace("block/water_still"),
                ResourceLocation.withDefaultNamespace("block/water_flow"),
                0x6B8E3D,
                24.0f,
                0xFF6B8E3D,
                false
            ),
            AddonFluids.GASEOUS_BIOGAS_TYPE
        );
        event.registerFluidType(
            new ModClientFluidTypeExtensionImpl(
                ResourceLocation.withDefaultNamespace("block/water_still"),
                ResourceLocation.withDefaultNamespace("block/water_flow"),
                0xD9F2FF,
                48.0f,
                0x66D9F2FF,
                false
            ),
            AddonFluids.COMPRESSED_AIR_TYPE
        );
        event.registerFluidType(
            new ModClientFluidTypeExtensionImpl(
                ResourceLocation.withDefaultNamespace("block/water_still"),
                ResourceLocation.withDefaultNamespace("block/water_flow"),
                0x6E5F2C,
                20.0f,
                0xFF6E5F2C,
                false
            ),
            AddonFluids.MIXED_BIOMASS_TYPE
        );
        event.registerFluidType(
            new ModClientFluidTypeExtensionImpl(
                ResourceLocation.withDefaultNamespace("block/water_still"),
                ResourceLocation.withDefaultNamespace("block/water_flow"),
                0x8FD2B3,
                28.0f,
                0xD08FD2B3,
                false
            ),
            AddonFluids.LIQUEFIED_BIOGAS_TYPE
        );
        event.registerFluidType(
            new ModClientFluidTypeExtensionImpl(
                ResourceLocation.withDefaultNamespace("block/water_still"),
                ResourceLocation.withDefaultNamespace("block/water_flow"),
                0x87CEEB,
                8.0f,
                0x7087CEEB,
                false
            ),
            AddonFluids.LIQUID_OXYGEN_TYPE
        );
        event.registerFluidType(
            new ModClientFluidTypeExtensionImpl(
                ResourceLocation.withDefaultNamespace("block/water_still"),
                ResourceLocation.withDefaultNamespace("block/water_flow"),
                0xB8E2F4,
                8.0f,
                0x70B8E2F4,
                false
            ),
            AddonFluids.LIQUID_HYDROGEN_TYPE
        );
        event.registerFluidType(
            new ModClientFluidTypeExtensionImpl(
                ResourceLocation.fromNamespaceAndPath(
                    AnvilCraftPigeonPlus.MOD_ID,
                    "block/liquid_chocolate"
                ),
                ResourceLocation.fromNamespaceAndPath(
                    AnvilCraftPigeonPlus.MOD_ID,
                    "block/liquid_chocolate_flow"
                )
            ),
            AddonFluids.LIQUID_CHOCOLATE_TYPE
        );
        event.registerFluidType(
            new ModClientFluidTypeExtensionImpl(
                ResourceLocation.fromNamespaceAndPath(
                    AnvilCraftPigeonPlus.MOD_ID,
                    "block/liquid_chocolate_dark"
                ),
                ResourceLocation.fromNamespaceAndPath(
                    AnvilCraftPigeonPlus.MOD_ID,
                    "block/liquid_chocolate_dark_flow"
                )
            ),
            AddonFluids.LIQUID_CHOCOLATE_DARK_TYPE
        );
        event.registerFluidType(
            new ModClientFluidTypeExtensionImpl(
                ResourceLocation.fromNamespaceAndPath(
                    AnvilCraftPigeonPlus.MOD_ID,
                    "block/liquid_chocolate_white"
                ),
                ResourceLocation.fromNamespaceAndPath(
                    AnvilCraftPigeonPlus.MOD_ID,
                    "block/liquid_chocolate_white_flow"
                )
            ),
            AddonFluids.LIQUID_CHOCOLATE_WHITE_TYPE
        );
        // 药水的颜色随组件变化，所以不能用固定颜色的通用扩展，需专门的实现。
        event.registerFluidType(new PotionFluidClientExtensions(), AddonFluids.POTION_TYPE);
    }

    private void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        DynamicFluidContainerModel.Colors colors = new DynamicFluidContainerModel.Colors();
        event.register(
            colors,
            AddonItems.GASEOUS_BIOGAS_BUCKET.get(),
            AddonItems.COMPRESSED_AIR_BUCKET.get(),
            AddonItems.MIXED_BIOMASS_BUCKET.get()
        );
        event.register(
            (stack, tintIndex) -> {
                int color = colors.getColor(stack, tintIndex);
                return (color & 0x00FFFFFF) | 0xFF000000;
            },
            AddonItems.LIQUEFIED_BIOGAS_BUCKET.get(),
            AddonItems.LIQUID_OXYGEN_BUCKET.get()
        );
    }

    private void onRegisterBlockColors(RegisterColorHandlersEvent.Block event) {
        event.register(
            (state, level, pos, tintIndex) -> tintIndex == 0 ? 0x6E5F2C : 0xFFFFFF,
            AddonBlocks.MIXED_BIOMASS_CAULDRON.get()
        );
    }

    private void onRegisterParticleProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(AddonParticles.NOZZLE_IMPACT.get(), NozzleImpactParticle.Provider::new);
        event.registerSpriteSet(AddonParticles.NOZZLE_STEAM.get(), NozzleSteamParticle.Provider::new);
        event.registerSpriteSet(AddonParticles.ROLLING_PLASMA.get(), RollingPlasmaParticle.Provider::new);
        event.registerSpriteSet(AddonParticles.ROLLING_METHANE_PLASMA.get(), RollingPlasmaParticle.MethaneProvider::new);
        event.registerSpriteSet(AddonParticles.ROLLING_HYDROGEN_PLASMA.get(), RollingPlasmaParticle.HydrogenProvider::new);
    }

    /**
     * 注册火箭重拳的界面层。
     *
     * <p>同时抑制 AnvilCraft 的 {@code anvil_hammer_use} 层：那个 HUD 会在任何铁砧锤
     * “正在使用中”时画准心进度条，而铁拳附魔把右键改成了蓄力，于是它会以
     * {@code PORTABLE_ANVIL_USE_TICKS}(40) 为分母画一条与蓄力（32 tick）不同步的进度条。
     *
     * <p>这里用 {@code wrapLayer} 而不是 {@code replaceLayer}：NeoForge 的
     * {@code wrapLayer} 会拿到原层，我们才能在“非铁拳”情况下继续调用原实现，
     * 保持其他铁砧锤的便携铁砧进度条不变。
     *
     * <p>注意 {@code wrapLayer} 在目标层不存在时会抛 {@code IllegalArgumentException}，
     * 而模组监听器的执行顺序并不保证 AnvilCraft 先注册，因此这里包一层 try/catch：
     * 万一顺序不利就放弃抑制，只失去“隐藏原进度条”这一项，不至于让客户端崩溃。
     */
    private void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(
            ResourceLocation.fromNamespaceAndPath(AnvilCraftPigeonPlus.MOD_ID, "rocket_punch_charge"),
            RocketPunchChargeHud::render
        );
        event.registerAboveAll(
            ResourceLocation.fromNamespaceAndPath(AnvilCraftPigeonPlus.MOD_ID, "skill_cooldown"),
            SkillCooldownHud::render
        );
        event.registerAboveAll(
            ResourceLocation.fromNamespaceAndPath(AnvilCraftPigeonPlus.MOD_ID, "slam_damage"),
            SlamDamageHud::render
        );
        try {
            event.wrapLayer(
                ResourceLocation.fromNamespaceAndPath("anvilcraft", "anvil_hammer_use"),
                original -> (graphics, deltaTracker) -> {
                    // 手持带铁拳附魔的铁砧锤蓄力时，改由 RocketPunchChargeHud 绘制
                    Minecraft minecraft = Minecraft.getInstance();
                    if (minecraft.player != null
                        && minecraft.player.isUsingItem()
                        && DoomfistEnchantmentUtil.isDoomfistHammer(minecraft.player.getUseItem())) {
                        return;
                    }
                    original.render(graphics, deltaTracker);
                }
            );
        } catch (IllegalArgumentException ignored) {
            // AnvilCraft 的层尚未注册；放弃抑制，优先保证客户端不崩
        }
    }
}
