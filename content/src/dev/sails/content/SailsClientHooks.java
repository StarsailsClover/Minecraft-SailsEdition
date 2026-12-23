package dev.sails.content;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.item.ItemStack;

/** Client-only item and camera hooks for the Voidcrystal Spyglass. */
public final class SailsClientHooks {
    private SailsClientHooks() {
    }

    /**
     * Static-forwarding target for ItemStack.is(Items.SPYGLASS) inside Player.isScoping.
     * Makes the Voidcrystal Spyglass participate in all vanilla scoping behavior.
     */
    public static boolean isSpyglass(ItemStack stack, Object vanillaSpyglass) {
        return stack.getItem() == vanillaSpyglass
                || (SailsContent.VOIDCRYSTAL_SPYGLASS != null
                && stack.getItem() == SailsContent.VOIDCRYSTAL_SPYGLASS);
    }

    /**
     * Redirect target for AbstractClientPlayer.getFieldOfViewModifier in Camera.tickFov.
     * Vanilla spyglass returns 0.1F (10x); Voidcrystal Spyglass returns 0.05F (20x, "2x vanilla").
     */
    public static float getFieldOfViewModifier(AbstractClientPlayer player, boolean firstPerson,
                                               float effectScale) {
        if (SailsContent.VOIDCRYSTAL_SPYGLASS != null
                && player.getUseItem().is(SailsContent.VOIDCRYSTAL_SPYGLASS)) {
            return 0.05F;
        }
        return player.getFieldOfViewModifier(firstPerson, effectScale);
    }

    /**
     * Redirect target for Math.clamp in Camera.tickFov. Vanilla clamps FOV modifiers to [0.1, 1.5];
     * permit the 0.05 Voidcrystal Spyglass zoom while preserving every other clamp boundary.
     */
    public static float clampFov(float value, float min, float max) {
        if (value >= 0.05F && value < min) {
            return value;
        }
        return Math.clamp(value, min, max);
    }
}