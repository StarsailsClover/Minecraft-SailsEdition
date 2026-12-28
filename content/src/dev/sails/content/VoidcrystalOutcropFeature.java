package dev.sails.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

import java.util.ArrayList;
import java.util.List;

/**
 * 末地外岛自然生成的虚晶矿：表层矿块嵌入末地石顶面并在正上方放置同 preset 虚晶簇，
 * 同时在该处末地石内部生成 1~4 格不露天的埋藏小矿脉。
 *
 * <p>不依赖结构，由 placed_feature 按概率触发；只在末地石顶面生成，遇到紫颂树、水等
 * 非末地石覆盖会自动跳过，同一次触发最多连生 1~3 格表层矿簇。</p>
 */
public final class VoidcrystalOutcropFeature implements Feature {
    public static final VoidcrystalOutcropFeature INSTANCE = new VoidcrystalOutcropFeature();
    public static final MapCodec<VoidcrystalOutcropFeature> CODEC = MapCodec.unit(INSTANCE);
    private static final int MAX_SURFACE_VEIN = 3;
    private static final int MAX_BURIED_VEIN = 4;

    private VoidcrystalOutcropFeature() {
    }

    @Override
    public MapCodec<? extends Feature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        if (!isOpenEndStoneTop(level, origin)) {
            return false;
        }
        VoidcrystalPreset preset;
        do {
            preset = VoidcrystalPreset.randomWeighted(random);
        } while (!preset.hasCluster());

        int surfaceTarget = 1 + random.nextInt(MAX_SURFACE_VEIN);
        int surfacePlaced = placeEmbeddedOreWithCluster(level, origin, preset) ? 1 : 0;
        for (int attempt = 0; attempt < 6 && surfacePlaced < surfaceTarget; attempt++) {
            int dx = random.nextInt(5) - 2;
            int dz = random.nextInt(5) - 2;
            if (dx == 0 && dz == 0) {
                continue;
            }
            int minY = origin.getY() - 2;
            for (int y = origin.getY() + 1; y >= minY; y--) {
                BlockPos neighbor = new BlockPos(origin.getX() + dx, y, origin.getZ() + dz);
                if (isOpenEndStoneTop(level, neighbor)) {
                    if (placeEmbeddedOreWithCluster(level, neighbor, preset)) {
                        surfacePlaced++;
                    }
                    break;
                }
                // 邻柱顶面已高于搜索起点或顶面不是末地石时，提前结束这一列。
                if (!level.getBlockState(neighbor).isAir()
                        || level.getBlockState(neighbor.below()).is(Blocks.END_STONE)) {
                    break;
                }
            }
        }
        int buriedPlaced = placeBuriedVein(level, random, origin, preset);
        return surfacePlaced > 0 || buriedPlaced > 0;
    }

    private static boolean isOpenEndStoneTop(WorldGenLevel level, BlockPos pos) {
        BlockState at = level.getBlockState(pos);
        if (!at.isAir() && !at.canBeReplaced()) {
            return false;
        }
        BlockState above = level.getBlockState(pos.above());
        if (!above.isAir() && !above.canBeReplaced()) {
            return false;
        }
        return level.getBlockState(pos.below()).is(Blocks.END_STONE);
    }

    /**
     * 把露天末地石顶格本身替换成虚晶矿石（矿块嵌入地面、不再向上凸出一格），并在上方空气格放同 preset 晶簇。
     */
    private static boolean placeEmbeddedOreWithCluster(WorldGenLevel level, BlockPos airPos,
                                                       VoidcrystalPreset preset) {
        if (!isOpenEndStoneTop(level, airPos)) {
            return false;
        }
        BlockPos surfaceStone = airPos.below();
        level.setBlock(surfaceStone,
                SailsContent.VOIDCRYSTAL_ORE.defaultBlockState().setValue(SailsOreBlock.PRESET, preset), 2);
        level.setBlock(airPos,
                SailsContent.VOIDCRYSTAL_CLUSTER.defaultBlockState().setValue(SailsClusterBlock.PRESET, preset), 2);
        return true;
    }

    /**
     * 在表层矿簇下方的末地石内部生成 1~4 格连通的同 preset 矿脉；只替换被实心方块覆盖的末地石，
     * 保证矿脉保持埋藏状态，不会在坡面或空气中露出无晶簇的孤立方块。
     */
    private static int placeBuriedVein(WorldGenLevel level, RandomSource random, BlockPos origin,
                                      VoidcrystalPreset preset) {
        BlockPos cursor = findBuriedStart(level, random, origin);
        if (cursor == null) {
            return 0;
        }
        int target = 1 + random.nextInt(MAX_BURIED_VEIN);
        List<BlockPos> frontier = new ArrayList<>();
        int placed = 0;
        int minY = origin.getY() - 8;
        int maxY = origin.getY() - 2;
        while (cursor != null && placed < target) {
            if (isBuriedEndStone(level, cursor)) {
                level.setBlock(cursor,
                        SailsContent.VOIDCRYSTAL_ORE.defaultBlockState().setValue(SailsOreBlock.PRESET, preset), 2);
                placed++;
                for (Direction direction : Direction.values()) {
                    BlockPos next = cursor.relative(direction);
                    if (next.getY() <= maxY && next.getY() >= minY && isBuriedEndStone(level, next)) {
                        frontier.add(next);
                    }
                }
            }
            cursor = frontier.isEmpty() ? null : frontier.remove(random.nextInt(frontier.size()));
        }
        return placed;
    }

    private static BlockPos findBuriedStart(WorldGenLevel level, RandomSource random, BlockPos origin) {
        BlockPos direct = origin.below().below();
        if (isBuriedEndStone(level, direct)) {
            return direct;
        }
        for (int attempt = 0; attempt < 12; attempt++) {
            int dx = random.nextInt(7) - 3;
            int dz = random.nextInt(7) - 3;
            int drop = 2 + random.nextInt(3);
            BlockPos candidate = new BlockPos(origin.getX() + dx, origin.getY() - drop, origin.getZ() + dz);
            if (isBuriedEndStone(level, candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean isBuriedEndStone(WorldGenLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).is(Blocks.END_STONE)) {
            return false;
        }
        BlockState above = level.getBlockState(pos.above());
        return !above.isAir() && !above.canBeReplaced();
    }
}