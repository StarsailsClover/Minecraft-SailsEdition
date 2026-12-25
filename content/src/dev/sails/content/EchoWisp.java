package dev.sails.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Passive End wisp that circles a home point or a nearby voidcrystal cluster. */
public class EchoWisp extends PathfinderMob {
    /** Animation clips shared with {@link EchoWispAnimations}. */
    public static final int ANIM_IDLE = 0;
    public static final int ANIM_FLY = 1;
    public static final int ANIM_STARTLE = 2;

    private static final double HOME_RADIUS = 16.0D;
    private static final double ORBIT_RADIUS = 8.0D;
    private static final int TELEPORT_COOLDOWN_TICKS = 30;
    private static final int PANIC_TICKS = 40;
    private static final int STARTLE_TICKS = 14;
    /** 0.20 s into the startle clip: the upward launch stretch where the blink happens. */
    private static final int STARTLE_TELEPORT_TICK = 4;
    private static final double MOVING_SPEED_SQR = 0.0025D;

    private static final EntityDataAccessor<Integer> DATA_ANIM_STATE =
            SynchedEntityData.defineId(EchoWisp.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANIM_TICKS =
            SynchedEntityData.defineId(EchoWisp.class, EntityDataSerializers.INT);

    private BlockPos homePos;
    private BlockPos orbitCenter;
    private int orbitRefreshTick;
    private int nextTeleportTick;
    private int panicTicks;

    public EchoWisp(EntityType<? extends EchoWisp> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ANIM_STATE, ANIM_IDLE);
        builder.define(DATA_ANIM_TICKS, 0);
    }

    public int getAnimState() {
        return this.entityData.get(DATA_ANIM_STATE);
    }

    public int getAnimTicks() {
        return this.entityData.get(DATA_ANIM_TICKS);
    }

    private void setAnim(int state, int ticks) {
        this.entityData.set(DATA_ANIM_STATE, state);
        this.entityData.set(DATA_ANIM_TICKS, ticks);
    }

    /** Advances a looping clip, or resets to tick 0 when switching clips. */
    private void advanceAnim(int state) {
        if (this.getAnimState() == state) {
            this.entityData.set(DATA_ANIM_TICKS, this.getAnimTicks() + 1);
        } else {
            this.setAnim(state, 0);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 8.0D)
                .add(Attributes.FLYING_SPEED, 0.25D)
                .add(Attributes.MOVEMENT_SPEED, 0.15D);
    }

    @Override
    protected void registerGoals() {
        // Custom flight AI lives in aiStep(); no vanilla goal selectors are used.
    }

    @Override
    public void aiStep() {
        if (this.level() instanceof ServerLevel serverLevel) {
            if (this.isNoAi()) {
                this.serverIdleTick();
            } else {
                this.serverTick(serverLevel);
            }
        }
        super.aiStep();
        // No-gravity fliers never land, but Entity.move still accumulates fallDistance
        // while drifting downward; clear it each tick so touching a block cannot hurt.
        this.resetFallDistance();
    }

    /** NoAI wisps hover still and keep the idle loop ticking. */
    private void serverIdleTick() {
        if (this.getDeltaMovement().lengthSqr() > 1.0E-4D) {
            this.setDeltaMovement(Vec3.ZERO);
        }
        this.advanceAnim(ANIM_IDLE);
    }

    private void serverTick(ServerLevel level) {
        if (this.getAnimState() == ANIM_STARTLE) {
            this.tickStartle(level);
            return;
        }
        if (this.homePos == null) {
            this.homePos = this.blockPosition();
        }
        if (this.orbitCenter == null || this.tickCount >= this.orbitRefreshTick) {
            this.orbitCenter = findOrbitCenter(level);
            this.orbitRefreshTick = this.tickCount + 80;
        }

        Player nearest = level.getNearestPlayer(this, 4.0D);
        if (nearest != null && this.tickCount >= this.nextTeleportTick) {
            this.beginStartle();
            return;
        }

        Vec3 pos = this.position();
        Vec3 target;
        double speed;
        if (this.panicTicks > 0) {
            this.panicTicks--;
            Vec3 away = null;
            if (nearest != null) {
                away = new Vec3(this.getX() - nearest.getX(), 0.0D, this.getZ() - nearest.getZ());
            }
            if (away == null || away.lengthSqr() < 1.0E-4D) {
                away = pos.subtract(Vec3.atCenterOf(this.homePos)).multiply(1.0D, 0.0D, 1.0D);
            }
            if (away.lengthSqr() < 1.0E-4D) {
                away = new Vec3(this.random.nextDouble() - 0.5D, 0.0D, this.random.nextDouble() - 0.5D);
            }
            away = away.normalize();
            target = pos.add(away.scale(5.0D)).add(0.0D, 1.5D, 0.0D);
            speed = 0.28D;
        } else {
            Vec3 center = Vec3.atCenterOf(this.orbitCenter);
            double angle = this.tickCount * 0.035D + this.getId() * 0.73D;
            double radius = 2.4D + Math.sin(this.tickCount * 0.021D + this.getId()) * 1.2D;
            target = new Vec3(
                    center.x + Math.cos(angle) * radius,
                    center.y + 0.8D + Math.sin(angle * 1.7D) * 0.9D,
                    center.z + Math.sin(angle) * radius);
            speed = 0.12D;
        }

        if (pos.distanceToSqr(Vec3.atCenterOf(this.homePos)) > HOME_RADIUS * HOME_RADIUS) {
            target = Vec3.atCenterOf(this.homePos).add(0.0D, 1.0D, 0.0D);
            speed = 0.24D;
        }

        Vec3 desired = target.subtract(pos);
        double length = desired.length();
        if (length > 1.0E-4D) {
            double distance = Math.min(length, 5.0D);
            desired = desired.scale(speed / length * Math.min(1.0D, distance / 1.5D));
            this.setDeltaMovement(this.getDeltaMovement().add(desired.subtract(this.getDeltaMovement()).scale(0.3D)));
            float yaw = (float) (Math.atan2(desired.z, desired.x) * (180.0D / Math.PI)) - 90.0F;
            this.setYRot(yaw);
            this.setYHeadRot(yaw);
        }

        if (this.tickCount % 4 == 0) {
            level.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 0.2D, this.getZ(),
                    1, 0.15D, 0.15D, 0.15D, 0.02D);
        }

        boolean moving = this.panicTicks > 0 || this.getDeltaMovement().lengthSqr() > MOVING_SPEED_SQR;
        this.advanceAnim(moving ? ANIM_FLY : ANIM_IDLE);
    }

    private BlockPos findOrbitCenter(ServerLevel level) {
        BlockPos origin = this.homePos;
        BlockPos best = null;
        double bestDistance = ORBIT_RADIUS * ORBIT_RADIUS;
        for (BlockPos candidate : BlockPos.betweenClosed(
                origin.offset(-8, -8, -8), origin.offset(8, 8, 8))) {
            if (level.getBlockState(candidate).is(SailsContent.VOIDCRYSTAL_CLUSTER)) {
                double dx = candidate.getX() - origin.getX();
                double dy = candidate.getY() - origin.getY();
                double dz = candidate.getZ() - origin.getZ();
                double distance = dx * dx + dy * dy + dz * dz;
                if (distance <= bestDistance) {
                    bestDistance = distance;
                    best = candidate.immutable();
                }
            }
        }
        return best != null ? best : origin;
    }

    /** Enters the one-shot startle clip; the blink itself fires mid-clip. */
    private void beginStartle() {
        this.setDeltaMovement(Vec3.ZERO);
        this.setAnim(ANIM_STARTLE, 0);
    }

    private void tickStartle(ServerLevel level) {
        int ticks = this.getAnimTicks() + 1;
        this.setDeltaMovement(Vec3.ZERO);
        if (ticks == STARTLE_TELEPORT_TICK) {
            this.tryTeleport(level);
        }
        if (ticks >= STARTLE_TICKS) {
            this.setAnim(ANIM_FLY, 0);
        } else {
            this.entityData.set(DATA_ANIM_TICKS, ticks);
        }
    }

    private boolean tryTeleport(ServerLevel level) {
        if (this.tickCount < this.nextTeleportTick) {
            return false;
        }
        RandomSource random = this.getRandom();
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double distance = 8.0D + random.nextDouble() * 8.0D;
            double targetX = this.getX() + Math.cos(angle) * distance;
            double targetZ = this.getZ() + Math.sin(angle) * distance;
            int baseY = Mth.floor(this.getY());
            for (int dy = 3; dy >= -5; dy--) {
                double targetY = baseY + dy;
                BlockPos feet = BlockPos.containing(targetX, targetY, targetZ);
                if (!level.isLoaded(feet) || !level.isLoaded(feet.above())) {
                    continue;
                }
                if (!isSafeLanding(level, feet)) {
                    continue;
                }
                Vec3 oldPos = this.position();
                this.teleportTo(targetX, targetY, targetZ);
                this.setDeltaMovement(Vec3.ZERO);
                level.sendParticles(ParticleTypes.PORTAL, oldPos.x, oldPos.y + 0.25D, oldPos.z,
                        16, 0.3D, 0.3D, 0.3D, 0.08D);
                level.sendParticles(ParticleTypes.PORTAL, targetX, targetY + 0.25D, targetZ,
                        16, 0.3D, 0.3D, 0.3D, 0.08D);
                level.playSound(null, targetX, targetY, targetZ, SoundEvents.ENDERMAN_TELEPORT,
                        SoundSource.HOSTILE, 0.8F, 1.2F);
                this.nextTeleportTick = this.tickCount + TELEPORT_COOLDOWN_TICKS;
                this.panicTicks = PANIC_TICKS;
                return true;
            }
        }
        this.nextTeleportTick = this.tickCount + 10;
        return false;
    }

    private static boolean isSafeLanding(ServerLevel level, BlockPos feet) {
        BlockState feetState = level.getBlockState(feet);
        BlockState headState = level.getBlockState(feet.above());
        if (!feetState.getCollisionShape(level, feet).isEmpty()
                || !headState.getCollisionShape(level, feet.above()).isEmpty()) {
            return false;
        }
        if (!feetState.getFluidState().isEmpty() || !headState.getFluidState().isEmpty()) {
            return false;
        }
        BlockPos below = feet.below();
        BlockState belowState = level.getBlockState(below);
        return !belowState.getCollisionShape(level, below).isEmpty()
                && belowState.getFluidState().isEmpty();
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        boolean hurt = super.hurtServer(level, source, amount);
        if (hurt && this.isAlive() && this.getAnimState() != ANIM_STARTLE) {
            this.beginStartle();
        }
        return hurt;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ALLAY_AMBIENT_WITHOUT_ITEM;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ALLAY_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ALLAY_DEATH;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (this.homePos != null) {
            output.putLong("HomePos", this.homePos.asLong());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        long packed = input.getLongOr("HomePos", Long.MIN_VALUE);
        if (packed != Long.MIN_VALUE) {
            this.homePos = BlockPos.of(packed);
        }
    }
}