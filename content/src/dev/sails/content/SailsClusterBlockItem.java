package dev.sails.content;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Cluster item: placement is only allowed on the top of a matching-preset ore
 * and inherits that ore's preset (p5 is a plain cap and accepts no cluster).
 */
public class SailsClusterBlockItem extends BlockItem {
    public SailsClusterBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        BlockState below = context.getLevel().getBlockState(pos.below());
        if (!below.is(SailsContent.VOIDCRYSTAL_ORE)) {
            return null;
        }
        VoidcrystalPreset preset = below.getValue(SailsOreBlock.PRESET);
        if (!preset.hasCluster()) {
            return null;
        }
        BlockState state = this.getBlock().defaultBlockState()
                .setValue(SailsClusterBlock.PRESET, preset);
        return this.canPlace(context, state) ? state : null;
    }
}