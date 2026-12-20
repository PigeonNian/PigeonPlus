package dev.anvilcraft.pigeonplus.data.recipe;

import dev.anvilcraft.lib.v2.registrum.providers.generators.RegistrumRecipeProvider;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.init.AddonFluids;
import dev.anvilcraft.pigeonplus.recipe.GasLiquefactionRecipe;
import dev.dubhe.anvilcraft.init.block.ModFluids;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.fluids.FluidStackTemplate;

public class AddonGasLiquefactionRecipeLoader {
    public static void init(RegistrumRecipeProvider provider) {
        provider.accept(
            ResourceKey.create(Registries.RECIPE, AnvilCraftPigeonPlus.of("gas_liquefaction/compressed_air")),
            new GasLiquefactionRecipe(
                new FluidStackTemplate(AddonFluids.COMPRESSED_AIR.get(), 415),
                new FluidStackTemplate(AddonFluids.LIQUID_OXYGEN.get(), 1)
            ),
            null
        );

        provider.accept(
            ResourceKey.create(Registries.RECIPE, AnvilCraftPigeonPlus.of("gas_liquefaction/gaseous_biogas")),
            new GasLiquefactionRecipe(
                new FluidStackTemplate(AddonFluids.GASEOUS_BIOGAS.get(), 512),
                new FluidStackTemplate(AddonFluids.LIQUEFIED_BIOGAS.get(), 1)
            ),
            null
        );

        provider.accept(
            ResourceKey.create(Registries.RECIPE, AnvilCraftPigeonPlus.of("gas_liquefaction/oxygen")),
            new GasLiquefactionRecipe(
                new FluidStackTemplate(ModFluids.OXYGEN.get(), 100),
                new FluidStackTemplate(AddonFluids.LIQUID_OXYGEN.get(), 1)
            ),
            null
        );

        // 氢气来自蒸汽重整，液化比与本体甲烷的 512:1 同一套体积口径（氢气更轻，取 400:1）。
        provider.accept(
            ResourceKey.create(Registries.RECIPE, AnvilCraftPigeonPlus.of("gas_liquefaction/hydrogen")),
            new GasLiquefactionRecipe(
                new FluidStackTemplate(ModFluids.HYDROGEN.get(), 400),
                new FluidStackTemplate(AddonFluids.LIQUID_HYDROGEN.get(), 1)
            ),
            null
        );
    }
}
