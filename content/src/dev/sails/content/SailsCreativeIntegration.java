package dev.sails.content;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;

/**
 * Places Sails Edition content into the vanilla creative category tabs instead
 * of exposing a separate "Sails Edition" tab.
 *
 * <p>Called from a {@code CreativeModeTab.buildContents} before-return hook,
 * after the vanilla generator has populated the tab and its search contents.
 * The collection returned by {@link CreativeModeTab#getDisplayItems()} is the
 * mutable {@code ItemDisplayBuilder.tabContents} set, and the search set is
 * likewise mutable.</p>
 */
public final class SailsCreativeIntegration {
    private SailsCreativeIntegration() {
    }

    public static void onBuildContents(CreativeModeTab tab,
                                       CreativeModeTab.ItemDisplayParameters parameters) {
        if (tab == null || SailsContent.VOIDCRYSTAL_BLOCK == null) {
            return;
        }
        Identifier id = BuiltInRegistries.CREATIVE_MODE_TAB.getKey(tab);
        if (id == null || !"minecraft".equals(id.getNamespace())) {
            return;
        }
        Item[] items = itemsForTab(id.getPath());
        if (items == null) {
            return;
        }
        Collection<ItemStack> displayItems = tab.getDisplayItems();
        if (displayItems == null) {
            return;
        }
        Collection<ItemStack> searchItems = tab.getSearchTabDisplayItems();
        for (Item item : items) {
            if (item == null) {
                continue;
            }
            ItemStack stack = new ItemStack(item);
            if (!displayItems.contains(stack)) {
                displayItems.add(stack);
            }
            if (searchItems != null && !searchItems.contains(stack)) {
                searchItems.add(stack);
            }
        }
    }

    private static Item[] itemsForTab(String tabPath) {
        return switch (tabPath) {
            case "building_blocks" -> new Item[] {
                    SailsContent.VOIDCRYSTAL_BLOCK.asItem(),
                    SailsContent.VOIDCRYSTAL_BRICKS.asItem(),
                    SailsContent.CHISELED_VOIDCRYSTAL_BRICKS.asItem(),
                    SailsContent.ECHO_BRICKS.asItem(),
                    SailsContent.VOIDCRYSTAL_BRICK_STAIRS.asItem(),
                    SailsContent.VOIDCRYSTAL_BRICK_SLAB.asItem(),
                    SailsContent.VOIDCRYSTAL_BRICK_WALL.asItem(),
                    SailsContent.ECHO_BRICK_STAIRS.asItem(),
                    SailsContent.ECHO_BRICK_SLAB.asItem(),
                    SailsContent.ECHO_BRICK_WALL.asItem()
            };
            case "natural_blocks" -> new Item[] {
                    SailsContent.VOIDCRYSTAL_ORE.asItem(),
                    SailsContent.VOIDCRYSTAL_CLUSTER.asItem()
            };
            case "functional_blocks" -> new Item[] {
                    SailsContent.VOIDCRYSTAL_FROGLIGHT.asItem()
            };
            case "tools_and_utilities" -> new Item[] {
                    SailsContent.VOIDCRYSTAL_SPYGLASS,
                    SailsContent.EYE_OF_ECHO
            };
            case "combat" -> new Item[] {
                    SailsContent.VOIDCRYSTAL_SPEAR
            };
            case "food_and_drinks" -> new Item[] {
                    SailsContent.ROASTED_CHORUS_FRUIT,
                    SailsContent.CHORUS_FRUIT_STEW,
                    SailsContent.CHORUS_MUSHROOM_STEW,
                    SailsContent.VIAL_OF_STILL_GAZE
            };
            case "ingredients" -> new Item[] {
                    SailsContent.VOID_SHARD,
                    SailsContent.VOID_CRYSTAL,
                    SailsContent.REFINED_VOIDCRYSTAL
            };
            case "spawn_eggs" -> new Item[] {
                    SailsContent.ECHO_WISP_SPAWN_EGG,
                    SailsContent.VOIDCRYSTAL_FROG_SPAWN_EGG
            };
            default -> null;
        };
    }
}