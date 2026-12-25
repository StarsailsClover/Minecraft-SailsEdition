package dev.sails.content;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.dispenser.DispenseBehaviorIds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import java.util.ArrayList;
import java.util.List;

/**
 * Sails Edition Drop 1 content registry (v0.5 art integration).
 *
 * <p>Injected before {@code BuiltinRegistryBuilder.freeze()} so all entries are
 * present in the built-in registries without loading a mod loader.</p>
 */
public final class SailsContent {
    public static final String NAMESPACE = "sails";

    private static boolean bootstrapped;

    public static final List<Block> BLOCKS = new ArrayList<>();
    public static final List<Item> ITEMS = new ArrayList<>();

    public static Block VOIDCRYSTAL_ORE;
    public static Block VOIDCRYSTAL_BLOCK;
    public static Block VOIDCRYSTAL_BRICKS;
    public static Block CHISELED_VOIDCRYSTAL_BRICKS;
    public static Block ECHO_BRICKS;
    public static Block VOIDCRYSTAL_BRICK_STAIRS;
    public static Block VOIDCRYSTAL_BRICK_SLAB;
    public static Block VOIDCRYSTAL_BRICK_WALL;
    public static Block ECHO_BRICK_STAIRS;
    public static Block ECHO_BRICK_SLAB;
    public static Block ECHO_BRICK_WALL;
    public static Block VOIDCRYSTAL_FROGLIGHT;
    public static Block VOIDCRYSTAL_CLUSTER;

    public static Item VOID_SHARD;
    public static Item VOID_CRYSTAL;
    public static Item REFINED_VOIDCRYSTAL;
    public static Item VOIDCRYSTAL_SPYGLASS;
    public static Item VOIDCRYSTAL_SPEAR;
    public static Item EYE_OF_ECHO;
    public static Item ROASTED_CHORUS_FRUIT;
    public static Item CHORUS_FRUIT_STEW;
    public static Item CHORUS_MUSHROOM_STEW;
    public static Item VIAL_OF_STILL_GAZE;
    public static Item ECHO_WISP_SPAWN_EGG;
    public static Item VOIDCRYSTAL_FROG_SPAWN_EGG;

    public static EntityType<EchoWisp> ECHO_WISP;
    public static EntityType<EyeOfEcho> EYE_OF_ECHO_ENTITY;
    public static EntityType<VoidcrystalFrog> VOIDCRYSTAL_FROG;
    public static AttributeSupplier ECHO_WISP_ATTRIBUTES;
    public static AttributeSupplier VOIDCRYSTAL_FROG_ATTRIBUTES;

    public static MobEffect BLINK;
    public static Holder<MobEffect> BLINK_HOLDER;
    public static MobEffect STILL_GAZE;
    public static Holder<MobEffect> STILL_GAZE_HOLDER;
    public static Potion BLINK_POTION;
    public static Potion LONG_BLINK_POTION;

    public static StructureType<EchoPortalRuinStructure> ECHO_PORTAL_RUIN_STRUCTURE_TYPE;
    public static StructurePieceType ECHO_PORTAL_RUIN_PIECE_TYPE;

    private static final ToolMaterial VOIDCRYSTAL_TOOL_MATERIAL = new ToolMaterial(
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL,
            1950,
            8.0F,
            4.0F,
            16,
            TagKey.create(Registries.ITEM, id("voidcrystal_tool_materials")));

    private SailsContent() {
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(NAMESPACE, path);
    }

    private static ResourceKey<Block> blockKey(String path) {
        return ResourceKey.create(Registries.BLOCK, id(path));
    }

    private static ResourceKey<Item> itemKey(String path) {
        return ResourceKey.create(Registries.ITEM, id(path));
    }

    private static ResourceKey<MobEffect> effectKey(String path) {
        return ResourceKey.create(Registries.MOB_EFFECT, id(path));
    }

    private static ResourceKey<Potion> potionKey(String path) {
        return ResourceKey.create(Registries.POTION, id(path));
    }

    private static net.minecraft.world.level.block.state.BlockBehaviour.Properties solidProps(
            String path, float destroyTime, float explosionResistance) {
        return net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                .setId(blockKey(path))
                .mapColor(MapColor.COLOR_PURPLE)
                .strength(destroyTime, explosionResistance)
                .sound(BlockSoundSets.AMETHYST_BLOCK)
                .requiresCorrectToolForDrops();
    }

    private static Block registerSimpleBlock(String path, float destroyTime, float explosionResistance) {
        Block block = new Block(solidProps(path, destroyTime, explosionResistance));
        return registerBlock(path, block);
    }

    private static Block registerBlock(String path, Block block) {
        Registry.register(BuiltInRegistries.BLOCK, blockKey(path), block);
        BLOCKS.add(block);
        return block;
    }

    private static boolean attributesInstalled;

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void onDefaultAttributesLookup(EntityType<?> requested) {
        if (attributesInstalled) {
            return;
        }
        attributesInstalled = true;
        ECHO_WISP_ATTRIBUTES = EchoWisp.createAttributes().build();
        VOIDCRYSTAL_FROG_ATTRIBUTES = VoidcrystalFrog.createAttributes().build();
        try {
            java.lang.reflect.Field suppliersField = net.minecraft.world.entity.ai.attributes.DefaultAttributes.class
                    .getDeclaredField("SUPPLIERS");
            suppliersField.setAccessible(true);
            java.util.Map<EntityType<?>, AttributeSupplier> current =
                    (java.util.Map<EntityType<?>, AttributeSupplier>) suppliersField.get(null);
            java.util.Map<EntityType<?>, AttributeSupplier> updated = new java.util.HashMap<>(current);
            updated.put(ECHO_WISP, ECHO_WISP_ATTRIBUTES);
            updated.put(VOIDCRYSTAL_FROG, VOIDCRYSTAL_FROG_ATTRIBUTES);

            Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
            java.lang.reflect.Field theUnsafe = unsafeClass.getDeclaredField("theUnsafe");
            theUnsafe.setAccessible(true);
            Object unsafe = theUnsafe.get(null);
            java.lang.reflect.Method staticFieldBase = unsafeClass.getMethod("staticFieldBase", java.lang.reflect.Field.class);
            java.lang.reflect.Method staticFieldOffset = unsafeClass.getMethod("staticFieldOffset", java.lang.reflect.Field.class);
            java.lang.reflect.Method putObject = unsafeClass.getMethod("putObject", Object.class, long.class, Object.class);
            Object base = staticFieldBase.invoke(unsafe, suppliersField);
            long offset = (Long) staticFieldOffset.invoke(unsafe, suppliersField);
            putObject.invoke(unsafe, base, offset, java.util.Collections.unmodifiableMap(updated));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unable to install Sails entity attributes", e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static <T extends net.minecraft.world.entity.Entity> EntityType<T> registerEntityType(
            String path, EntityType.Builder<T> builder) {
        ResourceKey key = ResourceKey.create(Registries.ENTITY_TYPE, id(path));
        EntityType<T> type = builder.build(key);
        return (EntityType<T>) Registry.register((Registry) BuiltInRegistries.ENTITY_TYPE, key, type);
    }

    private static Item.Properties blockItemProperties(String path) {
        return new Item.Properties()
                .setId(itemKey(path))
                .useBlockDescriptionPrefix();
    }

    private static Item registerBlockItem(String path, Block block) {
        return registerBlockItem(path, new BlockItem(block, blockItemProperties(path)));
    }

    private static Item registerBlockItem(String path, BlockItem item) {
        ResourceKey<Item> key = itemKey(path);
        item.registerBlocks(Item.BY_BLOCK, item);
        Registry.register(BuiltInRegistries.ITEM, key, item);
        ITEMS.add(item);
        return item;
    }

    private static Item registerItem(String path, Item.Properties properties) {
        ResourceKey<Item> key = itemKey(path);
        properties.setId(key);
        Item item = new Item(properties);
        Registry.register(BuiltInRegistries.ITEM, key, item);
        ITEMS.add(item);
        return item;
    }

    private static void registerBlockStates(Block block) {
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            Block.BLOCK_STATE_REGISTRY.add(state);
            state.initCache();
        }
    }

    private static FoodProperties food(int nutrition, float saturationModifier, boolean alwaysEdible) {
        FoodProperties.Builder builder = new FoodProperties.Builder()
                .nutrition(nutrition)
                .saturationModifier(saturationModifier);
        if (alwaysEdible) {
            builder.alwaysEdible();
        }
        return builder.build();
    }

    private static net.minecraft.world.item.component.Consumable effectFood(Holder<MobEffect> effect, int durationTicks) {
        return Consumables.defaultFood()
                .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(effect, durationTicks)))
                .build();
    }

    private static net.minecraft.world.item.component.Consumable effectDrink(Holder<MobEffect> effect, int durationTicks) {
        return Consumables.defaultDrink()
                .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(effect, durationTicks)))
                .build();
    }

    public static void bootstrap(net.minecraft.core.registries.BuiltinRegistryBuilder ignored) {
        if (bootstrapped) {
            return;
        }
        bootstrapped = true;

        VOIDCRYSTAL_ORE = registerBlock("voidcrystal_ore", new SailsOreBlock(
                solidProps("voidcrystal_ore", 1.5F, 6.0F)));
        VOIDCRYSTAL_BLOCK = registerSimpleBlock("voidcrystal_block", 1.5F, 6.0F);
        VOIDCRYSTAL_BRICKS = registerSimpleBlock("voidcrystal_bricks", 1.5F, 6.0F);
        CHISELED_VOIDCRYSTAL_BRICKS = registerSimpleBlock("chiseled_voidcrystal_bricks", 1.5F, 6.0F);
        ECHO_BRICKS = registerSimpleBlock("echo_bricks", 1.5F, 6.0F);

        VOIDCRYSTAL_FROGLIGHT = registerBlock("voidcrystal_froglight", new SailsLampBlock(
                net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                        .setId(blockKey("voidcrystal_froglight"))
                        .mapColor(MapColor.COLOR_PURPLE)
                        .strength(0.3F, 3.0F)
                        .sound(BlockSoundSets.FROGLIGHT)
                        .lightLevel(state -> 15)
                        .requiresCorrectToolForDrops()));

        VOIDCRYSTAL_CLUSTER = registerBlock("voidcrystal_cluster", new SailsClusterBlock(
                net.minecraft.world.level.block.state.BlockBehaviour.Properties.of()
                        .setId(blockKey("voidcrystal_cluster"))
                        .mapColor(MapColor.COLOR_PURPLE)
                        .noCollision()
                        .noOcclusion()
                        .sound(BlockSoundSets.AMETHYST_CLUSTER)
                        .strength(0.5F, 1.5F)
                        .requiresCorrectToolForDrops()
                        .pushReaction(PushReaction.POPPED)));

        VOIDCRYSTAL_BRICK_STAIRS = registerBlock("voidcrystal_brick_stairs",
                new SailsStairBlock(VOIDCRYSTAL_BRICKS.defaultBlockState(),
                        solidProps("voidcrystal_brick_stairs", 1.5F, 6.0F)));
        VOIDCRYSTAL_BRICK_SLAB = registerBlock("voidcrystal_brick_slab",
                new SlabBlock(solidProps("voidcrystal_brick_slab", 1.5F, 6.0F)));
        VOIDCRYSTAL_BRICK_WALL = registerBlock("voidcrystal_brick_wall",
                new WallBlock(solidProps("voidcrystal_brick_wall", 1.5F, 6.0F)));
        ECHO_BRICK_STAIRS = registerBlock("echo_brick_stairs",
                new SailsStairBlock(ECHO_BRICKS.defaultBlockState(),
                        solidProps("echo_brick_stairs", 1.5F, 6.0F)));
        ECHO_BRICK_SLAB = registerBlock("echo_brick_slab",
                new SlabBlock(solidProps("echo_brick_slab", 1.5F, 6.0F)));
        ECHO_BRICK_WALL = registerBlock("echo_brick_wall",
                new WallBlock(solidProps("echo_brick_wall", 1.5F, 6.0F)));

        List<Block> allBlocks = new ArrayList<>();
        allBlocks.addAll(List.of(
                VOIDCRYSTAL_ORE,
                VOIDCRYSTAL_BLOCK, VOIDCRYSTAL_BRICKS, CHISELED_VOIDCRYSTAL_BRICKS, ECHO_BRICKS,
                VOIDCRYSTAL_BRICK_STAIRS, VOIDCRYSTAL_BRICK_SLAB, VOIDCRYSTAL_BRICK_WALL,
                ECHO_BRICK_STAIRS, ECHO_BRICK_SLAB, ECHO_BRICK_WALL,
                VOIDCRYSTAL_FROGLIGHT, VOIDCRYSTAL_CLUSTER));
        for (Block block : allBlocks) {
            registerBlockStates(block);
        }

        registerBlockItem("voidcrystal_ore",
                new SailsOreBlockItem(VOIDCRYSTAL_ORE, blockItemProperties("voidcrystal_ore")));
        registerBlockItem("voidcrystal_block", VOIDCRYSTAL_BLOCK);
        registerBlockItem("voidcrystal_bricks", VOIDCRYSTAL_BRICKS);
        registerBlockItem("chiseled_voidcrystal_bricks", CHISELED_VOIDCRYSTAL_BRICKS);
        registerBlockItem("echo_bricks", ECHO_BRICKS);
        registerBlockItem("voidcrystal_brick_stairs", VOIDCRYSTAL_BRICK_STAIRS);
        registerBlockItem("voidcrystal_brick_slab", VOIDCRYSTAL_BRICK_SLAB);
        registerBlockItem("voidcrystal_brick_wall", VOIDCRYSTAL_BRICK_WALL);
        registerBlockItem("echo_brick_stairs", ECHO_BRICK_STAIRS);
        registerBlockItem("echo_brick_slab", ECHO_BRICK_SLAB);
        registerBlockItem("echo_brick_wall", ECHO_BRICK_WALL);
        registerBlockItem("voidcrystal_froglight", VOIDCRYSTAL_FROGLIGHT);
        registerBlockItem("voidcrystal_cluster",
                new SailsClusterBlockItem(VOIDCRYSTAL_CLUSTER, blockItemProperties("voidcrystal_cluster")));

        VOID_SHARD = registerItem("void_shard", new Item.Properties());
        VOID_CRYSTAL = registerItem("voidcrystal", new Item.Properties());
        REFINED_VOIDCRYSTAL = registerItem("refined_voidcrystal", new Item.Properties());

        ResourceKey<Item> spyglassKey = itemKey("voidcrystal_spyglass");
        VOIDCRYSTAL_SPYGLASS = Registry.register(BuiltInRegistries.ITEM, spyglassKey,
                new VoidcrystalSpyglassItem(new Item.Properties().setId(spyglassKey).stacksTo(1)));
        ITEMS.add(VOIDCRYSTAL_SPYGLASS);

        ResourceKey<Item> spearKey = itemKey("voidcrystal_spear");
        VOIDCRYSTAL_SPEAR = Registry.register(BuiltInRegistries.ITEM, spearKey,
                new Item(new Item.Properties()
                        .setId(spearKey)
                        .spear(VOIDCRYSTAL_TOOL_MATERIAL,
                                1.05F, 1.10F, 0.45F, 2.5F, 10.0F, 6.5F, 5.1F, 10.0F, 4.6F)));
        ITEMS.add(VOIDCRYSTAL_SPEAR);

        ResourceKey<Item> eyeKey = itemKey("eye_of_echo");
        EYE_OF_ECHO = Registry.register(BuiltInRegistries.ITEM, eyeKey,
                new EyeOfEchoItem(new Item.Properties().setId(eyeKey).stacksTo(1)));
        ITEMS.add(EYE_OF_ECHO);

        ECHO_WISP = registerEntityType("echo_wisp",
                EntityType.Builder.<EchoWisp>of((type, level) -> new EchoWisp(type, level), MobCategory.AMBIENT)
                        .sized(0.5F, 0.5F)
                        .clientTrackingRange(8));
        EYE_OF_ECHO_ENTITY = registerEntityType("eye_of_echo",
                EntityType.Builder.<EyeOfEcho>of((type, level) -> new EyeOfEcho(type, level), MobCategory.MISC)
                        .sized(0.25F, 0.25F)
                        .clientTrackingRange(4)
                        .updateInterval(10));
        VOIDCRYSTAL_FROG = registerEntityType("voidcrystal_frog",
                EntityType.Builder.<VoidcrystalFrog>of(VoidcrystalFrog::new, MobCategory.CREATURE)
                        .sized(0.5F, 0.5F)
                        .clientTrackingRange(10));
        ECHO_PORTAL_RUIN_STRUCTURE_TYPE = Registry.register(BuiltInRegistries.STRUCTURE_TYPE,
                id("echo_portal_ruin"), EchoPortalRuinStructure.TYPE);
        Registry.register(BuiltInRegistries.FEATURE_TYPE,
                id("voidcrystal_outcrop"), VoidcrystalOutcropFeature.CODEC);
        ECHO_PORTAL_RUIN_PIECE_TYPE = Registry.register(BuiltInRegistries.STRUCTURE_PIECE,
                id("echo_portal_ruin"),
                (StructurePieceType.ContextlessType) EchoPortalRuinPiece::new);
        ResourceKey<Item> spawnEggKey = itemKey("echo_wisp_spawn_egg");
        ECHO_WISP_SPAWN_EGG = Registry.register(BuiltInRegistries.ITEM, spawnEggKey,
                new SpawnEggItem(new Item.Properties()
                        .setId(spawnEggKey)
                        .spawns(ECHO_WISP)
                        .dispensed(DispenseBehaviorIds.SPAWN_EGG)));
        ITEMS.add(ECHO_WISP_SPAWN_EGG);
        ResourceKey<Item> frogEggKey = itemKey("voidcrystal_frog_spawn_egg");
        VOIDCRYSTAL_FROG_SPAWN_EGG = Registry.register(BuiltInRegistries.ITEM, frogEggKey,
                new SpawnEggItem(new Item.Properties()
                        .setId(frogEggKey)
                        .spawns(VOIDCRYSTAL_FROG)
                        .dispensed(DispenseBehaviorIds.SPAWN_EGG)));
        ITEMS.add(VOIDCRYSTAL_FROG_SPAWN_EGG);

        BLINK = Registry.register(BuiltInRegistries.MOB_EFFECT, effectKey("blink"),
                new SailsMobEffect(MobEffectCategory.BENEFICIAL, 0x795c96));
        BLINK_HOLDER = BuiltInRegistries.MOB_EFFECT.wrapAsHolder(BLINK);
        STILL_GAZE = Registry.register(BuiltInRegistries.MOB_EFFECT, effectKey("still_gaze"),
                new SailsMobEffect(MobEffectCategory.BENEFICIAL, 0xbfa1d4));
        STILL_GAZE_HOLDER = BuiltInRegistries.MOB_EFFECT.wrapAsHolder(STILL_GAZE);

        BLINK_POTION = Registry.register(BuiltInRegistries.POTION, potionKey("blink"),
                new Potion("blink", new MobEffectInstance(BLINK_HOLDER, 3600)));
        LONG_BLINK_POTION = Registry.register(BuiltInRegistries.POTION, potionKey("long_blink"),
                new Potion("long_blink", new MobEffectInstance(BLINK_HOLDER, 9600)));

        ROASTED_CHORUS_FRUIT = registerItem("roasted_chorus_fruit", new Item.Properties()
                .food(food(6, 0.4F, true),
                        Consumables.defaultFood()
                                .onConsume(new TeleportRandomlyConsumeEffect(30.0F, true))
                                .build()));
        CHORUS_FRUIT_STEW = registerItem("chorus_fruit_stew", new Item.Properties()
                .stacksTo(1)
                .usingConvertsTo(Items.BOWL)
                .food(food(8, 0.6F, true), effectFood(BLINK_HOLDER, 900)));
        CHORUS_MUSHROOM_STEW = registerItem("chorus_mushroom_stew", new Item.Properties()
                .stacksTo(1)
                .usingConvertsTo(Items.BOWL)
                .food(food(6, 0.6F, true), effectFood(STILL_GAZE_HOLDER, 600)));
        VIAL_OF_STILL_GAZE = registerItem("vial_of_still_gaze", new Item.Properties()
                .stacksTo(1)
                .usingConvertsTo(Items.GLASS_BOTTLE)
                .food(food(0, 0.0F, true), effectDrink(STILL_GAZE_HOLDER, 1200)));
    }
}