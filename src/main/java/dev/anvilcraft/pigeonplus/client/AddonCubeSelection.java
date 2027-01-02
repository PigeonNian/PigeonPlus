package dev.anvilcraft.pigeonplus.client;

import dev.anvilcraft.lib.v2.cube.client.CubeSelection;
import dev.anvilcraft.lib.v2.cube.client.SelectionPart;
import dev.anvilcraft.pigeonplus.AnvilCraftPigeonPlus;
import dev.anvilcraft.pigeonplus.client.selection.AddonModelSelectionDenylist;
import dev.dubhe.anvilcraft.client.selection.ModelBlockSelection;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;

public final class AddonCubeSelection {
    public static final ContextKey<BlockPos> SUBMITTED_OUTLINE = new ContextKey<>(AnvilCraftPigeonPlus.of("submitted_outline"));
    private static final AABB DYNAMIC_BOUNDS = new AABB(-2, -2, -2, 3, 3, 3);

    private AddonCubeSelection() {
    }

    public static void enableOwnNamespace() {
        CubeSelection.enableNamespace(AnvilCraftPigeonPlus.MOD_ID);
        CubeSelection.registerTargetExclusion(AnvilCraftPigeonPlus.of("picking"), state ->
            AddonModelSelectionDenylist.excludesPicking(state.getBlock()));
    }

    public static void registerDynamicModels() {
        for (Block block : AddonModelSelectionDenylist.dynamicSelectionBlocks()) {
            CubeSelection.registerDynamic(block, DYNAMIC_BOUNDS, true, AddonCubeSelection::rendererParts);
        }
    }

    private static List<SelectionPart> rendererParts(
        ClientLevel level,
        BlockPos pos,
        BlockState state,
        float partialTick
    ) {
        if (!AddonModelSelectionDenylist.usesDynamicSelection(state.getBlock())) {
            return List.of();
        }
        BlockEntity entity = level.getBlockEntity(pos);
        return entity == null ? List.of() : ModelBlockSelection.rendererParts(entity, partialTick);
    }
}
