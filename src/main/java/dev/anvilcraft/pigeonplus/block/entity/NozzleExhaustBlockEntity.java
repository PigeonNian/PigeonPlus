package dev.anvilcraft.pigeonplus.block.entity;

import com.mojang.datafixers.util.Pair;
import dev.anvilcraft.pigeonplus.block.NozzleBlock;
import dev.anvilcraft.pigeonplus.block.NozzleLightBlock;
import dev.anvilcraft.pigeonplus.client.particle.NozzleImpactParticle;
import dev.anvilcraft.pigeonplus.init.AddonBlocks;
import dev.anvilcraft.pigeonplus.init.AddonDamageTypes;
import dev.anvilcraft.pigeonplus.init.AddonHeaterInfos;
import dev.anvilcraft.pigeonplus.init.AddonParticles;
import dev.anvilcraft.pigeonplus.init.ModCriterionTriggers;
import dev.anvilcraft.pigeonplus.recipe.NozzleJetRecipe;
import dev.anvilcraft.pigeonplus.util.NozzleCoordinates;
import dev.anvilcraft.pigeonplus.util.NozzleExhaustUtil;
import dev.anvilcraft.pigeonplus.util.NozzleOcclusion;
import dev.anvilcraft.pigeonplus.util.NozzleSoundField;
import dev.anvilcraft.pigeonplus.util.StasisTimeFreezeManager;
import dev.dubhe.anvilcraft.api.chargecollector.ChargeCollectorManager;
import dev.dubhe.anvilcraft.api.heat.HeatRecorder;
import dev.dubhe.anvilcraft.api.heat.HeatTier;
import dev.dubhe.anvilcraft.api.heat.HeaterManager;
import dev.dubhe.anvilcraft.block.entity.heatable.HeatableBlockEntity;
import dev.dubhe.anvilcraft.AnvilCraft;
import dev.dubhe.anvilcraft.block.entity.LargeCauldronBlockEntity;
import dev.dubhe.anvilcraft.init.ModParticles;
import dev.dubhe.anvilcraft.init.block.ModBlockTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;

public class NozzleExhaustBlockEntity extends BlockEntity {
    public static final int STARTUP_TICKS = 28;
    public static final int VISUAL_PARTICLE_DELAY_TICKS = 10;
    public static final int FLAME_GROWTH_TICKS = 6;
    public static final double NOZZLE_ACTIVATION_RADIUS = 8.0;
    private static final int CENTER_HEAT_INTERVAL_TICKS = 10;
    private static final int CENTER_HEAT_DURATION_TICKS = 20 * 20;
    private static final int STEAM_SAMPLE_STRIDE = 3;
    private static final int CHARGE_PER_HEATABLE = 512;
    public static final int BLOCKED_EXPLODE_TICKS = 200;
    private static final float NOZZLE_EXPLOSION_RADIUS = 2.5F;
    private static final String EXHAUST_TICKS_TAG = "ExhaustTicks";
    private static final String BLOCKED_TICKS_TAG = "BlockedTicks";
    private static final String ACTIVE_PROPELLANT_TAG = "ActivePropellant";

    private int duration;
    private int blockedTicks;
    private @Nullable NozzleOcclusion damageOcclusion;
    private NozzleExhaustUtil.JetPropellant activePropellant =
        NozzleExhaustUtil.JetPropellant.KEROSENE;

    public NozzleExhaustBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NOZZLE_EXHAUST.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, NozzleExhaustBlockEntity entity) {
        if (level instanceof ServerLevel serverLevel) {
            entity.serverTick(serverLevel);
            return;
        }
        entity.clientTick(level);
    }

    private void serverTick(ServerLevel level) {
        var jet = NozzleExhaustUtil.findStructuralJet(level, this.worldPosition);
        if (jet == null) {
            this.stopExhaust();
            return;
        }
        LargeCauldronBlockEntity cauldron = jet.cauldron();
        Direction facing = jet.facing();
        BlockPos outletPos = jet.outletPos();
        NozzleJetRecipe recipe = NozzleExhaustUtil.findRecipe(cauldron);
        if (recipe == null || !cauldron.isIgnited() || jet.isPowered(level, this.worldPosition)) {
            this.stopExhaust();
            return;
        }
        boolean styleChanged = this.activePropellant != recipe.renderType();
        this.activePropellant = recipe.renderType();

        if (level.getGameTime() % recipe.intervalTicks() == 0
            && !NozzleExhaustUtil.consumePropellantOnce(cauldron, recipe)) {
            this.stopExhaust();
            return;
        }

        if (NozzleExhaustUtil.isOutletAreaFullyBlocked(level, outletPos, facing)) {
            this.blockedTicks++;
            if (this.blockedTicks >= BLOCKED_EXPLODE_TICKS) {
                this.explodeNozzle(level, outletPos);
                return;
            }
        } else if (this.blockedTicks != 0) {
            this.blockedTicks = 0;
            this.setChanged();
        }

        HeaterManager.addProducer(this.worldPosition, level, AddonHeaterInfos.NO_MAGNET_NOZZLE_EXHAUST);
        HeaterManager.addProducer(this.worldPosition, level, AddonHeaterInfos.MAGNET_NOZZLE_EXHAUST);
        if (this.duration >= VISUAL_PARTICLE_DELAY_TICKS + FLAME_GROWTH_TICKS) {
            this.accelerateEntities(level, outletPos, facing, recipe.momentum());
        }
        this.hurtEntities(level, outletPos, facing);
        this.igniteObstructingBlock(level, outletPos, facing);
        this.provideCharge(level);
        boolean activating = this.duration == 0;
        this.tickExhaust(styleChanged);
        if (this.duration > VISUAL_PARTICLE_DELAY_TICKS && cauldron.isIgnited() && !this.isRemoved()) {
            AddonBlocks.NOZZLE_LIGHT.get().illuminate(level, outletPos, facing, flameLength(this.duration));
            int age = this.duration - VISUAL_PARTICLE_DELAY_TICKS - 1;
            // 相邻声段的尾音交叠，停机后已经发出的声音仍会传到远处。
            if (age % NozzleSoundField.INTERVAL == 0) {
                NozzleSoundField.emit(level, outletPos, age == 0);
            }
        }
        if (activating) {
            this.grantNozzleActivation(level);
        }
    }

    private static int flameLength(int duration) {
        int age = Math.min(duration - VISUAL_PARTICLE_DELAY_TICKS, FLAME_GROWTH_TICKS);
        return Math.ceilDiv(NozzleExhaustUtil.JET_RENDER_LENGTH * age, FLAME_GROWTH_TICKS);
    }

    private void clientTick(Level level) {
        if (this.getExhaustPhase() == ExhaustPhase.IDLE) {
            return;
        }
        var jet = NozzleExhaustUtil.findStructuralJet(level, this.worldPosition);
        if (jet == null || !jet.isActive(level, this.worldPosition)) {
            return;
        }
        if (this.duration < VISUAL_PARTICLE_DELAY_TICKS) {
            this.duration++;
            return;
        }
        this.spawnParticles(level, jet.facing(), jet.outletPos());
        this.duration++;
    }

    public ExhaustPhase getExhaustPhase() {
        if (this.duration <= 0) {
            return ExhaustPhase.IDLE;
        }
        return this.duration <= STARTUP_TICKS ? ExhaustPhase.STARTING : ExhaustPhase.FIRING;
    }

    public boolean isExhaustStarting() {
        return this.getExhaustPhase() == ExhaustPhase.STARTING;
    }

    public boolean isExhaustFiring() {
        return this.getExhaustPhase() == ExhaustPhase.FIRING;
    }

    public NozzleExhaustUtil.JetPropellant getActivePropellant() {
        return this.activePropellant;
    }

    private void tickExhaust(boolean styleChanged) {
        ExhaustPhase previous = this.getExhaustPhase();
        this.duration++;
        if (styleChanged || previous != this.getExhaustPhase()) {
            this.syncToClient();
        } else {
            this.setChanged();
        }
    }

    private void stopExhaust() {
        if (this.duration == 0 && this.blockedTicks == 0) {
            return;
        }
        this.duration = 0;
        this.blockedTicks = 0;
        this.damageOcclusion = null;
        this.syncToClient();
    }

    private void explodeNozzle(ServerLevel level, BlockPos outletPos) {
        this.grantNozzleExplosion(level);
        BlockState state = this.getBlockState();
        if (state.getBlock() instanceof NozzleBlock nozzle && nozzle.isMainPart(state)) {
            nozzle.forEachPart(level, this.worldPosition, partPos -> {
                BlockState oldState = level.getBlockState(partPos);
                BlockState newState = oldState.getFluidState().createLegacyBlock();
                level.setBlockAndUpdate(partPos, newState);
            });
        }
        Vec3 center = Vec3.atCenterOf(outletPos);
        level.explode(null, center.x, center.y, center.z, NOZZLE_EXPLOSION_RADIUS, Level.ExplosionInteraction.BLOCK);
    }

    private void grantNozzleExplosion(ServerLevel level) {
        Vec3 center = Vec3.atCenterOf(this.worldPosition);
        double radiusSqr = NOZZLE_ACTIVATION_RADIUS * NOZZLE_ACTIVATION_RADIUS;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || player.distanceToSqr(center) > radiusSqr) {
                continue;
            }
            ModCriterionTriggers.NOZZLE_EXPLOSION.get().trigger(player);
        }
    }

    private void grantNozzleActivation(ServerLevel level) {
        Vec3 center = Vec3.atCenterOf(this.worldPosition);
        double radiusSqr = NOZZLE_ACTIVATION_RADIUS * NOZZLE_ACTIVATION_RADIUS;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || player.distanceToSqr(center) > radiusSqr) {
                continue;
            }
            ModCriterionTriggers.NOZZLE_GAS_ACTIVATED.get().trigger(player);
        }
    }

    private void syncToClient() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = this.getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    public Pair<Set<BlockPos>, Set<BlockPos>> getHeatingPoses() {
        if (this.level == null) {
            return Pair.of(Set.of(), Set.of());
        }
        return NozzleExhaustUtil.collectRingTargets(this.level, this.worldPosition).toHeatingPoses();
    }

    private void hurtEntities(Level level, BlockPos startPos, Direction facing) {
        if (level.getGameTime() % 10 != 0) {
            return;
        }
        Collection<Entity> entities = level.getEntitiesOfClass(
            Entity.class,
            NozzleOcclusion.damageBounds(startPos, facing),
            entity -> !entity.fireImmune()
        );
        if (entities.isEmpty()) {
            return;
        }
        NozzleOcclusion jet = this.damageOcclusion;
        if (jet == null || !jet.matches(facing, NozzleOcclusion.RUNNING_RADIUS)) {
            jet = new NozzleOcclusion(facing, NozzleOcclusion.RUNNING_RADIUS);
            this.damageOcclusion = jet;
        }
        jet.update(level, startPos);
        for (Entity entity : entities) {
            if (!jet.reaches(startPos, entity.getBoundingBox())) {
                continue;
            }
            entity.igniteForSeconds(15.0f);
            if (entity.hurt(AddonDamageTypes.nozzleExhaust(level), 16.0f)) {
                entity.playSound(SoundEvents.GENERIC_BURN, 0.4f, 2.0f + RandomSource.create().nextFloat() * 0.4f);
            }
        }
    }

    private void igniteObstructingBlock(ServerLevel level, BlockPos startPos, Direction facing) {
        if (level.getGameTime() % CENTER_HEAT_INTERVAL_TICKS != 0) {
            return;
        }
        BlockPos obstructionPos = NozzleExhaustUtil.getJetRenderObstructionPos(
            level,
            startPos,
            facing,
            NozzleExhaustUtil.JET_RENDER_LENGTH
        );
        if (obstructionPos == null) {
            return;
        }
        BlockState obstructionState = level.getBlockState(obstructionPos);
        if (this.heatObstructingBlockToIncandescent(level, obstructionPos, obstructionState)) {
            return;
        }
        if (!obstructionState.isFlammable(level, obstructionPos, facing.getOpposite())) {
            return;
        }
        BlockPos firePos = obstructionPos.relative(facing.getOpposite());
        // 原版点火要求目标格为空气，喷焰光源必须先让出位置。
        NozzleLightBlock.clear(level, firePos);
        if (!BaseFireBlock.canBePlacedAt(level, firePos, facing)) {
            return;
        }
        level.setBlockAndUpdate(firePos, BaseFireBlock.getState(level, firePos));
    }

    private boolean heatObstructingBlockToIncandescent(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(ModBlockTags.HEATABLE_BLOCKS)) {
            return false;
        }
        Optional<HeatTier> currentTier = HeatRecorder.getTier(level, pos, state);
        if (currentTier.isPresent() && currentTier.get().compareTo(HeatTier.INCANDESCENT) >= 0) {
            if (level.getBlockEntity(pos) instanceof HeatableBlockEntity heatable) {
                heatable.addDurationInTick(CENTER_HEAT_DURATION_TICKS);
            }
            return true;
        }
        Optional<Block> incandescentBlock = HeatRecorder.getId(level, pos, state)
            .flatMap(id -> HeatRecorder.getHeatableBlock(id, HeatTier.INCANDESCENT));
        if (incandescentBlock.isEmpty()) {
            return false;
        }
        Block block = incandescentBlock.get();
        BlockState incandescentState = block.defaultBlockState();
        level.setBlock(pos, incandescentState, Block.UPDATE_CLIENTS);
        if (block instanceof EntityBlock entityBlock) {
            BlockEntity blockEntity = entityBlock.newBlockEntity(pos, incandescentState);
            if (blockEntity instanceof HeatableBlockEntity heatable) {
                level.setBlockEntity(heatable);
                heatable.addDurationInTick(CENTER_HEAT_DURATION_TICKS);
            }
        }
        return true;
    }

    private void accelerateEntities(
        ServerLevel level,
        BlockPos startPos,
        Direction facing,
        double momentum
    ) {
        int effectiveHeight = NozzleExhaustUtil.getEffectiveJetLength(
            level,
            startPos,
            facing,
            NozzleExhaustUtil.JET_RANGE_HEIGHT
        );
        if (effectiveHeight <= 0) {
            return;
        }
        Vec3 acceleration = Vec3.atLowerCornerOf(facing.getNormal()).scale(momentum);
        Collection<Entity> entities = level.getEntitiesOfClass(
            Entity.class,
            NozzleExhaustUtil.getJetEffectBounds(startPos, facing, effectiveHeight),
            entity -> !entity.isSpectator() && NozzleExhaustUtil.isInJetCenterLine(entity, startPos, facing)
        );
        for (Entity entity : entities) {
            if (!StasisTimeFreezeManager.captureMomentum(entity, acceleration)) {
                entity.setDeltaMovement(entity.getDeltaMovement().add(acceleration));
                entity.hurtMarked = true;
            }
        }
    }

    private void provideCharge(Level level) {
        if (level.getGameTime() % (AnvilCraft.CONFIG.machines.chargeCollectorInputCooldown * 20) != 0) {
            return;
        }
        ChargeCollectorManager instance = ChargeCollectorManager.getInstance(level);
        NozzleExhaustUtil.NozzleRingTargets targets =
            NozzleExhaustUtil.collectRingTargets(level, this.worldPosition);
        for (BlockPos pos : targets.magnetHeatablePoses()) {
            instance.charge(CHARGE_PER_HEATABLE, pos);
        }
        for (BlockPos pos : targets.noMagnetHeatablePoses()) {
            instance.charge(CHARGE_PER_HEATABLE, pos);
        }
    }

    private void spawnParticles(Level level, Direction facing, BlockPos outletPos) {
        RandomSource random = level.getRandom();
        NozzleExhaustUtil.JetPropellant propellant = this.activePropellant;
        var intakeParticle = propellant == NozzleExhaustUtil.JetPropellant.HYDROGEN
            ? AddonParticles.ROLLING_HYDROGEN_PLASMA.get()
            : AddonParticles.ROLLING_PLASMA.get();
        double baseAxis = -0.92;
        if (this.duration % 3 == 0) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = 0.64 + random.nextDouble() * 0.3;
            double dx = Math.cos(angle);
            double dz = Math.sin(angle);
            Vec3 pos = NozzleCoordinates.point(outletPos, facing, 0.5 + dx * radius, baseAxis, 0.5 + dz * radius);
            Vec3 velocity = NozzleCoordinates.vector(facing, -dz * 0.022, 0.85 + random.nextDouble() * 0.38, dx * 0.022);
            var spark = switch (propellant) {
                case HYDROGEN -> AddonParticles.ROLLING_HYDROGEN_PLASMA.get();
                case METHANE -> AddonParticles.ROLLING_METHANE_PLASMA.get();
                default -> ModParticles.PLASMA_JETS.get();
            };
            level.addParticle(spark, pos.x, pos.y, pos.z, velocity.x, velocity.y, velocity.z);
        }

        for (int i = 0; i < 2; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = 2.0 + random.nextDouble() * 0.4;
            double dirX = Math.cos(angle);
            double dirZ = Math.sin(angle);
            double rimX = 0.5 + dirX * radius;
            double rimZ = 0.5 + dirZ * radius;
            double rimAxis = baseAxis + 0.5 + random.nextDouble() * 0.22;
            double targetScale = 0.5 / Math.max(Math.abs(dirX), Math.abs(dirZ));
            double targetX = 0.5 + dirX * targetScale;
            double targetAxis = rimAxis + 2.0;
            double targetZ = 0.5 + dirZ * targetScale;
            double speed = 0.11 + random.nextDouble() * 0.09;
            double inwardX = targetX - rimX;
            double inwardY = targetAxis - rimAxis;
            double inwardZ = targetZ - rimZ;
            double inwardLength = Math.sqrt(inwardX * inwardX + inwardY * inwardY + inwardZ * inwardZ);
            if (inwardLength > 1.0E-6) {
                inwardX = inwardX / inwardLength * speed;
                inwardY = inwardY / inwardLength * speed;
                inwardZ = inwardZ / inwardLength * speed;
            }
            Vec3 pos = NozzleCoordinates.point(outletPos, facing, rimX, rimAxis, rimZ);
            Vec3 fastVelocity = NozzleCoordinates.vector(
                facing,
                inwardX * 0.72 + (random.nextDouble() - 0.5) * 0.012,
                inwardY * 0.72 + (random.nextDouble() - 0.5) * 0.012,
                inwardZ * 0.72 + (random.nextDouble() - 0.5) * 0.012
            );
            Vec3 slowVelocity = NozzleCoordinates.vector(
                facing,
                inwardX * 0.56 + (random.nextDouble() - 0.5) * 0.010,
                inwardY * 0.56 + (random.nextDouble() - 0.5) * 0.010,
                inwardZ * 0.56 + (random.nextDouble() - 0.5) * 0.010
            );
            level.addParticle(intakeParticle, pos.x, pos.y, pos.z, fastVelocity.x, fastVelocity.y, fastVelocity.z);
            level.addParticle(intakeParticle, pos.x, pos.y, pos.z, slowVelocity.x, slowVelocity.y, slowVelocity.z);
        }

        // 客户端在生成粒子后递增计时，取本刻结束时的喷焰长度。
        int length = flameLength(this.duration + 1);
        if (!NozzleImpactParticle.inRange(outletPos, facing, length)) {
            return;
        }
        BlockPos obstructionPos = NozzleExhaustUtil.getJetRenderObstructionPos(level, outletPos, facing, length - 1);
        if (obstructionPos != null) {
            spawnImpactParticles(level, outletPos, obstructionPos, facing, length);
            length = outletPos.distManhattan(obstructionPos);
        }
        if (facing.getAxis().isHorizontal()) {
            this.spawnSteam(level, outletPos, facing, length);
        }
    }

    private void spawnSteam(Level level, BlockPos outlet, Direction facing, int length) {
        Direction side = facing.getClockWise();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        RandomSource random = level.getRandom();
        // 分刻轮换采样，整条水道每刻最多生成八团蒸汽，单格水面也能被采到。
        int first = this.duration % STEAM_SAMPLE_STRIDE;
        for (int offset = first; offset < length; offset += STEAM_SAMPLE_STRIDE) {
            int firstLane = (offset / STEAM_SAMPLE_STRIDE + this.duration / STEAM_SAMPLE_STRIDE) % 3;
            for (int i = 0; i < 3; i++) {
                int lane = (firstLane + i) % 3 - 1;
                pos.set(outlet).move(facing, offset).move(side, lane);
                float height = findWaterSurface(level, pos);
                if (height <= 0) {
                    continue;
                }
                double forward = 0.24 + random.nextDouble() * 0.28;
                int sign = lane == 0 ? (random.nextBoolean() ? 1 : -1) : lane;
                double lateral = sign * (0.09 + random.nextDouble() * 0.23);
                level.addParticle(AddonParticles.NOZZLE_STEAM.get(),
                    pos.getX() + 0.1 + random.nextDouble() * 0.8,
                    pos.getY() + (double) height + 0.08,
                    pos.getZ() + 0.1 + random.nextDouble() * 0.8,
                    facing.getStepX() * forward + side.getStepX() * lateral,
                    0.035 + random.nextDouble() * 0.09,
                    facing.getStepZ() * forward + side.getStepZ() * lateral
                );
                break;
            }
        }
    }

    // 成功时游标停在水面所在格，返回格内水位。喷流与水面之间最多留一格空隙。
    private static float findWaterSurface(Level level, BlockPos.MutableBlockPos pos) {
        if (!level.isLoaded(pos)) {
            return 0;
        }
        for (int depth = 0; depth <= 2; depth++, pos.move(Direction.DOWN)) {
            BlockState state = level.getBlockState(pos);
            var fluid = state.getFluidState();
            var collision = state.getCollisionShape(level, pos);
            if (depth > 0 && fluid.is(FluidTags.WATER)) {
                float height = fluid.getHeight(level, pos);
                return collision.isEmpty() || collision.max(Direction.Axis.Y) < height ? height : 0;
            }
            if (!fluid.isEmpty() || !collision.isEmpty()) {
                break;
            }
        }
        return 0;
    }

    private static void spawnImpactParticles(Level level, BlockPos outlet, BlockPos obstacle, Direction facing, int length) {
        BlockState state = level.getBlockState(obstacle);
        Vec3 contact = NozzleCoordinates.impactPoint(obstacle, facing, state.getCollisionShape(level, obstacle));
        Vec3 origin = NozzleCoordinates.point(outlet, facing, 0.5, -1, 0.5);
        double distance = contact.distanceTo(origin);
        if (distance >= length) {
            return;
        }
        double strength = Math.sqrt(1 - distance / NozzleExhaustUtil.JET_RENDER_LENGTH) * Math.min(1, (length - distance) / 3);
        RandomSource random = level.getRandom();
        int count = (int) (9 * strength + random.nextDouble());
        if (count == 0) {
            return;
        }
        MapColor material = state.getMapColor(level, obstacle);
        int color = material == MapColor.NONE ? MapColor.STONE.col : material.col;
        var dust = ColorParticleOption.create(AddonParticles.NOZZLE_IMPACT.get(), 0xFF000000 | color);
        double phase = random.nextDouble() * Math.TAU;
        // 来流的侧向分量决定撞击后的扩散方向，分扇区采样让稀疏的尘团也能围住落点。
        for (int i = 0; i < count; i++) {
            double angle = phase + (i + random.nextDouble() * 0.65) * Math.TAU / count;
            Vec3 flow = NozzleCoordinates.vector(facing, Math.cos(angle) * 0.4, 1, Math.sin(angle) * 0.4).scale(strength);
            level.addParticle(dust, contact.x, contact.y, contact.z, flow.x, flow.y, flow.z);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(EXHAUST_TICKS_TAG, this.duration);
        tag.putInt(BLOCKED_TICKS_TAG, this.blockedTicks);
        tag.putString(ACTIVE_PROPELLANT_TAG, this.activePropellant.name());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains(EXHAUST_TICKS_TAG)) {
            this.duration = Math.max(0, tag.getInt(EXHAUST_TICKS_TAG));
        }
        if (tag.contains(BLOCKED_TICKS_TAG)) {
            this.blockedTicks = Math.max(0, tag.getInt(BLOCKED_TICKS_TAG));
        }
        this.activePropellant = parsePropellant(tag.getString(ACTIVE_PROPELLANT_TAG));
    }

    private static NozzleExhaustUtil.JetPropellant parsePropellant(String name) {
        for (NozzleExhaustUtil.JetPropellant propellant : NozzleExhaustUtil.JetPropellant.values()) {
            if (propellant.name().equals(name)) {
                return propellant;
            }
        }
        return NozzleExhaustUtil.JetPropellant.KEROSENE;
    }

    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveWithoutMetadata(registries);
    }

    public enum ExhaustPhase {
        IDLE,
        STARTING,
        FIRING
    }
}
