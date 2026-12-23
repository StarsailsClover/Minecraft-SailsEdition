package dev.sails.content;

import net.minecraft.client.model.animal.frog.FrogModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.FrogRenderState;
import net.minecraft.resources.Identifier;

/** Renders Voidcrystal Frog with vanilla FrogModel and the v0.5 star-dust texture. */
public final class VoidcrystalFrogRenderer
        extends MobRenderer<VoidcrystalFrog, FrogRenderState, FrogModel> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("sails", "textures/entity/voidcrystal_frog.png");

    public VoidcrystalFrogRenderer(EntityRendererProvider.Context context) {
        super(context, new FrogModel(context.bakeLayer(ModelLayers.FROG)), 0.3F);
    }

    @Override
    public FrogRenderState createRenderState() {
        return new FrogRenderState();
    }

    @Override
    public void extractRenderState(VoidcrystalFrog frog, FrogRenderState state, float partialTick) {
        super.extractRenderState(frog, state, partialTick);
        state.isSwimming = frog.isInWater();
        state.jumpAnimationState.copyFrom(frog.jumpAnimationState);
        state.croakAnimationState.copyFrom(frog.croakAnimationState);
        state.tongueAnimationState.copyFrom(frog.tongueAnimationState);
        state.swimIdleAnimationState.copyFrom(frog.swimIdleAnimationState);
        state.texture = TEXTURE;
    }

    @Override
    public Identifier getTextureLocation(FrogRenderState state) {
        return TEXTURE;
    }
}