package dev.sails.content;

import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** Public subclass so the content module can construct a stair block outside the block package. */
public final class SailsStairBlock extends StairBlock {
    public SailsStairBlock(BlockState baseState, BlockBehaviour.Properties properties) {
        super(baseState, properties);
    }
}