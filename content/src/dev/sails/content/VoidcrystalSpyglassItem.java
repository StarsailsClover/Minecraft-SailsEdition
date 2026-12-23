package dev.sails.content;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpyglassItem;

/** Vanilla SpyglassItem behavior; scoping and 2x zoom are wired through SailsClientHooks. */
public final class VoidcrystalSpyglassItem extends SpyglassItem {
    public VoidcrystalSpyglassItem(Item.Properties properties) {
        super(properties);
    }
}