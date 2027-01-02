package dev.anvilcraft.pigeonplus.block.entity;

import dev.anvilcraft.pigeonplus.block.AirIntakeBlock;
import dev.dubhe.anvilcraft.util.GravityManager.GravitySource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** 引力按位置采样，生物稳定吸附还需检测包围盒露出障碍物的部分。 */
public final class IntakeSight {
    private IntakeSight() {
    }

    public static boolean blocked(Level level, GravitySource source, Vec3 target) {
        if (!AirIntakeBlockEntity.GRAVITY.equals(source.type())) {
            return false;
        }
        BlockPos pos = source.id();
        if (!level.isLoaded(pos)) {
            return false;
        }
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof AirIntakeBlock)) {
            return false;
        }
        Direction face = AirIntakeBlock.getIntakeDirection(state);
        return !clear(level, pos, face, target);
    }

    static boolean visible(Level level, BlockPos pos, Direction face, AABB bounds) {
        if (clear(level, pos, face, bounds.getCenter())) {
            return true;
        }
        // 采样点略微内缩，防止紧贴墙面的包围盒在墙的另一侧命中。
        AABB box = bounds.deflate(1e-4);
        for (int i = 0; i < 8; i++) {
            Vec3 corner = new Vec3(
                (i & 1) == 0 ? box.minX : box.maxX,
                (i & 2) == 0 ? box.minY : box.maxY,
                (i & 4) == 0 ? box.minZ : box.maxZ
            );
            if (clear(level, pos, face, corner)) {
                return true;
            }
        }
        return false;
    }

    private static boolean clear(Level level, BlockPos pos, Direction face, Vec3 target) {
        Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
        Vec3 start = Vec3.atCenterOf(pos).add(normal.scale(0.5));
        if (target.subtract(start).dot(normal) < 0) {
            return false;
        }
        if (pos.relative(face).equals(BlockPos.containing(target))) {
            return true;
        }
        return level.clip(new ClipContext(
            start, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()
        )).getType() == HitResult.Type.MISS;
    }
}
