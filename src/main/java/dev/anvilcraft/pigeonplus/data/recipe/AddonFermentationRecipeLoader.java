package dev.anvilcraft.pigeonplus.data.recipe;

import dev.anvilcraft.lib.v2.registrum.providers.generators.RegistrumRecipeProvider;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.anvilcraft.pigeonplus.recipe.FermentationRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.fluids.FluidInstance;
import net.neoforged.neoforge.fluids.FluidStackTemplate;

public class AddonFermentationRecipeLoader {
    public static void init(RegistrumRecipeProvider provider) {
        provider.accept(
            ResourceKey.create(Registries.RECIPE, AnvilCraftPigeonPlus.of("fermentation/mixed_biomass_to_gaseous_biogas")),
            new FermentationRecipe(
                new FluidStackTemplate(AddonFluids.MIXED_BIOMASS.get(), FluidInstance.BUCKET_VOLUME),
                new FluidStackTemplate(AddonFluids.GASEOUS_BIOGAS.get(), 2 * FluidInstance.BUCKET_VOLUME)
            ),
            null
        );
    }
}
