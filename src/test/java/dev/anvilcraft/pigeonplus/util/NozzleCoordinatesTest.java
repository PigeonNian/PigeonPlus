package dev.anvilcraft.pigeonplus.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

final class NozzleCoordinatesTest {
    public static void main(String[] args) {
        if (!NozzleCoordinatesTest.class.desiredAssertionStatus()) {
            throw new IllegalStateException("回归检查需要启用 Java 断言");
        }
        BlockPos outlet = new BlockPos(-12, 30, 7);
        var slab = Shapes.box(0, 0, 0, 1, 0.5, 1);
        Vec3 middle = Vec3.atCenterOf(outlet);
        assert NozzleCoordinates.impactPoint(outlet, Direction.DOWN, slab).equals(middle);
        assert NozzleCoordinates.impactPoint(outlet, Direction.UP, slab).equals(middle.relative(Direction.DOWN, 0.5));
        for (Direction facing : Direction.values()) {
            Vec3 center = NozzleCoordinates.point(outlet, facing, 0.5, 0.5, 0.5);
            assert center.equals(Vec3.atCenterOf(outlet)) : facing;
            Vec3 contact = NozzleCoordinates.impactPoint(outlet, facing, Shapes.block());
            assert contact.equals(center.relative(facing.getOpposite(), 0.5)) : facing;
            Vec3 behind = NozzleCoordinates.point(outlet, facing, 0.25, -0.75, 0.875);
            Vec3 ahead = NozzleCoordinates.point(outlet, facing, 0.25, 1.25, 0.875);
            Vec3 axial = Vec3.atLowerCornerOf(facing.getNormal()).scale(2);
            assert ahead.subtract(behind).equals(axial) : facing;
            assert NozzleCoordinates.vector(facing, 0, 2, 0).equals(axial) : facing;
            Vec3 offset = NozzleCoordinates.vector(facing, 0.25, 0.75, 0.875);
            Vec3 origin = NozzleCoordinates.point(outlet, facing, 0, 0, 0);
            Vec3 point = NozzleCoordinates.point(outlet, facing, 0.25, 0.75, 0.875);
            assert point.subtract(origin).equals(offset) : facing;
        }
        assert NozzleCoordinates.vector(Direction.WEST, 1, 2, 3).equals(new Vec3(-2, 1, 3));
        assert NozzleCoordinates.vector(Direction.NORTH, 1, 2, 3).equals(new Vec3(1, 3, -2));
        assert NozzleCoordinates.vector(Direction.DOWN, 1, 2, 3).equals(new Vec3(1, -2, 3));
    }
}
