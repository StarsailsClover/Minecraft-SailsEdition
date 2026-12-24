package dev.sails.content;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Render state carrying the synchronized Echo Wisp animation clip and its elapsed ticks. */
public class EchoWispRenderState extends LivingEntityRenderState {
    public int animState;
    public float animTicks;
}