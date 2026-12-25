package dev.sails.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

/**
 * 末地外岛自然生成的虚晶露头：在露天末地石上方生成一块突出的虚晶矿石，再在矿石上方放置同 preset 虚晶簇。
 *
 * <p>不依赖结构，由 placed_feature 按概率触发；只在末地石顶面生成，遇到紫颂树、水等
 * 非末地石覆盖会自动跳过，同一次触发最多连生 1~3 格小矿脉。</p>
 */
public final class VoidcrystalOutcropFeature implements Feature {
    public static final VoidcrystalOutcropFeature INSTANCE = new VoidcrystalOutcropFeature();
    public static final MapCodec<VoidcrystalOutcropFeature> CODEC = MapCodec.unit(INSTANCE);
    private static final int MAX_VEIN = 3;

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

        int veinSize = 1 + random.nextInt(MAX_VEIN);
        int placed = placeOreWithCluster(level, origin, preset) ? 1 : 0;
        for (int attempt = 0; attempt < 6 && placed < veinSize; attempt++) {
            int dx = random.nextInt(5) - 2;
            int dz = random.nextInt(5) - 2;
            if (dx == 0 && dz == 0) {
                continue;
            }
            int minY = origin.getY() - 2;
            for (int y = origin.getY() + 1; y >= minY; y--) {
                BlockPos neighbor = new BlockPos(origin.getX() + dx, y, origin.getZ() + dz);
                if (isOpenEndStoneTop(level, neighbor)) {
                    if (placeOreWithCluster(level, neighbor, preset)) {
                        placed++;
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
        return placed > 0;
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

    private static boolean placeOreWithCluster(WorldGenLevel level, BlockPos pos, VoidcrystalPreset preset) {
        if (!isOpenEndStoneTop(level, pos)) {
            return false;
        }
        level.setBlock(pos,
                SailsContent.VOIDCRYSTAL_ORE.defaultBlockState().setValue(SailsOreBlock.PRESET, preset), 2);
        level.setBlock(pos.above(),
                SailsContent.VOIDCRYSTAL_CLUSTER.defaultBlockState().setValue(SailsClusterBlock.PRESET, preset), 2);
        return true;
    }
}