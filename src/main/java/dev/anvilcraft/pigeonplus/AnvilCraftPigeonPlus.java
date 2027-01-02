package dev.anvilcraft.pigeonplus;

import com.mojang.logging.LogUtils;
import dev.anvilcraft.pigeonplus.block.entity.AirIntakeBlockEntity;
import dev.anvilcraft.pigeonplus.block.entity.ModBlockEntities;
import dev.anvilcraft.pigeonplus.data.AddonDatagen;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.init.AddonEntities;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.anvilcraft.pigeonplus.init.AddonHeaterInfos;
import dev.anvilcraft.pigeonplus.init.AddonInteractionMap;
import dev.anvilcraft.pigeonplus.init.AddonItemGroups;
import dev.anvilcraft.pigeonplus.init.AddonItems;
import dev.anvilcraft.pigeonplus.init.AddonMobEffects;
import dev.anvilcraft.pigeonplus.init.ModCriterionTriggers;
import dev.anvilcraft.pigeonplus.init.AddonParticles;
import dev.anvilcraft.pigeonplus.init.AddonRecipeTypes;
import dev.anvilcraft.pigeonplus.init.AddonSounds;
import dev.anvilcraft.pigeonplus.event.PotionBottleDispenseBehavior;
import dev.anvilcraft.pigeonplus.util.StasisTimeFreezeManager;
import dev.anvilcraft.lib.v2.registrum.Registrum;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLLoadCompleteEvent;
import org.slf4j.Logger;

@Mod(AnvilCraftPigeonPlus.MOD_ID)
public class AnvilCraftPigeonPlus {
    public static final String MOD_ID = "anvilcraft_pigeon_plus";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final Registrum REGISTRUM = Registrum.create(MOD_ID);

    public AnvilCraftPigeonPlus(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(ModBlockEntities::registerCapabilities);
        modEventBus.addListener(AnvilCraftPigeonPlus::loadComplete);
        StasisTimeFreezeManager.register(modEventBus);
        AddonItemGroups.register(modEventBus);
        AddonFluids.register(modEventBus);
        AddonParticles.register(modEventBus);
        AddonSounds.register(modEventBus);
        AddonMobEffects.register(modEventBus);
        modEventBus.addListener(AnvilCraftPigeonPlus::registerPayload);
        AddonRecipeTypes.register(modEventBus);
        AddonBlocks.register();
        AddonItems.register();
        AddonEntities.register();
        AddonDatagen.init();
        ModCriterionTriggers.register(modEventBus);
        ModBlockEntities.register(modEventBus);
    }

    public static ResourceLocation of(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    /**
     * 注册本模组的网络包。
     *
     * <p>{@code NetworkRegistrar} 会扫描 {@code dev.anvilcraft.pigeonplus.network} 包下所有
     * 实现 {@code IPacket} 的类，因此新增数据包无需在此逐个登记。
     */
    private static void registerPayload(net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent event) {
        dev.anvilcraft.lib.v2.network.register.NetworkRegistrar.register(event.registrar("1"), MOD_ID);
    }

    private static void loadComplete(FMLLoadCompleteEvent event) {
        event.enqueueWork(AddonInteractionMap::init);
        event.enqueueWork(AddonHeaterInfos::init);
        event.enqueueWork(AirIntakeBlockEntity::registerGravity);
        event.enqueueWork(() -> {
            DispenseItemBehavior previous = DispenserBlock.DISPENSER_REGISTRY.get(Items.GLASS_BOTTLE);
            DispenserBlock.registerBehavior(
                Items.GLASS_BOTTLE,
                new PotionBottleDispenseBehavior(
                    previous != null ? previous : new DefaultDispenseItemBehavior())
            );
        });
    }
}
