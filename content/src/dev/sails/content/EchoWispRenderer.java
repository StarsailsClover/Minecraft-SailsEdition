package dev.sails.content;

import net.minecraft.client.model.animal.allay.AllayModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.AllayRenderState;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/** Renders Echo Wisp using the Allay model with the Sails texture and full-bright lighting. */
public final class EchoWispRenderer extends MobRenderer<EchoWisp, AllayRenderState, AllayModel> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath("sails", "textures/entity/echo_wisp.png");

    private final ItemModelResolver itemModelResolver;

    public EchoWispRenderer(EntityRendererProvider.Context context) {
        super(context, new AllayModel(context.bakeLayer(ModelLayers.ALLAY)), 0.35F);
        this.itemModelResolver = context.getItemModelResolver();
    }

    @Override
    public AllayRenderState createRenderState() {
        return new AllayRenderState();
    }

    @Override
    public void extractRenderState(EchoWisp entity, AllayRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        ArmedEntityRenderState.extractArmedEntityRenderState(entity, state, this.itemModelResolver, partialTick);
        state.isDancing = false;
        state.isSpinning = false;
        state.spinningProgress = 0.0F;
        state.holdingAnimationProgress = 0.0F;
    }

    @Override
    public Identifier getTextureLocation(AllayRenderState state) {
        return TEXTURE;
    }

    @Override
    protected int getBlockLightLevel(EchoWisp entity, BlockPos pos) {
        return 15;
    }
}