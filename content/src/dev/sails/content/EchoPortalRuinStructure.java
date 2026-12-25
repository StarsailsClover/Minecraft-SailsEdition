package dev.sails.content;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import java.util.Optional;

/**
 * 回响传送门遗迹（阶段性）：先只生成随机末地浮岛与岛上的小生态，
 * 遗迹本体后续在浮岛中央的预留空地中生成。
 */
public class EchoPortalRuinStructure extends Structure {
    public static final MapCodec<EchoPortalRuinStructure> CODEC =
            Structure.simpleCodec(EchoPortalRuinStructure::new);
    public static final StructureType<EchoPortalRuinStructure> TYPE = () -> CODEC;

    /** 浮岛半径范围（格），topY 为岛面实心方块所在层。 */
    public static final int MIN_RADIUS = 11;
    public static final int MAX_RADIUS = 15;
    /** 遗迹预留区半径（格），生态不会侵入中心，供后续放置遗迹本体。 */
    public static final double RUIN_CLEAR_RADIUS = 4.5D;
    /**
     * 岛面离下方地形（含天然末地岛与天然紫颂树）的最小净空。
     * 浮岛最多向下约 11 层，天然紫颂树最高约 22 格，取 36 可保证岛底与地形/树冠都不相碰。
     */
    private static final int ISLAND_CLEARANCE_OVER_TERRAIN = 36;
    /** 浮岛基础高度范围（下方为虚空或低地时）。 */
    private static final int MIN_TOP_Y = 80;
    private static final int TOP_Y_RANDOM = 9;
    /** 扫描浮岛覆盖范围内最高地形的采样步长。 */
    private static final int TERRAIN_SAMPLE_STEP = 4;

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

        RandomSource random = context.random();
        int radius = MIN_RADIUS + random.nextInt(MAX_RADIUS - MIN_RADIUS + 1);
        int highestTerrainY = highestTerrainInFootprint(context, centerX, centerZ, radius);
        int topY = Math.max(highestTerrainY + ISLAND_CLEARANCE_OVER_TERRAIN,
                MIN_TOP_Y + random.nextInt(TOP_Y_RANDOM));
        int maxTopY = context.heightAccessor().getMaxY() - 24;
        if (topY > maxTopY) {
            return Optional.empty();
        }

        long layoutSeed = random.nextLong();
        BlockPos origin = new BlockPos(centerX, topY, centerZ);
        return Optional.of(new GenerationStub(origin, builder ->
                builder.addPiece(new EchoPortalRuinPiece(layoutSeed, radius, centerX, topY, centerZ))));
    }

    /**
     * 扫描浮岛覆盖范围（含外扩 3 格的方形安全区）内的最高地表，避免只检查中心点
     * 导致浮岛贴着天然末地岛边缘生成、被天然地形和紫颂树穿透。
     */
    private static int highestTerrainInFootprint(GenerationContext context, int centerX, int centerZ, int radius) {
        int span = radius + 3;
        int steps = Math.max(1, (span + TERRAIN_SAMPLE_STEP - 1) / TERRAIN_SAMPLE_STEP);
        int highest = context.chunkGenerator().getFirstFreeHeight(
                centerX, centerZ, Heightmap.Types.WORLD_SURFACE_WG,
                context.heightAccessor(), context.randomState());
        for (int ix = -steps; ix <= steps; ix++) {
            int x = centerX + Math.round(ix * (float) span / steps);
            for (int iz = -steps; iz <= steps; iz++) {
                if (ix == 0 && iz == 0) {
                    continue;
                }
                int z = centerZ + Math.round(iz * (float) span / steps);
                int height = context.chunkGenerator().getFirstFreeHeight(
                        x, z, Heightmap.Types.WORLD_SURFACE_WG,
                        context.heightAccessor(), context.randomState());
                highest = Math.max(highest, height);
            }
        }
        return highest;
    }

    @Override
    public StructureType<?> type() {
        return SailsContent.ECHO_PORTAL_RUIN_STRUCTURE_TYPE;
    }
}