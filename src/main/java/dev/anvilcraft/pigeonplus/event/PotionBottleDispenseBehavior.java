package dev.anvilcraft.pigeonplus.event;

import com.mojang.serialization.MapCodec;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.dispenser.DropItemDispenseBehavior;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

/** 优先从相邻储罐装药水，失败时继续执行玻璃瓶的其他发射行为。 */
public final class PotionBottleDispenseBehavior implements DispenseBehavior {
    private static final PotionBottleDispenseBehavior INSTANCE = new PotionBottleDispenseBehavior();
    private static final MapCodec<PotionBottleDispenseBehavior> CODEC = MapCodec.unit(INSTANCE);

    private PotionBottleDispenseBehavior() {
    }

    public static void register(IEventBus modEventBus) {
        DeferredRegister<MapCodec<? extends DispenseBehavior>> behaviors =
            DeferredRegister.create(Registries.DISPENSE_BEHAVIOR_TYPE, AnvilCraftPigeonPlus.MOD_ID);
        behaviors.register("fill_potion_bottle", () -> CODEC);
        behaviors.register(modEventBus);
        modEventBus.addListener(PotionBottleDispenseBehavior::prependBehavior);
    }

    private static void prependBehavior(ModifyDefaultComponentsEvent event) {
        event.modify(Items.GLASS_BOTTLE, (components, context, key) -> {
            List<DispenseBehavior> merged = new ArrayList<>();
            merged.add(INSTANCE);
            Holder<List<DispenseBehavior>> existing = components.get(DataComponents.DISPENSE_BEHAVIOR);
            if (existing == null || existing.value().isEmpty()) {
                merged.add(DropItemDispenseBehavior.INSTANCE);
            } else {
                merged.addAll(existing.value());
            }
            components.set(DataComponents.DISPENSE_BEHAVIOR, Holder.direct(List.copyOf(merged)));
        });
    }

    @Override
    public DispenseResult execute(BlockSource source, ItemStack stack) {
        Direction facing = source.state().getValue(DispenserBlock.FACING);
        BlockPos pos = source.pos().relative(facing);
        ItemStack potion = PotionBottleFillEventListener.withdrawPotion(source.level(), pos, facing.getOpposite(), null, stack);
        if (potion == null) {
            return DispenseResult.failure();
        }
        source.level().playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, 1);
        return DispenseBehavior.consumeWithRemainder(source, stack, potion);
    }

    @Override
    public MapCodec<? extends DispenseBehavior> codec() {
        return CODEC;
    }
}
