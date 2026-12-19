package megamountain;

import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A long fall through the air. A body does not keep accelerating: spread out and stable it settles near 54 m/s, and
 * leaning into the air it can track a little across the face, towards snow or away from a ledge. Striking the wall on
 * the way down ends that: for a moment the faller tumbles, falls faster and cannot steer.
 */
public final class Freefall {
   /** Fall speed, in blocks a tick, at which the air starts to matter. */
   public static final double ONSET = 0.55;
   private static final double STABLE = 0.0034;
   private static final double TUMBLING = 0.0022;

   private Freefall() {
   }

   private static boolean falling(Player p) {
      return ClientState.on
         && !p.onGround()
         && !p.isInWater()
         && !p.isInLava()
         && !p.getAbilities().flying
         && !p.isFallFlying()
         && !p.isPassenger()
         && !p.isSpectator()
         && !p.onClimbable()
         && !ClientState.hung
         && !ClientState.sliding
         && Climbing.hands(p) == 0
         && !MountainEvents.onRope(p)
         && !p.hasEffect(MobEffects.SLOW_FALLING)
         && !p.hasEffect(MobEffects.LEVITATION);
   }

   /** The local player's fall, once a tick, after everything else has had its say about the velocity. */
   public static void local(Player p) {
      Vec3 v = p.getDeltaMovement();
      if (!falling(p) || v.y > -ONSET) {
         if (p.onGround() || v.y > -0.1) {
            ClientState.fallTicks = 0;
            ClientState.tumble = 0;
         }

         ClientState.fallSpeed *= 0.6F;
      } else {
         double speed = -v.y;
         ClientState.fallTicks++;
         ClientState.fallSpeed = (float)speed;
         if (ClientState.tumble > 0) {
            ClientState.tumble--;
         }

         if (p.horizontalCollision && speed > 1.0 && ClientState.tumble < 15) {
            // felt at once; the server confirms with what it cost
            ClientState.tumble = 30;
         }

         boolean tumbling = ClientState.tumble > 0;
         double vy = v.y + (tumbling ? TUMBLING : STABLE) * speed * speed;
         double vx = v.x;
         double vz = v.z;
         if (tumbling) {
            vx += (p.getRandom().nextDouble() - 0.5) * 0.03;
            vz += (p.getRandom().nextDouble() - 0.5) * 0.03;
         } else {
            float forward = p.zza;
            float strafe = p.xxa;
            float len = Mth.sqrt(forward * forward + strafe * strafe);
            if (len > 0.01F) {
               // the faster the air goes by, the more there is to lean on
               double push = 0.03 * Mth.clamp((speed - ONSET) / 0.9, 0.0, 1.0) / (double)Math.max(1.0F, len);
               float sin = Mth.sin(p.getYRot() * (float) (Math.PI / 180.0));
               float cos = Mth.cos(p.getYRot() * (float) (Math.PI / 180.0));
               vx += ((double)strafe * (double)cos - (double)forward * (double)sin) * push;
               vz += ((double)forward * (double)cos + (double)strafe * (double)sin) * push;
            }
         }

         p.setDeltaMovement(vx, vy, vz);
      }
   }
}
