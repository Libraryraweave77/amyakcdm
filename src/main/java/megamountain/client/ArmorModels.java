package megamountain.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

public final class ArmorModels {
   private ArmorModels() {
   }

   public static LayerDefinition down_jacket() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition body = root.addOrReplaceChild(
         "body",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.75F, 0.75F, 0.75F))
            .texOffs(0, 16)
            .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 3.0F, 4.0F, new CubeDeformation(1.1F, -0.18F, 1.1F))
            .texOffs(24, 16)
            .addBox(-4.0F, 3.0F, -2.0F, 8.0F, 3.0F, 4.0F, new CubeDeformation(1.1F, -0.18F, 1.1F))
            .texOffs(0, 23)
            .addBox(-4.0F, 6.0F, -2.0F, 8.0F, 3.0F, 4.0F, new CubeDeformation(1.1F, -0.18F, 1.1F))
            .texOffs(24, 23)
            .addBox(-4.0F, 9.0F, -2.0F, 8.0F, 3.0F, 4.0F, new CubeDeformation(1.1F, -0.18F, 1.1F))
            .texOffs(52, 44)
            .addBox(0.9F, 3.4F, -4.1F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.1F, 0.0F, -0.2F))
            .texOffs(0, 44)
            .addBox(-4.0F, -2.0F, 3.2F, 8.0F, 3.0F, 2.0F, new CubeDeformation(0.2F, 0.2F, 0.3F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition rightarm = root.addOrReplaceChild(
         "right_arm",
         CubeListBuilder.create()
            .texOffs(24, 0)
            .addBox(-3.0F, -2.0F, -2.0F, 4.0F, 10.0F, 4.0F, new CubeDeformation(0.6F, 0.6F, 0.6F))
            .texOffs(48, 23)
            .addBox(-3.0F, -2.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.95F, -0.18F, 0.95F))
            .texOffs(16, 30)
            .addBox(-3.0F, 1.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.95F, -0.18F, 0.95F))
            .texOffs(48, 30)
            .addBox(-3.0F, 4.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.95F, -0.18F, 0.95F))
            .texOffs(20, 44)
            .addBox(-3.0F, 7.0F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.75F, 0.0F, 0.75F))
            .texOffs(16, 37)
            .addBox(-3.0F, 7.8F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.85F, -0.25F, 0.85F))
            .texOffs(58, 44)
            .addBox(-1.6F, 8.0F, -3.9F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.1F, -0.1F, 0.0F)),
         PartPose.offset(-5.0F, 2.0F, 0.0F)
      );
      PartDefinition leftarm = root.addOrReplaceChild(
         "left_arm",
         CubeListBuilder.create()
            .texOffs(40, 0)
            .addBox(-1.0F, -2.0F, -2.0F, 4.0F, 10.0F, 4.0F, new CubeDeformation(0.6F, 0.6F, 0.6F))
            .texOffs(0, 30)
            .addBox(-1.0F, -2.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.95F, -0.18F, 0.95F))
            .texOffs(32, 30)
            .addBox(-1.0F, 1.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.95F, -0.18F, 0.95F))
            .texOffs(0, 37)
            .addBox(-1.0F, 4.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.95F, -0.18F, 0.95F))
            .texOffs(36, 44)
            .addBox(-1.0F, 7.0F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.75F, 0.0F, 0.75F))
            .texOffs(32, 37)
            .addBox(-1.0F, 7.8F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.85F, -0.25F, 0.85F))
            .texOffs(0, 49)
            .addBox(0.6F, 8.0F, -3.9F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.1F, -0.1F, 0.0F)),
         PartPose.offset(5.0F, 2.0F, 0.0F)
      );
      PartDefinition rightleg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      PartDefinition leftleg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition down_trousers() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition body = root.addOrReplaceChild(
         "body",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.4F, 0.4F, 0.4F))
            .texOffs(16, 30)
            .addBox(-4.0F, 9.2F, -2.0F, 8.0F, 2.0F, 4.0F, new CubeDeformation(0.75F, -0.2F, 0.75F))
            .texOffs(16, 37)
            .addBox(-0.5F, 10.6F, -3.75F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F, 0.0F, -0.2F))
            .texOffs(0, 30)
            .addBox(-5.75F, 10.6F, -1.6F, 1.0F, 4.0F, 3.0F, new CubeDeformation(-0.3F, 0.0F, 0.0F))
            .texOffs(40, 30)
            .addBox(4.85F, 10.6F, -0.6F, 1.0F, 5.0F, 1.0F, new CubeDeformation(-0.15F, 0.0F, -0.15F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      body.addOrReplaceChild(
         "detail1",
         CubeListBuilder.create().texOffs(8, 30).addBox(-0.5F, 0.0F, -1.2F, 1.0F, 4.0F, 3.0F, new CubeDeformation(-0.3F, 0.0F, 0.0F)),
         PartPose.offsetAndRotation(-5.25F, 10.9F, 1.0F, 0.0F, 0.5F, 0.0F)
      );
      PartDefinition rightarm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition leftarm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition rightleg = root.addOrReplaceChild(
         "right_leg",
         CubeListBuilder.create()
            .texOffs(24, 0)
            .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.42F, 0.42F, 0.42F))
            .texOffs(0, 16)
            .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(32, 16)
            .addBox(-2.0F, 3.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(0, 23)
            .addBox(-2.0F, 6.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(32, 23)
            .addBox(-2.0F, 9.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(44, 30)
            .addBox(-2.0F, 1.2F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.95F, -0.05F, 0.95F)),
         PartPose.offset(-1.9F, 12.0F, 0.0F)
      );
      PartDefinition leftleg = root.addOrReplaceChild(
         "left_leg",
         CubeListBuilder.create()
            .texOffs(40, 0)
            .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.42F, 0.42F, 0.42F))
            .texOffs(16, 16)
            .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(48, 16)
            .addBox(-2.0F, 3.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(16, 23)
            .addBox(-2.0F, 6.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(48, 23)
            .addBox(-2.0F, 9.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(0, 37)
            .addBox(-2.0F, 1.2F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.95F, -0.05F, 0.95F)),
         PartPose.offset(1.9F, 12.0F, 0.0F)
      );
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition down_trousers_over() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition body = root.addOrReplaceChild(
         "body",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.4F, 0.4F, 0.4F))
            .texOffs(16, 30)
            .addBox(-4.0F, 9.2F, -2.0F, 8.0F, 2.0F, 4.0F, new CubeDeformation(1.25F, -0.2F, 1.25F))
            .texOffs(16, 37)
            .addBox(-0.5F, 10.6F, -4.25F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F, 0.0F, -0.2F))
            .texOffs(0, 30)
            .addBox(-6.25F, 10.6F, -1.6F, 1.0F, 4.0F, 3.0F, new CubeDeformation(-0.3F, 0.0F, 0.0F))
            .texOffs(40, 30)
            .addBox(5.35F, 10.6F, -0.6F, 1.0F, 5.0F, 1.0F, new CubeDeformation(-0.15F, 0.0F, -0.15F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      body.addOrReplaceChild(
         "detail1",
         CubeListBuilder.create().texOffs(8, 30).addBox(-0.5F, 0.0F, -1.2F, 1.0F, 4.0F, 3.0F, new CubeDeformation(-0.3F, 0.0F, 0.0F)),
         PartPose.offsetAndRotation(-5.75F, 10.9F, 1.0F, 0.0F, 0.5F, 0.0F)
      );
      PartDefinition rightarm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition leftarm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition rightleg = root.addOrReplaceChild(
         "right_leg",
         CubeListBuilder.create()
            .texOffs(24, 0)
            .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.42F, 0.42F, 0.42F))
            .texOffs(0, 16)
            .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(32, 16)
            .addBox(-2.0F, 3.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(0, 23)
            .addBox(-2.0F, 6.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(32, 23)
            .addBox(-2.0F, 9.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(44, 30)
            .addBox(-2.0F, 1.2F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.95F, -0.05F, 0.95F)),
         PartPose.offset(-1.9F, 12.0F, 0.0F)
      );
      PartDefinition leftleg = root.addOrReplaceChild(
         "left_leg",
         CubeListBuilder.create()
            .texOffs(40, 0)
            .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.42F, 0.42F, 0.42F))
            .texOffs(16, 16)
            .addBox(-2.0F, 0.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(48, 16)
            .addBox(-2.0F, 3.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(16, 23)
            .addBox(-2.0F, 6.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(48, 23)
            .addBox(-2.0F, 9.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(0.72F, -0.18F, 0.72F))
            .texOffs(0, 37)
            .addBox(-2.0F, 1.2F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(0.95F, -0.05F, 0.95F)),
         PartPose.offset(1.9F, 12.0F, 0.0F)
      );
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition crampon_boots() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition rightarm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition leftarm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition rightleg = root.addOrReplaceChild(
         "right_leg",
         CubeListBuilder.create()
            .texOffs(44, 0)
            .addBox(-2.0F, 6.2F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.85F, 0.0F, 0.85F))
            .texOffs(16, 9)
            .addBox(-2.0F, 9.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(1.0F, 0.0F, 1.0F))
            .texOffs(16, 17)
            .addBox(-2.0F, 10.0F, -4.4F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.95F, 0.0F, 0.0F))
            .texOffs(0, 0)
            .addBox(-2.0F, 10.55F, -4.4F, 4.0F, 2.0F, 7.0F, new CubeDeformation(1.3F, -0.35F, 0.25F))
            .texOffs(48, 9)
            .addBox(-2.0F, 8.7F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(1.2F, -0.15F, 1.2F))
            .texOffs(0, 22)
            .addBox(-2.0F, 9.55F, -4.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(1.1F, -0.2F, -0.1F)),
         PartPose.offset(-1.9F, 12.0F, 0.0F)
      );
      rightleg.addOrReplaceChild(
         "detail1",
         CubeListBuilder.create().texOffs(40, 17).addBox(-0.5F, -0.5F, -1.9F, 1.0F, 1.0F, 2.0F, new CubeDeformation(-0.2F, -0.25F, 0.0F)),
         PartPose.offsetAndRotation(-2.1F, 11.5F, -4.4F, 0.42F, 0.0F, 0.0F)
      );
      rightleg.addOrReplaceChild(
         "detail2",
         CubeListBuilder.create().texOffs(52, 17).addBox(-0.5F, -0.5F, -1.9F, 1.0F, 1.0F, 2.0F, new CubeDeformation(-0.2F, -0.25F, 0.0F)),
         PartPose.offsetAndRotation(1.1F, 11.5F, -4.4F, 0.42F, 0.0F, 0.0F)
      );
      PartDefinition leftleg = root.addOrReplaceChild(
         "left_leg",
         CubeListBuilder.create()
            .texOffs(0, 9)
            .addBox(-2.0F, 6.2F, -2.0F, 4.0F, 4.0F, 4.0F, new CubeDeformation(0.85F, 0.0F, 0.85F))
            .texOffs(32, 9)
            .addBox(-2.0F, 9.0F, -2.0F, 4.0F, 3.0F, 4.0F, new CubeDeformation(1.0F, 0.0F, 1.0F))
            .texOffs(28, 17)
            .addBox(-2.0F, 10.0F, -4.4F, 4.0F, 2.0F, 2.0F, new CubeDeformation(0.95F, 0.0F, 0.0F))
            .texOffs(22, 0)
            .addBox(-2.0F, 10.55F, -4.4F, 4.0F, 2.0F, 7.0F, new CubeDeformation(1.3F, -0.35F, 0.25F))
            .texOffs(0, 17)
            .addBox(-2.0F, 8.7F, -2.0F, 4.0F, 1.0F, 4.0F, new CubeDeformation(1.2F, -0.15F, 1.2F))
            .texOffs(10, 22)
            .addBox(-2.0F, 9.55F, -4.0F, 4.0F, 1.0F, 1.0F, new CubeDeformation(1.1F, -0.2F, -0.1F)),
         PartPose.offset(1.9F, 12.0F, 0.0F)
      );
      leftleg.addOrReplaceChild(
         "detail3",
         CubeListBuilder.create().texOffs(46, 17).addBox(-0.5F, -0.5F, -1.9F, 1.0F, 1.0F, 2.0F, new CubeDeformation(-0.2F, -0.25F, 0.0F)),
         PartPose.offsetAndRotation(2.1F, 11.5F, -4.4F, 0.42F, -0.0F, -0.0F)
      );
      leftleg.addOrReplaceChild(
         "detail4",
         CubeListBuilder.create().texOffs(58, 17).addBox(-0.5F, -0.5F, -1.9F, 1.0F, 1.0F, 2.0F, new CubeDeformation(-0.2F, -0.25F, 0.0F)),
         PartPose.offsetAndRotation(-1.1F, 11.5F, -4.4F, 0.42F, -0.0F, -0.0F)
      );
      return LayerDefinition.create(mesh, 64, 32);
   }

   public static LayerDefinition glacier_goggles() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-4.0F, -6.0F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.35F, -0.2F, 0.35F))
            .texOffs(32, 0)
            .addBox(-4.0F, -6.6F, -5.35F, 8.0F, 4.0F, 1.0F, new CubeDeformation(0.25F, -0.1F, 0.0F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition rightarm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition leftarm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition rightleg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      PartDefinition leftleg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 32);
   }

   public static LayerDefinition oxygen_mask() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(0, 16)
            .addBox(-4.0F, -6.0F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.35F, -0.2F, 0.35F))
            .texOffs(14, 26)
            .addBox(-4.0F, -6.6F, -5.35F, 8.0F, 4.0F, 1.0F, new CubeDeformation(0.25F, -0.1F, 0.0F))
            .texOffs(32, 26)
            .addBox(-2.0F, -3.2F, -5.7F, 4.0F, 3.0F, 2.0F, new CubeDeformation(0.2F, 0.0F, -0.15F))
            .texOffs(8, 33)
            .addBox(-1.0F, -2.6F, -6.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.1F, -0.1F, 0.0F))
            .texOffs(22, 33)
            .addBox(-3.3F, -2.3F, -5.4F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F, 0.1F, 0.0F))
            .texOffs(26, 33)
            .addBox(2.3F, -2.3F, -5.4F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F, 0.1F, 0.0F))
            .texOffs(32, 16)
            .addBox(-4.0F, -2.6F, -4.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.3F, -0.1F, 0.3F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      head.addOrReplaceChild(
         "detail1",
         CubeListBuilder.create().texOffs(14, 33).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F, 0.0F, 0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.0F, -5.8F, 0.0F, 0.0F, 0.5F)
      );
      PartDefinition body = root.addOrReplaceChild(
         "body",
         CubeListBuilder.create()
            .texOffs(44, 26)
            .addBox(-3.3F, -0.44F, -3.2F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(0, 26)
            .addBox(-3.3F, -1.3F, -2.7F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F, 0.0F, 0.4F))
            .texOffs(18, 33)
            .addBox(-3.3F, -0.64F, 2.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(0, 0)
            .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.22F, 0.22F, 0.22F))
            .texOffs(24, 0)
            .addBox(-1.5F, 1.2F, 2.35F, 3.0F, 9.0F, 3.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(0, 33)
            .addBox(-1.0F, 0.2F, 2.85F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(48, 26)
            .addBox(-1.5F, -0.8F, 2.7F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F, 0.0F, 0.1F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition rightarm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition leftarm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition rightleg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      PartDefinition leftleg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition oxygen_mask_over() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(0, 16)
            .addBox(-4.0F, -6.0F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.35F, -0.2F, 0.35F))
            .texOffs(14, 26)
            .addBox(-4.0F, -6.6F, -5.35F, 8.0F, 4.0F, 1.0F, new CubeDeformation(0.25F, -0.1F, 0.0F))
            .texOffs(32, 26)
            .addBox(-2.0F, -3.2F, -5.7F, 4.0F, 3.0F, 2.0F, new CubeDeformation(0.2F, 0.0F, -0.15F))
            .texOffs(8, 33)
            .addBox(-1.0F, -2.6F, -6.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.1F, -0.1F, 0.0F))
            .texOffs(22, 33)
            .addBox(-3.3F, -2.3F, -5.4F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F, 0.1F, 0.0F))
            .texOffs(26, 33)
            .addBox(2.3F, -2.3F, -5.4F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F, 0.1F, 0.0F))
            .texOffs(32, 16)
            .addBox(-4.0F, -2.6F, -4.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.3F, -0.1F, 0.3F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      head.addOrReplaceChild(
         "detail1",
         CubeListBuilder.create().texOffs(14, 33).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F, 0.0F, 0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.0F, -5.8F, 0.0F, 0.0F, 0.5F)
      );
      PartDefinition body = root.addOrReplaceChild(
         "body",
         CubeListBuilder.create()
            .texOffs(44, 26)
            .addBox(-3.3F, -0.88F, -4.3F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(0, 26)
            .addBox(-3.3F, -2.4F, -3.8F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F, 0.0F, 1.5F))
            .texOffs(18, 33)
            .addBox(-3.3F, -1.08F, 3.6F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(0, 0)
            .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(1.32F, 1.32F, 1.32F))
            .texOffs(24, 0)
            .addBox(-1.5F, 1.2F, 3.45F, 3.0F, 9.0F, 3.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(0, 33)
            .addBox(-1.0F, 0.2F, 3.95F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(48, 26)
            .addBox(-1.5F, -0.8F, 3.8F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F, 0.0F, 0.1F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition rightarm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition leftarm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition rightleg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      PartDefinition leftleg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition climbing_helmet() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(0, 0)
            .addBox(-4.0F, -8.3F, -4.0F, 8.0F, 4.0F, 8.0F, new CubeDeformation(0.75F, 0.3F, 0.75F))
            .texOffs(0, 12)
            .addBox(-3.0F, -10.0F, -3.0F, 6.0F, 1.0F, 6.0F, new CubeDeformation(0.55F, -0.1F, 0.55F))
            .texOffs(18, 19)
            .addBox(-1.0F, -5.6F, 4.6F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.1F, 0.1F, -0.2F))
            .texOffs(0, 19)
            .addBox(-4.0F, -0.75F, -2.55F, 8.0F, 1.0F, 1.0F, new CubeDeformation(0.45F, -0.3F, -0.1F))
            .texOffs(32, 0)
            .addBox(-4.0F, -6.0F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.35F, -0.2F, 0.35F))
            .texOffs(24, 12)
            .addBox(-4.0F, -6.6F, -5.35F, 8.0F, 4.0F, 1.0F, new CubeDeformation(0.25F, -0.1F, 0.0F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      head.addOrReplaceChild(
         "detail1",
         CubeListBuilder.create().texOffs(50, 12).addBox(-2.0F, -1.4F, -1.0F, 4.0F, 3.0F, 1.0F, new CubeDeformation(-0.25F, -0.3F, 0.15F)),
         PartPose.offsetAndRotation(0.0F, -7.0F, -4.9F, 0.12F, 0.0F, 0.0F)
      );
      head.addOrReplaceChild(
         "detail2",
         CubeListBuilder.create().texOffs(42, 12).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F, new CubeDeformation(-0.3F, 0.1F, 0.0F)),
         PartPose.offsetAndRotation(-4.25F, -4.2F, -1.0F, 0.25F, 0.0F, 0.0F)
      );
      head.addOrReplaceChild(
         "detail3",
         CubeListBuilder.create().texOffs(46, 12).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F, new CubeDeformation(-0.3F, 0.1F, 0.0F)),
         PartPose.offsetAndRotation(4.25F, -4.2F, -1.0F, 0.25F, 0.0F, 0.0F)
      );
      PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0.0F, 0.0F, 0.0F));
      PartDefinition rightarm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition leftarm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition rightleg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      PartDefinition leftleg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 32);
   }

   public static LayerDefinition expedition_helmet() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(24, 0)
            .addBox(-4.0F, -8.3F, -4.0F, 8.0F, 4.0F, 8.0F, new CubeDeformation(0.75F, 0.3F, 0.75F))
            .texOffs(32, 28)
            .addBox(-3.0F, -10.0F, -3.0F, 6.0F, 1.0F, 6.0F, new CubeDeformation(0.55F, -0.1F, 0.55F))
            .texOffs(0, 48)
            .addBox(-1.0F, -5.6F, 4.6F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.1F, 0.1F, -0.2F))
            .texOffs(42, 44)
            .addBox(-4.0F, -0.75F, -2.55F, 8.0F, 1.0F, 1.0F, new CubeDeformation(0.45F, -0.3F, -0.1F))
            .texOffs(12, 16)
            .addBox(-4.0F, -6.0F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.35F, -0.2F, 0.35F))
            .texOffs(14, 37)
            .addBox(-4.0F, -6.6F, -5.35F, 8.0F, 4.0F, 1.0F, new CubeDeformation(0.25F, -0.1F, 0.0F))
            .texOffs(32, 37)
            .addBox(-2.0F, -3.2F, -5.7F, 4.0F, 3.0F, 2.0F, new CubeDeformation(0.2F, 0.0F, -0.15F))
            .texOffs(28, 44)
            .addBox(-1.0F, -2.6F, -6.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.1F, -0.1F, 0.0F))
            .texOffs(6, 48)
            .addBox(-3.3F, -2.3F, -5.4F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F, 0.1F, 0.0F))
            .texOffs(10, 48)
            .addBox(2.3F, -2.3F, -5.4F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F, 0.1F, 0.0F))
            .texOffs(0, 28)
            .addBox(-4.0F, -2.6F, -4.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.3F, -0.1F, 0.3F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      head.addOrReplaceChild(
         "detail1",
         CubeListBuilder.create().texOffs(0, 44).addBox(-2.0F, -1.4F, -1.0F, 4.0F, 3.0F, 1.0F, new CubeDeformation(-0.25F, -0.3F, 0.15F)),
         PartPose.offsetAndRotation(0.0F, -7.0F, -4.9F, 0.12F, 0.0F, 0.0F)
      );
      head.addOrReplaceChild(
         "detail2",
         CubeListBuilder.create().texOffs(44, 37).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F, new CubeDeformation(-0.3F, 0.1F, 0.0F)),
         PartPose.offsetAndRotation(-4.25F, -4.2F, -1.0F, 0.25F, 0.0F, 0.0F)
      );
      head.addOrReplaceChild(
         "detail3",
         CubeListBuilder.create().texOffs(48, 37).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F, new CubeDeformation(-0.3F, 0.1F, 0.0F)),
         PartPose.offsetAndRotation(4.25F, -4.2F, -1.0F, 0.25F, 0.0F, 0.0F)
      );
      head.addOrReplaceChild(
         "detail4",
         CubeListBuilder.create().texOffs(34, 44).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F, 0.0F, 0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.0F, -5.8F, 0.0F, 0.0F, 0.5F)
      );
      PartDefinition body = root.addOrReplaceChild(
         "body",
         CubeListBuilder.create()
            .texOffs(52, 37)
            .addBox(-3.3F, -0.44F, -3.2F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(0, 37)
            .addBox(-3.3F, -1.3F, -2.7F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F, 0.0F, 0.4F))
            .texOffs(38, 44)
            .addBox(-3.3F, -0.64F, 2.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(0, 0)
            .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.22F, 0.22F, 0.22F))
            .texOffs(0, 16)
            .addBox(-1.5F, 1.2F, 2.35F, 3.0F, 9.0F, 3.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(20, 44)
            .addBox(-1.0F, 0.2F, 2.85F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(10, 44)
            .addBox(-1.5F, -0.8F, 2.7F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F, 0.0F, 0.1F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition rightarm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition leftarm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition rightleg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      PartDefinition leftleg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 64);
   }

   public static LayerDefinition expedition_helmet_over() {
      MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
      PartDefinition root = mesh.getRoot();
      root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
      PartDefinition head = root.addOrReplaceChild(
         "head",
         CubeListBuilder.create()
            .texOffs(24, 0)
            .addBox(-4.0F, -8.3F, -4.0F, 8.0F, 4.0F, 8.0F, new CubeDeformation(0.75F, 0.3F, 0.75F))
            .texOffs(32, 28)
            .addBox(-3.0F, -10.0F, -3.0F, 6.0F, 1.0F, 6.0F, new CubeDeformation(0.55F, -0.1F, 0.55F))
            .texOffs(0, 48)
            .addBox(-1.0F, -5.6F, 4.6F, 2.0F, 1.0F, 1.0F, new CubeDeformation(0.1F, 0.1F, -0.2F))
            .texOffs(42, 44)
            .addBox(-4.0F, -0.75F, -2.55F, 8.0F, 1.0F, 1.0F, new CubeDeformation(0.45F, -0.3F, -0.1F))
            .texOffs(12, 16)
            .addBox(-4.0F, -6.0F, -4.0F, 8.0F, 2.0F, 8.0F, new CubeDeformation(0.35F, -0.2F, 0.35F))
            .texOffs(14, 37)
            .addBox(-4.0F, -6.6F, -5.35F, 8.0F, 4.0F, 1.0F, new CubeDeformation(0.25F, -0.1F, 0.0F))
            .texOffs(32, 37)
            .addBox(-2.0F, -3.2F, -5.7F, 4.0F, 3.0F, 2.0F, new CubeDeformation(0.2F, 0.0F, -0.15F))
            .texOffs(28, 44)
            .addBox(-1.0F, -2.6F, -6.5F, 2.0F, 2.0F, 1.0F, new CubeDeformation(-0.1F, -0.1F, 0.0F))
            .texOffs(6, 48)
            .addBox(-3.3F, -2.3F, -5.4F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F, 0.1F, 0.0F))
            .texOffs(10, 48)
            .addBox(2.3F, -2.3F, -5.4F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F, 0.1F, 0.0F))
            .texOffs(0, 28)
            .addBox(-4.0F, -2.6F, -4.0F, 8.0F, 1.0F, 8.0F, new CubeDeformation(0.3F, -0.1F, 0.3F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      head.addOrReplaceChild(
         "detail1",
         CubeListBuilder.create().texOffs(0, 44).addBox(-2.0F, -1.4F, -1.0F, 4.0F, 3.0F, 1.0F, new CubeDeformation(-0.25F, -0.3F, 0.15F)),
         PartPose.offsetAndRotation(0.0F, -7.0F, -4.9F, 0.12F, 0.0F, 0.0F)
      );
      head.addOrReplaceChild(
         "detail2",
         CubeListBuilder.create().texOffs(44, 37).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F, new CubeDeformation(-0.3F, 0.1F, 0.0F)),
         PartPose.offsetAndRotation(-4.25F, -4.2F, -1.0F, 0.25F, 0.0F, 0.0F)
      );
      head.addOrReplaceChild(
         "detail3",
         CubeListBuilder.create().texOffs(48, 37).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 4.0F, 1.0F, new CubeDeformation(-0.3F, 0.1F, 0.0F)),
         PartPose.offsetAndRotation(4.25F, -4.2F, -1.0F, 0.25F, 0.0F, 0.0F)
      );
      head.addOrReplaceChild(
         "detail4",
         CubeListBuilder.create().texOffs(34, 44).addBox(-0.5F, 0.0F, -0.5F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F, 0.0F, 0.0F)),
         PartPose.offsetAndRotation(0.0F, -1.0F, -5.8F, 0.0F, 0.0F, 0.5F)
      );
      PartDefinition body = root.addOrReplaceChild(
         "body",
         CubeListBuilder.create()
            .texOffs(52, 37)
            .addBox(-3.3F, -0.88F, -4.3F, 1.0F, 4.0F, 1.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(0, 37)
            .addBox(-3.3F, -2.4F, -3.8F, 1.0F, 1.0F, 6.0F, new CubeDeformation(0.0F, 0.0F, 1.5F))
            .texOffs(38, 44)
            .addBox(-3.3F, -1.08F, 3.6F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(0, 0)
            .addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(1.32F, 1.32F, 1.32F))
            .texOffs(0, 16)
            .addBox(-1.5F, 1.2F, 3.45F, 3.0F, 9.0F, 3.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(20, 44)
            .addBox(-1.0F, 0.2F, 3.95F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F, 0.0F, 0.0F))
            .texOffs(10, 44)
            .addBox(-1.5F, -0.8F, 3.8F, 3.0F, 1.0F, 2.0F, new CubeDeformation(0.0F, 0.0F, 0.1F)),
         PartPose.offset(0.0F, 0.0F, 0.0F)
      );
      PartDefinition rightarm = root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0F, 2.0F, 0.0F));
      PartDefinition leftarm = root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0F, 2.0F, 0.0F));
      PartDefinition rightleg = root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12.0F, 0.0F));
      PartDefinition leftleg = root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12.0F, 0.0F));
      return LayerDefinition.create(mesh, 64, 64);
   }
}
