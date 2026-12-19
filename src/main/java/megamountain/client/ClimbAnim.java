package megamountain.client;

import megamountain.Anchor;
import megamountain.ClientState;
import megamountain.Climbing;
import megamountain.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class ClimbAnim {
   static final float ARM = 0.625F;
   static final double AXE_DROP = 0.36;
   static final double AXE_OUT = 0.32;
   static final float AXE_SCALE = 0.72F;
   private static final float DEG = (float) (Math.PI / 180.0);

   private ClimbAnim() {
   }

   static float partial() {
      return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
   }

   public static boolean climbing(Player p) {
      return Climbing.hands(p) > 0;
   }

   private static float smooth(float v) {
      v = Mth.clamp(v, 0.0F, 1.0F);
      return v * v * (3.0F - 2.0F * v);
   }

   static Vec3 hand(Player p, int arm, float partial) {
      Anchor[] g = Climbing.grips(p);
      if (g != null && g[arm] != null) {
         Direction face = g[arm].face();
         boolean axe = p.getItemInHand(Climbing.hand(p, arm)).is(ModItems.ICE_AXE.get());
         double off = axe ? 0.32 : 0.08;
         Vec3 at = g[arm].point().add((double)face.getStepX() * off, axe ? -0.36 : 0.0, (double)face.getStepZ() * off);
         boolean local = p instanceof LocalPlayer;
         ClimbBody.State other = local ? null : ClimbBody.state(p);
         if (local || other != null) {
            float t = (float)p.tickCount + partial;
            float k = (t - (float)(local ? ClientState.handAt[arm] : other.handAt[arm])) / 5.0F;
            Vec3 from = local ? ClientState.handFrom[arm] : other.handFrom[arm];
            if (k < 1.0F && k >= 0.0F && from != null) {
               float out = Mth.sin(k * (float) Math.PI) * 0.28F;
               at = from.lerp(at, (double)smooth(k)).add((double)((float)face.getStepX() * out), 0.0, (double)((float)face.getStepZ() * out));
            }

            if (local && ClientState.stamina < 25.0F) {
               double a = 0.014 * (1.0 - (double)(ClientState.stamina / 25.0F));
               at = at.add(
                  Math.sin((double)t * 2.3 + (double)arm) * a, Math.sin((double)t * 3.1 + (double)arm * 2.0) * a, Math.cos((double)t * 2.7 + (double)arm) * a
               );
            }
         }

         return at;
      } else {
         return null;
      }
   }

   static Vector3f fromShoulder(Player p, int arm, Vec3 point, float partial) {
      float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
      Matrix4f model = new Matrix4f().rotateY((180.0F - yaw) * (float) (Math.PI / 180.0)).scale(-0.9375F, -0.9375F, 0.9375F).translate(0.0F, -1.501F, 0.0F);
      Vector3f v = new Vector3f(
         (float)(point.x - Mth.lerp((double)partial, p.xo, p.getX())),
         (float)(point.y - Mth.lerp((double)partial, p.yo, p.getY())),
         (float)(point.z - Mth.lerp((double)partial, p.zo, p.getZ()))
      );
      model.invert().transformPosition(v);
      return v.sub(arm == 1 ? -0.3125F : 0.3125F, 0.125F, 0.0F);
   }

   static float pitch(Vector3f v) {
      return -((float)Math.acos((double)Mth.clamp(v.y / Math.max(1.0E-4F, v.length()), -1.0F, 1.0F)));
   }

   static float yaw(Vector3f v) {
      return v.x * v.x + v.z * v.z < 1.0E-6F ? 0.0F : (float)Math.atan2((double)(-v.x), (double)(-v.z));
   }

   private static void arm(ModelPart part, Player p, int arm) {
      Vec3 hand = hand(p, arm, partial());
      if (hand != null) {
         Vector3f v = fromShoulder(p, arm, hand, partial());
         part.xRot = pitch(v);
         part.yRot = yaw(v);
         part.zRot = 0.0F;
         part.yScale = Mth.clamp(v.length() / 0.625F, 1.0F, 1.35F);
      }
   }

   public static void poseArms(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
      if (entity instanceof Player p) {
         boolean right = arm == HumanoidArm.RIGHT;
         arm(right ? model.rightArm : model.leftArm, p, right ? 1 : 0);
         ArmPose other = right ? model.leftArmPose : model.rightArmPose;
         if (other == ArmPose.EMPTY) {
            arm(right ? model.leftArm : model.rightArm, p, right ? 0 : 1);
         }
      }
   }

   public static void body(AbstractClientPlayer p) {
      Direction dir = Climbing.wall(p);
      if (dir != null && !p.onGround()) {
         p.yBodyRot = Mth.rotLerp(0.35F, p.yBodyRot, dir.toYRot());
         boolean moving = p instanceof LocalPlayer ? ClientState.climbMode != 1 && ClientState.climbMode != 0 : Math.abs(p.getY() - p.yo) > 0.01;
         if (moving) {
            p.walkAnimation.update(1.0F, 0.5F);
         }
      }
   }

   public static float sway(LocalPlayer player, float partialTick) {
      int mode = ClientState.climbMode;
      return mode != 2 && mode != 5 ? 0.0F : Mth.sin(((float)player.tickCount + partialTick) * 0.45F) * 0.5F;
   }
}
