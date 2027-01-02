package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.event.CauldronReactionTest;
import dev.anvilcraft.pigeonplus.rocket.RocketTankGameTest;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.Map;
import java.util.function.Consumer;

/** 测试函数和实例分属两个注册表，使用相同的标识符关联两者。 */
@EventBusSubscriber(modid = AnvilCraftPigeonPlus.MOD_ID)
public final class AddonGameTests {
    private static final Map<Identifier, Consumer<GameTestHelper>> TESTS = Map.ofEntries(
        Map.entry(AnvilCraftPigeonPlus.of("intake_sight"), AirIntakeGameTest::sight),
        Map.entry(AnvilCraftPigeonPlus.of("intake_release"), AirIntakeGameTest::release),
        Map.entry(AnvilCraftPigeonPlus.of("intake_side"), AirIntakeGameTest::side),
        Map.entry(AnvilCraftPigeonPlus.of("intake_hoglins"), AirIntakeGameTest::hoglins),
        Map.entry(AnvilCraftPigeonPlus.of("cauldron_reactions"), CauldronReactionTest::verify),
        Map.entry(AnvilCraftPigeonPlus.of("bottle_layers"), CauldronReactionTest::bottleLayers),
        Map.entry(AnvilCraftPigeonPlus.of("liquefaction"), LiquefactionGameTest::lastGasLayer),
        Map.entry(AnvilCraftPigeonPlus.of("chocolate_advancement"), ChocolateAdvancementGameTest::verify),
        Map.entry(AnvilCraftPigeonPlus.of("falling_anvil"), StasisGameTest::fallingAnvil),
        Map.entry(AnvilCraftPigeonPlus.of("stasis_redstone"), StasisGameTest::redstone),
        Map.entry(AnvilCraftPigeonPlus.of("blocked_center"), NozzleDamageGameTest::blockedCenter),
        Map.entry(AnvilCraftPigeonPlus.of("change_filter"), NozzleSilencerGameTest::changeFilter),
        Map.entry(AnvilCraftPigeonPlus.of("rocket_launch"), RocketTankGameTest::launchWithSideFilledTanks)
    );
    private static final Identifier HEATING = AnvilCraftPigeonPlus.of("nozzle_heating");

    private AddonGameTests() {
    }

    @SubscribeEvent
    public static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> {
            TESTS.forEach(registry::register);
            registry.register(HEATING, NozzleHeatingGameTest::heat);
        });
    }

    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(AnvilCraftPigeonPlus.of("default"));
        var data = new TestData<>(environment, AnvilCraftPigeonPlus.of("stasis"), 100, 0, true);
        event.registerTest(HEATING, new FunctionGameTestInstance(
            ResourceKey.create(Registries.TEST_FUNCTION, HEATING), new TestData<>(environment, HEATING, 140, 0, true)
        ));
        var rocketData = new TestData<>(environment, AnvilCraftPigeonPlus.of("stasis"), 500, 0, true);
        for (Identifier id : TESTS.keySet()) {
            var testData = id.getPath().equals("rocket_launch") ? rocketData : data;
            event.registerTest(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id), testData));
        }
    }
}
