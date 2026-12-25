package dev.sails.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseColumn;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * 回响传送门遗迹（阶段性）：先生成随机末地浮岛与岛上的小生态，
 * 遗迹本体后续在浮岛中央的预留空地中生成。
 *
 * <p>浮岛选址于天然末地地形为虚空的柱列，避免像旧版一样被抬到天然末地岛上方。
 * 岛体形状由 {@link EchoPortalRuinPiece} 用原版末地噪声场推导。</p>
 */
public class EchoPortalRuinStructure extends Structure {
    public static final MapCodec<EchoPortalRuinStructure> CODEC =
            Structure.simpleCodec(EchoPortalRuinStructure::new);
    public static final StructureType<EchoPortalRuinStructure> TYPE = () -> CODEC;

    /** 遗迹预留区半径（格），生态不会侵入中心，供后续放置遗迹本体。 */
    public static final double RUIN_CLEAR_RADIUS = 4.5D;
    /** 岛体最大水平半径（格），用于固定生成片段的包围盒。 */
    public static final int ISLAND_BBOX_RADIUS = 24;
    /** 浮岛基础高度范围，与天然末地外岛同高，自然融入末地空域。 */
    private static final int MIN_TOP_Y = 58;
    private static final int TOP_Y_RANDOM = 10;
    /** 选址时检查虚空的范围与采样步长。 */
    private static final int VOID_CHECK_RADIUS = 21;
    private static final int VOID_CHECK_STEP = 7;

    public EchoPortalRuinStructure(StructureSettings settings) {
        super(settings);
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        ChunkPos chunkPos = context.chunkPos();
        int centerX = chunkPos.getBlockX(8);
        int centerZ = chunkPos.getBlockZ(8);
        if (!context.couldValidBiomeExistInTerrainColumn(centerX, centerZ)) {
            return Optional.empty();
        }
        if (!isFootprintVoid(context, centerX, centerZ)) {
            return Optional.empty();
        }

        RandomSource random = context.random();
        int topY = MIN_TOP_Y + random.nextInt(TOP_Y_RANDOM);
        int maxTopY = context.heightAccessor().getMaxY() - 24;
        if (topY > maxTopY) {
            return Optional.empty();
        }

        long layoutSeed = random.nextLong();
        BlockPos origin = new BlockPos(centerX, topY, centerZ);
        return Optional.of(new GenerationStub(origin, builder ->
                builder.addPiece(new EchoPortalRuinPiece(layoutSeed, centerX, topY, centerZ))));
    }

    /**
     * 用原版区块生成器的基岩柱确认整个浮岛覆盖范围内没有任何天然末地地形，
     * 因此浮岛只会生成在真正的虚空中，而不是悬在天然岛上方。
     */
    private static boolean isFootprintVoid(GenerationContext context, int centerX, int centerZ) {
        ChunkGenerator generator = context.chunkGenerator();
        int limitSqr = VOID_CHECK_RADIUS * VOID_CHECK_RADIUS;
        int minY = context.heightAccessor().getMinY();
        for (int dz = -VOID_CHECK_RADIUS; dz <= VOID_CHECK_RADIUS; dz += VOID_CHECK_STEP) {
            for (int dx = -VOID_CHECK_RADIUS; dx <= VOID_CHECK_RADIUS; dx += VOID_CHECK_STEP) {
                if (dx * dx + dz * dz > limitSqr) {
                    continue;
                }
                NoiseColumn column = generator.getBaseColumn(
                        centerX + dx, centerZ + dz, context.heightAccessor(), context.randomState());
                if (column.findTopSolidBlockY() >= minY) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public StructureType<?> type() {
        return SailsContent.ECHO_PORTAL_RUIN_STRUCTURE_TYPE;
    }
}