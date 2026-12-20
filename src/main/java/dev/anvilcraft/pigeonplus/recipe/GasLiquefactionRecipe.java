package dev.anvilcraft.pigeonplus.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.anvilcraft.pigeonplus.init.AddonRecipeTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidStackTemplate;

public record GasLiquefactionRecipe(FluidStackTemplate inputTemplate, FluidStackTemplate outputTemplate)
    implements FluidProcessRecipe<GasLiquefactionRecipe.Input> {
    public static final MapCodec<GasLiquefactionRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        FluidStackTemplate.CODEC.fieldOf("input").forGetter(GasLiquefactionRecipe::inputTemplate),
        FluidStackTemplate.CODEC.fieldOf("output").forGetter(GasLiquefactionRecipe::outputTemplate)
    ).apply(instance, GasLiquefactionRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, GasLiquefactionRecipe> STREAM_CODEC = StreamCodec.composite(
        FluidStackTemplate.STREAM_CODEC,
        GasLiquefactionRecipe::inputTemplate,
        FluidStackTemplate.STREAM_CODEC,
        GasLiquefactionRecipe::outputTemplate,
        GasLiquefactionRecipe::new
    );

    public static final RecipeSerializer<GasLiquefactionRecipe> SERIALIZER = new RecipeSerializer<>(CODEC, STREAM_CODEC);

    public FluidStack input() {
        return inputTemplate.create();
    }

    public FluidStack output() {
        return outputTemplate.create();
    }

    public int ratio() {
        return inputTemplate.amount() / outputTemplate.amount();
    }

    @Override
    public boolean matches(Input input, Level level) {
        return false;
    }

    @Override
    public String group() {
        return "gas_liquefaction";
    }

    @Override
    public RecipeSerializer<GasLiquefactionRecipe> getSerializer() {
        return AddonRecipeTypes.GAS_LIQUEFACTION_SERIALIZER.get();
    }

    @Override
    public RecipeType<GasLiquefactionRecipe> getType() {
        return AddonRecipeTypes.GAS_LIQUEFACTION_TYPE.get();
    }

    public record Input() implements RecipeInput {
        @Override
        public ItemStack getItem(int index) {
            return ItemStack.EMPTY;
        }

        @Override
        public int size() {
            return 0;
        }
    }
}
