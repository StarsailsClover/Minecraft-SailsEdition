package dev.sails.content;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.util.Mth;

/**
 * Echo Wisp v0.5 "Chime Jelly" model: 14 boxes in 5 groups (bell, skirt, core, chime, tendrils),
 * built for the 64x64 box-UV texture.
 */
public final class EchoWispModel extends EntityModel<LivingEntityRenderState> {
    private final ModelPart root;
    private final ModelPart bell;
    private final ModelPart skirt;
    private final ModelPart core;
    private final ModelPart chime;
    private final ModelPart tendrils;

    public EchoWispModel(ModelPart root) {
        super(root);
        this.root = root;
        this.bell = root.getChild("bell");
        this.skirt = root.getChild("skirt");
        this.core = root.getChild("core");
        this.chime = root.getChild("chime");
        this.tendrils = root.getChild("tendrils");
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

        // Group pivots are Blockbench y-up; converted with y -> -y.
        PartDefinition bell = root.addOrReplaceChild("bell", CubeListBuilder.create(),
                PartPose.offset(0.0F, -11.0F, 0.0F));
        bell.addOrReplaceChild("dome_top",
                CubeListBuilder.create().texOffs(0, 0).addBox(-1.5F, -1.0F, -1.5F, 3, 1, 3),
                cubePose(0, 0, 0, 0, 0, 0));
        bell.addOrReplaceChild("dome_mid",
                CubeListBuilder.create().texOffs(0, 8).addBox(-2.5F, -2.0F, -2.5F, 5, 2, 5),
                cubePose(0, 2, 0, 0, 0, 0));

        PartDefinition skirt = root.addOrReplaceChild("skirt", CubeListBuilder.create(),
                PartPose.offset(0.0F, -9.0F, 0.0F));
        skirt.addOrReplaceChild("skirt_front",
                CubeListBuilder.create().texOffs(0, 16).addBox(-2.5F, 0.0F, -0.5F, 5, 3, 1),
                cubePose(0, 0, 3, -12, 0, 0));
        skirt.addOrReplaceChild("skirt_back",
                CubeListBuilder.create().texOffs(12, 16).addBox(-2.5F, 0.0F, -0.5F, 5, 3, 1),
                cubePose(0, 0, -3, 12, 0, 0));
        skirt.addOrReplaceChild("skirt_left",
                CubeListBuilder.create().texOffs(24, 16).addBox(-0.5F, 0.0F, -2.5F, 1, 3, 5),
                cubePose(-3, 0, 0, 0, 0, -12));
        skirt.addOrReplaceChild("skirt_right",
                CubeListBuilder.create().texOffs(36, 16).addBox(-0.5F, 0.0F, -2.5F, 1, 3, 5),
                cubePose(3, 0, 0, 0, 0, 12));

        PartDefinition core = root.addOrReplaceChild("core", CubeListBuilder.create(),
                PartPose.offset(0.0F, -6.5F, 0.0F));
        core.addOrReplaceChild("crystal_core",
                CubeListBuilder.create().texOffs(48, 8).addBox(-1.5F, -1.5F, -1.5F, 3, 3, 3),
                cubePose(0, 0, 0, 0, 0, 0));
        core.addOrReplaceChild("connector",
                CubeListBuilder.create().texOffs(48, 20).addBox(-0.5F, -1.0F, -0.5F, 1, 1, 1),
                cubePose(0, 1.5, 0, 0, 0, 0));

        PartDefinition chime = root.addOrReplaceChild("chime", CubeListBuilder.create(),
                PartPose.offset(0.0F, -4.0F, 0.0F));
        chime.addOrReplaceChild("chime_bell",
                CubeListBuilder.create().texOffs(48, 28).addBox(-1.0F, -2.0F, -1.0F, 2, 2, 2),
                cubePose(0, 0, 0, 0, 0, 0));
        chime.addOrReplaceChild("bead",
                CubeListBuilder.create().texOffs(56, 20).addBox(-0.5F, -1.0F, -0.5F, 1, 1, 1),
                cubePose(0, 2, 0, 0, 0, 0));

        PartDefinition tendrils = root.addOrReplaceChild("tendrils", CubeListBuilder.create(),
                PartPose.offset(0.0F, -6.0F, 0.0F));
        tendrils.addOrReplaceChild("tendril_bl",
                CubeListBuilder.create().texOffs(4, 28).addBox(-0.5F, 0.0F, -0.5F, 1, 4, 1),
                cubePose(-2, 0, -2, 14, 0, -14));
        tendrils.addOrReplaceChild("tendril_br",
                CubeListBuilder.create().texOffs(0, 28).addBox(-0.5F, 0.0F, -0.5F, 1, 5, 1),
                cubePose(2, 0, -2, 14, 0, 14));
        tendrils.addOrReplaceChild("tendril_fl",
                CubeListBuilder.create().texOffs(8, 28).addBox(-0.5F, 0.0F, -0.5F, 1, 4, 1),
                cubePose(-2, 0, 2, -14, 0, -14));
        tendrils.addOrReplaceChild("tendril_fr",
                CubeListBuilder.create().texOffs(12, 28).addBox(-0.5F, 0.0F, -0.5F, 1, 5, 1),
                cubePose(2, 0, 2, -14, 0, 14));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(LivingEntityRenderState state) {
        float age = state.ageInTicks;
        this.root.y = Mth.sin(age * 0.08F) * 0.25F;

        this.bell.yRot = Mth.sin(age * 0.06F) * 0.12F;
        this.bell.xRot = Mth.sin(age * 0.045F) * 0.05F;

        this.skirt.yRot = Mth.sin(age * 0.09F + 1.0F) * 0.18F;
        this.skirt.xRot = Mth.sin(age * 0.07F + 0.4F) * 0.04F;

        this.core.yRot = Mth.sin(age * 0.07F) * 0.05F;

        this.chime.xRot = Mth.sin(age * 0.12F + 0.7F) * 0.22F;
        this.chime.zRot = Mth.cos(age * 0.11F) * 0.18F;

        this.tendrils.yRot = -Mth.sin(age * 0.09F + 1.0F) * 0.15F;
        this.tendrils.xRot = Mth.sin(age * 0.10F) * 0.06F;
    }
}