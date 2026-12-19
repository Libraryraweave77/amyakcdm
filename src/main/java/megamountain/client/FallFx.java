package megamountain.client;

import megamountain.ClientState;
import megamountain.Climbing;
import megamountain.Freefall;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles;

/** How a long fall looks and sounds: the rush of air, the buffeting, the spin after striking the wall, the body spread out. */
public final class FallFx {
   private static LoopSound rush;
   private static float spin;

   private FallFx() {
   }

   /** 0 at the speed where the air starts to matter, 1 near terminal velocity. */
   private static float pace() {
      return Mth.clamp((ClientState.fallSpeed - (float)Freefall.ONSET) / 2.0F, 0.0F, 1.0F);
   }

   static void tick(Minecraft mc, ClientLevel level, LocalPlayer player) {
      spin += ((ClientState.tumble > 0 ? 1.0F : 0.0F) - spin) * 0.2F;
      if (pace() > 0.02F && (rush == null || rush.done()) && Settings.ambienceVolume() > 0.0F) {
         rush = new LoopSound(SoundEvents.ELYTRA_FLYING, SoundSource.PLAYERS, () -> {
            float p = pace();
            return p <= 0.01F ? null : p * p * 0.9F * Settings.ambienceVolume();
         });
         mc.getSoundManager().play(rush);
      }
   }

   static void camera(ComputeCameraAngles event, float t) {
      float p = pace();
      if (p > 0.0F) {
         // the air is never smooth
         event.setPitch(event.getPitch() + Mth.sin(t * 2.3F) * 0.9F * p);
         event.setRoll(event.getRoll() + Mth.sin(t * 1.7F + 0.6F) * 1.4F * p);
      }

      if (spin > 0.01F) {
         event.setRoll(event.getRoll() + Mth.sin(t * 0.33F) * 38.0F * spin);
         event.setPitch(event.getPitch() + Mth.sin(t * 0.47F + 1.0F) * 16.0F * spin);
         event.setYaw(event.getYaw() + Mth.sin(t * 0.29F + 2.0F) * 12.0F * spin);
      }
   }

   /** Seen from outside: belly to the earth, limbs spread; flailing when out of control. */
   public static void pose(HumanoidModel<?> model, LivingEntity entity, float age) {
      if (entity instanceof AbstractClientPlayer p
         && model instanceof PlayerModel
         && !p.onGround()
         && !p.isFallFlying()
         && !p.isInWater()
         && !p.isPassenger()
         && p.getPose() == Pose.STANDING
         && Climbing.hands(p) == 0) {
         float speed = (float)(p.yOld - p.getY());
         float k = Mth.clamp((speed - (float)Freefall.ONSET) / 0.5F, 0.0F, 1.0F);
         if (k > 0.0F) {
            boolean wild = p == Minecraft.getInstance().player && ClientState.tumble > 0;
            float f = wild ? 1.0F : 0.12F;
            float rate = wild ? 0.9F : 1.7F;
            model.rightArm.xRot = Mth.lerp(k, model.rightArm.xRot, -0.5F + Mth.sin(age * rate) * f);
            model.leftArm.xRot = Mth.lerp(k, model.leftArm.xRot, -0.5F + Mth.sin(age * rate + 2.0F) * f);
            model.rightArm.zRot = Mth.lerp(k, model.rightArm.zRot, 1.9F + Mth.sin(age * rate * 0.8F + 1.0F) * f);
            model.leftArm.zRot = Mth.lerp(k, model.leftArm.zRot, -1.9F - Mth.sin(age * rate * 0.8F + 3.0F) * f);
            model.rightLeg.xRot = Mth.lerp(k, model.rightLeg.xRot, 0.3F + Mth.sin(age * rate + 4.0F) * f);
            model.leftLeg.xRot = Mth.lerp(k, model.leftLeg.xRot, 0.3F + Mth.sin(age * rate + 5.0F) * f);
            model.rightLeg.zRot = Mth.lerp(k, model.rightLeg.zRot, 0.4F);
            model.leftLeg.zRot = Mth.lerp(k, model.leftLeg.zRot, -0.4F);
         }
      }
   }
}
