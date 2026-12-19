package megamountain.mixin;

import megamountain.client.TeamAnim;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({HumanoidModel.class})
public abstract class HumanoidModelMixin {
   @Inject(
      method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"},
      at = {@At("TAIL")}
   )
   private void megamountain$teamPose(
      LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci
   ) {
      TeamAnim.pose((HumanoidModel<?>)(Object)this, entity);
      megamountain.client.ClimbBody.pose((HumanoidModel<?>)(Object)this, entity);
      megamountain.client.FallFx.pose((HumanoidModel<?>)(Object)this, entity, ageInTicks);
   }
}
