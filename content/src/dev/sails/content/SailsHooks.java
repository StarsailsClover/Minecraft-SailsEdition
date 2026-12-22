package dev.sails.content;

import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.player.Player;

/** Runtime hook targets for Drop 1 gameplay behaviour. */
public final class SailsHooks {
    private SailsHooks() {
    }

    /**
     * Static-forwarding target for LivingEntity.isLookingAtMe called from
     * Enderman.isBeingStaredBy. Players with Still Gaze never trigger the
     * enderman stare; all other cases delegate to the vanilla logic.
     */
    public static boolean isLookingAtMe(Enderman looker, LivingEntity target,
                                        double tolerance, boolean scale,
                                        boolean useLocation, double[] eyeYOffset) {
        if (target instanceof Player player) {
            Holder<MobEffect> stillGaze = SailsContent.STILL_GAZE_HOLDER;
            if (stillGaze != null && player.hasEffect(stillGaze)) {
                return false;
            }
        }
        return looker.isLookingAtMe(target, tolerance, scale, useLocation, eyeYOffset);
    }
}