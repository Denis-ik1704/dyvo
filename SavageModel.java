package ua.dyvo;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

public class SavageModel extends EntityModel<SavageEntity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(DyvoMod.MODID, "savage"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart trap;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart gift;

    public SavageModel(ModelPart root) {
        this.root = root;
        this.head = root.getChild("head");
        this.trap = root.getChild("trap");
        this.rightArm = root.getChild("right_arm");
        this.leftArm = root.getChild("left_arm");
        this.rightLeg = root.getChild("right_leg");
        this.leftLeg = root.getChild("left_leg");
        this.gift = rightArm.getChild("gift");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-7.0F, -4.0F, -4.0F, 14.0F, 7.0F, 9.0F),
                PartPose.offsetAndRotation(0.0F, 14.0F, 2.0F, 0.0F, 0.0F, 0.0F));
        root.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(46, 0).addBox(-10.0F, -16.0F, -6.0F, 20.0F, 16.0F, 12.0F)
                .texOffs(110, 0).addBox(-8.0F, -19.0F, -2.0F, 16.0F, 4.0F, 8.0F),
                PartPose.offsetAndRotation(0.0F, 12.0F, 2.0F, 0.45F, 0.0F, 0.0F));
        root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(158, 0).addBox(-5.0F, -6.0F, -7.0F, 10.0F, 10.0F, 9.0F)
                .texOffs(196, 0).addBox(-6.0F, -8.0F, -5.0F, 12.0F, 4.0F, 9.0F)
                .texOffs(0, 28).addBox(-4.0F, 4.0F, -8.0F, 8.0F, 5.0F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -9.0F, 0.0F, 0.0F, 0.0F));
        PartDefinition rightArmDef = root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(22, 28).addBox(-4.0F, -3.0F, -4.0F, 8.0F, 13.0F, 8.0F)
                .texOffs(54, 28).addBox(-3.0F, 10.0F, -3.0F, 6.0F, 11.0F, 6.0F)
                .texOffs(78, 28).addBox(-4.0F, 21.0F, -5.0F, 8.0F, 3.0F, 8.0F),
                PartPose.offsetAndRotation(-13.0F, 0.0F, -4.0F, 0.0F, 0.0F, 0.0F));
        rightArmDef.addOrReplaceChild("gift", CubeListBuilder.create()
                .texOffs(0, 100).addBox(-2.5F, 23.0F, -2.5F, 5.0F, 5.0F, 5.0F),
                PartPose.ZERO);
        root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(110, 28).addBox(-4.0F, -3.0F, -4.0F, 8.0F, 13.0F, 8.0F)
                .texOffs(142, 28).addBox(-3.0F, 10.0F, -3.0F, 6.0F, 11.0F, 6.0F)
                .texOffs(166, 28).addBox(-4.0F, 21.0F, -5.0F, 8.0F, 3.0F, 8.0F),
                PartPose.offsetAndRotation(13.0F, 0.0F, -4.0F, 0.0F, 0.0F, 0.0F));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(198, 28).addBox(-3.0F, 0.0F, -3.0F, 6.0F, 6.0F, 7.0F)
                .texOffs(0, 49).addBox(-3.0F, 5.0F, -1.0F, 6.0F, 4.0F, 11.0F),
                PartPose.offsetAndRotation(-5.0F, 15.0F, 3.0F, 0.0F, 0.0F, 0.0F));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(34, 49).addBox(-3.0F, 0.0F, -3.0F, 6.0F, 6.0F, 7.0F)
                .texOffs(60, 49).addBox(-3.0F, 5.0F, -1.0F, 6.0F, 4.0F, 11.0F),
                PartPose.offsetAndRotation(5.0F, 15.0F, 3.0F, 0.0F, 0.0F, 0.0F));
        root.addOrReplaceChild("trap", CubeListBuilder.create()
                .texOffs(94, 49).addBox(-7.0F, -1.0F, -7.0F, 14.0F, 1.0F, 14.0F)
                .texOffs(150, 49).addBox(-7.0F, -4.0F, -7.0F, 14.0F, 3.0F, 1.0F)
                .texOffs(180, 49).addBox(-7.0F, -4.0F, 6.0F, 14.0F, 3.0F, 1.0F)
                .texOffs(210, 49).addBox(-6.0F, -6.0F, -7.0F, 1.0F, 2.0F, 1.0F)
                .texOffs(214, 49).addBox(-6.0F, -6.0F, 6.0F, 1.0F, 2.0F, 1.0F)
                .texOffs(218, 49).addBox(-3.0F, -6.0F, -7.0F, 1.0F, 2.0F, 1.0F)
                .texOffs(222, 49).addBox(-3.0F, -6.0F, 6.0F, 1.0F, 2.0F, 1.0F)
                .texOffs(226, 49).addBox(2.0F, -6.0F, -7.0F, 1.0F, 2.0F, 1.0F)
                .texOffs(230, 49).addBox(2.0F, -6.0F, 6.0F, 1.0F, 2.0F, 1.0F)
                .texOffs(234, 49).addBox(5.0F, -6.0F, -7.0F, 1.0F, 2.0F, 1.0F)
                .texOffs(238, 49).addBox(5.0F, -6.0F, 6.0F, 1.0F, 2.0F, 1.0F),
                PartPose.offsetAndRotation(13.0F, 24.0F, -6.0F, 0.0F, 0.0F, 0.0F));
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void setupAnim(SavageEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        float yaw = Math.max(-60.0F, Math.min(60.0F, netHeadYaw));
        head.yRot = yaw * ((float) Math.PI / 180F);
        head.xRot = headPitch * ((float) Math.PI / 180F);
        trap.visible = entity.isCaptive();
        boolean offering = entity.isOffering();
        gift.visible = entity.offerKind() == 1;
        float swing = (float) Math.cos(limbSwing * 0.6662F) * 1.2F * limbSwingAmount;
        rightLeg.xRot = swing;
        leftLeg.xRot = -swing;
        leftArm.xRot = entity.offerKind() >= 2 ? -1.45F : -swing * 0.6F;
        rightArm.xRot = offering ? -1.45F : swing * 0.6F;
    }

    @Override
    public void renderToBuffer(PoseStack pose, VertexConsumer buffer, int light, int overlay,
                               float red, float green, float blue, float alpha) {
        root.render(pose, buffer, light, overlay, red, green, blue, alpha);
    }
}
