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

public record FermentationRecipe(FluidStackTemplate inputTemplate, FluidStackTemplate outputTemplate)
    implements FluidProcessRecipe<FermentationRecipe.Input> {
    public static final MapCodec<FermentationRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        FluidStackTemplate.CODEC.fieldOf("input").forGetter(FermentationRecipe::inputTemplate),
        FluidStackTemplate.CODEC.fieldOf("output").forGetter(FermentationRecipe::outputTemplate)
    ).apply(instance, FermentationRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, FermentationRecipe> STREAM_CODEC = StreamCodec.composite(
        FluidStackTemplate.STREAM_CODEC,
        FermentationRecipe::inputTemplate,
        FluidStackTemplate.STREAM_CODEC,
        FermentationRecipe::outputTemplate,
        FermentationRecipe::new
    );

    public static final RecipeSerializer<FermentationRecipe> SERIALIZER = new RecipeSerializer<>(CODEC, STREAM_CODEC);

    public FluidStack input() {
        return inputTemplate.create();
    }

    public FluidStack output() {
        return outputTemplate.create();
    }

    @Override
    public boolean matches(Input input, Level level) {
        return false;
    }

    @Override
    public String group() {
        return "fermentation";
    }

    @Override
    public RecipeSerializer<FermentationRecipe> getSerializer() {
        return AddonRecipeTypes.FERMENTATION_SERIALIZER.get();
    }

    @Override
    public RecipeType<FermentationRecipe> getType() {
        return AddonRecipeTypes.FERMENTATION_TYPE.get();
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
