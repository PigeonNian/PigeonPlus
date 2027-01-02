package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.dubhe.anvilcraft.advancements.criterion.InWorldRecipeTrigger;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(AnvilCraftPigeonPlus.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ChocolateAdvancementGameTest {
    @GameTest(template = "stasis")
    public static void verify(GameTestHelper helper) {
        helper.assertFalse(unlocks(helper, "blending/mixed_biomass_from_crops"), "搅拌混合生物质不应解锁液态的幸福");
        helper.assertFalse(unlocks(helper, "fermentation/mixed_biomass_to_gaseous_biogas"), "发酵沼气不应解锁液态的幸福");
        helper.assertFalse(unlocks(helper, "super_heating/liquid_chocolate"), "加热融化巧克力不应计为搅拌");
        helper.assertTrue(unlocks(helper, "blending/liquid_chocolate"), "搅拌普通巧克力应能单独解锁进度");
        helper.assertTrue(unlocks(helper, "blending/liquid_chocolate_dark"), "搅拌黑巧克力应能单独解锁进度");
        helper.assertTrue(unlocks(helper, "blending/liquid_chocolate_white"), "搅拌白巧克力应能单独解锁进度");
        helper.succeed();
    }

    private static boolean unlocks(GameTestHelper helper, String path) {
        var server = helper.getLevel().getServer();
        var holder = server.getAdvancements().get(AnvilCraftPigeonPlus.of("liquid_chocolate"));
        var id = AnvilCraftPigeonPlus.of(path);
        var recipe = server.getRecipeManager().byKey(id).orElse(null);
        if (holder == null || recipe == null) {
            throw new IllegalStateException("缺少液态的幸福进度或配方：" + id);
        }
        var advancement = holder.value();
        var type = ResourceLocation.parse(recipe.value().getType().toString());
        return advancement.requirements().test(name ->
            advancement.criteria().get(name).triggerInstance() instanceof InWorldRecipeTrigger.TriggerInstance trigger
                && trigger.matches(type, id));
    }
}
