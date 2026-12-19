package megamountain.client;

import com.mojang.blaze3d.vertex.PoseStack;
import megamountain.ClientState;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

public final class PackLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
   static final ModelLayerLocation LAYER = new ModelLayerLocation(ClientSetup.id("hiking_backpack"), "main");
   private static final ResourceLocation TEXTURE = ClientSetup.id("textures/models/hiking_backpack.png");
   private final ModelPart pack;

   PackLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent, ModelPart root) {
      super(parent);
      this.pack = root.getChild("pack");
   }

   static LayerDefinition definition() {
      MeshDefinition mesh = new MeshDefinition();
      mesh.getRoot()
         .addOrReplaceChild(
            "pack",
            CubeListBuilder.create()
               .texOffs(0, 0)
               .addBox(-3.5F, 1.5F, 2.0F, 7.0F, 10.0F, 4.0F)
               .texOffs(0, 14)
               .addBox(-4.0F, -1.5F, 2.5F, 8.0F, 3.0F, 3.0F)
               .texOffs(22, 0)
               .addBox(-2.5F, 6.0F, 6.0F, 5.0F, 5.0F, 1.0F)
               .texOffs(22, 6)
               .addBox(-4.5F, 6.5F, 3.0F, 1.0F, 4.0F, 2.0F)
               .texOffs(28, 6)
               .addBox(3.5F, 6.5F, 3.0F, 1.0F, 4.0F, 2.0F)
               .texOffs(34, 0)
               .addBox(-3.4F, -0.3F, -3.0F, 1.0F, 9.0F, 1.0F)
               .texOffs(38, 0)
               .addBox(2.4F, -0.3F, -3.0F, 1.0F, 9.0F, 1.0F)
               .texOffs(22, 12)
               .addBox(-3.4F, -1.0F, -3.0F, 1.0F, 1.0F, 6.0F)
               .texOffs(36, 12)
               .addBox(2.4F, -1.0F, -3.0F, 1.0F, 1.0F, 6.0F),
            PartPose.ZERO
         );
      return LayerDefinition.create(mesh, 64, 32);
   }

   public void render(
      PoseStack pose,
      MultiBufferSource buffers,
      int light,
      AbstractClientPlayer player,
      float limbSwing,
      float limbSwingAmount,
      float partial,
      float age,
      float headYaw,
      float headPitch
   ) {
      if (ClientState.packs.contains(player.getId()) && !player.isInvisible()) {
         pose.pushPose();
         this.getParentModel().body.translateAndRotate(pose);
         this.pack.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY);
         pose.popPose();
      }
   }
}
