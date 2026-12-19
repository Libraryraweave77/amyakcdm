package megamountain;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class Climbing {
   public static final int NONE = 0;
   public static final int HANG = 1;
   public static final int UP = 2;
   public static final int DOWN = 3;
   public static final int TRAVERSE = 4;
   public static final int MANTLE = 5;
   public static final int LEFT = 0;
   public static final int RIGHT = 1;
   private static final Map<Anchor, Long> BROKEN = new ConcurrentHashMap<>();
   public static final double REACH = 1.5;
   public static final double AIM = 3.5;
   public static final int SWING = 5;
   private static final double LOCK_OFF = 0.2;
   private static final double STAND_OFF = 0.7;

   static void breakHold(Level level, Anchor a) {
      BROKEN.values().removeIf(t -> t < level.getGameTime());
      BROKEN.put(a, level.getGameTime() + 6000L);
   }

   public static boolean broken(Level level, Anchor a) {
      if (level.isClientSide) {
         Long until = ClientState.broken.get(a);
         return until != null && until > System.currentTimeMillis();
      } else {
         Long until = BROKEN.get(a);
         return until != null && until > level.getGameTime();
      }
   }

   private Climbing() {
   }

   public static Vec3 shoulder(Player p) {
      return new Vec3(p.getX(), p.getY() + 1.4, p.getZ());
   }

   public static InteractionHand hand(Player p, int arm) {
      return p.getMainArm() == HumanoidArm.LEFT == (arm == 0) ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
   }

   public static int arm(Player p, InteractionHand hand) {
      return p.getMainArm() == HumanoidArm.LEFT == (hand == InteractionHand.MAIN_HAND) ? 0 : 1;
   }

   private static boolean axe(ItemStack stack) {
      return stack.is(ModItems.ICE_AXE.get());
   }

   public static boolean usable(Player p, int arm, int kind) {
      ItemStack held = p.getItemInHand(hand(p, arm));
      return axe(held) ? kind != 0 : kind == 1 && held.isEmpty();
   }

   public static boolean canStart(Player p) {
      return MountainEvents.holdsAxe(p) || p.getMainHandItem().isEmpty() || p.getOffhandItem().isEmpty();
   }

   public static boolean usable(Player p, int kind) {
      return usable(p, 0, kind) || usable(p, 1, kind);
   }

   public static Anchor[] grips(Player p) {
      if (!p.level().isClientSide) {
         return MountainEvents.grips(p);
      } else {
         return p.isLocalPlayer() ? ClientState.grip : ClientState.remote.get(p.getId());
      }
   }

   public static int hands(Player p) {
      Anchor[] g = grips(p);
      return g == null ? 0 : (g[0] != null ? 1 : 0) + (g[1] != null ? 1 : 0);
   }

   public static Direction wall(Player p) {
      Anchor[] g = grips(p);
      if (g == null) {
         return null;
      } else {
         Anchor lead = p.isLocalPlayer() && g[ClientState.lead] != null ? g[ClientState.lead] : (g[0] != null ? g[0] : g[1]);
         return lead == null ? null : lead.face().getOpposite();
      }
   }

   public static Vec3 rest(Player p, int arm) {
      float yaw = p.yBodyRot * (float) (Math.PI / 180.0);
      double side = arm == 0 ? 0.32 : -0.32;
      return new Vec3(
         p.getX() + (double)Mth.cos(yaw) * side - (double)Mth.sin(yaw) * 0.25,
         p.getY() + 0.95,
         p.getZ() + (double)Mth.sin(yaw) * side + (double)Mth.cos(yaw) * 0.25
      );
   }

   private static void release(int arm) {
      if (ClientState.grip[arm] != null) {
         ClientState.grip[arm] = null;
         ClientState.gripDirty |= 1 << arm;
      }
   }

   public static void releaseAll() {
      release(0);
      release(1);
   }

   private static void latch(Player p, int arm, Anchor a, boolean pick) {
      Anchor old = ClientState.grip[arm];
      ClientState.handFrom[arm] = old != null ? old.point() : rest(p, arm);
      ClientState.handAt[arm] = p.tickCount;
      ClientState.grip[arm] = a;
      ClientState.lead = arm;
      ClientState.gripDirty |= 1 << arm;
      strike(p.level(), a, pick);
   }

   public static void strike(Level level, Anchor a, boolean pick) {
      Vec3 at = a.point();
      BlockState state = level.getBlockState(a.pos());

      for (int i = 0; i < (pick ? 9 : 3); i++) {
         level.addParticle(
            new BlockParticleOption(ParticleTypes.BLOCK, state),
            at.x + (level.random.nextDouble() - 0.5) * 0.2,
            at.y + (level.random.nextDouble() - 0.5) * 0.2,
            at.z + (level.random.nextDouble() - 0.5) * 0.2,
            (double)a.face().getStepX() * 0.08,
            0.05,
            (double)a.face().getStepZ() * 0.08
         );
      }

      if (pick) {
         level.playLocalSound(at.x, at.y, at.z, ModSounds.AXE_STRIKE.get(), SoundSource.PLAYERS, 0.8F, 0.9F + level.random.nextFloat() * 0.2F, false);
      } else {
         level.playLocalSound(at.x, at.y, at.z, SoundEvents.STONE_HIT, SoundSource.PLAYERS, 0.5F, 0.7F + level.random.nextFloat() * 0.2F, false);
      }
   }

   public static boolean click(Player p, int arm, boolean fresh) {
      Anchor[] g = ClientState.grip;
      boolean climbing = g[0] != null || g[1] != null;
      ItemStack mine = p.getItemInHand(hand(p, arm));
      ItemStack other = p.getItemInHand(hand(p, 1 - arm));
      boolean tool = !mine.isEmpty() && !axe(mine);
      if (arm != 1 || !tool && (other.isEmpty() || axe(other))) {
         if (!fresh || tool || p.isSpectator() || p.getAbilities().flying || ClientState.exhausted) {
            return climbing;
         } else if (!climbing && !canStart(p)) {
            return false;
         } else if (p.isShiftKeyDown()) {
            boolean held = g[arm] != null;
            release(arm);
            return held || climbing;
         } else {
            Anchor aim = Anchor.aimed(p.level(), p.getEyePosition(), p.getLookAngle(), 3.5);
            if (aim == null || broken(p.level(), aim) || shoulder(p).distanceTo(aim.point()) > 1.5) {
               return climbing;
            } else if (aim.equals(g[0]) || aim.equals(g[1])) {
               return true;
            } else if (usable(p, arm, aim.kind(p.level()))) {
               latch(p, arm, aim, axe(mine));
               return true;
            } else {
               p.displayClientMessage(Component.translatable("message.megamountain.need_axe"), true);
               return climbing || MountainEvents.holdsAxe(p);
            }
         }
      } else {
         return false;
      }
   }

   public static int steer(Player p, float stamina, boolean jump) {
      Anchor[] g = ClientState.grip;

      for (int arm = 0; arm < 2; arm++) {
         Anchor a = g[arm];
         if (a != null && (ClientState.exhausted || !a.exists(p.level()) || !usable(p, arm, a.kind(p.level())))) {
            release(arm);
         }
      }

      if (g[0] == null && g[1] == null) {
         return 0;
      } else if (!p.isInWater() && !p.getAbilities().flying && !p.isPassenger() && !p.isSpectator()) {
         Direction dir = wall(p);
         double nx = (double)dir.getStepX();
         double nz = (double)dir.getStepZ();
         Vec3 v = p.getDeltaMovement();
         Vec3 c = shoulder(p);
         float yaw = p.getYRot() * (float) (Math.PI / 180.0);
         double sin = (double)Mth.sin(yaw);
         double cos = (double)Mth.cos(yaw);
         double facing = -sin * nx + cos * nz >= 0.0 ? 1.0 : -1.0;
         double wx = (double)ClientState.climbStrafe * cos;
         double wz = (double)ClientState.climbStrafe * sin;
         double toward = Mth.clamp((double)ClientState.climbForward * facing, -1.0, 1.0);
         double along = Mth.clamp(-wx * nz + wz * nx, -1.0, 1.0);
         if (p.onGround() && toward <= 0.1) {
            for (int armx = 0; armx < 2; armx++) {
               if (g[armx] != null && c.distanceTo(g[armx].point()) > 1.65) {
                  release(armx);
               }
            }

            return g[0] == null && g[1] == null ? 0 : 1;
         } else {
            p.resetFallDistance();
            if (jump) {
               releaseAll();
               if (toward <= 0.1) {
                  p.setDeltaMovement(v.x - nx * 0.24, Math.max(v.y, 0.12), v.z - nz * 0.24);
               }

               return 0;
            } else {
               Anchor top = g[0] == null || g[1] != null && g[1].point().y > g[0].point().y ? g[1] : g[0];
               int lip = top.pos().getY() + 1;
               BlockPos over = top.pos().above();
               if (toward > 0.1
                  && (double)lip - p.getY() < 2.7
                  && c.y > top.point().y - 0.75
                  && p.level().getBlockState(over).getCollisionShape(p.level(), over).isEmpty()
                  && p.level().noCollision(p, p.getBoundingBox().move(nx * 0.8, (double)lip - p.getY() + 0.02, nz * 0.8))) {
                  if (p.getY() + 0.2 >= (double)lip) {
                     releaseAll();
                     p.setDeltaMovement(nx * 0.3, 0.14, nz * 0.3);
                  } else {
                     p.setDeltaMovement(nx * 0.03, 0.2, nz * 0.03);
                  }

                  return 5;
               } else {
                  boolean both = g[0] != null && g[1] != null;
                  double dy = 0.0;
                  if (toward > 0.1) {
                     dy = (stamina < 25.0F ? 0.05 : 0.09) * (both ? 1.0 : 0.6);
                  } else if (toward < -0.1) {
                     dy = -0.1;
                  }

                  double side = Math.abs(along) > 0.1 ? along * 0.07 : 0.0;
                  int mode = dy > 0.0 ? 2 : (dy < 0.0 ? 3 : (side != 0.0 ? 4 : 1));
                  double tx = c.x - nz * side;
                  double ty = c.y + dy;
                  double tz = c.z + nx * side;
                  double ceiling = Double.MAX_VALUE;

                  for (int pass = 0; pass < 3; pass++) {
                     for (Anchor a : g) {
                        if (a != null) {
                           Vec3 at = a.point();
                           ceiling = Math.min(ceiling, at.y + 0.2);
                           double dx = tx - at.x;
                           double dyy = ty - at.y;
                           double dz = tz - at.z;
                           double d = Math.sqrt(dx * dx + dyy * dyy + dz * dz);
                           if (d > 1.5) {
                              double k = 1.5 / d;
                              tx = at.x + dx * k;
                              ty = at.y + dyy * k;
                              tz = at.z + dz * k;
                           }
                        }
                     }

                     ty = Math.min(ty, ceiling);
                  }

                  double mx = tx - c.x;
                  double my = ty - c.y;
                  double mz = tz - c.z;
                  double into = mx * nx + mz * nz;
                  mx -= nx * into;
                  mz -= nz * into;
                  double len = Math.sqrt(mx * mx + my * my + mz * mz);
                  if (len > 0.3) {
                     mx *= 0.3 / len;
                     my *= 0.3 / len;
                     mz *= 0.3 / len;
                  }

                  if (Math.abs(my) < 0.005 && mode != 4) {
                     mode = 1;
                  }

                  Vec3 hold = g[ClientState.lead] != null ? g[ClientState.lead].point() : top.point();
                  double gap = (hold.x - p.getX()) * nx + (hold.z - p.getZ()) * nz;
                  double in = Mth.clamp((gap - 0.7) * 0.5, -0.08, 0.12);
                  p.setDeltaMovement(mx + nx * in, my, mz + nz * in);
                  return mode;
               }
            }
         }
      } else {
         releaseAll();
         return 0;
      }
   }
}
