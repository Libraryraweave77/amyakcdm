package megamountain.client;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import megamountain.Anchor;
import megamountain.Climbing;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The whole climber as seen from outside. Hands are already pinned to their holds; this adds the rest: each foot finds
 * a place on the rock and stays on it in the world while the body moves past, the reach of a hand is animated for
 * other players too, and the trunk leans onto the limb that is holding while the other one moves. Every climber is
 * posed from their synced grips and the terrain, so all clients see the same climb without more network traffic.
 */
public final class ClimbBody {
   private static final Map<Integer, ClimbBody.State> STATES = new HashMap<>();
   private static final int HOLDS = 8;
   private static int now;
   private static float frame;
   private static float frameO;

   private ClimbBody() {
   }

   static ClimbBody.State state(Player p) {
      return STATES.get(p.getId());
   }

   private static boolean onWall(Player p) {
      return Climbing.wall(p) != null && !p.onGround();
   }

   /** Whether a foot can stand on a point from where the hips are: below them, and within a leg's length. */
   private static boolean reaches(Vec3 hip, Vec3 at) {
      double down = hip.y - at.y;
      return down >= 0.2 && down <= 0.95 && Math.hypot(at.x - hip.x, at.z - hip.z) <= 0.7;
   }

   /**
    * Feet follow hands. A foot that has to move goes to the highest hold a hand has left that it can reach; only when
    * there is none does it look for a place on the bare wall.
    */
   private static void step(ClientLevel level, Player p, Direction dir, ClimbBody.State s) {
      TeamAnim.Feet f = s.feet;
      Vec3 face = new Vec3((double)dir.getStepX(), 0.0, (double)dir.getStepZ());
      f.age++;
      f.out = face.scale(-0.14);
      Vec3 right = new Vec3(-face.z, 0.0, face.x);

      for (int leg = 0; leg < 2; leg++) {
         double side = leg == 1 ? 0.12 : -0.12;
         Vec3 hip = new Vec3(p.getX() + right.x * side, p.getY() + 0.72, p.getZ() + right.z * side);
         Vec3 foot = f.at[leg];
         Vec3 other = f.at[1 - leg];
         boolean free = f.age - f.moved[1 - leg] >= 3 || other == null;
         if ((foot == null || !reaches(hip, foot)) && free && f.age - f.moved[leg] >= 3) {
            Vec3 next = null;

            for (int i = 0; i < HOLDS; i++) {
               Vec3 h = s.holds[i];
               if (h != null && reaches(hip, h) && (other == null || other.distanceToSqr(h) > 0.01) && (next == null || h.y > next.y)) {
                  boolean held = false;

                  for (int arm = 0; arm < 2; arm++) {
                     held |= s.grip[arm] != null && s.grip[arm].point().distanceToSqr(h) < 0.04;
                  }

                  if (!held) {
                     next = h;
                  }
               }
            }

            if (next == null) {
               next = TeamAnim.hold(level, p, hip, face, hip.y - (leg == 0 ? 0.64 : 0.56));
            }

            if (next == null) {
               next = TeamAnim.hold(level, p, hip, face, hip.y - 0.82);
            }

            if (next != null || foot != null) {
               f.from[leg] = foot;
               f.at[leg] = next;
               f.moved[leg] = f.age;
            }
         }
      }
   }

   static void tick(Minecraft mc, ClientLevel level) {
      now++;

      for (AbstractClientPlayer p : level.players()) {
         Direction dir = Climbing.wall(p);
         if (dir != null && !p.onGround()) {
            ClimbBody.State s = STATES.computeIfAbsent(p.getId(), k -> new ClimbBody.State());
            s.seen = now;
            Anchor[] g = Climbing.grips(p);
            float want = 0.0F;

            for (int arm = 0; arm < 2; arm++) {
               Anchor a = g == null ? null : g[arm];
               if (!Objects.equals(a, s.grip[arm])) {
                  // a hand has let go or caught: it travels from where it was
                  if (s.grip[arm] != null) {
                     // what a hand has just left is where a foot will go: a little out from the rock, under the sole
                     Direction out = s.grip[arm].face();
                     s.holds[s.nextHold++ % HOLDS] = s.grip[arm].point().add((double)out.getStepX() * 0.06, 0.0, (double)out.getStepZ() * 0.06);
                  }

                  s.handFrom[arm] = s.grip[arm] != null ? s.grip[arm].point() : Climbing.rest(p, arm);
                  s.handAt[arm] = p.tickCount;
                  s.grip[arm] = a;
               }

               boolean moving = a == null || p.tickCount - s.handAt[arm] < 5;
               // arm 0 is the left: while it moves, the weight goes onto the right
               want += moving ? (arm == 0 ? 1.0F : -1.0F) : 0.0F;
            }

            step(level, p, dir, s);
            // and off a foot that is stepping
            for (int leg = 0; leg < 2; leg++) {
               if (s.feet.age - s.feet.moved[leg] < 3) {
                  want += leg == 0 ? 0.4F : -0.4F;
               }
            }

            s.leanO = s.lean;
            s.lean += (want - s.lean) * 0.3F;
         }
      }

      STATES.values().removeIf(s -> s.seen != now);
      LocalPlayer local = mc.player;
      boolean far = local != null && onWall(local) && Settings.climbCamera() && mc.options.getCameraType() != CameraType.FIRST_PERSON;
      frameO = frame;
      frame += ((far ? 1.0F : 0.0F) - frame) * 0.12F;
   }

   /** Third-person camera distance: backs off while climbing until hands, feet and the next holds are all in view. */
   static float cameraDistance(float distance, float partial) {
      float k = Mth.lerp(partial, frameO, frame);
      return k < 0.005F ? distance : Mth.lerp(k * k * (3.0F - 2.0F * k), distance, Math.max(distance, Settings.climbDistance()));
   }

   public static void pose(HumanoidModel<?> model, LivingEntity entity) {
      if (entity instanceof AbstractClientPlayer p && model instanceof PlayerModel) {
         model.body.zRot = 0.0F;
         ClimbBody.State s = STATES.get(p.getId());
         if (s != null && onWall(p)) {
            float partial = ClimbAnim.partial();
            float time = (float)p.tickCount + partial;

            for (int arm = 0; arm < 2; arm++) {
               ModelPart part = arm == 1 ? model.rightArm : model.leftArm;
               Vec3 hand = ClimbAnim.hand(p, arm, partial);
               if (hand == null && s.handFrom[arm] != null && (float)(p.tickCount - s.handAt[arm]) + partial < 4.0F) {
                  // letting go: the hand comes off the rock before it drops
                  hand = s.handFrom[arm].lerp(Climbing.rest(p, arm), (double)(((float)(p.tickCount - s.handAt[arm]) + partial) / 4.0F));
               }

               if (hand != null) {
                  TeamAnim.aim(part, p, hand, partial, 1.0F, 0.625F, 0.8F, 1.35F);
               } else {
                  // a free hand hangs loose and shakes out
                  part.xRot = -0.25F + Mth.sin(time * 0.5F) * 0.08F;
                  part.yRot = 0.0F;
                  part.zRot = arm == 1 ? 0.22F : -0.22F;
               }
            }

            for (int leg = 0; leg < 2; leg++) {
               ModelPart part = leg == 1 ? model.rightLeg : model.leftLeg;
               Vec3 at = TeamAnim.foot(s.feet, leg, partial);
               if (at != null) {
                  // a leg is one straight piece: shortening it reads as a bent knee and keeps the foot on its hold
                  TeamAnim.aim(part, p, at, partial, 1.0F, 0.75F, 0.5F, 1.3F);
                  part.yRot = Mth.clamp(Mth.wrapDegrees(part.yRot * (180.0F / (float)Math.PI)), -50.0F, 50.0F) * (float) (Math.PI / 180.0);
               } else {
                  // nothing to stand on: the legs hang and swing a little
                  part.xRot = 0.12F + Mth.sin(time * 0.22F + (float)leg * (float) Math.PI) * 0.1F;
                  part.yRot = 0.0F;
                  part.zRot = 0.0F;
               }
            }

            float lean = Mth.lerp(partial, s.leanO, s.lean);
            model.body.zRot = lean * 0.09F;
            model.body.yRot += lean * 0.12F;
            model.hat.copyFrom(model.head);
         }
      }
   }

   static final class State {
      final TeamAnim.Feet feet = new TeamAnim.Feet();
      final Anchor[] grip = new Anchor[2];
      final Vec3[] handFrom = new Vec3[2];
      final int[] handAt = new int[]{-100, -100};
      /** Where hands have been, newest last written: the places feet prefer. */
      final Vec3[] holds = new Vec3[HOLDS];
      int nextHold;
      float lean;
      float leanO;
      int seen;
   }
}
