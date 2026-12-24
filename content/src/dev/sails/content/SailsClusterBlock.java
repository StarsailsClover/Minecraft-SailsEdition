package dev.sails.content;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/**
 * Vein cluster that only lives on the top face of a voidcrystal ore with the
 * same preset. It has no collision and drops itself when its supporting ore
 * disappears or changes preset.
 */
public class SailsClusterBlock extends Block {
    public static final EnumProperty<VoidcrystalPreset> PRESET = EnumProperty.create(
            "preset", VoidcrystalPreset.class,
            List.of(VoidcrystalPreset.P0, VoidcrystalPreset.P1, VoidcrystalPreset.P2,
                    VoidcrystalPreset.P3, VoidcrystalPreset.P4));

    private static final VoxelShape SHAPE_FULL = Shapes.box(0.0625D, 0.0D, 0.0625D, 0.9375D, 0.4375D, 0.9375D);
    private static final VoxelShape SHAPE_MINI = Shapes.box(0.62D, 0.0D, 0.16D, 0.9D, 0.3125D, 0.44D);

    public SailsClusterBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(PRESET, VoidcrystalPreset.P0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PRESET);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(SailsContent.VOIDCRYSTAL_ORE)
                && below.getValue(SailsOreBlock.PRESET) == state.getValue(PRESET);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess tickAccess,
                                     BlockPos pos, Direction direction, BlockPos neighborPos,
                                     BlockState neighborState, RandomSource random) {
        if (direction == Direction.DOWN && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, tickAccess, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(PRESET) == VoidcrystalPreset.P4 ? SHAPE_MINI : SHAPE_FULL;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }
}