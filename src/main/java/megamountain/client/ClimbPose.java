package megamountain.client;

import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

public final class ClimbPose {
   public static final EnumProxy<ArmPose> CLIMB = new EnumProxy<>(
      ArmPose.class, false, (IArmPoseTransformer)(model, entity, arm) -> ClimbAnim.poseArms(model, entity, arm)
   );

   private ClimbPose() {
   }
}
