package dev.sails.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;

/** Eye of Echo: consumes one void shard and points toward an End structure. */
public class EyeOfEchoItem extends Item {
    private static final TagKey<Structure> LOCATABLE = TagKey.create(Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath("sails", "eye_of_echo_locatable"));

    public EyeOfEchoItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        if (level.dimension() != Level.END) {
            message(player, "message.sails.eye_of_echo.wrong_dimension");
            return InteractionResult.CONSUME;
        }
        if (hasFlyingEye(serverLevel, player)) {
            message(player, "message.sails.eye_of_echo.already_flying");
            return InteractionResult.CONSUME;
        }
        boolean creative = player.hasInfiniteMaterials();
        if (!creative && !hasVoidShard(player)) {
            message(player, "message.sails.eye_of_echo.no_shard");
            return InteractionResult.CONSUME;
        }
        BlockPos target = serverLevel.findNearestMapStructure(LOCATABLE, player.blockPosition(), 100, false);
        if (target == null) {
            message(player, "message.sails.eye_of_echo.no_structure");
            return InteractionResult.CONSUME;
        }
        if (!creative) {
            consumeVoidShard(player);
        }

        EyeOfEcho eye = new EyeOfEcho(level, player.getX(), player.getY(0.5D), player.getZ());
        eye.setItem(stack.copyWithCount(1));
        eye.setOwner(player.getUUID());
        eye.signalTo(Vec3.atLowerCornerOf(target));
        level.gameEvent(GameEvent.PROJECTILE_SHOOT, eye.position(), GameEvent.Context.of(player));
        level.addFreshEntity(eye);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ENDER_EYE_LAUNCH, SoundSource.NEUTRAL, 1.0F,
                0.5F + level.getRandom().nextFloat() * 0.33F);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.getCooldowns().addCooldown(stack, 40);
            serverPlayer.awardStat(Stats.ITEM_USED.get(this));
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    private static boolean hasVoidShard(Player player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).getItem() == SailsContent.VOID_SHARD) {
                return true;
            }
        }
        return false;
    }

    private static void consumeVoidShard(Player player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() == SailsContent.VOID_SHARD) {
                stack.shrink(1);
                inventory.setChanged();
                return;
            }
        }
    }

    private static boolean hasFlyingEye(ServerLevel level, Player player) {
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof EyeOfEcho eye && player.getUUID().equals(eye.getOwner())) {
                return true;
            }
        }
        return false;
    }

    private static void message(Player player, String key) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendSystemMessage(Component.translatable(key), true);
        }
    }
}