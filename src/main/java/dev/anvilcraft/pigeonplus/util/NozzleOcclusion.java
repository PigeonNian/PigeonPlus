package dev.anvilcraft.pigeonplus.util;

import dev.anvilcraft.pigeonplus.block.NozzleBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

import java.util.Arrays;
import java.util.function.Function;

/** 客户端绘制和服务端伤害共用同一截面，每个模型像素记录喷流最先碰到的表面。 */
public final class NozzleOcclusion {
    public static final float RUNNING_RADIUS = 1.5F;
    public static final double ORIGIN_OFFSET = -1.5;
    private static final int PIXELS = 16;
    private static final float LENGTH = NozzleExhaustUtil.JET_RENDER_LENGTH;
    // 与喷焰着色器中透明度降至零的位置一致，排除代理盒四角。
    private static final double DAMAGE_RADIUS = RUNNING_RADIUS * NozzleExhaustUtil.JET_SCALE * 0.99;
    private static final float[] CLEAR = new float[0];
    private final Direction facing;
    private final Direction right;
    private final Direction forward;
    private final int width;
    private float[] depths = CLEAR;
    private float[] renderMask = CLEAR;
    private long tick = Long.MIN_VALUE;
    private long lastOutlet;
    private float length;
    private boolean partial;
    private int xEdges;
    private int zEdges;

    public NozzleOcclusion(Direction facing, float radius) {
        this.facing = facing;
        Matrix4f rotation = new Matrix4f().rotation(facing.getRotation());
        right = Direction.rotate(rotation, Direction.EAST);
        forward = Direction.rotate(rotation, Direction.SOUTH);
        int half = Math.round(radius * NozzleExhaustUtil.JET_SCALE);
        width = (2 * half + 1) * PIXELS;
    }

    public boolean matches(Direction direction, float radius) {
        return facing == direction && width == (2 * Math.round(radius * NozzleExhaustUtil.JET_SCALE) + 1) * PIXELS;
    }

    public void update(Level level, BlockPos outlet) {
        if (tick == level.getGameTime() && lastOutlet == outlet.asLong()) {
            return;
        }
        tick = level.getGameTime();
        lastOutlet = outlet.asLong();
        scan(outlet, pos -> {
            if (!level.isClientSide() && !level.isLoaded(pos)) {
                return Shapes.block();
            }
            var state = level.getBlockState(pos);
            return state.isAir() || state.getBlock() instanceof NozzleBlock ? Shapes.empty() : state.getCollisionShape(level, pos);
        });
    }

    void scan(BlockPos outlet, Function<BlockPos, VoxelShape> collision) {
        boolean clear = true;
        xEdges = zEdges = PIXELS;
        int half = width / PIXELS / 2;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        // 栅栏和矮墙可高出所在格，水平喷流还需检查截面下方的一排方块。
        int minX = -half - (right == Direction.UP ? 1 : 0);
        int maxX = half + (right == Direction.DOWN ? 1 : 0);
        int minZ = -half - (forward == Direction.UP ? 1 : 0);
        int maxZ = half + (forward == Direction.DOWN ? 1 : 0);
        for (int z = minZ; z <= maxZ; z++) {
            for (int x = minX; x <= maxX; x++) {
                cursor.set(outlet).move(right, x).move(forward, z);
                // 喷焰原点在出口格迎流面后方一格。
                for (int distance = 1; distance < LENGTH; distance++, cursor.move(facing)) {
                    VoxelShape shape = collision.apply(cursor);
                    if (shape.isEmpty()) {
                        continue;
                    }
                    if (clear) {
                        if (depths == CLEAR) {
                            depths = new float[width * width];
                        }
                        Arrays.fill(depths, LENGTH);
                        clear = false;
                    }
                    int u = (x + half) * PIXELS;
                    int v = (z + half) * PIXELS;
                    if (shape == Shapes.block()) {
                        cover(u, v, u + PIXELS, v + PIXELS, distance);
                        break;
                    }
                    project(shape, u, v, distance);
                }
            }
        }
        if (clear) {
            length = LENGTH;
            partial = false;
            return;
        }
        float min = LENGTH;
        length = 0;
        for (float depth : depths) {
            min = Math.min(min, depth);
            length = Math.max(length, depth);
        }
        partial = min < length;
    }

    private void project(VoxelShape shape, int u, int v, int distance) {
        shape.forAllBoxes((x0, y0, z0, x1, y1, z1) -> {
            double left = near(right, x0, y0, z0, x1, y1, z1);
            double top = near(forward, x0, y0, z0, x1, y1, z1);
            double depth = near(facing, x0, y0, z0, x1, y1, z1);
            double spanX = right.getAxis().choose(x1 - x0, y1 - y0, z1 - z0);
            double spanZ = forward.getAxis().choose(x1 - x0, y1 - y0, z1 - z0);
            // 非整像素碰撞体向外覆盖到相交单元，防止薄边界在投影时消失。
            cover(u + (int) Math.floor(left * PIXELS), v + (int) Math.floor(top * PIXELS),
                u + (int) Math.ceil((left + spanX) * PIXELS), v + (int) Math.ceil((top + spanZ) * PIXELS),
                (float) (distance + depth));
        });
    }

    private static double near(Direction axis, double x0, double y0, double z0, double x1, double y1, double z1) {
        return axis.getAxisDirection() == Direction.AxisDirection.POSITIVE
            ? axis.getAxis().choose(x0, y0, z0) : 1 - axis.getAxis().choose(x1, y1, z1);
    }

    private void cover(int x0, int z0, int x1, int z1, float depth) {
        // 边界坐标共同的低位零数决定等深格的最大跨度，横纵方向独立计算。
        xEdges |= x0 | x1;
        zEdges |= z0 | z1;
        int rightEdge = Math.min(width, x1);
        int bottom = Math.min(width, z1);
        for (int z = Math.max(0, z0); z < bottom; z++) {
            for (int x = Math.max(0, x0); x < rightEdge; x++) {
                int index = z * width + x;
                depths[index] = Math.min(depths[index], depth);
            }
        }
    }

    /** 先按喷口外的完整射程查询候选实体，中心受到遮挡时仍要覆盖两侧。 */
    public static AABB damageBounds(BlockPos outlet, Direction facing) {
        double start = -0.5;
        double end = ORIGIN_OFFSET + LENGTH;
        Vec3 center = Vec3.atCenterOf(outlet).relative(facing, (start + end) / 2);
        double diameter = DAMAGE_RADIUS * 2;
        return AABB.ofSize(center,
            facing.getStepX() == 0 ? diameter : end - start,
            facing.getStepY() == 0 ? diameter : end - start,
            facing.getStepZ() == 0 ? diameter : end - start);
    }

    /** 碰撞箱只要有一部分伸入畅通的喷流即可受击，仅与障碍边缘相切时仍受保护。 */
    public boolean reaches(BlockPos outlet, AABB target) {
        AABB box = target.move(-outlet.getX() - 0.5, -outlet.getY() - 0.5, -outlet.getZ() - 0.5);
        double distance = Math.max(-0.5, minAlong(box, facing)) - ORIGIN_OFFSET;
        if (distance >= length || minAlong(box, facing.getOpposite()) >= 0.5) {
            return false;
        }
        double left = minAlong(box, right);
        double rightEdge = -minAlong(box, right.getOpposite());
        double top = minAlong(box, forward);
        double bottom = -minAlong(box, forward.getOpposite());
        double dx = Math.max(0, Math.max(left, -rightEdge));
        double dz = Math.max(0, Math.max(top, -bottom));
        if (dx * dx + dz * dz >= DAMAGE_RADIUS * DAMAGE_RADIUS) {
            return false;
        }
        if (!partial) {
            return true;
        }
        // 向外取整以覆盖不足一个模型像素的露出部分，再排除圆形喷流以外的通道。
        int half = width / 2;
        int x0 = Math.max(-half, (int) Math.floor(left * PIXELS));
        int x1 = Math.min(half, (int) Math.ceil(rightEdge * PIXELS));
        int z0 = Math.max(-half, (int) Math.floor(top * PIXELS));
        int z1 = Math.min(half, (int) Math.ceil(bottom * PIXELS));
        for (int z = z0; z < z1; z++) {
            double cellZ = Math.max(dz, Math.max(z, -z - 1) / (double) PIXELS);
            int row = (z + half) * width + half;
            for (int x = x0; x < x1; x++) {
                if (depths[row + x] <= distance) {
                    continue;
                }
                double cellX = Math.max(dx, Math.max(x, -x - 1) / (double) PIXELS);
                if (cellX * cellX + cellZ * cellZ < DAMAGE_RADIUS * DAMAGE_RADIUS) {
                    return true;
                }
            }
        }
        return false;
    }

    private static double minAlong(AABB box, Direction direction) {
        return direction.getAxisDirection() == Direction.AxisDirection.POSITIVE
            ? box.min(direction.getAxis()) : -box.max(direction.getAxis());
    }

    /** 沿局部 X 轴可合并的相邻像素数的二进制对数。 */
    public int xShift() {
        return Integer.numberOfTrailingZeros(xEdges);
    }

    /** 沿局部 Z 轴可合并的相邻像素数的二进制对数。 */
    public int zShift() {
        return Integer.numberOfTrailingZeros(zEdges);
    }

    public float length() {
        return length;
    }

    /** 返回当前截面供渲染批次读取，深度一致时仅需使用整体长度。 */
    public float[] mask() {
        if (!partial) {
            return CLEAR;
        }
        // 提交阶段仍可能读取上一帧的截面，不能将扫描用的数组交给渲染器。
        if (!Arrays.equals(renderMask, depths)) {
            renderMask = depths.clone();
        }
        return renderMask;
    }
}
