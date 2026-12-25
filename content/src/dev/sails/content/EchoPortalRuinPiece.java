package dev.sails.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChorusFlowerBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 末地浮岛 + 小生态的生成片段。
 *
 * <p>布局完全由 {@code layoutSeed} 确定性推导：浮岛、按面积计算的水坑、紫颂树、
 * 虚晶蛙与回响灵位置都会在每个区块的 postProcess 中重新推导出同一份结果，
 * 因此跨区块的树不会被重复生成或截断，实体也只在所属区块的 postProcess 中创建一次。</p>
 */
public class EchoPortalRuinPiece extends StructurePiece {
    private static final byte PLANT = 0;
    private static final byte FLOWER = 1;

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
    /** 回响灵集中在遗迹预留区周围的环带半径。 */
    private static final double WISP_RING_MIN = 3.2D;
    private static final double WISP_RING_MAX = 7.2D;

    private static final int TREE_MAX_DEPTH = 3;
    private static final int TREE_MAX_HEIGHT = 12;
    private static final int TREE_MAX_SPREAD = 3;

    private static final int BBOX_HORIZONTAL_PADDING = 5;
    private static final int BBOX_DEPTH = 14;
    private static final int BBOX_TOP_PADDING = 16;

    private final long layoutSeed;
    private final int radius;
    private final int centerX;
    private final int topY;
    private final int centerZ;
    private transient Layout cachedLayout;

    public EchoPortalRuinPiece(long layoutSeed, int radius, int centerX, int topY, int centerZ) {
        super(SailsContent.ECHO_PORTAL_RUIN_PIECE_TYPE, 0, makeBoundingBox(centerX, topY, centerZ, radius));
        this.layoutSeed = layoutSeed;
        this.radius = radius;
        this.centerX = centerX;
        this.topY = topY;
        this.centerZ = centerZ;
    }

    public EchoPortalRuinPiece(CompoundTag tag) {
        super(SailsContent.ECHO_PORTAL_RUIN_PIECE_TYPE, tag);
        this.layoutSeed = tag.getLongOr("LayoutSeed", 0L);
        this.radius = Math.max(1, tag.getIntOr("Radius", EchoPortalRuinStructure.MIN_RADIUS));
        this.centerX = tag.getIntOr("CenterX", 0);
        this.topY = tag.getIntOr("TopY", 80);
        this.centerZ = tag.getIntOr("CenterZ", 0);
    }

    private static BoundingBox makeBoundingBox(int centerX, int topY, int centerZ, int radius) {
        int horizontal = radius + BBOX_HORIZONTAL_PADDING;
        return new BoundingBox(
                centerX - horizontal, topY - BBOX_DEPTH, centerZ - horizontal,
                centerX + horizontal, topY + BBOX_TOP_PADDING, centerZ + horizontal);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLong("LayoutSeed", this.layoutSeed);
        tag.putInt("Radius", this.radius);
        tag.putInt("CenterX", this.centerX);
        tag.putInt("TopY", this.topY);
        tag.putInt("CenterZ", this.centerZ);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator chunkGenerator,
                            RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pivot) {
        Layout layout = this.cachedLayout;
        if (layout == null) {
            layout = buildLayout(this.layoutSeed, this.centerX, this.topY, this.centerZ, this.radius);
            this.cachedLayout = layout;
        }

        for (Placement placement : layout.blocks) {
            if (!box.isInside(placement.x, placement.y, placement.z)) {
                continue;
            }
            level.setBlock(new BlockPos(placement.x, placement.y, placement.z), placement.state, 2);
        }

        spawnEntities(level, layout, chunkPos, random);
    }

    private static void spawnEntities(WorldGenLevel level, Layout layout, ChunkPos chunkPos, RandomSource random) {
        ServerLevel serverLevel = level.getLevel();
        for (BlockPos feet : layout.frogs) {
            if (SectionPos.blockToSectionCoord(feet.getX()) != chunkPos.x()
                    || SectionPos.blockToSectionCoord(feet.getZ()) != chunkPos.z()) {
                continue;
            }
            VoidcrystalFrog frog = SailsContent.VOIDCRYSTAL_FROG.create(serverLevel, EntitySpawnReason.STRUCTURE);
            if (frog == null) {
                continue;
            }
            frog.snapTo(feet.getX() + 0.5D, feet.getY(), feet.getZ() + 0.5D, random.nextFloat() * 360.0F, 0.0F);
            frog.finalizeSpawn(level, level.getCurrentDifficultyAt(feet), EntitySpawnReason.STRUCTURE, null);
            addFreshEntity(level, serverLevel, frog);
        }

        for (WispSpawn spawn : layout.wisps) {
            BlockPos blockPos = BlockPos.containing(spawn.x, spawn.y, spawn.z);
            if (SectionPos.blockToSectionCoord(blockPos.getX()) != chunkPos.x()
                    || SectionPos.blockToSectionCoord(blockPos.getZ()) != chunkPos.z()) {
                continue;
            }
            EchoWisp wisp = SailsContent.ECHO_WISP.create(serverLevel, EntitySpawnReason.STRUCTURE);
            if (wisp == null) {
                continue;
            }
            wisp.snapTo(spawn.x, spawn.y, spawn.z, random.nextFloat() * 360.0F, 0.0F);
            wisp.finalizeSpawn(level, level.getCurrentDifficultyAt(blockPos), EntitySpawnReason.STRUCTURE, null);
            addFreshEntity(level, serverLevel, wisp);
        }
    }

    private static void addFreshEntity(WorldGenLevel level, ServerLevel serverLevel, net.minecraft.world.entity.Entity entity) {
        if (level instanceof WorldGenRegion region) {
            region.addFreshEntity(entity);
        } else {
            serverLevel.addFreshEntity(entity);
        }
    }

    // ------------------------------------------------------------------
    // Layout generation
    // ------------------------------------------------------------------

    private static Layout buildLayout(long seed, int centerX, int topY, int centerZ, int radius) {
        RandomSource random = RandomSource.create(seed);

        // 1. 岛体：自上而下逐层收窄的扁平透镜状末地石浮岛。
        Map<Long, Integer> columnBottom = new LinkedHashMap<>();
        float layerRadius = radius;
        int layer = 0;
        while (layerRadius >= 1.0F && layer < 12) {
            int reach = Mth.ceil(layerRadius);
            float limitSqr = layerRadius * layerRadius + 1.0E-4F;
            for (int dx = -reach; dx <= reach; dx++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    if (dx * dx + dz * dz <= limitSqr) {
                        columnBottom.merge(packColumn(dx, dz), topY - layer, Math::min);
                    }
                }
            }
            layerRadius -= 1.15F + random.nextFloat() * 0.75F;
            layer++;
        }

        List<int[]> topCells = new ArrayList<>();
        Set<Long> topSet = new HashSet<>();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz <= radius * radius) {
                    long key = packColumn(dx, dz);
                    topSet.add(key);
                    topCells.add(new int[]{dx, dz});
                }
            }
        }
        int area = topCells.size();

        // 2. 水坑：按面积计算数量，单坑面积 4~7 格、一格深、嵌在岛面里。
        int poolTarget = clamp((int) Math.round(area / POOL_AREA_PER), 1, MAX_POOLS);
        List<Pool> pools = new ArrayList<>();
        Set<Long> waterCells = new HashSet<>();
        Set<Long> usedPoolCells = new HashSet<>();
        Set<Long> usedShoreCells = new HashSet<>();
        List<BlockPos> frogSpawns = new ArrayList<>();

        for (int attempt = 0; attempt < poolTarget * 160 && pools.size() < poolTarget; attempt++) {
            int[] center = pickPoolCenter(random, radius, topSet);
            if (center == null) {
                continue;
            }
            List<int[]> blob = growPool(random, center[0], center[1], radius, topSet, usedPoolCells);
            if (blob.size() < MIN_POOL_SIZE) {
                continue;
            }
            Pool pool = new Pool(blob);
            pools.add(pool);
            for (int[] cell : blob) {
                long key = packColumn(cell[0], cell[1]);
                usedPoolCells.add(key);
                waterCells.add(key);
            }
        }
        // 保底：至少有一个合法水坑。
        if (pools.isEmpty()) {
            List<int[]> candidates = new ArrayList<>();
            for (int[] cell : topCells) {
                if (isPoolRadiusAllowed(cell[0], cell[1], radius)) {
                    candidates.add(cell);
                }
            }
            while (!candidates.isEmpty() && pools.isEmpty()) {
                int[] center = candidates.remove(random.nextInt(candidates.size()));
                List<int[]> blob = growPool(random, center[0], center[1], radius, topSet, usedPoolCells);
                if (blob.size() < MIN_POOL_SIZE) {
                    continue;
                }
                pools.add(new Pool(blob));
                for (int[] cell : blob) {
                    long key = packColumn(cell[0], cell[1]);
                    usedPoolCells.add(key);
                    waterCells.add(key);
                }
            }
        }
        for (Pool pool : pools) {
            BlockPos shore = pickShore(random, pool.cells, waterCells, topCells, topSet, usedShoreCells,
                    centerX, topY, centerZ);
            if (shore != null) {
                usedShoreCells.add(packColumn(shore.getX() - centerX, shore.getZ() - centerZ));
                frogSpawns.add(shore);
            }
        }

        // 3. 紫颂树：按面积计算数量，放生成好的完整紫颂树（含紫颂花）。
        int treeTarget = clamp((int) Math.round(area / TREE_AREA_PER), 1, MAX_TREES);
        List<int[]> treeCandidates = new ArrayList<>();
        for (int[] cell : topCells) {
            double distSqr = cell[0] * (double) cell[0] + cell[1] * (double) cell[1];
            double minBase = EchoPortalRuinStructure.RUIN_CLEAR_RADIUS + 1.2D;
            double maxBase = radius - 1.7D;
            if (distSqr < minBase * minBase || distSqr > maxBase * maxBase) {
                continue;
            }
            if (isNearWater(cell[0], cell[1], waterCells, 2)) {
                continue;
            }
            treeCandidates.add(cell);
        }

        List<TreeInstance> trees = new ArrayList<>();
        Map<Long, Byte> allTreeCells = new HashMap<>();
        Set<Long> treeBaseKeys = new HashSet<>();
        while (!treeCandidates.isEmpty() && trees.size() < treeTarget) {
            int[] base = treeCandidates.remove(random.nextInt(treeCandidates.size()));
            long baseKey = packColumn(base[0], base[1]);
            boolean tooClose = false;
            for (long existingBase : treeBaseKeys) {
                int ex = unpackX(existingBase);
                int ez = unpackZ(existingBase);
                int ddx = base[0] - ex;
                int ddz = base[1] - ez;
                if (ddx * ddx + ddz * ddz < 16) {
                    tooClose = true;
                    break;
                }
            }
            if (tooClose) {
                continue;
            }
            Map<Long, Byte> cells = generateChorusTree(RandomSource.create(random.nextLong()),
                    centerX + base[0], topY + 1, centerZ + base[1]);
            if (!treeFits(cells, allTreeCells, centerX, centerZ)) {
                continue;
            }
            trees.add(new TreeInstance(cells, topY + 1));
            treeBaseKeys.add(baseKey);
            allTreeCells.putAll(cells);
        }

        // 4. 回响灵：围绕遗迹预留区成环状分布，位于岛面上方。
        int wispTarget = clamp((int) Math.round(area / WISP_AREA_PER), 2, MAX_WISPS);
        List<WispSpawn> wispSpawns = new ArrayList<>();
        for (int i = 0; i < wispTarget; i++) {
            double angle = (Math.PI * 2.0D * i / wispTarget) + (random.nextDouble() - 0.5D) * 0.7D;
            double distance = WISP_RING_MIN + random.nextDouble() * (WISP_RING_MAX - WISP_RING_MIN);
            double x = centerX + 0.5D + Math.cos(angle) * distance;
            double z = centerZ + 0.5D + Math.sin(angle) * distance;
            int y = topY + 3 + random.nextInt(3);
            for (int tries = 0; tries < 8; tries++) {
                BlockPos pos = BlockPos.containing(x, y, z);
                if (!allTreeCells.containsKey(pos.asLong()) && !allTreeCells.containsKey(pos.above().asLong())) {
                    break;
                }
                y++;
            }
            wispSpawns.add(new WispSpawn(x, y, z));
        }

        // 5. 汇总方块放置：岛体 + 水坑 + 树；水坑直接替换顶层的末地石。
        List<Placement> placements = new ArrayList<>();
        BlockState endStone = Blocks.END_STONE.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        for (Map.Entry<Long, Integer> entry : columnBottom.entrySet()) {
            long key = entry.getKey();
            int dx = unpackX(key);
            int dz = unpackZ(key);
            int bottomY = entry.getValue();
            for (int y = bottomY; y <= topY; y++) {
                boolean poolSurface = y == topY && waterCells.contains(key);
                placements.add(new Placement(centerX + dx, y, centerZ + dz, poolSurface ? water : endStone));
            }
        }
        for (TreeInstance tree : trees) {
            addTreePlacements(placements, tree);
        }

        return new Layout(placements, frogSpawns, wispSpawns);
    }

    private static int[] pickPoolCenter(RandomSource random, int radius, Set<Long> topSet) {
        double minCenter = EchoPortalRuinStructure.RUIN_CLEAR_RADIUS + 1.7D;
        double maxCenter = radius - 3.2D;
        if (maxCenter < minCenter) {
            return null;
        }
        for (int attempt = 0; attempt < 80; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double distance = minCenter + random.nextDouble() * (maxCenter - minCenter);
            int dx = (int) Math.round(Math.cos(angle) * distance);
            int dz = (int) Math.round(Math.sin(angle) * distance);
            if (topSet.contains(packColumn(dx, dz)) && isPoolRadiusAllowed(dx, dz, radius)) {
                return new int[]{dx, dz};
            }
        }
        return null;
    }

    private static boolean isPoolRadiusAllowed(int dx, int dz, int radius) {
        double distSqr = dx * (double) dx + dz * (double) dz;
        double minRadius = EchoPortalRuinStructure.RUIN_CLEAR_RADIUS + 0.5D;
        double maxRadius = radius - 2.1D;
        return distSqr >= minRadius * minRadius && distSqr <= maxRadius * maxRadius;
    }

    private static boolean isPoolCellAllowed(int dx, int dz, int radius, Set<Long> topSet,
                                             Set<Long> usedPoolCells) {
        long key = packColumn(dx, dz);
        if (!topSet.contains(key) || !isPoolRadiusAllowed(dx, dz, radius)) {
            return false;
        }
        for (long used : usedPoolCells) {
            int ux = unpackX(used);
            int uz = unpackZ(used);
            int ddx = dx - ux;
            int ddz = dz - uz;
            if (ddx * ddx + ddz * ddz < 9) {
                return false;
            }
        }
        return true;
    }

    private static List<int[]> growPool(RandomSource random, int centerDx, int centerDz, int radius,
                                        Set<Long> topSet, Set<Long> usedPoolCells) {
        List<int[]> cells = new ArrayList<>();
        Set<Long> blobKeys = new HashSet<>();
        if (!isPoolCellAllowed(centerDx, centerDz, radius, topSet, usedPoolCells)) {
            return cells;
        }
        cells.add(new int[]{centerDx, centerDz});
        blobKeys.add(packColumn(centerDx, centerDz));
        int targetSize = MIN_POOL_SIZE + random.nextInt(MAX_POOL_SIZE - MIN_POOL_SIZE + 1);
        for (int iter = 0; iter < 160 && cells.size() < targetSize; iter++) {
            int[] from = cells.get(random.nextInt(cells.size()));
            Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(random);
            int nx = from[0] + dir.getStepX();
            int nz = from[1] + dir.getStepZ();
            long key = packColumn(nx, nz);
            if (blobKeys.contains(key) || !isPoolCellAllowed(nx, nz, radius, topSet, usedPoolCells)) {
                continue;
            }
            blobKeys.add(key);
            cells.add(new int[]{nx, nz});
        }
        return cells;
    }

    private static BlockPos pickShore(RandomSource random, List<int[]> poolCells, Set<Long> waterCells,
                                      List<int[]> topCells, Set<Long> topSet, Set<Long> usedShore,
                                      int centerX, int topY, int centerZ) {
        List<int[]> candidates = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (int[] cell : poolCells) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                int nx = cell[0] + dir.getStepX();
                int nz = cell[1] + dir.getStepZ();
                long key = packColumn(nx, nz);
                if (seen.add(key) && topSet.contains(key) && !waterCells.contains(key) && !usedShore.contains(key)) {
                    candidates.add(new int[]{nx, nz});
                }
            }
        }
        if (candidates.isEmpty()) {
            for (int[] cell : topCells) {
                long key = packColumn(cell[0], cell[1]);
                if (!waterCells.contains(key) && !usedShore.contains(key)) {
                    candidates.add(cell);
                }
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        int[] pick = candidates.get(random.nextInt(candidates.size()));
        return new BlockPos(centerX + pick[0], topY + 1, centerZ + pick[1]);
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

    private static boolean treeFits(Map<Long, Byte> cells, Map<Long, Byte> allTreeCells,
                                    int centerX, int centerZ) {
        // 树冠可以向中心稍微探出，但树干和大部分树冠仍避免覆盖中心的遗迹空地。
        double clearRadius = Math.max(1.0D, EchoPortalRuinStructure.RUIN_CLEAR_RADIUS - 2.0D);
        double clearSqr = clearRadius * clearRadius;
        for (long key : cells.keySet()) {
            if (allTreeCells.containsKey(key)) {
                return false;
            }
            BlockPos pos = BlockPos.of(key);
            for (Direction dir : Direction.values()) {
                if (allTreeCells.containsKey(pos.relative(dir).asLong())) {
                    return false;
                }
            }
            int dx = pos.getX() - centerX;
            int dz = pos.getZ() - centerZ;
            if (dx * (double) dx + dz * (double) dz < clearSqr) {
                return false;
            }
        }
        return true;
    }

    private static Map<Long, Byte> generateChorusTree(RandomSource random, int baseX, int baseY, int baseZ) {
        Map<Long, Byte> cells = new LinkedHashMap<>();
        BlockPos origin = new BlockPos(baseX, baseY, baseZ);
        // 从 origin 下方一格开始向上生长，使第一块紫颂植物正好落在 baseY（岛面之上），
        // 而不是悬空一格。
        growChorusSegment(random, cells, origin.below(), 0, origin, baseY);
        if (!cells.containsValue(FLOWER)) {
            BlockPos best = null;
            for (Map.Entry<Long, Byte> entry : cells.entrySet()) {
                if (entry.getValue() != PLANT) {
                    continue;
                }
                BlockPos pos = BlockPos.of(entry.getKey());
                if (!cells.containsKey(pos.above().asLong()) && (best == null || pos.getY() > best.getY())) {
                    best = pos;
                }
            }
            if (best != null) {
                cells.put(best.above().asLong(), FLOWER);
            }
        }
        return cells;
    }

    private static void growChorusSegment(RandomSource random, Map<Long, Byte> cells, BlockPos tip,
                                          int depth, BlockPos origin, int baseY) {
        int length = 1 + random.nextInt(4);
        if (depth == 0) {
            length += 1;
        }
        int grown = 0;
        for (int i = 1; i <= length; i++) {
            BlockPos pos = tip.above(i);
            if (pos.getY() > baseY + TREE_MAX_HEIGHT) {
                break;
            }
            if (Math.abs(pos.getX() - origin.getX()) > TREE_MAX_SPREAD
                    || Math.abs(pos.getZ() - origin.getZ()) > TREE_MAX_SPREAD) {
                break;
            }
            if (cells.containsKey(pos.asLong())) {
                break;
            }
            cells.put(pos.asLong(), PLANT);
            grown++;
        }
        if (grown == 0) {
            return;
        }
        BlockPos top = tip.above(grown);
        boolean branched = false;
        if (depth < TREE_MAX_DEPTH) {
            int branchTries = 1 + random.nextInt(3);
            for (int t = 0; t < branchTries; t++) {
                Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(random);
                BlockPos side = top.relative(dir);
                if (side.getY() > baseY + TREE_MAX_HEIGHT) {
                    continue;
                }
                if (Math.abs(side.getX() - origin.getX()) > TREE_MAX_SPREAD
                        || Math.abs(side.getZ() - origin.getZ()) > TREE_MAX_SPREAD) {
                    continue;
                }
                if (cells.containsKey(side.asLong())) {
                    continue;
                }
                boolean clear = true;
                for (Direction check : Direction.values()) {
                    if (check == dir.getOpposite()) {
                        continue;
                    }
                    if (cells.containsKey(side.relative(check).asLong())) {
                        clear = false;
                        break;
                    }
                }
                if (!clear) {
                    continue;
                }
                cells.put(side.asLong(), PLANT);
                branched = true;
                growChorusSegment(random, cells, side, depth + 1, origin, baseY);
            }
        }
        if (!branched && !cells.containsKey(top.asLong())) {
            cells.put(top.asLong(), FLOWER);
        }
    }

    private static void addTreePlacements(List<Placement> placements, TreeInstance tree) {
        BlockState chorusFlower = Blocks.CHORUS_FLOWER.defaultBlockState()
                .setValue(ChorusFlowerBlock.AGE, 5);
        for (Map.Entry<Long, Byte> entry : tree.cells.entrySet()) {
            BlockPos pos = BlockPos.of(entry.getKey());
            if (entry.getValue() == FLOWER) {
                placements.add(new Placement(pos.getX(), pos.getY(), pos.getZ(), chorusFlower));
                continue;
            }
            BlockState state = Blocks.CHORUS_PLANT.defaultBlockState();
            for (Direction dir : Direction.values()) {
                boolean connected;
                if (dir == Direction.DOWN) {
                    connected = tree.cells.containsKey(pos.below().asLong()) || pos.getY() == tree.baseY;
                } else {
                    connected = tree.cells.containsKey(pos.relative(dir).asLong());
                }
                state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir), connected);
            }
            placements.add(new Placement(pos.getX(), pos.getY(), pos.getZ(), state));
        }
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

        Pool(List<int[]> cells) {
            this.cells = cells;
        }
    }

    private static final class TreeInstance {
        final Map<Long, Byte> cells;
        final int baseY;

        TreeInstance(Map<Long, Byte> cells, int baseY) {
            this.cells = cells;
            this.baseY = baseY;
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

        Layout(List<Placement> blocks, List<BlockPos> frogs, List<WispSpawn> wisps) {
            this.blocks = blocks;
            this.frogs = frogs;
            this.wisps = wisps;
        }
    }
}