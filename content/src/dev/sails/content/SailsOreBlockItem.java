package dev.sails.content;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ore item: a bare stack picks a weighted random vein preset on placement.
 * Stacks carrying an explicit {@code block_state} preset keep that preset.
 */
public class SailsOreBlockItem extends BlockItem {
    public SailsOreBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        BlockState state = super.getPlacementState(context);
        if (state == null) {
            return null;
        }
        BlockItemStateProperties properties = context.getItemInHand()
                .getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY);
        if (properties.get(SailsOreBlock.PRESET) == null) {
            state = state.setValue(SailsOreBlock.PRESET,
                    VoidcrystalPreset.randomWeighted(context.getLevel().getRandom()));
        }
        return state;
    }
}