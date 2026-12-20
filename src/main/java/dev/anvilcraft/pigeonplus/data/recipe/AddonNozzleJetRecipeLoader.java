package dev.anvilcraft.pigeonplus.data.recipe;

import com.mojang.datafixers.util.Either;
import dev.anvilcraft.lib.v2.registrum.providers.generators.RegistrumRecipeProvider;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.anvilcraft.pigeonplus.recipe.NozzleJetRecipe;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil.JetPropellant;
import dev.dubhe.anvilcraft.init.block.ModFluidTags;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;

public final class AddonNozzleJetRecipeLoader {
    private AddonNozzleJetRecipeLoader() {
    }

    public static void init(RegistrumRecipeProvider provider) {
        provider.accept(
            ResourceKey.create(Registries.RECIPE, AnvilCraftPigeonPlus.of("nozzle_jet/methane")),
            new NozzleJetRecipe(
                fluid(AddonFluids.LIQUEFIED_BIOGAS.get()),
                fluid(AddonFluids.LIQUID_OXYGEN.get()),
                1000,
                1500,
                20,
                0.32,
                JetPropellant.METHANE,
                30
            ),
            null
        );
        provider.accept(
            ResourceKey.create(Registries.RECIPE, AnvilCraftPigeonPlus.of("nozzle_jet/hydrogen")),
            new NozzleJetRecipe(
                fluid(AddonFluids.LIQUID_HYDROGEN.get()),
                fluid(AddonFluids.LIQUID_OXYGEN.get()),
                1000,
                500,
                20,
                0.25,
                JetPropellant.HYDROGEN,
                20
            ),
            null
        );
        provider.accept(
            ResourceKey.create(Registries.RECIPE, AnvilCraftPigeonPlus.of("nozzle_jet/kerosene")),
            new NozzleJetRecipe(
                tag(ModFluidTags.OIL),
                fluid(AddonFluids.LIQUID_OXYGEN.get()),
                1000,
                2000,
                20,
                0.55,
                JetPropellant.KEROSENE,
                10
            ),
            null
        );
    }

    private static NozzleJetRecipe.Selector fluid(Fluid fluid) {
        return new NozzleJetRecipe.Selector(Either.right(fluid));
    }

    private static NozzleJetRecipe.Selector tag(TagKey<Fluid> tag) {
        return new NozzleJetRecipe.Selector(Either.left(tag));
    }
}
