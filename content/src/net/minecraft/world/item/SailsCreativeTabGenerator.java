package net.minecraft.world.item;

import dev.sails.content.SailsContent;

/**
 * Helper placed in the vanilla item package because CreativeModeTab.Output is
 * protected at compile time in 26.4.1.
 */
public final class SailsCreativeTabGenerator implements CreativeModeTab.DisplayItemsGenerator {
    @Override
    public void accept(CreativeModeTab.ItemDisplayParameters parameters, CreativeModeTab.Output output) {
        for (Item item : SailsContent.ITEMS) {
            output.accept(item);
        }
    }
}