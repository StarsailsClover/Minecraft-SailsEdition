package dev.sails.content;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/** Renders Echo Wisp with the v0.5 Chime Jelly model and full-bright lighting. */
public final class EchoWispRenderer extends MobRenderer<EchoWisp, LivingEntityRenderState, EchoWispModel> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("sails", "textures/entity/echo_wisp.png");

    public EchoWispRenderer(EntityRendererProvider.Context context) {
        super(context, new EchoWispModel(EchoWispModel.createBodyLayer().bakeRoot()), 0.35F);
    }

    @Override
    public LivingEntityRenderState createRenderState() {
        return new LivingEntityRenderState();
    }

    @Override
    public Identifier getTextureLocation(LivingEntityRenderState state) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(EchoWisp entity, BlockPos pos) {
        return 15;
    }
}