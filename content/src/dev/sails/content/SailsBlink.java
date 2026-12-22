package dev.sails.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Server-side implementation of the Blink effect's sneak + jump dash. */
public final class SailsBlink {
    private static final int MAX_DISTANCE = 4;
    private static final int COOLDOWN_TICKS = 10;
    private static final TagKey<Block> BLACKLIST = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath("sails", "blink_blacklist"));
    private static final Map<UUID, Integer> COOLDOWNS = new ConcurrentHashMap<>();

    private SailsBlink() {
    }

    public static void tick(ServerPlayer player) {
        UUID uuid = player.getUUID();
        Integer cooldown = COOLDOWNS.get(uuid);
        if (cooldown != null) {
            if (cooldown > 1) {
                COOLDOWNS.put(uuid, cooldown - 1);
                return;
            }
            COOLDOWNS.remove(uuid);
        }
        if (!player.hasEffect(SailsContent.BLINK_HOLDER)) {
            return;
        }
        Input input = player.getLastClientInput();
        if (input == null || !input.jump() || !input.shift()) {
            return;
        }
        if (player.isSpectator() || player.isPassenger() || player.isSleeping() || !player.onGround()) {
            return;
        }
        Vec3 look = player.getLookAngle();
        double horizontal = Math.sqrt(look.x * look.x + look.z * look.z);
        if (horizontal < 1.0E-4D) {
            return;
        }
        double dx = look.x / horizontal;
        double dz = look.z / horizontal;
        ServerLevel level = player.level();
        double startX = player.getX();
        double startY = player.getY();
        double startZ = player.getZ();
        for (int distance = MAX_DISTANCE; distance >= 1; distance--) {
            double targetX = startX + dx * distance;
            double targetZ = startZ + dz * distance;
            BlockPos feet = BlockPos.containing(targetX, startY, targetZ);
            if (!level.isLoaded(feet) || !level.isLoaded(feet.above())) {
                continue;
            }
            if (!pathClear(level, startX, startY, startZ, targetX, startY, targetZ)) {
                continue;
            }
            if (!canStandAt(level, feet)) {
                continue;
            }
            level.sendParticles(ParticleTypes.PORTAL, startX, startY + 1.0D, startZ,
                    24, 0.4D, 0.7D, 0.4D, 0.05D);
            level.playSound(null, startX, startY, startZ,
                    SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
            player.teleportTo(targetX, startY, targetZ);
            player.resetFallDistance();
            level.sendParticles(ParticleTypes.PORTAL, targetX, startY + 1.0D, targetZ,
                    24, 0.4D, 0.7D, 0.4D, 0.05D);
            level.playSound(null, targetX, startY, targetZ,
                    SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
            COOLDOWNS.put(uuid, COOLDOWN_TICKS);
            return;
        }
    }

    private static boolean pathClear(ServerLevel level, double x0, double y0, double z0,
                                     double x1, double y1, double z1) {
        double length = Math.sqrt((x1 - x0) * (x1 - x0) + (z1 - z0) * (z1 - z0));
        int steps = Math.max(1, (int) Math.ceil(length / 0.25D));
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            double x = x0 + (x1 - x0) * t;
            double y = y0 + (y1 - y0) * t;
            double z = z0 + (z1 - z0) * t;
            BlockPos feet = BlockPos.containing(x, y, z);
            if (!level.isLoaded(feet) || !level.isLoaded(feet.above())) {
                return false;
            }
            if (isBlacklisted(level, feet) || isBlacklisted(level, feet.above())) {
                return false;
            }
        }
        return true;
    }

    private static boolean canStandAt(ServerLevel level, BlockPos feet) {
        BlockState feetState = level.getBlockState(feet);
        BlockState headState = level.getBlockState(feet.above());
        if (isBlacklisted(level, feet) || isBlacklisted(level, feet.above())) {
            return false;
        }
        if (!feetState.getCollisionShape(level, feet).isEmpty()
                || !headState.getCollisionShape(level, feet.above()).isEmpty()) {
            return false;
        }
        if (!feetState.getFluidState().isEmpty() || !headState.getFluidState().isEmpty()) {
            return false;
        }
        BlockPos below = feet.below();
        BlockState belowState = level.getBlockState(below);
        if (belowState.getCollisionShape(level, below).isEmpty()) {
            return false;
        }
        return belowState.getFluidState().isEmpty();
    }

    private static boolean isBlacklisted(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(BLACKLIST);
    }
}