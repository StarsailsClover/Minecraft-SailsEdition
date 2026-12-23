package dev.sails.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/** Endermite spawning rules around End chorus trees (Drop 1 v0.5). */
public final class SailsEndermiteSpawn {
    private static final int AMBIENT_CHECK_INTERVAL = 100;
    private static final int AMBIENT_CHANCE = 8; // percent per check
    private static final int AMBIENT_RADIUS = 10;
    private static final int AMBIENT_CAP = 3;
    private static final int BREAK_CHANCE = 25; // percent per broken chorus block
    private static final int BREAK_CAP = 4;
    private static final double CAP_RADIUS = 24.0D;

    private SailsEndermiteSpawn() {
    }

    /** Hooked at entry of ServerPlayer.tick(). */
    public static void tick(ServerPlayer player) {
        if (player.tickCount % AMBIENT_CHECK_INTERVAL != 0 || player.isSpectator()) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.END) {
            return;
        }
        if (level.getRandom().nextInt(100) >= AMBIENT_CHANCE) {
            return;
        }
        if (countNearbyEndermites(level, player.blockPosition()) >= AMBIENT_CAP) {
            return;
        }

        BlockPos origin = player.blockPosition();
        List<BlockPos> chorusBlocks = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(
                origin.offset(-AMBIENT_RADIUS, -6, -AMBIENT_RADIUS),
                origin.offset(AMBIENT_RADIUS, 6, AMBIENT_RADIUS))) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.CHORUS_PLANT) || state.is(Blocks.CHORUS_FLOWER)) {
                chorusBlocks.add(pos.immutable());
            }
        }
        if (chorusBlocks.isEmpty()) {
            return;
        }

        BlockPos center = chorusBlocks.get(level.getRandom().nextInt(chorusBlocks.size()));
        BlockPos spawnPos = findSpawnPos(level, center, 3);
        if (spawnPos != null) {
            spawnEndermite(level, spawnPos);
        }
    }

    /** Hooked at entry of Block.playerDestroy(). */
    public static void onChorusBroken(Block block, ServerLevel level, ServerPlayer player,
                                      BlockPos pos, BlockState state, BlockEntity blockEntity,
                                      ItemStack tool) {
        if (!state.is(Blocks.CHORUS_PLANT) && !state.is(Blocks.CHORUS_FLOWER)) {
            return;
        }
        if (level.getRandom().nextInt(100) >= BREAK_CHANCE) {
            return;
        }
        if (countNearbyEndermites(level, pos) >= BREAK_CAP) {
            return;
        }
        BlockPos spawnPos = findSpawnPos(level, pos, 2);
        if (spawnPos != null) {
            spawnEndermite(level, spawnPos);
        }
    }

    private static int countNearbyEndermites(ServerLevel level, BlockPos center) {
        AABB box = new AABB(center).inflate(CAP_RADIUS);
        return level.getEntitiesOfClass(Endermite.class, box, Endermite::isAlive).size();
    }

    private static BlockPos findSpawnPos(ServerLevel level, BlockPos center, int radius) {
        for (int attempt = 0; attempt < 16; attempt++) {
            int dx = level.getRandom().nextInt(radius * 2 + 1) - radius;
            int dy = level.getRandom().nextInt(5) - 2;
            int dz = level.getRandom().nextInt(radius * 2 + 1) - radius;
            BlockPos feet = center.offset(dx, dy, dz);
            if (isValidSpawnPos(level, feet)) {
                return feet;
            }
        }
        return null;
    }

    private static boolean isValidSpawnPos(ServerLevel level, BlockPos feet) {
        if (!level.isLoaded(feet) || !level.isLoaded(feet.above())) {
            return false;
        }
        BlockState feetState = level.getBlockState(feet);
        BlockState headState = level.getBlockState(feet.above());
        if (!feetState.getCollisionShape(level, feet).isEmpty()
                || !headState.getCollisionShape(level, feet.above()).isEmpty()) {
            return false;
        }
        if (!feetState.getFluidState().isEmpty() || !headState.getFluidState().isEmpty()) {
            return false;
        }
        BlockPos below = feet.below();
        BlockState belowState = level.getBlockState(below);
        return !belowState.getCollisionShape(level, below).isEmpty()
                && belowState.getFluidState().isEmpty();
    }

    private static void spawnEndermite(ServerLevel level, BlockPos feet) {
        Endermite endermite = EntityTypes.ENDERMITE.spawn(level, feet, EntitySpawnReason.NATURAL);
        if (endermite == null) {
            return;
        }
        level.sendParticles(ParticleTypes.PORTAL,
                feet.getX() + 0.5D, feet.getY() + 0.25D, feet.getZ() + 0.5D,
                12, 0.25D, 0.25D, 0.25D, 0.05D);
        level.playSound(null, feet, SoundEvents.ENDERMITE_AMBIENT, SoundSource.HOSTILE, 0.7F, 0.9F);
    }
}
