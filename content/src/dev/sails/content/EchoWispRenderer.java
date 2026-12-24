package dev.sails.content;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/** Renders Echo Wisp with the v0.6 Chime Jelly rig, keyframe animation and full-bright lighting. */
public final class EchoWispRenderer extends MobRenderer<EchoWisp, EchoWispRenderState, EchoWispModel> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("sails", "textures/entity/echo_wisp.png");

    public EchoWispRenderer(EntityRendererProvider.Context context) {
        super(context, new EchoWispModel(EchoWispModel.createBodyLayer().bakeRoot()), 0.35F);
    }

    @Override
    public EchoWispRenderState createRenderState() {
        return new EchoWispRenderState();
    }

    @Override
    public void extractRenderState(EchoWisp entity, EchoWispRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.animState = entity.getAnimState();
        state.animTicks = entity.getAnimTicks() + partialTick;
    }

    @Override
    public Identifier getTextureLocation(EchoWispRenderState state) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(EchoWisp entity, BlockPos pos) {
        return 15;
    }
}