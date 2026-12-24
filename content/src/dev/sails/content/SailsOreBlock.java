package dev.sails.content;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Full-cube voidcrystal ore with a vein preset; its top face may host a matching cluster. */
public class SailsOreBlock extends Block {
    public static final EnumProperty<VoidcrystalPreset> PRESET =
            EnumProperty.create("preset", VoidcrystalPreset.class);

    public SailsOreBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(PRESET, VoidcrystalPreset.P0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PRESET);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        BlockPos abovePos = pos.above();
        BlockState above = level.getBlockState(abovePos);
        if (above.is(SailsContent.VOIDCRYSTAL_CLUSTER) && !above.canSurvive(level, abovePos)) {
            level.destroyBlock(abovePos, true);
        }
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }
}