package dev.sails.content;

import net.minecraft.core.Holder;
import net.minecraft.server.packs.VanillaPackResourcesBuilder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.animal.frog.Frog;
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

    /**
     * Redirect target for VanillaPackResourcesBuilder.exposeNamespace calls
     * in the client and server built-in pack builders. Vanilla only exposes
     * the hard-coded "minecraft"/"realms" namespaces, so Sails' assets and
     * data inside the patched jar need the explicit "sails" namespace.
     */
    public static VanillaPackResourcesBuilder exposeSailsNamespaces(VanillaPackResourcesBuilder builder,
                                                                    String[] namespaces) {
        VanillaPackResourcesBuilder result = builder.exposeNamespace(namespaces);
        for (String namespace : namespaces) {
            if ("sails".equals(namespace)) {
                return result;
            }
        }
        result.exposeNamespace("sails");
        return result;
    }

    /**
     * Redirect target for DefaultAttributes' validate() lambda. Echo Wisp's
     * attribute supplier is installed lazily on the first getSupplier call
     * (after attribute holders are bound), so validate() must not report it
     * as attribute-less during early bootstrap.
     */
    public static boolean hasSupplierSails(EntityType<?> type) {
        return type == SailsContent.ECHO_WISP
                || type == SailsContent.VOIDCRYSTAL_FROG
                || DefaultAttributes.hasSupplier(type);
    }

    /**
     * Redirect target for Frog.canEat calls in FrogAttackablesSensor and ShootTongue.
     * Endermites are added to the frog diet for Voidcrystal Frogs (vanilla frogs also
     * accept them through the shared predicate, matching the vanilla brain path).
     */
    public static boolean canEat(LivingEntity target) {
        return target.getType() == EntityTypes.ENDERMITE || Frog.canEat(target);
    }
}
