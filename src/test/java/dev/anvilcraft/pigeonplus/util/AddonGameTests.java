package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.event.CauldronReactionTest;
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
    private static final Map<Identifier, Consumer<GameTestHelper>> TESTS = Map.of(
        AnvilCraftPigeonPlus.of("intake_sight"), AirIntakeGameTest::sight,
        AnvilCraftPigeonPlus.of("intake_release"), AirIntakeGameTest::release,
        AnvilCraftPigeonPlus.of("intake_side"), AirIntakeGameTest::side,
        AnvilCraftPigeonPlus.of("intake_hoglins"), AirIntakeGameTest::hoglins,
        AnvilCraftPigeonPlus.of("cauldron_reactions"), CauldronReactionTest::verify,
        AnvilCraftPigeonPlus.of("bottle_layers"), CauldronReactionTest::bottleLayers,
        AnvilCraftPigeonPlus.of("liquefaction"), LiquefactionGameTest::lastGasLayer,
        AnvilCraftPigeonPlus.of("falling_anvil"), StasisGameTest::fallingAnvil,
        AnvilCraftPigeonPlus.of("blocked_center"), NozzleDamageGameTest::blockedCenter,
        AnvilCraftPigeonPlus.of("change_filter"), NozzleSilencerGameTest::changeFilter
    );

    private AddonGameTests() {
    }

    @SubscribeEvent
    public static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> TESTS.forEach(registry::register));
    }

    @SubscribeEvent
    public static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(AnvilCraftPigeonPlus.of("default"));
        var data = new TestData<>(environment, AnvilCraftPigeonPlus.of("stasis"), 100, 0, true);
        for (Identifier id : TESTS.keySet()) {
            event.registerTest(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id), data));
        }
    }
}
