package dev.anvilcraft.pigeonplus.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.anvilcraft.pigeonplus.init.AddonRecipeTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidStackTemplate;

import java.util.List;

/**
 * 蒸汽重整配方：多种流体在大型炼药锅里被催化重整成另一种流体。
 *
 * <p>与发酵的单流体进出不同，重整天然是「甲烷 + 水 → 氢气」这种多输入反应，
 * 因此输入是一张流体表，每项都自带单批次消耗量。
 */
public record ReformingRecipe(List<FluidStackTemplate> inputTemplates, FluidStackTemplate outputTemplate)
    implements FluidProcessRecipe<ReformingRecipe.Input> {
    public static final MapCodec<ReformingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        FluidStackTemplate.CODEC.listOf().fieldOf("inputs").forGetter(ReformingRecipe::inputTemplates),
        FluidStackTemplate.CODEC.fieldOf("output").forGetter(ReformingRecipe::outputTemplate)
    ).apply(instance, ReformingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ReformingRecipe> STREAM_CODEC = StreamCodec.composite(
        FluidStackTemplate.STREAM_CODEC.apply(ByteBufCodecs.list()),
        ReformingRecipe::inputTemplates,
        FluidStackTemplate.STREAM_CODEC,
        ReformingRecipe::outputTemplate,
        ReformingRecipe::new
    );

    public static final RecipeSerializer<ReformingRecipe> SERIALIZER = new RecipeSerializer<>(CODEC, STREAM_CODEC);

    public ReformingRecipe {
        inputTemplates = List.copyOf(inputTemplates);
        if (inputTemplates.isEmpty()) {
            throw new IllegalArgumentException("Reforming recipe needs at least one fluid input");
        }
    }

    public List<FluidStack> inputs() {
        return inputTemplates.stream().map(FluidStackTemplate::create).toList();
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
        return "reforming";
    }

    @Override
    public RecipeSerializer<ReformingRecipe> getSerializer() {
        return AddonRecipeTypes.REFORMING_SERIALIZER.get();
    }

    @Override
    public RecipeType<ReformingRecipe> getType() {
        return AddonRecipeTypes.REFORMING_TYPE.get();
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
