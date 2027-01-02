package dev.anvilcraft.pigeonplus.block.entity;

import dev.anvilcraft.pigeonplus.block.AirIntakeBlock;
import dev.anvilcraft.pigeonplus.util.AirIntakeFluidHandler;
import dev.anvilcraft.pigeonplus.util.StasisTimeFreezeManager;
import dev.dubhe.anvilcraft.util.GravityManager.GravitySourceManager;
import dev.dubhe.anvilcraft.util.GravityManager.GravitySourceType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public class AirIntakeBlockEntity extends BlockEntity {
    static final GravitySourceType GRAVITY = new GravitySourceType(2, 4);
    private static final Map<Entity, Pull> PULLED = new WeakHashMap<>();
    private @Nullable Pull currentPull;
    private final AirIntakeFluidHandler fluidHandler = new AirIntakeFluidHandler(this);

    public AirIntakeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public AirIntakeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIR_INTAKE.get(), pos, state);
    }

    public static void registerGravity() {
        GravitySourceManager.registerSourceType(AirIntakeBlock.class, GRAVITY::radius, GRAVITY::strength);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AirIntakeBlockEntity intake) {
        if (!intake.isWorking()) {
            intake.stopPulling();
            return;
        }
        Direction face = AirIntakeBlock.getIntakeDirection(state);
        Vec3 normal = Vec3.atLowerCornerOf(face.getNormal());
        Vec3 center = Vec3.atCenterOf(pos).add(normal.scale(0.375));
        if (intake.currentPull == null || intake.currentPull.face != face) {
            GravitySourceManager.upsertSource(level, pos, center, GRAVITY);
        }

        var pull = new Pull(pos, face, center, level.getGameTime());
        intake.currentPull = pull;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(GRAVITY.radius()))) {
            Vec3 target = mob.getBoundingBox().getCenter();
            Vec3 offset = center.subtract(target);
            double distance = offset.length();
            if (distance > GRAVITY.radius() || offset.dot(normal) >= 0 || mob.isPassenger() || mob.isVehicle()
                || !mob.isAlive() || mob.noPhysics || mob.isNoGravity() || StasisTimeFreezeManager.isFrozen(mob)) {
                continue;
            }
            Pull other = PULLED.get(mob);
            if (other != null && other.tick == pull.tick && other.center.distanceTo(target) <= distance) {
                continue;
            }
            if (!IntakeSight.visible(level, pos, face, mob.getBoundingBox())) {
                continue;
            }
            PULLED.put(mob, pull);
            // 只调整速度，靠方块碰撞让不同体型的生物贴住进气面，避免横向惯性使它们来回摆动。
            Vec3 velocity = offset.scale(Math.min(0.5, 0.45 / distance));
            mob.setDeltaMovement(velocity);
        }
    }

    public static void excludePulledNeighbors(Entity entity, List<Entity> neighbors) {
        if (neighbors.isEmpty() || entity.level().isClientSide()) {
            return;
        }
        Pull pull = PULLED.get(entity);
        // 实体先于方块实体更新，同一进气口上一刻吸住的生物共享同一个 Pull。
        Level level = entity.level();
        if (pull != null && pull.tick == level.getGameTime() - 1 && level.isLoaded(pull.pos)
            && level.getBlockEntity(pull.pos) instanceof AirIntakeBlockEntity intake && intake.currentPull == pull) {
            neighbors.removeIf(other -> PULLED.get(other) == pull);
        }
    }

    private void stopPulling() {
        if (this.currentPull != null && this.level != null) {
            GravitySourceManager.removeSource(this.level, this.worldPosition);
            this.currentPull = null;
        }
    }

    @Override
    public void setRemoved() {
        this.stopPulling();
        super.setRemoved();
    }

    private record Pull(BlockPos pos, Direction face, Vec3 center, long tick) {
    }

    public AirIntakeFluidHandler getFluidHandler() {
        return this.fluidHandler;
    }

    public Direction intakeDirection() {
        return AirIntakeBlock.getIntakeDirection(this.getBlockState());
    }

    public Direction portDirection() {
        return AirIntakeBlock.getPortDirection(this.getBlockState());
    }

    public boolean isWorking() {
        return this.fluidHandler.canIntake();
    }
}
