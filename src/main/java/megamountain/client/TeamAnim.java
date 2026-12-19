package megamountain.client;

import java.util.HashMap;
import java.util.Map;
import megamountain.Hand;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class TeamAnim {
   private static final float ARM = 0.625F;
   private static final float LEG = 0.75F;
   private static final int STEP_TICKS = 3;
   private static final Map<Integer, TeamAnim.Feet> FEET = new HashMap<>();

   private TeamAnim() {
   }

   private static float smooth(float v) {
      v = Mth.clamp(v, 0.0F, 1.0F);
      return v * v * (3.0F - 2.0F * v);
   }

   static int mainArm(Player p) {
      return p.getMainArm() == HumanoidArm.LEFT ? 0 : 1;
   }

   static Vec3 shoulders(Player p, float partial) {
      return p.getPosition(partial).add(0.0, p.getPose() == Pose.CROUCHING ? 1.15 : 1.4, 0.0);
   }

   static Vec3 clasp(Player helper, Player climber, float partial) {
      return shoulders(helper, partial).lerp(shoulders(climber, partial), 0.5);
   }

   static Player taker(Player helper) {
      Player best = null;
      double bestDist = Double.MAX_VALUE;

      for (Player other : helper.level().players()) {
         double d = other.distanceToSqr(helper);
         if (d < bestDist && Hand.reach(helper, other)) {
            best = other;
            bestDist = d;
         }
      }

      return best;
   }

   static Vec3 offered(Player helper, float partial) {
      Player taker = taker(helper);
      Vec3 from = shoulders(helper, partial);
      if (taker != null) {
         Vec3 to = shoulders(taker, partial).add(0.0, 0.5, 0.0).subtract(from);
         double len = to.length();
         return len < 1.0E-4 ? from : from.add(to.scale(Math.min(len, 0.78) / len));
      } else {
         float yaw = Mth.rotLerp(partial, helper.yBodyRotO, helper.yBodyRot) * (float) (Math.PI / 180.0);
         return from.add((double)(-Mth.sin(yaw)) * 0.55, -0.5, (double)Mth.cos(yaw) * 0.55);
      }
   }

   static float pointing(long age) {
      return age >= 0L && age < 1400L ? smooth(Math.min((float)age / 160.0F, (float)(1400L - age) / 260.0F)) : 0.0F;
   }

   static void tick(ClientLevel level) {
      FEET.keySet().removeIf(id -> Hand.pulledBy(id) == null);

      for (Hand.Link l : Hand.links.values()) {
         if (l.state == 2) {
            Entity dx = level.getEntity(l.other);
            if (dx instanceof AbstractClientPlayer) {
               AbstractClientPlayer climber = (AbstractClientPlayer)dx;
               if (level.getEntity(l.helper) instanceof Player helper) {
                  double dxx = helper.getX() - climber.getX();
                  double dz = helper.getZ() - climber.getZ();
                  double flat = Math.hypot(dxx, dz);
                  Vec3 face = flat < 0.05 ? Vec3.directionFromRotation(0.0F, climber.yBodyRot) : new Vec3(dxx / flat, 0.0, dz / flat);
                  climber.yBodyRot = Mth.rotLerp(0.4F, climber.yBodyRot, (float)(Mth.atan2(-face.x, face.z) * 180.0 / (float) Math.PI));
                  step(level, climber, face, FEET.computeIfAbsent(l.other, k -> new TeamAnim.Feet()));
               }
            }
         }
      }
   }

   private static Vec3 hold(ClientLevel level, Player p, Vec3 hip, Vec3 face, double y) {
      Vec3 a = new Vec3(hip.x - face.x * 0.25, y, hip.z - face.z * 0.25);
      Vec3 b = new Vec3(hip.x + face.x * 0.85, y, hip.z + face.z * 0.85);
      BlockHitResult hit = level.clip(new ClipContext(a, b, Block.COLLIDER, Fluid.NONE, p));
      return hit.getType() == Type.BLOCK && !hit.isInside() && hit.getDirection().getAxis() != Axis.Y ? hit.getLocation().subtract(face.scale(0.03)) : null;
   }

   static void step(ClientLevel level, Player p, Vec3 face, TeamAnim.Feet f) {
      f.age++;
      f.out = face.scale(-0.14);
      Vec3 right = new Vec3(-face.z, 0.0, face.x);

      for (int leg = 0; leg < 2; leg++) {
         double side = leg == 1 ? 0.12 : -0.12;
         Vec3 hip = new Vec3(p.getX() + right.x * side, p.getY() + 0.72, p.getZ() + right.z * side);
         Vec3 foot = f.at[leg];
         boolean spent = foot == null || hip.y - foot.y > 0.7 + f.drop || foot.y > hip.y - 0.15 || Math.hypot(foot.x - hip.x, foot.z - hip.z) > 0.72;
         boolean free = f.age - f.moved[1 - leg] >= 3 || f.at[1 - leg] == null;
         if (spent && free && f.age - f.moved[leg] >= 3) {
            Vec3 next = hold(level, p, hip, face, hip.y - (leg == 0 ? 0.44 : 0.36) - f.drop);
            if (next == null) {
               next = hold(level, p, hip, face, hip.y - 0.62 - f.drop * 0.5);
            }

            if (next != null || foot != null) {
               f.from[leg] = foot;
               f.at[leg] = next;
               f.moved[leg] = f.age;
            }
         }
      }
   }

   static Vec3 foot(TeamAnim.Feet f, int leg, float partial) {
      Vec3 at = f.at[leg];
      Vec3 from = f.from[leg];
      float k = ((float)f.age + partial - (float)f.moved[leg]) / 3.0F;
      return at != null && from != null && !(k >= 1.0F)
         ? from.lerp(at, (double)smooth(k)).add(f.out.scale((double)Mth.sin(Math.max(0.0F, k) * (float) Math.PI)))
         : at;
   }

   private static Vector3f local(Player p, Vec3 point, float partial) {
      float yaw = Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot);
      Matrix4f model = new Matrix4f().rotateY((180.0F - yaw) * (float) (Math.PI / 180.0)).scale(-0.9375F, -0.9375F, 0.9375F).translate(0.0F, -1.501F, 0.0F);
      Vec3 at = p.getPosition(partial);
      Vector3f v = new Vector3f((float)(point.x - at.x), (float)(point.y - at.y), (float)(point.z - at.z));
      model.invert().transformPosition(v);
      return v;
   }

   static void aim(ModelPart part, Player p, Vec3 point, float partial, float blend, float limb, float shortest, float longest) {
      Vector3f v = local(p, point, partial).sub(part.x / 16.0F, part.y / 16.0F, part.z / 16.0F);
      part.xRot = Mth.lerp(blend, part.xRot, ClimbAnim.pitch(v));
      part.yRot = Mth.lerp(blend, part.yRot, ClimbAnim.yaw(v));
      part.zRot = Mth.lerp(blend, part.zRot, 0.0F);
      part.yScale = Mth.lerp(blend, 1.0F, Mth.clamp(v.length() / limb, shortest, longest));
   }

   private static void lean(HumanoidModel<?> model, float k) {
      if (!model.crouching && k > 0.0F) {
         model.body.xRot = Mth.lerp(k, model.body.xRot, 0.5F);
         model.body.y = Mth.lerp(k, model.body.y, 3.2F);
         model.head.y = Mth.lerp(k, model.head.y, 4.2F);
         model.hat.copyFrom(model.head);
         model.leftArm.y = Mth.lerp(k, model.leftArm.y, 5.2F);
         model.rightArm.y = Mth.lerp(k, model.rightArm.y, 5.2F);

         for (ModelPart leg : new ModelPart[]{model.leftLeg, model.rightLeg}) {
            leg.y = Mth.lerp(k, leg.y, 12.2F);
            leg.z = Mth.lerp(k, leg.z, 4.0F);
         }
      }
   }

   private static ModelPart arm(HumanoidModel<?> model, int arm) {
      return arm == 1 ? model.rightArm : model.leftArm;
   }

   public static void pose(HumanoidModel<?> model, LivingEntity entity) {
      if (entity instanceof AbstractClientPlayer p && model instanceof PlayerModel && (!Hand.links.isEmpty() || !Hand.marks.isEmpty())) {
         float partial = ClimbAnim.partial();
         float time = (float)p.tickCount + partial;
         int main = mainArm(p);
         ClientLevel level = Minecraft.getInstance().level;
         Hand.Link own = Hand.links.get(p.getId());
         Hand.Link by = Hand.pulledBy(p.getId());
         if (level == null) {
            return;
         }

         if (by != null && level.getEntity(by.helper) instanceof Player helper) {
            aim(arm(model, main), p, clasp(helper, p, partial), partial, 1.0F, 0.625F, 1.0F, 1.35F);
            ModelPart off = arm(model, 1 - main);
            off.xRot = -2.2F + Mth.sin(time * 0.55F) * 0.4F;
            off.yRot = 0.0F;
            off.zRot = main == 1 ? 0.18F : -0.18F;
            TeamAnim.Feet f = FEET.get(p.getId());

            for (int leg = 0; leg < 2; leg++) {
               ModelPart part = leg == 1 ? model.rightLeg : model.leftLeg;
               Vec3 at = f == null ? null : foot(f, leg, partial);
               if (at != null) {
                  aim(part, p, at, partial, 1.0F, 0.75F, 0.5F, 1.12F);
                  part.yRot = Mth.clamp(Mth.wrapDegrees(part.yRot * (180.0F / (float)Math.PI)), -50.0F, 50.0F) * (float) (Math.PI / 180.0);
               } else {
                  part.xRot = 0.2F + Mth.sin(time * 0.6F + (float)leg * (float) Math.PI) * 0.3F;
                  part.yRot = 0.0F;
                  part.zRot = 0.0F;
               }
            }
         } else if (own != null && own.state == 2 && level.getEntity(own.other) instanceof Player climber) {
            lean(model, 1.0F);
            Vec3 grip = clasp(p, climber, partial);
            float heave = Mth.sin(time * 0.7F) * 0.5F + 0.5F;

            for (int a = 0; a < 2; a++) {
               ModelPart part = arm(model, a);
               aim(part, p, grip, partial, 1.0F, 0.625F, 0.8F, 1.35F);
               part.yScale *= 1.0F - 0.12F * (a == main ? heave : 1.0F - heave);
            }
         } else if (own != null && own.state == 1) {
            float in = smooth((float)(System.currentTimeMillis() - own.since) / 250.0F);
            lean(model, in);
            aim(arm(model, main), p, offered(p, partial), partial, in, 0.625F, 1.0F, 1.25F);
            ModelPart off = arm(model, 1 - main);
            off.xRot = Mth.lerp(in, off.xRot, -0.55F);
            off.zRot = Mth.lerp(in, off.zRot, main == 1 ? -0.25F : 0.25F);
         } else {
            Hand.Mark mark = Hand.marks.get(p.getId());
            if (mark != null) {
               float k = pointing(System.currentTimeMillis() - mark.born);
               if (k > 0.0F) {
                  Vec3 from = shoulders(p, partial);
                  Vec3 to = mark.at.subtract(from);
                  double len = to.length();
                  if (len > 1.0E-4) {
                     aim(arm(model, main), p, from.add(to.scale(0.7 / len)), partial, k, 0.625F, 1.0F, 1.12F);
                  }
               }
            }
         }
      }
   }

   static final class Feet {
      final Vec3[] at = new Vec3[2];
      final Vec3[] from = new Vec3[2];
      final int[] moved = new int[]{-100, -100};
      Vec3 out = Vec3.ZERO;
      int age;
      /** Extra depth below the hips at which footholds are looked for; a climber stands lower on the feet than someone being hauled. */
      double drop;
   }
}
