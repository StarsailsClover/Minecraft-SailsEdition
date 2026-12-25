package dev.sails.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.state.properties.WallSide;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.level.levelgen.densityfunction.generator.EndIslandFunction;
import net.minecraft.world.level.levelgen.densityfunction.op.upscale.Upscaler;
import net.minecraft.world.level.levelgen.feature.ChorusPlantFeature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.synth.BlendedNoise;
import net.minecraft.world.level.levelgen.synth.Noise;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 末地浮岛 + 小生态的生成片段。
 *
 * <p>岛体复用原版末地的 {@link EndIslandFunction} 高度场与 {@link BlendedNoise} 3D 噪声，
 * 按原版末地 {@code slideEnd} 的垂直包络裁出自然、不规则、厚薄不一的浮岛；
 * 紫颂树直接调用原版 {@link ChorusPlantFeature#place}（内部即 {@link ChorusFlowerBlock#generatePlant}）
 * 生成完整紫颂树并按区块写入。布局由 {@code layoutSeed} 确定性推导并在片段实例内缓存。</p>
 */
public class EchoPortalRuinPiece extends StructurePiece {
    /** 水坑密度：每 50 格² 一个，至少 1 个、至多 5 个。 */
    private static final double POOL_AREA_PER = 50.0D;
    private static final int MAX_POOLS = 5;
    private static final int MIN_POOL_SIZE = 4;
    private static final int MAX_POOL_SIZE = 7;
    /** 紫颂树密度：每 50 格² 一棵，至少 1 棵、至多 5 棵。 */
    private static final double TREE_AREA_PER = 50.0D;
    private static final int MAX_TREES = 5;
    /** 回响灵密度：每 30 格² 一只，至少 2 只、至多 10 只。 */
    private static final double WISP_AREA_PER = 30.0D;
    private static final int MAX_WISPS = 10;

    // ---- 岛心回响传送门遗迹本体 ----
    private static final ResourceKey<LootTable> ECHO_PORTAL_RUIN_LOOT = ResourceKey.create(
            Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath("sails", "chests/echo_portal_ruin"));
    /** 平台水平半径：9×9，四角切去。 */
    private static final int RUIN_PLATFORM_RADIUS = 4;
    /** 门框外轮廓：宽 4 格、高 5 格（四角共享，内部 2×3 门洞），顶行距平台基座 baseY 的偏移。 */
    private static final int RUIN_FRAME_TOP = 4;
    private static final int RUIN_FRAME_WIDTH = 4;
    private static final int RUIN_FRAME_HEIGHT = 5;
    /**
     * 三种 4×5 外轮廓的残破门框砌法（从顶行 y=+4 到底行 y=0，宽 4 列映射为 x=-2..1，门框平面 z=0）。
     * O=黑曜石 E=回响砖 B=虚晶砖 V=虚晶块 C=雕纹虚晶砖 .=内部 2×3 门洞或残破缺口（不放置）。
     * 三套都保留落地门楣与四材质，但分别断角 / 咬口 / 断肩，避免再读成完整矩形门。
     */
    private static final String[][] RUIN_FRAME_VARIANTS = {
            { // 断角残门：右上角缺失、右柱上段断开，只剩地面起的下半截残柱
                    "OEB.",
                    "V...",
                    "O..E",
                    "B..B",
                    "OEVO"
            },
            { // 咬口残门：右柱中上段缺两格，顶梁仍由完整左柱支撑
                    "BVEO",
                    "V...",
                    "E...",
                    "B..O",
                    "OBEV"
            },
            { // 断肩残门：左柱上段缺一格，左上角挂在顶梁上，下段成为残柱
                    "EOBV",
                    "...E",
                    "O..E",
                    "B..O",
                    "BVOE"
            }
    };
    /** 每座岛固定随机生成 2 根末地烛（立于岛面，避让遗迹、水坑、紫颂树与地面碎板）。 */
    private static final int END_RODS_PER_ISLAND = 2;

    // ---- 原版末地噪声复用参数 ----
    /** 与原版 end/base_3d_noise 相同的 BlendedNoise 参数。 */
    private static final double NOISE_XZ_SCALE = 0.25D;
    private static final double NOISE_Y_SCALE = 0.25D;
    private static final double NOISE_XZ_FACTOR = 80.0D;
    private static final double NOISE_Y_FACTOR = 160.0D;
    private static final double NOISE_SMEAR = 4.0D;
    /** 局部采样时 xz 步进缩放，让原版 3D 噪声在 24~40 格的岛上有合适尺度的破碎海岸。 */
    private static final double BASE_NOISE_SPREAD = 4.0D;
    /** 抬高后的高度阈值与 3D 噪声权重，用于从原版外岛高峰裁出小浮岛。 */
    private static final double MASK_BIAS = 0.30D;
    private static final double BASE_NOISE_WEIGHT = 0.60D;
    /** 原版 slideEnd 的垂直压缩比例。 */
    private static final double VERTICAL_SCALE = 2.5D;
    private static final int MASK_RADIUS = 22;
    private static final int MIN_ISLAND_AREA = 280;
    private static final double MAX_ISLAND_RADIUS = 17.5D;
    private static final int MASK_FIT_ATTEMPTS = 6;

    private static final int BBOX_BOTTOM_PADDING = 26;
    private static final int BBOX_TOP_PADDING = 20;

    private final long layoutSeed;
    private final int centerX;
    private final int topY;
    private final int centerZ;
    private transient Layout cachedLayout;

    public EchoPortalRuinPiece(long layoutSeed, int centerX, int topY, int centerZ) {
        super(SailsContent.ECHO_PORTAL_RUIN_PIECE_TYPE, 0, makeBoundingBox(centerX, topY, centerZ));
        this.layoutSeed = layoutSeed;
        this.centerX = centerX;
        this.topY = topY;
        this.centerZ = centerZ;
    }

    public EchoPortalRuinPiece(CompoundTag tag) {
        super(SailsContent.ECHO_PORTAL_RUIN_PIECE_TYPE, tag);
        this.layoutSeed = tag.getLongOr("LayoutSeed", 0L);
        this.centerX = tag.getIntOr("CenterX", 0);
        this.topY = tag.getIntOr("TopY", 80);
        this.centerZ = tag.getIntOr("CenterZ", 0);
    }

    private static BoundingBox makeBoundingBox(int centerX, int topY, int centerZ) {
        int r = EchoPortalRuinStructure.ISLAND_BBOX_RADIUS;
        return new BoundingBox(
                centerX - r, topY - BBOX_BOTTOM_PADDING, centerZ - r,
                centerX + r, topY + BBOX_TOP_PADDING, centerZ + r);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLong("LayoutSeed", this.layoutSeed);
        tag.putInt("CenterX", this.centerX);
        tag.putInt("TopY", this.topY);
        tag.putInt("CenterZ", this.centerZ);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator chunkGenerator,
                            RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pivot) {
        Layout layout = layout();

        for (Placement placement : layout.blocks) {
            if (!box.isInside(placement.x, placement.y, placement.z)) {
                continue;
            }
            level.setBlock(new BlockPos(placement.x, placement.y, placement.z), placement.state, 2);
        }
        if (layout.chestPos != null && isInChunk(layout.chestPos.getX(), layout.chestPos.getZ(), chunkPos)) {
            BlockEntity blockEntity = level.getBlockEntity(layout.chestPos);
            if (blockEntity instanceof ChestBlockEntity chest) {
                chest.setLootTable(ECHO_PORTAL_RUIN_LOOT);
                chest.setLootTableSeed(random.nextLong());
            }
        }

        spawnEntities(level, layout, chunkPos, random);
    }

    private Layout layout() {
        Layout layout = this.cachedLayout;
        if (layout == null) {
            layout = buildLayout(this.layoutSeed, this.centerX, this.topY, this.centerZ);
            this.cachedLayout = layout;
        }
        return layout;
    }

    /** 等待末地岛全部区块的实体从异步存储加载完成的最长 tick 数。 */
    private static final int ECOLOGY_WAIT_TICKS = 200;
    /** 待执行的生态补全检查（按 ServerLevel 分组，仅在服务端主线程访问）。 */
    private static final Map<ServerLevel, List<PendingEcology>> PENDING_ECOLOGY = new WeakHashMap<>();

    private static final class PendingEcology {
        final EchoPortalRuinPiece piece;
        final int deadlineTick;

        PendingEcology(EchoPortalRuinPiece piece, int deadlineTick) {
            this.piece = piece;
            this.deadlineTick = deadlineTick;
        }
    }

    private boolean sameIsland(EchoPortalRuinPiece other) {
        return this.layoutSeed == other.layoutSeed
                && this.centerX == other.centerX
                && this.topY == other.topY
                && this.centerZ == other.centerZ;
    }

    /**
     * 区块进入 ticking 时登记生态补全检查。
     * 26.4.1 的实体改为独立 entities 区域文件并异步加载，{@code startTickingChunk} 触发时
     * 实体往往还没进入 ServerLevel；不能立刻扫描后按“缺失”补生成，否则每次加载都会多刷一整批。
     * 这里改为由 {@link #onLevelTick} 等到整座岛覆盖区块的实体全部加载完成后再按全岛总数对账。
     */
    public static void onChunkStartTicking(ServerLevel level, LevelChunk chunk) {
        if (level.dimension() != net.minecraft.world.level.Level.END) {
            return;
        }
        ChunkPos chunkPos = chunk.getPos();
        BlockPos probe = new BlockPos(chunkPos.getBlockX(8), 64, chunkPos.getBlockZ(8));
        StructureStart start = level.structureManager().getStructureWithPieceAt(
                probe, holder -> holder.value() instanceof EchoPortalRuinStructure);
        if (start == null) {
            return;
        }
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof EchoPortalRuinPiece ruin) {
                queueEcology(level, ruin);
                return;
            }
        }
    }

    private static void queueEcology(ServerLevel level, EchoPortalRuinPiece piece) {
        List<PendingEcology> pending = PENDING_ECOLOGY.computeIfAbsent(level, ignored -> new ArrayList<>());
        for (PendingEcology existing : pending) {
            if (existing.piece.sameIsland(piece)) {
                return;
            }
        }
        pending.add(new PendingEcology(piece, level.getServer().getTickCount() + ECOLOGY_WAIT_TICKS));
    }

    /** ServerLevel.tick 末尾逐 tick 推进待处理的生态补全检查。 */
    public static void onLevelTick(ServerLevel level, java.util.function.BooleanSupplier tickAll) {
        List<PendingEcology> pending = PENDING_ECOLOGY.get(level);
        if (pending == null || pending.isEmpty()) {
            return;
        }
        int tick = level.getServer().getTickCount();
        Iterator<PendingEcology> iterator = pending.iterator();
        while (iterator.hasNext()) {
            PendingEcology entry = iterator.next();
            EchoPortalRuinPiece ruin = entry.piece;
            if (ruin.ecologyChunksLoaded(level)) {
                ruin.ensureEcology(level);
                iterator.remove();
            } else if (tick >= entry.deadlineTick) {
                iterator.remove();
            }
        }
        if (pending.isEmpty()) {
            PENDING_ECOLOGY.remove(level);
        }
    }

    /** 结构包围盒覆盖的所有区块都存在且实体已从异步存储加载完成。 */
    private boolean ecologyChunksLoaded(ServerLevel level) {
        for (ChunkPos chunkPos : this.getBoundingBox().intersectingChunks().toList()) {
            if (level.getChunkSource().getChunkNow(chunkPos.x(), chunkPos.z()) == null
                    || !level.areEntitiesLoaded(chunkPos.pack())) {
                return false;
            }
        }
        return true;
    }

    /**
     * 按整座岛的实体总数对账，只补缺失的虚晶蛙/回响灵；不按单个区块分别结算，
     * 避免实体游走到相邻区块后被重复补生成。
     */
    private void ensureEcology(ServerLevel level) {
        Layout layout = layout();
        if (layout.blocks.isEmpty()) {
            return;
        }
        BoundingBox box = this.getBoundingBox();
        AABB islandBox = new AABB(
                box.minX(), level.getMinY(), box.minZ(),
                box.maxX() + 1.0D, level.getMaxY() + 1.0D, box.maxZ() + 1.0D);
        List<VoidcrystalFrog> frogs = new ArrayList<>();
        for (VoidcrystalFrog frog : level.getEntitiesOfClass(VoidcrystalFrog.class, islandBox)) {
            if (frog.isAlive()) {
                frogs.add(frog);
            }
        }
        List<EchoWisp> wisps = new ArrayList<>();
        for (EchoWisp wisp : level.getEntitiesOfClass(EchoWisp.class, islandBox)) {
            if (wisp.isAlive()) {
                wisps.add(wisp);
            }
        }
        RandomSource random = RandomSource.create(this.layoutSeed ^ 0x5A17EC01L);

        int frogMissing = layout.frogs.size() - frogs.size();
        if (frogMissing > 0) {
            boolean[] claimed = new boolean[layout.frogs.size()];
            for (VoidcrystalFrog frog : frogs) {
                int best = -1;
                double bestDist = 9.0D;
                for (int i = 0; i < layout.frogs.size(); i++) {
                    if (claimed[i]) {
                        continue;
                    }
                    BlockPos feet = layout.frogs.get(i);
                    double dx = frog.getX() - (feet.getX() + 0.5D);
                    double dz = frog.getZ() - (feet.getZ() + 0.5D);
                    if (Math.abs(frog.getY() - feet.getY()) > 4.0D) {
                        continue;
                    }
                    double dist = dx * dx + dz * dz;
                    if (dist <= bestDist) {
                        best = i;
                        bestDist = dist;
                    }
                }
                if (best >= 0) {
                    claimed[best] = true;
                }
            }
            for (int i = 0; i < layout.frogs.size() && frogMissing > 0; i++) {
                if (!claimed[i]) {
                    spawnFrog(level, layout.frogs.get(i), random);
                    frogMissing--;
                }
            }
        }

        int wispMissing = layout.wisps.size() - wisps.size();
        if (wispMissing > 0) {
            boolean[] claimed = new boolean[layout.wisps.size()];
            for (EchoWisp wisp : wisps) {
                int best = -1;
                double bestDist = 6.25D;
                for (int i = 0; i < layout.wisps.size(); i++) {
                    if (claimed[i]) {
                        continue;
                    }
                    WispSpawn spawn = layout.wisps.get(i);
                    double dx = wisp.getX() - spawn.x;
                    double dz = wisp.getZ() - spawn.z;
                    if (Math.abs(wisp.getY() - spawn.y) > 5.0D) {
                        continue;
                    }
                    double dist = dx * dx + dz * dz;
                    if (dist <= bestDist) {
                        best = i;
                        bestDist = dist;
                    }
                }
                if (best >= 0) {
                    claimed[best] = true;
                }
            }
            for (int i = 0; i < layout.wisps.size() && wispMissing > 0; i++) {
                if (!claimed[i]) {
                    spawnWisp(level, layout.wisps.get(i), random);
                    wispMissing--;
                }
            }
        }
    }

    private static boolean isInChunk(int x, int z, ChunkPos chunkPos) {
        return SectionPos.blockToSectionCoord(x) == chunkPos.x()
                && SectionPos.blockToSectionCoord(z) == chunkPos.z();
    }

    private static void spawnEntities(WorldGenLevel level, Layout layout, ChunkPos chunkPos, RandomSource random) {
        for (BlockPos feet : layout.frogs) {
            if (!isInChunk(feet.getX(), feet.getZ(), chunkPos)) {
                continue;
            }
            spawnFrog(level, feet, random);
        }
        for (WispSpawn spawn : layout.wisps) {
            if (!isInChunk((int) Math.floor(spawn.x), (int) Math.floor(spawn.z), chunkPos)) {
                continue;
            }
            spawnWisp(level, spawn, random);
        }
    }

    private static void spawnFrog(WorldGenLevel level, BlockPos feet, RandomSource random) {
        ServerLevel serverLevel = level.getLevel();
        VoidcrystalFrog frog = SailsContent.VOIDCRYSTAL_FROG.create(serverLevel, EntitySpawnReason.STRUCTURE);
        if (frog == null) {
            return;
        }
        frog.snapTo(feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D, random.nextFloat() * 360.0F, 0.0F);
        frog.finalizeSpawn(level, level.getCurrentDifficultyAt(feet), EntitySpawnReason.STRUCTURE, null);
        addFreshEntity(level, serverLevel, frog);
    }

    private static void spawnWisp(WorldGenLevel level, WispSpawn spawn, RandomSource random) {
        ServerLevel serverLevel = level.getLevel();
        BlockPos blockPos = BlockPos.containing(spawn.x, spawn.y, spawn.z);
        EchoWisp wisp = SailsContent.ECHO_WISP.create(serverLevel, EntitySpawnReason.STRUCTURE);
        if (wisp == null) {
            return;
        }
        wisp.snapTo(spawn.x, spawn.y, spawn.z, random.nextFloat() * 360.0F, 0.0F);
        wisp.finalizeSpawn(level, level.getCurrentDifficultyAt(blockPos), EntitySpawnReason.STRUCTURE, null);
        addFreshEntity(level, serverLevel, wisp);
    }

    private static void addFreshEntity(WorldGenLevel level, ServerLevel serverLevel, Entity entity) {
        if (level instanceof WorldGenRegion region) {
            region.addFreshEntity(entity);
        } else {
            serverLevel.addFreshEntity(entity);
        }
    }

    // ------------------------------------------------------------------
    // 岛体：原版 EndIslandFunction + BlendedNoise + slideEnd 垂直包络
    // ------------------------------------------------------------------

    private static Shape buildIslandShape(long seed, int centerX, int topY, int centerZ) {
        DensityFunction.CompileContext compileContext = new DensityFunction.CompileContext() {
            @Override
            public Noise createNoiseSampler(Holder<NormalNoise> holder) {
                throw new UnsupportedOperationException("EndIslandFunction does not use normal noise");
            }

            @Override
            public RandomSource createRandom(Identifier id) {
                throw new UnsupportedOperationException("EndIslandFunction does not use positional random");
            }

            @Override
            public RandomSource createEndIslandRandom() {
                return new LegacyRandomSource(seed);
            }

            @Override
            public Upscaler.Cache upscalerCache() {
                throw new UnsupportedOperationException("EndIslandFunction does not upscale");
            }

            @Override
            public VerticalAnchor.Context verticalAnchors() {
                throw new UnsupportedOperationException("EndIslandFunction is two-dimensional");
            }
        };
        DensitySampler islandField = new EndIslandFunction().compileSampler(compileContext);
        BlendedNoise baseNoise = new BlendedNoise(NOISE_XZ_SCALE, NOISE_Y_SCALE,
                NOISE_XZ_FACTOR, NOISE_Y_FACTOR, NOISE_SMEAR);
        DensitySampler baseSampler = baseNoise.compileSampler(RandomSource.create(seed ^ 0x5DEECE66DL));

        // 在局部噪声种子中爬山找一处原版外岛高峰，避开 EndIslandFunction 的 1024 格主岛抑制区。
        int peakX = 2048;
        int peakZ = 2048;
        double peakH = -999.0D;
        for (int attempt = 0; attempt < 8; attempt++) {
            int x = 2048 + (attempt % 4) * 512;
            int z = 2048 + (attempt / 4) * 512;
            double h = sampleIslandHeight(islandField, x, z);
            for (int step = 0; step < 96; step++) {
                int bestX = x;
                int bestZ = z;
                double bestH = h;
                for (int[] dir : HILL_CLIMB_DIRECTIONS) {
                    double nh = sampleIslandHeight(islandField, x + dir[0], z + dir[1]);
                    if (nh > bestH) {
                        bestH = nh;
                        bestX = x + dir[0];
                        bestZ = z + dir[1];
                    }
                }
                if (bestX == x && bestZ == z) {
                    break;
                }
                x = bestX;
                z = bestZ;
                h = bestH;
            }
            if (h > peakH) {
                peakH = h;
                peakX = x;
                peakZ = z;
            }
            if (h >= 70.0D) {
                break;
            }
        }

        double radiusZero = 0.0D;
        for (int k = 0; k < 24; k++) {
            double angle = Math.PI * 2.0D * k / 24.0D;
            double r = 0.0D;
            for (; r < 400.0D; r += 2.0D) {
                if (sampleIslandHeight(islandField,
                        peakX + Math.cos(angle) * r, peakZ + Math.sin(angle) * r) < 0.0D) {
                    break;
                }
            }
            radiusZero += r;
        }
        double hScale = clamp((radiusZero / 24.0D) * 0.425D / 11.0D, 0.8D, 12.0D);

        MaskResult accepted = null;
        MaskResult last = null;
        for (int iter = 0; iter < MASK_FIT_ATTEMPTS; iter++) {
            MaskResult mask = evaluateMask(islandField, baseSampler, peakX, peakZ, hScale);
            last = mask;
            int area = mask.cells.size();
            if (area > 0 && !mask.clipped && area >= MIN_ISLAND_AREA && mask.maxRadius <= MAX_ISLAND_RADIUS) {
                accepted = mask;
                break;
            }
            if (mask.clipped || mask.maxRadius > MAX_ISLAND_RADIUS) {
                hScale *= clamp((mask.maxRadius + 3.0D) / 16.0D, 1.12D, 1.45D);
            } else if (area < MIN_ISLAND_AREA) {
                hScale *= 0.88D;
            } else {
                accepted = mask;
                break;
            }
        }
        if (accepted == null) {
            accepted = last;
        }
        if (accepted == null || accepted.cells.isEmpty()) {
            return new Shape(new LinkedHashMap<>(), 0.0D);
        }

        int shiftX = (int) Math.round(accepted.centroidX);
        int shiftZ = (int) Math.round(accepted.centroidZ);
        Map<Long, IslandColumn> columns = new LinkedHashMap<>();
        double maxRadiusSqr = 0.0D;
        for (MaskCell cell : accepted.cells) {
            int dx = cell.dx - shiftX;
            int dz = cell.dz - shiftZ;
            IslandColumn column = new IslandColumn(dx, dz, topY + cell.topDy, topY + cell.bottomDy);
            columns.put(packColumn(dx, dz), column);
            maxRadiusSqr = Math.max(maxRadiusSqr, dx * (double) dx + dz * (double) dz);
        }
        return new Shape(columns, Math.sqrt(maxRadiusSqr));
    }

    private static final int[][] HILL_CLIMB_DIRECTIONS = {
            {8, 0}, {-8, 0}, {0, 8}, {0, -8}, {8, 8}, {8, -8}, {-8, 8}, {-8, -8}
    };

    /**
     * 复刻原版 {@code EndIslandFunction$Sampler} 的 (heightValue - 8) / 128，
     * 但对 8 格栅格的 heightValue 做双线性平滑，避免小尺度浮岛出现明显台阶。
     */
    private static double sampleIslandHeight(DensitySampler sampler, double x, double z) {
        double gx = x / 8.0D;
        double gz = z / 8.0D;
        int x0 = (int) Math.floor(gx);
        int z0 = (int) Math.floor(gz);
        double fx = gx - x0;
        double fz = gz - z0;
        double v00 = sampler.sampleValue(SamplerContext.EMPTY_UNCACHED, x0 * 8, 0, z0 * 8) * 128.0D + 8.0D;
        double v10 = sampler.sampleValue(SamplerContext.EMPTY_UNCACHED, (x0 + 1) * 8, 0, z0 * 8) * 128.0D + 8.0D;
        double v01 = sampler.sampleValue(SamplerContext.EMPTY_UNCACHED, x0 * 8, 0, (z0 + 1) * 8) * 128.0D + 8.0D;
        double v11 = sampler.sampleValue(SamplerContext.EMPTY_UNCACHED, (x0 + 1) * 8, 0, (z0 + 1) * 8) * 128.0D + 8.0D;
        double a = v00 + (v10 - v00) * fx;
        double b = v01 + (v11 - v01) * fx;
        return a + (b - a) * fz;
    }

    private static MaskResult evaluateMask(DensitySampler islandField, DensitySampler baseSampler,
                                           int peakX, int peakZ, double hScale) {
        int r = MASK_RADIUS;
        int side = 2 * r + 1;
        boolean[][] solid = new boolean[side][side];
        int[][] tops = new int[side][side];
        int[][] bottoms = new int[side][side];
        double cutoffSqr = (r - 0.5D) * (r - 0.5D);

        for (int dz = -r; dz <= r; dz++) {
            for (int dx = -r; dx <= r; dx++) {
                if (dx * (double) dx + dz * (double) dz > cutoffSqr) {
                    continue;
                }
                double h = sampleIslandHeight(islandField, peakX + dx * hScale, peakZ + dz * hScale);
                int top = -99;
                int bottom = -99;
                for (int dy = 6; dy >= -23; dy--) {
                    double sy = 56.0D + dy * VERTICAL_SCALE;
                    float base = baseSampler.sampleValue(SamplerContext.EMPTY_UNCACHED,
                            (int) Math.round(dx * BASE_NOISE_SPREAD),
                            (int) Math.round(sy),
                            (int) Math.round(dz * BASE_NOISE_SPREAD));
                    double raw = (h - 8.0D) / 128.0D + base * BASE_NOISE_WEIGHT - MASK_BIAS;
                    // 以下四行是原版 NoiseRouterData.slideEndLike(...) 的垂直包络。
                    double alpha = clamp((312.0D - sy) / 256.0D, 0.0D, 1.0D);
                    double a1 = -23.4375D + alpha * (raw + 23.4375D);
                    double bottomGrad = clamp((sy - 4.0D) / 28.0D, 0.0D, 1.0D);
                    double a2 = -0.234375D + bottomGrad * (a1 + 0.234375D);
                    if (a2 > 0.0D) {
                        if (top < -90) {
                            top = dy;
                        }
                        bottom = dy;
                    } else if (top > -90) {
                        break;
                    }
                }
                int gx = dx + r;
                int gz = dz + r;
                if (top > -90) {
                    solid[gz][gx] = true;
                    tops[gz][gx] = top;
                    bottoms[gz][gx] = bottom;
                }
            }
        }

        int sx = r;
        int sz = r;
        search:
        for (int ring = 0; ring <= 8; ring++) {
            for (int z = r - ring; z <= r + ring; z++) {
                for (int x = r - ring; x <= r + ring; x++) {
                    if (x < 0 || x > 2 * r || z < 0 || z > 2 * r) {
                        continue;
                    }
                    if (solid[z][x]) {
                        sx = x;
                        sz = z;
                        break search;
                    }
                }
            }
        }
        if (!solid[sz][sx]) {
            return new MaskResult(List.of(), false, 0.0D, 0.0D, 0.0D);
        }

        boolean[][] visited = new boolean[side][side];
        java.util.ArrayDeque<int[]> queue = new java.util.ArrayDeque<>();
        queue.add(new int[]{sx, sz});
        visited[sz][sx] = true;
        List<MaskCell> cells = new ArrayList<>();
        double sumX = 0.0D;
        double sumZ = 0.0D;
        boolean clipped = false;
        int edgeDistance = Math.max(1, r - 2);
        while (!queue.isEmpty()) {
            int[] current = queue.poll();
            int x = current[0];
            int z = current[1];
            int dx = x - r;
            int dz = z - r;
            cells.add(new MaskCell(dx, dz, tops[z][x], bottoms[z][x]));
            sumX += dx;
            sumZ += dz;
            if (Math.abs(dx) >= edgeDistance || Math.abs(dz) >= edgeDistance) {
                clipped = true;
            }
            for (int[] d : NEIGHBOR_DIRECTIONS_8) {
                int nx = x + d[0];
                int nz = z + d[1];
                if (nx >= 0 && nx <= 2 * r && nz >= 0 && nz <= 2 * r
                        && !visited[nz][nx] && solid[nz][nx]) {
                    visited[nz][nx] = true;
                    queue.add(new int[]{nx, nz});
                }
            }
        }
        double centroidX = sumX / cells.size();
        double centroidZ = sumZ / cells.size();
        double maxRadius = 0.0D;
        for (MaskCell cell : cells) {
            double ddx = cell.dx - centroidX;
            double ddz = cell.dz - centroidZ;
            maxRadius = Math.max(maxRadius, Math.hypot(ddx, ddz));
        }
        return new MaskResult(cells, clipped, centroidX, centroidZ, maxRadius);
    }

    private static final int[][] NEIGHBOR_DIRECTIONS_8 = {
            {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };

    // ------------------------------------------------------------------
    // Layout
    // ------------------------------------------------------------------

    private static Layout buildLayout(long seed, int centerX, int topY, int centerZ) {
        RandomSource random = RandomSource.create(seed);
        Shape shape = buildIslandShape(seed, centerX, topY, centerZ);
        Map<Long, IslandColumn> columns = shape.columns;
        int area = columns.size();
        if (area == 0) {
            return new Layout(List.of(), List.of(), List.of(), null);
        }
        List<IslandColumn> landColumns = new ArrayList<>(columns.values());
        int ruinFloorY = computeRuinFloorY(columns, findCenterColumn(columns));

        // 1. 水坑：按面积计算数量，单坑 4~7 格、一格深，同一水坑保持同一水面高度。
        int poolTarget = clamp((int) Math.round(area / POOL_AREA_PER), 1, MAX_POOLS);
        List<Pool> pools = new ArrayList<>();
        Set<Long> usedPoolCells = new HashSet<>();
        Set<Long> waterCells = new HashSet<>();
        Map<Long, Integer> waterLevels = new HashMap<>();
        double maxPoolRadius = Math.max(EchoPortalRuinStructure.RUIN_CLEAR_RADIUS + 2.0D, shape.maxRadius - 1.2D);
        for (int attempt = 0; attempt < poolTarget * 240 && pools.size() < poolTarget; attempt++) {
            IslandColumn start = landColumns.get(random.nextInt(landColumns.size()));
            long startKey = packColumn(start.dx, start.dz);
            if (!poolCellAllowed(start, start.surfaceY, columns, Set.of(startKey), usedPoolCells, maxPoolRadius)) {
                continue;
            }
            List<int[]> blob = growPool(random, start, columns, usedPoolCells, maxPoolRadius);
            if (blob.size() < MIN_POOL_SIZE) {
                continue;
            }
            Pool pool = new Pool(blob, start.surfaceY);
            pools.add(pool);
            for (int[] cell : blob) {
                long key = packColumn(cell[0], cell[1]);
                usedPoolCells.add(key);
                waterCells.add(key);
                waterLevels.put(key, pool.waterY);
            }
        }
        // 保底：至少有一个合法水坑。
        if (pools.isEmpty()) {
            List<IslandColumn> shuffled = new ArrayList<>(landColumns);
            for (int i = 0; i < 400 && pools.isEmpty() && !shuffled.isEmpty(); i++) {
                IslandColumn start = shuffled.get(random.nextInt(shuffled.size()));
                long startKey = packColumn(start.dx, start.dz);
                if (!poolCellAllowed(start, start.surfaceY, columns, Set.of(startKey), usedPoolCells, maxPoolRadius)) {
                    continue;
                }
                List<int[]> blob = growPool(random, start, columns, usedPoolCells, maxPoolRadius);
                if (blob.size() < MIN_POOL_SIZE) {
                    continue;
                }
                Pool pool = new Pool(blob, start.surfaceY);
                pools.add(pool);
                for (int[] cell : blob) {
                    long key = packColumn(cell[0], cell[1]);
                    usedPoolCells.add(key);
                    waterCells.add(key);
                    waterLevels.put(key, pool.waterY);
                }
            }
        }

        // 每坑岸边一只虚晶蛙。
        List<BlockPos> frogs = new ArrayList<>();
        Set<Long> usedShore = new HashSet<>();
        for (Pool pool : pools) {
            BlockPos shore = pickShore(random, pool, columns, waterCells, usedShore, centerX, centerZ);
            if (shore != null) {
                usedShore.add(packColumn(shore.getX() - centerX, shore.getZ() - centerZ));
                frogs.add(shore);
            }
        }

        // 2. 紫颂树：按面积计算数量，调用原版 ChorusPlantFeature / ChorusFlowerBlock.generatePlant。
        int treeTarget = clamp((int) Math.round(area / TREE_AREA_PER), 1, MAX_TREES);
        List<IslandColumn> treeCandidates = new ArrayList<>();
        double minBase = EchoPortalRuinStructure.RUIN_CLEAR_RADIUS + 1.2D;
        double maxBase = Math.max(minBase + 0.5D, shape.maxRadius - 1.2D);
        double minBaseSqr = minBase * minBase;
        double maxBaseSqr = maxBase * maxBase;
        for (IslandColumn column : landColumns) {
            long key = packColumn(column.dx, column.dz);
            if (waterCells.contains(key) || column.thickness < 2) {
                continue;
            }
            double d2 = column.dx * (double) column.dx + column.dz * (double) column.dz;
            if (d2 < minBaseSqr || d2 > maxBaseSqr) {
                continue;
            }
            if (isNearWater(column.dx, column.dz, waterCells, 2)) {
                continue;
            }
            treeCandidates.add(column);
        }

        List<TreeInstance> trees = new ArrayList<>();
        Map<Long, BlockState> allTreeCells = new HashMap<>();
        Set<Long> treeBaseKeys = new HashSet<>();
        int treeAttempts = 0;
        while (!treeCandidates.isEmpty() && trees.size() < treeTarget && treeAttempts < treeTarget * 80) {
            treeAttempts++;
            IslandColumn base = treeCandidates.remove(random.nextInt(treeCandidates.size()));
            long baseKey = packColumn(base.dx, base.dz);
            boolean tooClose = false;
            for (long existing : treeBaseKeys) {
                int ex = unpackX(existing);
                int ez = unpackZ(existing);
                int ddx = base.dx - ex;
                int ddz = base.dz - ez;
                if (ddx * ddx + ddz * ddz < 16) {
                    tooClose = true;
                    break;
                }
            }
            if (tooClose) {
                continue;
            }
            RandomSource treeRandom = RandomSource.create(random.nextLong());
            BlockPos basePos = new BlockPos(centerX + base.dx, base.surfaceY + 1, centerZ + base.dz);
            Map<Long, BlockState> captured = captureChorusTree(basePos, treeRandom);
            if (captured.isEmpty()) {
                continue;
            }
            if (!treeFits(captured, columns, waterLevels, allTreeCells, centerX, centerZ, base)) {
                continue;
            }
            trees.add(new TreeInstance(captured));
            treeBaseKeys.add(baseKey);
            allTreeCells.putAll(captured);
        }

        // 3. 回响灵：围绕遗迹外缘成簇分布，避开岛心平台与门框。
        int wispTarget = clamp((int) Math.round(area / WISP_AREA_PER), 2, MAX_WISPS);
        double minWispRadius = EchoPortalRuinStructure.RUIN_CLEAR_RADIUS + 0.6D;
        double minWispRadiusSqr = minWispRadius * minWispRadius;
        double anchorMin = EchoPortalRuinStructure.RUIN_CLEAR_RADIUS + 1.2D;
        int clusterCount = 1 + random.nextInt(2);
        double[] anchorX = new double[clusterCount];
        double[] anchorZ = new double[clusterCount];
        for (int c = 0; c < clusterCount; c++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double dist = anchorMin + random.nextDouble() * 1.4D;
            anchorX[c] = Math.cos(angle) * dist;
            anchorZ[c] = Math.sin(angle) * dist;
        }
        List<WispSpawn> wisps = new ArrayList<>();
        for (int i = 0; i < wispTarget; i++) {
            boolean placed = false;
            for (int tries = 0; tries < 32 && !placed; tries++) {
                int cluster = random.nextInt(clusterCount);
                double angle = random.nextDouble() * Math.PI * 2.0D;
                double offset = Math.pow(random.nextDouble(), 1.5D) * 3.0D;
                double dx = anchorX[cluster] + Math.cos(angle) * offset;
                double dz = anchorZ[cluster] + Math.sin(angle) * offset;
                double d2 = dx * dx + dz * dz;
                if (d2 < minWispRadiusSqr || d2 > shape.maxRadius * shape.maxRadius) {
                    continue;
                }
                int cellX = (int) Math.round(dx);
                int cellZ = (int) Math.round(dz);
                if (waterCells.contains(packColumn(cellX, cellZ))) {
                    continue;
                }
                IslandColumn column = columns.get(packColumn(cellX, cellZ));
                if (column == null) {
                    continue;
                }
                int y = column.surfaceY + 3 + random.nextInt(3);
                BlockPos pos = new BlockPos(centerX + cellX, y, centerZ + cellZ);
                for (int bump = 0; bump < 4 && isTreeCellNear(allTreeCells, pos); bump++) {
                    y++;
                    pos = pos.above();
                }
                wisps.add(new WispSpawn(centerX + dx + 0.5D, y, centerZ + dz + 0.5D));
                placed = true;
            }
            if (!placed) {
                for (int tries = 0; tries < 64 && !placed; tries++) {
                    IslandColumn column = landColumns.get(random.nextInt(landColumns.size()));
                    double d2 = column.dx * (double) column.dx + column.dz * (double) column.dz;
                    if (d2 < minWispRadiusSqr || waterCells.contains(packColumn(column.dx, column.dz))) {
                        continue;
                    }
                    int y = column.surfaceY + 3 + random.nextInt(3);
                    BlockPos pos = new BlockPos(centerX + column.dx, y, centerZ + column.dz);
                    for (int bump = 0; bump < 4 && isTreeCellNear(allTreeCells, pos); bump++) {
                        y++;
                        pos = pos.above();
                    }
                    wisps.add(new WispSpawn(centerX + column.dx + 0.5D, y, centerZ + column.dz + 0.5D));
                    placed = true;
                }
            }
        }

        // 4. 汇总方块放置：岛体 + 水坑 + 原版生成捕获的紫颂树 + 岛心回响传送门遗迹。
        List<Placement> placements = new ArrayList<>();
        BlockState endStone = Blocks.END_STONE.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        for (IslandColumn column : columns.values()) {
            int ax = centerX + column.dx;
            int az = centerZ + column.dz;
            long key = packColumn(column.dx, column.dz);
            Integer waterY = waterLevels.get(key);
            for (int y = column.bottomY; y <= column.surfaceY; y++) {
                BlockState state = (waterY != null && y == waterY) ? water : endStone;
                placements.add(new Placement(ax, y, az, state));
            }
        }
        for (TreeInstance tree : trees) {
            for (Map.Entry<Long, BlockState> entry : tree.blocks.entrySet()) {
                BlockPos pos = BlockPos.of(entry.getKey());
                placements.add(new Placement(pos.getX(), pos.getY(), pos.getZ(), entry.getValue()));
            }
        }
        BlockPos chestPos = appendEchoPortalRuin(placements, RandomSource.create(seed ^ 0x0EC40B01L),
                columns, waterCells, allTreeCells, centerX, centerZ, ruinFloorY);

        return new Layout(placements, frogs, wisps, chestPos);
    }

    // ------------------------------------------------------------------
    // 岛心回响传送门遗迹本体
    // ------------------------------------------------------------------

    private static IslandColumn findCenterColumn(Map<Long, IslandColumn> columns) {
        IslandColumn center = columns.get(packColumn(0, 0));
        if (center != null) {
            return center;
        }
        IslandColumn best = null;
        int bestDist = Integer.MAX_VALUE;
        for (IslandColumn column : columns.values()) {
            int dist = column.dx * column.dx + column.dz * column.dz;
            if (dist < bestDist) {
                bestDist = dist;
                best = column;
            }
        }
        return best;
    }

    /** 平台顶面取 9×9 平台覆盖列中的最高岛面，使平台不切山、低侧用地基补齐。 */
    private static int computeRuinFloorY(Map<Long, IslandColumn> columns, IslandColumn fallback) {
        int floorY = Integer.MIN_VALUE;
        for (int dx = -RUIN_PLATFORM_RADIUS; dx <= RUIN_PLATFORM_RADIUS; dx++) {
            for (int dz = -RUIN_PLATFORM_RADIUS; dz <= RUIN_PLATFORM_RADIUS; dz++) {
                if (Math.abs(dx) == RUIN_PLATFORM_RADIUS && Math.abs(dz) == RUIN_PLATFORM_RADIUS) {
                    continue;
                }
                IslandColumn column = columns.get(packColumn(dx, dz));
                if (column != null) {
                    floorY = Math.max(floorY, column.surfaceY);
                }
            }
        }
        return floorY == Integer.MIN_VALUE ? fallback.surfaceY : floorY;
    }

    /**
     * 将回响传送门遗迹本体追加到布局末尾（覆盖岛体顶面），返回箱子世界坐标。
     * 布局在本地坐标中构造（z=0 为门框平面），整体随机旋转 4 个方向之一。
     */
    private static BlockPos appendEchoPortalRuin(List<Placement> placements, RandomSource random,
                                                 Map<Long, IslandColumn> columns, Set<Long> waterCells,
                                                 Map<Long, BlockState> treeCells, int centerX, int centerZ,
                                                 int floorY) {
        if (columns.isEmpty()) {
            return null;
        }
        int baseY = floorY + 1;
        int variant = random.nextInt(RUIN_FRAME_VARIANTS.length);
        Rotation[] rotations = Rotation.values();
        Rotation rotation = rotations[random.nextInt(rotations.length)];
        boolean oreGround = random.nextBoolean();

        Map<Long, BlockState> local = new LinkedHashMap<>();

        // 1. 9×9 切角平台 + 地基。平台顶面位于 floorY，可站立面为 floorY+1。
        for (int dx = -RUIN_PLATFORM_RADIUS; dx <= RUIN_PLATFORM_RADIUS; dx++) {
            for (int dz = -RUIN_PLATFORM_RADIUS; dz <= RUIN_PLATFORM_RADIUS; dz++) {
                boolean cutCorner = Math.abs(dx) == RUIN_PLATFORM_RADIUS
                        && Math.abs(dz) == RUIN_PLATFORM_RADIUS;
                if (cutCorner) {
                    continue;
                }
                IslandColumn column = columns.get(packColumn(dx, dz));
                if (column == null) {
                    if (Math.abs(dx) <= 3 && Math.abs(dz) <= 3) {
                        for (int y = floorY - 2; y < floorY; y++) {
                            putRuinLocal(local, dx, y, dz, Blocks.END_STONE_BRICKS.defaultBlockState());
                        }
                        putRuinLocal(local, dx, floorY, dz, ruinPlatformFloorState(dx, dz));
                    }
                    continue;
                }
                for (int y = column.surfaceY + 1; y < floorY; y++) {
                    putRuinLocal(local, dx, y, dz, Blocks.END_STONE_BRICKS.defaultBlockState());
                }
                putRuinLocal(local, dx, floorY, dz, ruinPlatformFloorState(dx, dz));
            }
        }

        // 2. 4×5 外轮廓残破门框（四角共享，内部 2×3 门洞）：回响砖 / 虚晶块 / 虚晶砖 / 黑曜石。
        String[] frame = RUIN_FRAME_VARIANTS[variant];
        for (int row = 0; row < RUIN_FRAME_HEIGHT; row++) {
            int localY = RUIN_FRAME_TOP - row;
            String line = frame[row];
            for (int col = 0; col < RUIN_FRAME_WIDTH; col++) {
                BlockState state = ruinFrameState(line.charAt(col));
                if (state != null) {
                    putRuinLocal(local, col - 2, baseY + localY, 0, state);
                }
            }
        }
        appendRuinCrown(local, baseY, variant);

        // 3. 平台附着装饰：末地石砖 / 紫珀墙与铁栏杆、阶梯残件与吊坠残墙。
        putRuinDecoration(local, columns, -2, baseY, -4,
                ruinWall(Blocks.END_STONE_BRICK_WALL, true, false, true, false, false));
        putRuinDecoration(local, columns, -1, baseY, -4,
                ruinWall(Blocks.END_STONE_BRICK_WALL, true, true, false, false, false));
        putRuinDecoration(local, columns, 1, baseY, -4,
                ruinWall(SailsContent.ECHO_BRICK_WALL, true, false, true, false, false));
        putRuinDecoration(local, columns, 2, baseY, -4,
                ruinWall(SailsContent.VOIDCRYSTAL_BRICK_WALL, true, true, false, false, false));
        putRuinDecoration(local, columns, -3, baseY, -1,
                ruinWall(SailsContent.ECHO_BRICK_WALL, true, false, false, false, false));
        putRuinDecoration(local, columns, 3, baseY, -1,
                ruinWall(SailsContent.VOIDCRYSTAL_BRICK_WALL, true, false, false, false, false));

        putRuinDecoration(local, columns, 4, baseY, -1, ruinBars(false, false, true, false));
        putRuinDecoration(local, columns, 4, baseY, 0, ruinBars(true, false, true, false));
        putRuinDecoration(local, columns, 4, baseY, 1, ruinBars(true, false, false, false));

        putRuinDecoration(local, columns, -2, baseY, 2, ruinSlab(SailsContent.ECHO_BRICK_SLAB));
        putRuinDecoration(local, columns, 2, baseY, -2, ruinSlab(SailsContent.VOIDCRYSTAL_BRICK_SLAB));
        putRuinDecoration(local, columns, -2, baseY, 3,
                ruinStairs(SailsContent.ECHO_BRICK_STAIRS, Direction.EAST));
        putRuinDecoration(local, columns, 2, baseY, -3,
                ruinStairs(SailsContent.VOIDCRYSTAL_BRICK_STAIRS, Direction.WEST));

        // 4. 固定 1 个战利品箱子，位于门框右前方并朝向门洞。
        BlockPos chestLocal = new BlockPos(2, baseY, 2);
        putRuinLocal(local, 2, baseY, 2,
                Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH));
        BlockPos rotatedChest = chestLocal.rotate(rotation);
        BlockPos chestPos = new BlockPos(centerX + rotatedChest.getX(), rotatedChest.getY(),
                centerZ + rotatedChest.getZ());

        // 5. 按旋转写出本地布局。
        for (Map.Entry<Long, BlockState> entry : local.entrySet()) {
            BlockPos localPos = BlockPos.of(entry.getKey());
            BlockPos rotated = localPos.rotate(rotation);
            placements.add(new Placement(centerX + rotated.getX(), rotated.getY(), centerZ + rotated.getZ(),
                    entry.getValue().rotate(rotation)));
        }

        // 6. 平台外围地面：末地石铺地或带虚晶簇的虚晶矿石。
        Set<Long> groundUsed = new HashSet<>();
        appendRuinGround(placements, random, columns, waterCells, treeCells, centerX, centerZ, rotation,
                oreGround, groundUsed);
        // 7. 岛上随机 2 根末地烛，避让平台、水坑、紫颂树与地面装饰。
        appendEndRods(placements, random, columns, waterCells, treeCells, groundUsed, centerX, centerZ);
        return chestPos;
    }

    private static void putRuinLocal(Map<Long, BlockState> local, int dx, int y, int dz, BlockState state) {
        local.put(new BlockPos(dx, y, dz).asLong(), state);
    }

    private static void putRuinDecoration(Map<Long, BlockState> local, Map<Long, IslandColumn> columns,
                                          int dx, int y, int dz, BlockState state) {
        boolean inner = Math.abs(dx) <= 3 && Math.abs(dz) <= 3;
        if (!inner && !columns.containsKey(packColumn(dx, dz))) {
            return;
        }
        putRuinLocal(local, dx, y, dz, state);
    }

    private static BlockState ruinPlatformFloorState(int dx, int dz) {
        int adx = Math.abs(dx);
        int adz = Math.abs(dz);
        int edge = Math.max(adx, adz);
        if (edge == RUIN_PLATFORM_RADIUS) {
            // 正面（+z）三格宽末地石砖入口台阶，其余边缘为紫珀与末地石砖残边。
            if (dz == RUIN_PLATFORM_RADIUS && adx <= 1) {
                return Blocks.END_STONE_BRICK_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, Direction.NORTH);
            }
            if (dx == 3 && dz == -RUIN_PLATFORM_RADIUS) {
                return Blocks.PURPUR_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, Direction.SOUTH);
            }
            if (dx == 4 && dz == -2) {
                return ruinSlab(Blocks.PURPUR_SLAB);
            }
            if (adx == RUIN_PLATFORM_RADIUS && adz == 2) {
                return ruinSlab(Blocks.END_STONE_BRICK_SLAB);
            }
            if (dx == 0 || dz == 0) {
                return Blocks.PURPUR_PILLAR.defaultBlockState();
            }
            return ((adx + adz) & 1) == 0
                    ? Blocks.PURPUR_BLOCK.defaultBlockState()
                    : Blocks.END_STONE_BRICKS.defaultBlockState();
        }
        if (adx == 3 && dz == 0) {
            return SailsContent.CHISELED_VOIDCRYSTAL_BRICKS.defaultBlockState();
        }
        if (dz == 1 || dz == -1) {
            if (adx == 2) {
                return SailsContent.VOIDCRYSTAL_BRICKS.defaultBlockState();
            }
            if (dx == 0) {
                return Blocks.PURPUR_PILLAR.defaultBlockState();
            }
            if (adx == 1) {
                return Blocks.PURPUR_BLOCK.defaultBlockState();
            }
        }
        if (dx == 0 && dz == 2) {
            return SailsContent.VOIDCRYSTAL_BLOCK.defaultBlockState();
        }
        if (dx == 0 && dz == -2) {
            return SailsContent.CHISELED_VOIDCRYSTAL_BRICKS.defaultBlockState();
        }
        if (adx == 2 && adz == 2) {
            return Blocks.PURPUR_BLOCK.defaultBlockState();
        }
        return Blocks.END_STONE_BRICKS.defaultBlockState();
    }

    private static BlockState ruinFrameState(char c) {
        return switch (c) {
            case 'O' -> Blocks.OBSIDIAN.defaultBlockState();
            case 'E' -> SailsContent.ECHO_BRICKS.defaultBlockState();
            case 'B' -> SailsContent.VOIDCRYSTAL_BRICKS.defaultBlockState();
            case 'V' -> SailsContent.VOIDCRYSTAL_BLOCK.defaultBlockState();
            case 'C' -> SailsContent.CHISELED_VOIDCRYSTAL_BRICKS.defaultBlockState();
            case 'S' -> ruinSlab(SailsContent.ECHO_BRICK_SLAB);
            case 'T' -> ruinSlab(SailsContent.VOIDCRYSTAL_BRICK_SLAB);
            default -> null;
        };
    }

    /**
     * 门框顶部残冠：紧贴 4×5 门框顶行（baseY+5），中间固定 2 个虚晶蛙明灯（替代原版金块），
     * 两侧按变体配置台阶/半砖，并在其中一个明灯顶上压一块残半砖，形成残破的檐冠轮廓。
     */
    private static void appendRuinCrown(Map<Long, BlockState> local, int baseY, int variant) {
        int y = baseY + RUIN_FRAME_TOP + 1;
        BlockState light = SailsContent.VOIDCRYSTAL_FROGLIGHT.defaultBlockState();
        putRuinLocal(local, -1, y, 0, light);
        putRuinLocal(local, 0, y, 0, light);
        switch (variant) {
            case 0 -> {
                // 右上角已缺，右侧不再放台阶，残冠随断角向左侧倾斜。
                putRuinLocal(local, -2, y, 0, ruinStairs(SailsContent.ECHO_BRICK_STAIRS, Direction.EAST));
                putRuinLocal(local, -1, y + 1, 0, ruinSlab(SailsContent.ECHO_BRICK_SLAB));
            }
            case 1 -> {
                putRuinLocal(local, -2, y, 0, ruinSlab(SailsContent.ECHO_BRICK_SLAB));
                putRuinLocal(local, 1, y, 0, ruinStairs(SailsContent.VOIDCRYSTAL_BRICK_STAIRS, Direction.WEST));
                putRuinLocal(local, 0, y + 1, 0, ruinSlab(SailsContent.VOIDCRYSTAL_BRICK_SLAB));
            }
            default -> {
                putRuinLocal(local, -2, y, 0, ruinStairs(SailsContent.VOIDCRYSTAL_BRICK_STAIRS, Direction.EAST));
                putRuinLocal(local, 1, y, 0, ruinSlab(SailsContent.ECHO_BRICK_SLAB));
                putRuinLocal(local, -1, y + 1, 0, ruinSlab(SailsContent.ECHO_BRICK_SLAB));
            }
        }
    }

    private static BlockState ruinWall(Block wall, boolean up, boolean west, boolean east,
                                       boolean north, boolean south) {
        return wall.defaultBlockState()
                .setValue(WallBlock.UP, up)
                .setValue(WallBlock.WEST, west ? WallSide.LOW : WallSide.NONE)
                .setValue(WallBlock.EAST, east ? WallSide.LOW : WallSide.NONE)
                .setValue(WallBlock.NORTH, north ? WallSide.LOW : WallSide.NONE)
                .setValue(WallBlock.SOUTH, south ? WallSide.LOW : WallSide.NONE);
    }

    private static BlockState ruinBars(boolean north, boolean east, boolean south, boolean west) {
        return Blocks.IRON_BARS.defaultBlockState()
                .setValue(CrossCollisionBlock.NORTH, north)
                .setValue(CrossCollisionBlock.EAST, east)
                .setValue(CrossCollisionBlock.SOUTH, south)
                .setValue(CrossCollisionBlock.WEST, west);
    }

    private static BlockState ruinStairs(Block block, Direction facing) {
        return block.defaultBlockState().setValue(StairBlock.FACING, facing);
    }

    private static BlockState ruinSlab(Block block) {
        return block.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    }

    /**
     * 平台外圈地面：约一半变体在环带铺一片末地石碎板，另一半变体布置更多带虚晶簇的虚晶矿石；
     * 两种变体都会在平台外环生成带同 preset 虚晶簇的虚晶矿石，并优先保证正面 1 处、左右两侧各 1 处，
     * 再按目标数量补足，避免矿簇藏在门框背面看不到。
     */
    private static void appendRuinGround(List<Placement> placements, RandomSource random,
                                         Map<Long, IslandColumn> columns, Set<Long> waterCells,
                                         Map<Long, BlockState> treeCells, int centerX, int centerZ,
                                         Rotation rotation, boolean oreGround, Set<Long> groundUsed) {
        int oreTarget = oreGround ? 5 + random.nextInt(3) : 3 + random.nextInt(2);
        List<int[]> oreSpots = new ArrayList<>();
        // 先锁定正面视野内的 1 处，再在左右两侧各放 1 处，剩余的用通用环带补足。
        tryAppendOreSpot(placements, random, columns, waterCells, treeCells, centerX, centerZ,
                rotation, oreSpots, groundUsed, 1);
        int firstSide = random.nextBoolean() ? 2 : 3;
        tryAppendOreSpot(placements, random, columns, waterCells, treeCells, centerX, centerZ,
                rotation, oreSpots, groundUsed, firstSide);
        tryAppendOreSpot(placements, random, columns, waterCells, treeCells, centerX, centerZ,
                rotation, oreSpots, groundUsed, firstSide == 2 ? 3 : 2);
        for (int placed = oreSpots.size(); placed < oreTarget; placed++) {
            if (!tryAppendOreSpot(placements, random, columns, waterCells, treeCells, centerX, centerZ,
                    rotation, oreSpots, groundUsed, 0)) {
                break;
            }
        }

        // 末地石铺地：外环铺散落的末地石砖 / 紫珀 / 回响砖碎板（岛面本身已是末地石）。
        double minSqr = 25.0D;
        double maxRadius = EchoPortalRuinStructure.RUIN_CLEAR_RADIUS + 0.8D;
        double maxSqr = maxRadius * maxRadius;
        int debrisTarget = oreGround ? 3 : 6;
        int debrisPlaced = 0;
        for (int attempts = 0; attempts < 400 && debrisPlaced < debrisTarget; attempts++) {
            int ldx = random.nextInt(15) - 7;
            int ldz = random.nextInt(15) - 7;
            double r2 = ldx * (double) ldx + ldz * (double) ldz;
            if (r2 < minSqr || r2 > maxSqr) {
                continue;
            }
            if (Math.abs(ldx) <= RUIN_PLATFORM_RADIUS && Math.abs(ldz) <= RUIN_PLATFORM_RADIUS) {
                continue;
            }
            BlockPos rotated = new BlockPos(ldx, 0, ldz).rotate(rotation);
            int rdx = rotated.getX();
            int rdz = rotated.getZ();
            Long lookup = packColumn(rdx, rdz);
            IslandColumn column = columns.get(lookup);
            if (column == null || waterCells.contains(lookup)) {
                continue;
            }
            boolean occupied = false;
            for (int[] spot : oreSpots) {
                if (spot[0] == rdx && spot[1] == rdz) {
                    occupied = true;
                    break;
                }
            }
            if (occupied) {
                continue;
            }
            int wx = centerX + rdx;
            int wz = centerZ + rdz;
            int wy = column.surfaceY;
            if (treeCells.containsKey(new BlockPos(wx, wy, wz).asLong())
                    || treeCells.containsKey(new BlockPos(wx, wy + 1, wz).asLong())) {
                continue;
            }
            BlockState chip = switch (random.nextInt(4)) {
                case 0 -> ruinSlab(Blocks.PURPUR_SLAB);
                case 1 -> ruinSlab(SailsContent.ECHO_BRICK_SLAB);
                case 2 -> ruinSlab(SailsContent.VOIDCRYSTAL_BRICK_SLAB);
                default -> ruinSlab(Blocks.END_STONE_BRICK_SLAB);
            };
            placements.add(new Placement(wx, wy + 1, wz, chip));
            groundUsed.add(lookup);
            debrisPlaced++;
        }
    }

    /**
     * 在平台外环带尝试放置 1 处虚晶矿石 + 同 preset 虚晶簇。
     * sector：0 任意环带，1 正面（本地 +z），2 左侧（本地 -x），3 右侧（本地 +x），4 背面（本地 -z）。
     */
    private static boolean tryAppendOreSpot(List<Placement> placements, RandomSource random,
                                            Map<Long, IslandColumn> columns, Set<Long> waterCells,
                                            Map<Long, BlockState> treeCells, int centerX, int centerZ,
                                            Rotation rotation, List<int[]> oreSpots, Set<Long> groundUsed,
                                            int sector) {
        double minSqr = 25.0D; // 平台边框外的环带起点
        double maxRadius = EchoPortalRuinStructure.RUIN_CLEAR_RADIUS + 0.8D;
        double maxSqr = maxRadius * maxRadius;
        int attempts = sector == 0 ? 500 : 350;
        for (int attempt = 0; attempt < attempts; attempt++) {
            int ldx = random.nextInt(15) - 7;
            int ldz = random.nextInt(15) - 7;
            double r2 = ldx * (double) ldx + ldz * (double) ldz;
            if (r2 < minSqr || r2 > maxSqr) {
                continue;
            }
            if (Math.abs(ldx) <= RUIN_PLATFORM_RADIUS && Math.abs(ldz) <= RUIN_PLATFORM_RADIUS) {
                continue;
            }
            boolean inSector = switch (sector) {
                case 1 -> ldz >= 3 && Math.abs(ldx) <= 3;
                case 2 -> ldx <= -4 && ldz <= 3;
                case 3 -> ldx >= 4 && ldz <= 3;
                case 4 -> ldz <= -3;
                default -> true;
            };
            if (!inSector) {
                continue;
            }
            BlockPos rotated = new BlockPos(ldx, 0, ldz).rotate(rotation);
            int rdx = rotated.getX();
            int rdz = rotated.getZ();
            Long lookup = packColumn(rdx, rdz);
            IslandColumn column = columns.get(lookup);
            if (column == null || column.thickness < 2 || waterCells.contains(lookup)) {
                continue;
            }
            int wx = centerX + rdx;
            int wz = centerZ + rdz;
            int wy = column.surfaceY;
            if (treeCells.containsKey(new BlockPos(wx, wy, wz).asLong())
                    || treeCells.containsKey(new BlockPos(wx, wy + 1, wz).asLong())) {
                continue;
            }
            boolean tooClose = false;
            for (int[] spot : oreSpots) {
                int ddx = rdx - spot[0];
                int ddz = rdz - spot[1];
                if (ddx * ddx + ddz * ddz < 4) {
                    tooClose = true;
                    break;
                }
            }
            if (tooClose) {
                continue;
            }
            oreSpots.add(new int[]{rdx, rdz});
            groundUsed.add(lookup);
            VoidcrystalPreset preset = VoidcrystalPreset.values()[random.nextInt(5)];
            placements.add(new Placement(wx, wy, wz,
                    SailsContent.VOIDCRYSTAL_ORE.defaultBlockState().setValue(SailsOreBlock.PRESET, preset)));
            placements.add(new Placement(wx, wy + 1, wz,
                    SailsContent.VOIDCRYSTAL_CLUSTER.defaultBlockState().setValue(SailsClusterBlock.PRESET, preset)));
            return true;
        }
        return false;
    }

    /**
     * 在岛面随机放置 2 根竖直末地烛：避开 9×9 平台与遗迹净空、水坑、紫颂树贴邻列以及地面矿石/碎板，
     * 并尽量让两根末地烛相隔 6 格以上；随机失败时逐级放宽间距与最小半径，仍保证恰好 2 根。
     */
    private static void appendEndRods(List<Placement> placements, RandomSource random,
                                      Map<Long, IslandColumn> columns, Set<Long> waterCells,
                                      Map<Long, BlockState> treeCells, Set<Long> groundUsed,
                                      int centerX, int centerZ) {
        List<int[]> rods = new ArrayList<>();
        for (int pass = 0; pass < 3 && rods.size() < END_RODS_PER_ISLAND; pass++) {
            int attempts = pass == 0 ? 500 : 900;
            double minRadius = pass == 2 ? 6.2D : 7.0D;
            double minSepSqr = pass == 0 ? 36.0D : (pass == 1 ? 16.0D : 4.0D);
            for (int attempt = 0; attempt < attempts && rods.size() < END_RODS_PER_ISLAND; attempt++) {
                int dx = random.nextInt(33) - 16;
                int dz = random.nextInt(33) - 16;
                double r2 = dx * (double) dx + dz * (double) dz;
                if (r2 < minRadius * minRadius || r2 > 16.0D * 16.0D) {
                    continue;
                }
                Long lookup = packColumn(dx, dz);
                IslandColumn column = columns.get(lookup);
                if (column == null || column.thickness < 2 || waterCells.contains(lookup)
                        || groundUsed.contains(lookup)) {
                    continue;
                }
                int wx = centerX + dx;
                int wz = centerZ + dz;
                int wy = column.surfaceY;
                boolean blockedByTree = false;
                for (int dy = 0; dy <= 2; dy++) {
                    if (treeCells.containsKey(new BlockPos(wx, wy + dy, wz).asLong())) {
                        blockedByTree = true;
                        break;
                    }
                }
                if (blockedByTree) {
                    continue;
                }
                boolean tooClose = false;
                for (int[] rod : rods) {
                    int ddx = dx - rod[0];
                    int ddz = dz - rod[1];
                    if (ddx * ddx + ddz * ddz < minSepSqr) {
                        tooClose = true;
                        break;
                    }
                }
                if (tooClose) {
                    continue;
                }
                placements.add(new Placement(wx, wy + 1, wz, Blocks.END_ROD.defaultBlockState()));
                rods.add(new int[]{dx, dz});
            }
        }
        if (rods.size() >= END_RODS_PER_ISLAND) {
            return;
        }
        // 极端小岛兜底：遍历全部岛面列，仍避开所有占用，确保固定 2 根。
        for (IslandColumn column : columns.values()) {
            if (rods.size() >= END_RODS_PER_ISLAND) {
                break;
            }
            Long lookup = packColumn(column.dx, column.dz);
            double r2 = column.dx * (double) column.dx + column.dz * (double) column.dz;
            if (column.thickness < 2 || r2 < 36.0D || waterCells.contains(lookup)
                    || groundUsed.contains(lookup)) {
                continue;
            }
            int wx = centerX + column.dx;
            int wz = centerZ + column.dz;
            int wy = column.surfaceY;
            boolean blocked = false;
            for (int dy = 0; dy <= 2; dy++) {
                if (treeCells.containsKey(new BlockPos(wx, wy + dy, wz).asLong())) {
                    blocked = true;
                    break;
                }
            }
            if (blocked) {
                continue;
            }
            boolean tooClose = false;
            for (int[] rod : rods) {
                int ddx = column.dx - rod[0];
                int ddz = column.dz - rod[1];
                if (ddx * ddx + ddz * ddz < 4.0D) {
                    tooClose = true;
                    break;
                }
            }
            if (tooClose) {
                continue;
            }
            placements.add(new Placement(wx, wy + 1, wz, Blocks.END_ROD.defaultBlockState()));
            rods.add(new int[]{column.dx, column.dz});
        }
    }

    private static boolean poolCellAllowed(IslandColumn column, int waterY, Map<Long, IslandColumn> columns,
                                            Set<Long> poolCells, Set<Long> usedPoolCells,
                                            double maxPoolRadius) {
        if (column == null || column.surfaceY != waterY || column.thickness < 2) {
            return false;
        }
        double d2 = column.dx * (double) column.dx + column.dz * (double) column.dz;
        double minR = EchoPortalRuinStructure.RUIN_CLEAR_RADIUS + 1.0D;
        if (d2 < minR * minR || d2 > maxPoolRadius * maxPoolRadius) {
            return false;
        }
        for (long used : usedPoolCells) {
            int ux = unpackX(used);
            int uz = unpackZ(used);
            int ddx = column.dx - ux;
            int ddz = column.dz - uz;
            if (ddx * ddx + ddz * ddz < 9) {
                return false;
            }
        }
        // 水坑必须完整嵌在岛体内部：
        // - 紧邻的 8 格要么是本水坑的水格，要么是高度不低于水面的实心岛面（天然池壁，水不会侧漏）；
        // - 切比雪夫距离 2 以内所有列都必须仍是岛体，保证水格离岛缘至少 2 格，不会被边缘扰动带穿。
        for (int ox = -2; ox <= 2; ox++) {
            for (int oz = -2; oz <= 2; oz++) {
                if (ox == 0 && oz == 0) {
                    continue;
                }
                long neighborKey = packColumn(column.dx + ox, column.dz + oz);
                IslandColumn neighbor = columns.get(neighborKey);
                if (neighbor == null) {
                    return false;
                }
                if (Math.max(Math.abs(ox), Math.abs(oz)) == 1
                        && !poolCells.contains(neighborKey)
                        && neighbor.surfaceY < waterY) {
                    return false;
                }
            }
        }
        return true;
    }

    private static List<int[]> growPool(RandomSource random, IslandColumn start,
                                        Map<Long, IslandColumn> columns, Set<Long> usedPoolCells,
                                        double maxPoolRadius) {
        List<int[]> cells = new ArrayList<>();
        Set<Long> blob = new HashSet<>();
        cells.add(new int[]{start.dx, start.dz});
        blob.add(packColumn(start.dx, start.dz));
        int target = MIN_POOL_SIZE + random.nextInt(MAX_POOL_SIZE - MIN_POOL_SIZE + 1);
        int waterY = start.surfaceY;
        for (int iter = 0; iter < 120 && cells.size() < target; iter++) {
            // 从所有水坑格的四邻候选里随机扩展，并轻微偏好与已有水坑贴边的位置，
            // 得到紧凑但带凹口/斜角的不规则小水洼，而不是被强行填成矩形。
            int bestX = 0;
            int bestZ = 0;
            double bestScore = -1.0D;
            for (int[] cell : cells) {
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    int nx = cell[0] + dir.getStepX();
                    int nz = cell[1] + dir.getStepZ();
                    long key = packColumn(nx, nz);
                    if (blob.contains(key)) {
                        continue;
                    }
                    IslandColumn candidate = columns.get(key);
                    if (!poolCellAllowed(candidate, waterY, columns, blob, usedPoolCells, maxPoolRadius)) {
                        continue;
                    }
                    int neighbors = 0;
                    for (Direction check : Direction.Plane.HORIZONTAL) {
                        if (blob.contains(packColumn(nx + check.getStepX(), nz + check.getStepZ()))) {
                            neighbors++;
                        }
                    }
                    double score = neighbors * 0.55D + random.nextDouble() * 1.55D;
                    if (score > bestScore) {
                        bestScore = score;
                        bestX = nx;
                        bestZ = nz;
                    }
                }
            }
            if (bestScore < 0.0D) {
                break;
            }
            long key = packColumn(bestX, bestZ);
            blob.add(key);
            cells.add(new int[]{bestX, bestZ});
        }
        return cells;
    }

    private static BlockPos pickShore(RandomSource random, Pool pool, Map<Long, IslandColumn> columns,
                                      Set<Long> waterCells, Set<Long> usedShore, int centerX, int centerZ) {
        List<IslandColumn> preferred = new ArrayList<>();
        List<IslandColumn> others = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (int[] cell : pool.cells) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                int nx = cell[0] + dir.getStepX();
                int nz = cell[1] + dir.getStepZ();
                long key = packColumn(nx, nz);
                if (!seen.add(key) || waterCells.contains(key) || usedShore.contains(key)) {
                    continue;
                }
                IslandColumn column = columns.get(key);
                if (column == null) {
                    continue;
                }
                if (column.surfaceY == pool.waterY) {
                    preferred.add(column);
                } else {
                    others.add(column);
                }
            }
        }
        List<IslandColumn> candidates = preferred.isEmpty() ? others : preferred;
        if (candidates.isEmpty()) {
            return null;
        }
        IslandColumn pick = candidates.get(random.nextInt(candidates.size()));
        return new BlockPos(centerX + pick.dx, pick.surfaceY + 1, centerZ + pick.dz);
    }

    private static boolean isNearWater(int dx, int dz, Set<Long> waterCells, int range) {
        for (int x = dx - range; x <= dx + range; x++) {
            for (int z = dz - range; z <= dz + range; z++) {
                if (waterCells.contains(packColumn(x, z))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isTreeCellNear(Map<Long, BlockState> allTreeCells, BlockPos pos) {
        return allTreeCells.containsKey(pos.asLong()) || allTreeCells.containsKey(pos.above().asLong());
    }

    /**
     * 在原版 {@link ChorusPlantFeature} 的虚拟捕获环境里生成紫颂树：
     * 用动态代理的 {@link WorldGenLevel} 拦截 setBlock，把整个树形结构及正确的六向连接、
     * 紫颂花年龄全部原样录下来，再按区块写回真实世界。
     */
    private static Map<Long, BlockState> captureChorusTree(BlockPos base, RandomSource random) {
        Map<Long, BlockState> captured = new LinkedHashMap<>();
        BlockPos support = base.below();
        BlockState endStone = Blocks.END_STONE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        WorldGenLevel proxy = (WorldGenLevel) Proxy.newProxyInstance(
                EchoPortalRuinPiece.class.getClassLoader(),
                new Class<?>[]{WorldGenLevel.class},
                (p, method, args) -> {
                    switch (method.getName()) {
                        case "getBlockState": {
                            BlockPos pos = (BlockPos) args[0];
                            BlockState state = captured.get(pos.asLong());
                            if (state != null) {
                                return state;
                            }
                            return pos.equals(support) ? endStone : air;
                        }
                        case "isEmptyBlock": {
                            BlockPos pos = (BlockPos) args[0];
                            BlockState state = captured.get(pos.asLong());
                            if (state != null) {
                                return state.isAir();
                            }
                            return !pos.equals(support);
                        }
                        case "setBlock": {
                            captured.put(((BlockPos) args[0]).asLong(), (BlockState) args[1]);
                            return true;
                        }
                        case "removeBlock": {
                            captured.remove(((BlockPos) args[0]).asLong());
                            return true;
                        }
                        case "getRandom":
                            return random;
                        case "getMinY":
                            return -64;
                        case "getMaxY":
                            return 320;
                        case "isOutsideBuildHeight": {
                            int y = args[0] instanceof BlockPos pos ? pos.getY() : (Integer) args[0];
                            return y < -64 || y >= 320;
                        }
                        default: {
                            Class<?> returnType = method.getReturnType();
                            if (returnType == boolean.class) {
                                return false;
                            }
                            if (returnType == int.class) {
                                return 0;
                            }
                            if (returnType == long.class) {
                                return 0L;
                            }
                            if (returnType == float.class) {
                                return 0.0F;
                            }
                            if (returnType == double.class) {
                                return 0.0D;
                            }
                            return null;
                        }
                    }
                });
        new ChorusPlantFeature().place(proxy, null, random, base);
        if (captured.isEmpty()) {
            // 数据包标签尚未绑定时的兜底；在正常游戏内 ChorusPlantFeature 会成功。
            ChorusFlowerBlock.generatePlant(proxy, base, random, 8);
        }
        return captured;
    }

    private static boolean treeFits(Map<Long, BlockState> captured, Map<Long, IslandColumn> columns,
                                    Map<Long, Integer> waterLevels, Map<Long, BlockState> allTreeCells,
                                    int centerX, int centerZ, IslandColumn base) {
        double clearRadius = EchoPortalRuinStructure.RUIN_CLEAR_RADIUS + 1.0D;
        double clearSqr = clearRadius * clearRadius;
        int bboxLimit = EchoPortalRuinStructure.ISLAND_BBOX_RADIUS - 2;
        for (long key : captured.keySet()) {
            BlockPos pos = BlockPos.of(key);
            int dx = pos.getX() - centerX;
            int dz = pos.getZ() - centerZ;
            if (Math.abs(dx) > bboxLimit || Math.abs(dz) > bboxLimit) {
                return false;
            }
            if (dx * (double) dx + dz * (double) dz < clearSqr) {
                return false;
            }
            if (allTreeCells.containsKey(key)) {
                return false;
            }
            for (Direction dir : Direction.values()) {
                if (allTreeCells.containsKey(pos.relative(dir).asLong())) {
                    return false;
                }
            }
            long columnKey = packColumn(dx, dz);
            Integer waterY = waterLevels.get(columnKey);
            IslandColumn column = columns.get(columnKey);
            if (waterY != null) {
                if (pos.getY() <= waterY) {
                    return false;
                }
            } else if (column != null) {
                if (pos.getY() <= column.surfaceY) {
                    return false;
                }
            } else if (pos.getY() <= base.surfaceY) {
                return false;
            }
        }
        return true;
    }

    private static long packColumn(int dx, int dz) {
        return ((long) dx << 32) ^ (dz & 0xFFFFFFFFL);
    }

    private static int unpackX(long key) {
        return (int) (key >> 32);
    }

    private static int unpackZ(long key) {
        return (int) key;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static final class MaskCell {
        final int dx;
        final int dz;
        final int topDy;
        final int bottomDy;

        MaskCell(int dx, int dz, int topDy, int bottomDy) {
            this.dx = dx;
            this.dz = dz;
            this.topDy = topDy;
            this.bottomDy = bottomDy;
        }
    }

    private static final class MaskResult {
        final List<MaskCell> cells;
        final boolean clipped;
        final double centroidX;
        final double centroidZ;
        final double maxRadius;

        MaskResult(List<MaskCell> cells, boolean clipped, double centroidX, double centroidZ, double maxRadius) {
            this.cells = cells;
            this.clipped = clipped;
            this.centroidX = centroidX;
            this.centroidZ = centroidZ;
            this.maxRadius = maxRadius;
        }
    }

    private static final class IslandColumn {
        final int dx;
        final int dz;
        final int surfaceY;
        final int bottomY;
        final int thickness;

        IslandColumn(int dx, int dz, int surfaceY, int bottomY) {
            this.dx = dx;
            this.dz = dz;
            this.surfaceY = surfaceY;
            this.bottomY = bottomY;
            this.thickness = surfaceY - bottomY + 1;
        }
    }

    private static final class Shape {
        final Map<Long, IslandColumn> columns;
        final double maxRadius;

        Shape(Map<Long, IslandColumn> columns, double maxRadius) {
            this.columns = columns;
            this.maxRadius = maxRadius;
        }
    }

    private static final class Placement {
        final int x;
        final int y;
        final int z;
        final BlockState state;

        Placement(int x, int y, int z, BlockState state) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.state = state;
        }
    }

    private static final class Pool {
        final List<int[]> cells;
        final int waterY;

        Pool(List<int[]> cells, int waterY) {
            this.cells = cells;
            this.waterY = waterY;
        }
    }

    private static final class TreeInstance {
        final Map<Long, BlockState> blocks;

        TreeInstance(Map<Long, BlockState> blocks) {
            this.blocks = blocks;
        }
    }

    private static final class WispSpawn {
        final double x;
        final double y;
        final double z;

        WispSpawn(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private static final class Layout {
        final List<Placement> blocks;
        final List<BlockPos> frogs;
        final List<WispSpawn> wisps;
        final BlockPos chestPos;

        Layout(List<Placement> blocks, List<BlockPos> frogs, List<WispSpawn> wisps, BlockPos chestPos) {
            this.blocks = blocks;
            this.frogs = frogs;
            this.wisps = wisps;
            this.chestPos = chestPos;
        }
    }
}