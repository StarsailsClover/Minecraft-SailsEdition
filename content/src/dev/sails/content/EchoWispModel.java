package dev.sails.content;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Echo Wisp v0.6 "Chime Jelly" model: 14 boxes under the new {@code body} master bone
 * (bell, skirt, core, chime, tendrils), matching echo_wisp_anim_v0.6.bbmodel geometry,
 * UV layout and the idle / fly / startle keyframe clips.
 */
public final class EchoWispModel extends EntityModel<EchoWispRenderState> {
    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart bell;
    private final ModelPart skirt;
    private final ModelPart core;
    private final ModelPart chime;
    private final ModelPart tendrils;
    private final float[] sample = new float[3];

    public EchoWispModel(ModelPart root) {
        super(root);
        this.root = root;
        this.body = root.getChild("body");
        this.bell = this.body.getChild("bell");
        this.skirt = this.body.getChild("skirt");
        this.core = this.body.getChild("core");
        this.chime = this.body.getChild("chime");
        this.tendrils = this.body.getChild("tendrils");
    }

    private static float rad(float degrees) {
        return (float) Math.toRadians(degrees);
    }

    private static PartPose cubePose(double offsetX, double offsetY, double offsetZ,
                                     float bbRotX, float bbRotY, float bbRotZ) {
        // Blockbench y-up -> entity model y-down; X/Z rotation signs invert under the reflection.
        return PartPose.offsetAndRotation((float) offsetX, (float) offsetY, (float) offsetZ,
                rad(-bbRotX), rad(bbRotY), rad(-bbRotZ));
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Blockbench group origins are y-up world pixels; parent-relative offsets flip y.
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(),
                PartPose.offset(0.0F, -6.0F, 0.0F));

        PartDefinition bell = body.addOrReplaceChild("bell", CubeListBuilder.create(),
                PartPose.offset(0.0F, -4.0F, 0.0F));
        bell.addOrReplaceChild("dome_top",
                CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1.0F, -1.5F, 3, 1, 3),
                cubePose(0, -0.5, 0, 0, 0, 0));
        bell.addOrReplaceChild("dome_mid",
                CubeListBuilder.create().texOffs(0, 8).addBox(-2.5F, -2.0F, -2.5F, 5, 2, 5),
                cubePose(0, 1.5, 0, 0, 0, 0));

        PartDefinition skirt = body.addOrReplaceChild("skirt", CubeListBuilder.create(),
                PartPose.offset(0.0F, -2.5F, 0.0F));
        skirt.addOrReplaceChild("skirt_front",
                CubeListBuilder.create().texOffs(0, 16).addBox(-2.5F, 0.0F, -0.5F, 5, 3, 1),
                cubePose(0, 0, 3, -7, 0, 0));
        skirt.addOrReplaceChild("skirt_back",
                CubeListBuilder.create().texOffs(12, 16).addBox(-2.5F, 0.0F, -0.5F, 5, 3, 1),
                cubePose(0, 0, -3, 7, 0, 0));
        skirt.addOrReplaceChild("skirt_left",
                CubeListBuilder.create().texOffs(24, 16).addBox(-0.5F, 0.0F, -2.5F, 1, 3, 5),
                cubePose(-3, 0, 0, 0, 0, -7));
        skirt.addOrReplaceChild("skirt_right",
                CubeListBuilder.create().texOffs(36, 16).addBox(-0.5F, 0.0F, -2.5F, 1, 3, 5),
                cubePose(3, 0, 0, 0, 0, 7));

        PartDefinition core = body.addOrReplaceChild("core", CubeListBuilder.create(),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        core.addOrReplaceChild("crystal_core",
                CubeListBuilder.create().texOffs(48, 8).addBox(-1.5F, -1.5F, -1.5F, 3, 3, 3),
                cubePose(0, 0, 0, 0, 0, 0));
        core.addOrReplaceChild("connector",
                CubeListBuilder.create().texOffs(48, 20).addBox(-0.5F, 0.0F, -0.5F, 1, 1, 1),
                cubePose(0, 1.5, 0, 0, 0, 0));

        PartDefinition chime = body.addOrReplaceChild("chime", CubeListBuilder.create(),
                PartPose.offset(0.0F, 2.5F, 0.0F));
        chime.addOrReplaceChild("chime_bell",
                CubeListBuilder.create().texOffs(48, 28).addBox(-1.0F, 0.0F, -1.0F, 2, 2, 2),
                cubePose(0, 0, 0, 0, 0, 0));
        chime.addOrReplaceChild("bead",
                CubeListBuilder.create().texOffs(56, 20).addBox(-0.5F, 0.0F, -0.5F, 1, 1, 1),
                cubePose(0, 2, 0, 0, 0, 0));

        PartDefinition tendrils = body.addOrReplaceChild("tendrils", CubeListBuilder.create(),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        tendrils.addOrReplaceChild("tendril_bl",
                CubeListBuilder.create().texOffs(0, 28).addBox(-0.5F, 0.0F, -0.5F, 1, 5, 1),
                cubePose(-2, 0, -2, 9, 0, -9));
        tendrils.addOrReplaceChild("tendril_br",
                CubeListBuilder.create().texOffs(4, 28).addBox(-0.5F, 0.0F, -0.5F, 1, 4, 1),
                cubePose(2, 0, -2, 9, 0, 9));
        tendrils.addOrReplaceChild("tendril_fl",
                CubeListBuilder.create().texOffs(8, 28).addBox(-0.5F, 0.0F, -0.5F, 1, 4, 1),
                cubePose(-2, 0, 2, -9, 0, -9));
        tendrils.addOrReplaceChild("tendril_fr",
                CubeListBuilder.create().texOffs(12, 28).addBox(-0.5F, 0.0F, -0.5F, 1, 5, 1),
                cubePose(2, 0, 2, -9, 0, 9));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(EchoWispRenderState state) {
        super.setupAnim(state);
        this.root.resetPose();
        this.body.resetPose();
        this.bell.resetPose();
        this.skirt.resetPose();
        this.core.resetPose();
        this.chime.resetPose();
        this.tendrils.resetPose();

        int clip = state.animState;
        if (clip < EchoWispAnimations.IDLE || clip > EchoWispAnimations.STARTLE) {
            clip = EchoWispAnimations.IDLE;
        }
        float ticks = state.animTicks;
        this.applyClip(clip, ticks, this.body, EchoWispAnimations.BODY);
        this.applyClip(clip, ticks, this.bell, EchoWispAnimations.BELL);
        this.applyClip(clip, ticks, this.skirt, EchoWispAnimations.SKIRT);
        this.applyClip(clip, ticks, this.core, EchoWispAnimations.CORE);
        this.applyClip(clip, ticks, this.chime, EchoWispAnimations.CHIME);
        this.applyClip(clip, ticks, this.tendrils, EchoWispAnimations.TENDRILS);
    }

    private void applyClip(int clip, float ticks, ModelPart part, int bone) {
        EchoWispAnimations.sample(clip, bone, EchoWispAnimations.ROTATION, ticks, this.sample);
        part.xRot = -rad(this.sample[0]);
        part.yRot = rad(this.sample[1]);
        part.zRot = -rad(this.sample[2]);

        EchoWispAnimations.sample(clip, bone, EchoWispAnimations.POSITION, ticks, this.sample);
        part.x += this.sample[0];
        part.y -= this.sample[1];
        part.z += this.sample[2];

        EchoWispAnimations.sample(clip, bone, EchoWispAnimations.SCALE, ticks, this.sample);
        part.xScale = this.sample[0];
        part.yScale = this.sample[1];
        part.zScale = this.sample[2];
    }
}