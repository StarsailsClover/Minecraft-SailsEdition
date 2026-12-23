package dev.sails.content;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Voidcrystal Frog: reuses vanilla frog model/AI and drops one Voidcrystal Froglight
 * shortly after eating an endermite.
 */
public class VoidcrystalFrog extends Frog {
    private static final int FROGLIGHT_DROP_DELAY = 60;
    private static final int FROGLIGHT_COOLDOWN = 6000;

    private int froglightDropTick = -1;
    private int nextFroglightTick;

    public VoidcrystalFrog(EntityType<? extends Frog> type, Level level) {
        super(type, level);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        boolean hurt = super.doHurtTarget(level, target);
        if (hurt && target instanceof Endermite endermite && !endermite.isAlive()
                && this.froglightDropTick < 0 && this.tickCount >= this.nextFroglightTick) {
            this.froglightDropTick = this.tickCount + FROGLIGHT_DROP_DELAY;
            this.nextFroglightTick = this.tickCount + FROGLIGHT_COOLDOWN;
        }
        return hurt;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel level
                && this.froglightDropTick >= 0 && this.tickCount >= this.froglightDropTick) {
            this.froglightDropTick = -1;
            ItemEntity drop = new ItemEntity(level,
                    this.getX(), this.getY() + 0.5D, this.getZ(),
                    new ItemStack(SailsContent.VOIDCRYSTAL_FROGLIGHT));
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        return SailsContent.VOIDCRYSTAL_FROG.create(level, EntitySpawnReason.BREEDING);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("FroglightDropTick", this.froglightDropTick);
        output.putInt("NextFroglightTick", this.nextFroglightTick);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.froglightDropTick = input.getIntOr("FroglightDropTick", -1);
        this.nextFroglightTick = input.getIntOr("NextFroglightTick", 0);
    }
}