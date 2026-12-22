package dev.sails.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;

/** Locator eye projectile that always returns to the world as an item instead of shattering. */
public class EyeOfEcho extends Entity implements ItemSupplier {
    private static final EntityDataAccessor<ItemStack> DATA_ITEM_STACK =
            SynchedEntityData.defineId(EyeOfEcho.class, EntityDataSerializers.ITEM_STACK);
    private static final int FLIGHT_TICKS = 80;

    private Vec3 target;
    private int life;
    private UUID owner;

    public EyeOfEcho(EntityType<? extends EyeOfEcho> type, Level level) {
        super(type, level);
    }

    public EyeOfEcho(Level level, double x, double y, double z) {
        this(SailsContent.EYE_OF_ECHO_ENTITY, level);
        this.setPos(x, y, z);
    }

    public void setOwner(UUID owner) {
        this.owner = owner;
    }

    public UUID getOwner() {
        return this.owner;
    }

    public void setItem(ItemStack stack) {
        if (stack.isEmpty()) {
            this.getEntityData().set(DATA_ITEM_STACK, this.getDefaultItem());
        } else {
            this.getEntityData().set(DATA_ITEM_STACK, stack.copyWithCount(1));
        }
    }

    @Override
    public ItemStack getItem() {
        return this.getEntityData().get(DATA_ITEM_STACK);
    }

    private ItemStack getDefaultItem() {
        return new ItemStack(SailsContent.EYE_OF_ECHO);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_ITEM_STACK, this.getDefaultItem());
    }

    public void signalTo(Vec3 target) {
        Vec3 delta = target.subtract(this.position());
        double horizontal = delta.horizontalDistance();
        if (horizontal > 12.0D) {
            this.target = this.position().add(delta.x / horizontal * 12.0D, 8.0D,
                    delta.z / horizontal * 12.0D);
        } else {
            this.target = target;
        }
        this.life = 0;
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 current = this.position();
        Vec3 next = current.add(this.getDeltaMovement());
        if (!this.level().isClientSide() && this.target != null) {
            this.setDeltaMovement(updateDeltaMovement(this.getDeltaMovement(), next, this.target));
        }
        if (this.level().isClientSide()) {
            Vec3 particleStart = current.subtract(this.getDeltaMovement().scale(0.25D));
            this.spawnParticles(particleStart, this.getDeltaMovement());
        }
        this.setPos(next);

        if (!this.level().isClientSide() && ++this.life > FLIGHT_TICKS) {
            if (this.level() instanceof ServerLevel serverLevel) {
                ItemEntity item = new ItemEntity(serverLevel, this.getX(), this.getY(), this.getZ(),
                        this.getItem().copy());
                item.setDefaultPickUpDelay();
                serverLevel.addFreshEntity(item);
            }
            this.discard();
        }
    }

    private void spawnParticles(Vec3 pos, Vec3 movement) {
        if (this.isInWater()) {
            for (int i = 0; i < 4; i++) {
                this.level().addParticle(ParticleTypes.BUBBLE, pos.x, pos.y, pos.z,
                        movement.x, movement.y, movement.z);
            }
        } else {
            this.level().addParticle(ParticleTypes.PORTAL,
                    pos.x + this.random.nextDouble() * 0.6D - 0.3D,
                    pos.y - 0.5D,
                    pos.z + this.random.nextDouble() * 0.6D - 0.3D,
                    movement.x, movement.y, movement.z);
        }
    }

    private static Vec3 updateDeltaMovement(Vec3 movement, Vec3 pos, Vec3 target) {
        Vec3 toward = new Vec3(target.x - pos.x, 0.0D, target.z - pos.z);
        double distance = toward.length();
        double acceleration = Mth.lerp(0.0025D, movement.horizontalDistance(), distance);
        double y = movement.y;
        if (distance < 1.0D) {
            acceleration *= 0.8D;
            y *= 0.8D;
        }
        double direction = pos.y < movement.y ? 1.0D : -1.0D;
        return toward.scale(acceleration / distance)
                .add(0.0D, y + (direction - y) * 0.015D, 0.0D);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.store("Item", ItemStack.CODEC, this.getItem());
        if (this.owner != null) {
            output.putString("Owner", this.owner.toString());
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.setItem(input.read("Item", ItemStack.CODEC).orElse(this.getDefaultItem()));
        Optional<String> ownerId = input.getString("Owner");
        if (ownerId.isPresent()) {
            try {
                this.owner = UUID.fromString(ownerId.get());
            } catch (IllegalArgumentException ignored) {
                this.owner = null;
            }
        }
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }
}