package dev.anvilcraft.pigeonplus.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 将喷管截面内的坐标和轴向距离换算为粒子的世界位置或速度。 */
public final class NozzleCoordinates {
    private NozzleCoordinates() {
    }

    public static Vec3 point(BlockPos outlet, Direction facing, double sideX, double axis, double sideZ) {
        // 负轴从方块的另一侧起算，只有位置需要补上一个方块的偏移。
        double distance = facing.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? 1 - axis : axis;
        Vec3 local = orient(facing.getAxis(), sideX, distance, sideZ);
        return local.add(outlet.getX(), outlet.getY(), outlet.getZ());
    }

    /** 从来流侧寻找非空碰撞体上最靠近喷流中心的接触点。 */
    public static Vec3 impactPoint(BlockPos pos, Direction facing, VoxelShape shape) {
        Vec3 source = new Vec3(0.5, 0.5, 0.5).relative(facing, -2);
        return shape.closestPointTo(source).orElseThrow().add(pos.getX(), pos.getY(), pos.getZ());
    }

    public static Vec3 vector(Direction facing, double sideX, double axis, double sideZ) {
        return orient(facing.getAxis(), sideX, facing.getAxisDirection().getStep() * axis, sideZ);
    }

    private static Vec3 orient(Direction.Axis direction, double sideX, double axis, double sideZ) {
        return switch (direction) {
            case X -> new Vec3(axis, sideX, sideZ);
            case Y -> new Vec3(sideX, axis, sideZ);
            case Z -> new Vec3(sideX, sideZ, axis);
        };
    }
}
