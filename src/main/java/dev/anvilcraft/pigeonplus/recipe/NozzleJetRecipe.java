package dev.anvilcraft.pigeonplus.recipe;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.anvilcraft.pigeonplus.init.AddonRecipeTypes;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil.JetPropellant;
import dev.dubhe.anvilcraft.api.fluid.LargeCauldronFluidHandler;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

public record NozzleJetRecipe(
    Selector fuel, Selector oxidizer, int fuelAmount, int oxidizerAmount, int intervalTicks,
    double momentum, JetPropellant renderType, int priority
) implements Recipe<NozzleJetRecipe.Input> {
    private static final Codec<Integer> POSITIVE = Codec.intRange(1, Integer.MAX_VALUE);
    public static final MapCodec<NozzleJetRecipe> CODEC = RecordCodecBuilder.<NozzleJetRecipe>mapCodec(i -> i.group(
        Selector.CODEC.fieldOf("fuel").forGetter(NozzleJetRecipe::fuel),
        Selector.CODEC.fieldOf("oxidizer").forGetter(NozzleJetRecipe::oxidizer),
        POSITIVE.fieldOf("fuel_amount").forGetter(NozzleJetRecipe::fuelAmount),
        POSITIVE.fieldOf("oxidizer_amount").forGetter(NozzleJetRecipe::oxidizerAmount),
        POSITIVE.fieldOf("interval_ticks").forGetter(NozzleJetRecipe::intervalTicks),
        Codec.doubleRange(0, Double.MAX_VALUE).fieldOf("momentum").forGetter(NozzleJetRecipe::momentum),
        StringRepresentable.fromEnum(JetPropellant::values).fieldOf("render_type").forGetter(NozzleJetRecipe::renderType),
        Codec.INT.optionalFieldOf("priority", 0).forGetter(NozzleJetRecipe::priority)
    ).apply(i, NozzleJetRecipe::new)).validate(recipe -> recipe.fuel.equals(recipe.oxidizer)
        ? DataResult.error(() -> "Fuel and oxidizer must be distinct") : DataResult.success(recipe));

    public record Selector(Either<TagKey<Fluid>, Fluid> value) {
        private static final Codec<Selector> CODEC = Codec.either(
            TagKey.hashedCodec(Registries.FLUID), BuiltInRegistries.FLUID.byNameCodec()
        ).xmap(Selector::new, Selector::value);

        public boolean test(FluidStack stack) {
            return value.map(stack::is, fluid -> stack.getFluid().isSame(fluid));
        }
    }

    // Reserve overlapping tag entries for the oxidizer; never count a tank twice.
    public boolean acceptsFuel(FluidStack stack) {
        return fuel.test(stack) && !oxidizer.test(stack);
    }

    @Override
    public boolean matches(Input input, Level level) {
        long fuelAvailable = 0;
        long oxidizerAvailable = 0;
        for (int i = 0; i < input.fluids.getTanks(); i++) {
            FluidStack stack = input.fluids.getFluidInTank(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (oxidizer.test(stack)) {
                oxidizerAvailable += stack.getAmount();
            } else if (fuel.test(stack)) {
                fuelAvailable += stack.getAmount();
            }
            if (fuelAvailable >= fuelAmount && oxidizerAvailable >= oxidizerAmount) {
                return true;
            }
        }
        return false;
    }

    public record Input(LargeCauldronFluidHandler fluids) implements RecipeInput {
        @Override public ItemStack getItem(int index) { return ItemStack.EMPTY; }
        @Override public int size() { return 0; }
        @Override public boolean isEmpty() { return fluids.getTotalAmount() == 0; }
    }

    @Override public boolean isSpecial() { return true; }
    @Override public boolean canCraftInDimensions(int width, int height) { return false; }
    @Override public ItemStack assemble(Input input, HolderLookup.Provider registries) { return ItemStack.EMPTY; }
    @Override public ItemStack getResultItem(HolderLookup.Provider registries) { return ItemStack.EMPTY; }
    @Override public RecipeType<?> getType() { return AddonRecipeTypes.NOZZLE_JET_TYPE.get(); }
    @Override public RecipeSerializer<?> getSerializer() { return AddonRecipeTypes.NOZZLE_JET_SERIALIZER.get(); }

    public static class Serializer implements RecipeSerializer<NozzleJetRecipe> {
        private static final StreamCodec<RegistryFriendlyByteBuf, NozzleJetRecipe> STREAM_CODEC =
            ByteBufCodecs.fromCodecWithRegistries(CODEC.codec());

        @Override public MapCodec<NozzleJetRecipe> codec() { return CODEC; }
        @Override public StreamCodec<RegistryFriendlyByteBuf, NozzleJetRecipe> streamCodec() { return STREAM_CODEC; }
    }
}
