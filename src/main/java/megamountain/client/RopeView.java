package megamountain.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import megamountain.Belay;
import megamountain.ClientState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

final class RopeView {
   private static final double HALF_WIDTH = 0.042;
   private static final double PER_BLOCK = 0.0024;
   private static final double STRIPE = 0.3;
   private static final int EDGE = 1971474;
   private static final int TAUT = 16722466;
   private static final int[] BELAY = new int[]{15882539, 15882539, 15882539, 9319191};
   private static final int[] TEAM = new int[]{16742940, 16742940, 16769098, 16742940, 16742940, 2764602};
   private static final Vec3 UP = new Vec3(0.0, 1.0, 0.0);
   private static final Map<Long, Float> SLACK = new HashMap<>();
   private static final Set<Long> SEEN = new HashSet<>();
   private static long lastFrame;

   private RopeView() {
   }

   private static Vec3 waist(Player p, float partial) {
      return p.getPosition(partial).add(0.0, p.getPose() == Pose.CROUCHING ? 0.7 : 0.85, 0.0);
   }

   private static double slack(long key, double target, float ease) {
      SEEN.add(key);
      Float now = SLACK.get(key);
      float next = now == null ? (float)target : now + ((float)target - now) * ease;
      SLACK.put(key, next);
      return (double)next;
   }

   static void draw(Minecraft mc, Vec3 cam, float partial) {
      if (ClientState.belay.isEmpty() && ClientState.team.isEmpty()) {
         SLACK.clear();
      } else {
         long frame = System.nanoTime();
         float ease = 1.0F - (float)Math.exp(-Mth.clamp((double)(frame - lastFrame) / 1.0E9, 0.0, 0.25) * 9.0);
         lastFrame = frame;
         SEEN.clear();
         PoseStack pose = new PoseStack();
         pose.translate(-cam.x, -cam.y, -cam.z);
         Matrix4f m = pose.last().pose();
         BufferBuilder buf = null;
         Level level = mc.level;

         for (Entry<Integer, List<BlockPos>> e : ClientState.belay.entrySet()) {
            List<BlockPos> chain = e.getValue();
            Entity lead = level.getEntity(e.getKey());
            if (lead instanceof Player) {
               Player climber = (Player)lead;
               if (!chain.isEmpty()) {
                  Vec3 from = waist(climber, partial);
                  Vec3 top = Belay.point(chain.get(0));
                  double straight = from.distanceTo(top);
                  if (straight <= 46.0) {
                     if (buf == null) {
                        buf = begin();
                     }

                     boolean taut = climber == mc.player ? ClientState.hung : !climber.onGround() && ClientState.remote.get(e.getKey()) == null;
                     double sag = slack((long)e.getKey().intValue() << 1, taut ? 0.0 : Math.min(0.6, straight * 0.12), ease);
                     float strain = taut ? 1.0F - (float)Math.min(1.0, sag / 0.2) : 0.0F;
                     strand(buf, m, level, cam, from, top, sag, strain, BELAY);
                     knot(buf, m, cam, from, top, 2829107, 0.16, 0.3);
                     knot(buf, m, cam, top, from, 13225427, 0.0, 0.13);

                     for (int i = 1; i < chain.size(); i++) {
                        Vec3 a = Belay.point(chain.get(i - 1));
                        Vec3 b = Belay.point(chain.get(i));
                        strand(buf, m, level, cam, a, b, 0.06, 0.0F, BELAY);
                        knot(buf, m, cam, b, a, 13225427, 0.0, 0.13);
                     }
                  }
               }
            }
         }

         for (Entry<Integer, Integer> ex : ClientState.team.entrySet()) {
            if (ex.getKey() < ex.getValue()) {
               Entity var33 = level.getEntity(ex.getKey());
               if (var33 instanceof Player) {
                  Player one = (Player)var33;
                  var33 = level.getEntity(ex.getValue());
                  if (var33 instanceof Player) {
                     Player two = (Player)var33;
                     List<BlockPos> lead = ClientState.belay.get(one.getId());
                     Player second = two;
                     if (lead == null || lead.isEmpty()) {
                        lead = ClientState.belay.get(two.getId());
                        second = one;
                     }

                     boolean clipped = lead != null && !lead.isEmpty();
                     Vec3 from = clipped ? Belay.point(lead.get(lead.size() - 1)) : waist(one, partial);
                     Vec3 to = waist(clipped ? second : two, partial);
                     double straight = from.distanceTo(to);
                     if (straight <= 46.0) {
                        if (buf == null) {
                           buf = begin();
                        }

                        boolean mine = one == mc.player || two == mc.player;
                        boolean taut = !clipped && (mine && ClientState.hung || !one.onGround() || !two.onGround());
                        boolean end = !clipped && (mine ? ClientState.ropeEnd : straight > 39.0);
                        double sag = slack((long)ex.getKey().intValue() << 1 | 1L, !taut && !end ? Math.min(0.6, straight * 0.12) : 0.0, ease);
                        float strain = !taut && !end ? 0.0F : 1.0F - (float)Math.min(1.0, sag / 0.2);
                        if (end && !taut) {
                           strain *= 0.55F + 0.45F * Mth.sin((float)((double)frame / 1.0E9 * 6.0));
                        }

                        strand(buf, m, level, cam, from, to, sag, strain, TEAM);
                        knot(buf, m, cam, to, from, 2829107, 0.16, 0.3);
                        if (clipped) {
                           knot(buf, m, cam, from, to, 13225427, 0.0, 0.13);
                        } else {
                           knot(buf, m, cam, from, to, 2829107, 0.16, 0.3);
                        }
                     }
                  }
               }
            }
         }

         SLACK.keySet().retainAll(SEEN);
         if (buf != null) {
            MeshData mesh = buf.build();
            if (mesh != null) {
               BufferUploader.drawWithShader(mesh);
            }

            RenderSystem.enableCull();
         }
      }
   }

   private static BufferBuilder begin() {
      RenderSystem.disableBlend();
      RenderSystem.enableDepthTest();
      RenderSystem.depthMask(true);
      RenderSystem.disableCull();
      RenderSystem.setShader(GameRenderer::getPositionColorShader);
      return Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
   }

   private static Vec3 rest(Level level, Vec3 p) {
      for (int n = 0; n < 3; n++) {
         BlockPos pos = BlockPos.containing(p);
         VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
         if (shape.isEmpty()) {
            break;
         }

         double top = (double)pos.getY() + shape.max(Axis.Y);
         if (p.y >= top) {
            break;
         }

         p = new Vec3(p.x, top + 0.04, p.z);
      }

      return p;
   }

   private static double halfWidth(Vec3 cam, Vec3 at) {
      return Math.max(0.042, cam.distanceTo(at) * 0.0024);
   }

   private static Vec3 across(Vec3 cam, Vec3 at, Vec3 along) {
      Vec3 w = along.cross(at.subtract(cam));
      if (w.lengthSqr() < 1.0E-9) {
         w = along.cross(UP);
      }

      return w.lengthSqr() < 1.0E-9 ? new Vec3(1.0, 0.0, 0.0) : w.normalize();
   }

   private static Vec3 behind(Vec3 cam, Vec3 at) {
      Vec3 view = at.subtract(cam);
      double dist = view.length();
      return dist < 1.0E-4 ? at : at.add(view.scale((0.02 + dist * 0.004) / dist));
   }

   private static int shade(int rgb, float shade) {
      return 0xFF000000 | (int)((float)(rgb >> 16 & 0xFF) * shade) << 16 | (int)((float)(rgb >> 8 & 0xFF) * shade) << 8 | (int)((float)(rgb & 0xFF) * shade);
   }

   private static int mix(int a, int b, float k) {
      int r = (int)Mth.lerp(k, (float)(a >> 16 & 0xFF), (float)(b >> 16 & 0xFF));
      int g = (int)Mth.lerp(k, (float)(a >> 8 & 0xFF), (float)(b >> 8 & 0xFF));
      int bl = (int)Mth.lerp(k, (float)(a & 0xFF), (float)(b & 0xFF));
      return r << 16 | g << 8 | bl;
   }

   private static void ribbon(BufferBuilder buf, Matrix4f m, Vec3 a, Vec3 wa, Vec3 b, Vec3 wb, int color) {
      buf.addVertex(m, (float)(a.x - wa.x), (float)(a.y - wa.y), (float)(a.z - wa.z)).setColor(color);
      buf.addVertex(m, (float)(a.x + wa.x), (float)(a.y + wa.y), (float)(a.z + wa.z)).setColor(color);
      buf.addVertex(m, (float)(b.x + wb.x), (float)(b.y + wb.y), (float)(b.z + wb.z)).setColor(color);
      buf.addVertex(m, (float)(b.x - wb.x), (float)(b.y - wb.y), (float)(b.z - wb.z)).setColor(color);
   }

   private static void strand(BufferBuilder buf, Matrix4f m, Level level, Vec3 cam, Vec3 from, Vec3 to, double sag, float strain, int[] colors) {
      double length = from.distanceTo(to);
      if (!(length < 0.05)) {
         int steps = Mth.clamp((int)Math.ceil(length / 0.3), 4, 160);
         Vec3[] at = new Vec3[steps + 1];

         for (int i = 0; i <= steps; i++) {
            double t = (double)i / (double)steps;
            Vec3 p = from.lerp(to, t).add(0.0, -sag * 4.0 * t * (1.0 - t), 0.0);
            at[i] = i > 0 && i < steps ? rest(level, p) : p;
         }

         Vec3[] wide = new Vec3[steps + 1];

         for (int i = 0; i <= steps; i++) {
            Vec3 along = at[Math.min(steps, i + 1)].subtract(at[Math.max(0, i - 1)]);
            wide[i] = across(cam, at[i], along).scale(halfWidth(cam, at[i]));
         }

         float light = 0.58F + 0.42F * (float)level.getMaxLocalRawBrightness(BlockPos.containing(from.lerp(to, 0.5))) / 15.0F;
         int edge = shade(1971474, light);

         for (int i = 1; i <= steps; i++) {
            ribbon(buf, m, behind(cam, at[i - 1]), wide[i - 1].scale(1.55), behind(cam, at[i]), wide[i].scale(1.55), edge);
         }

         for (int i = 1; i <= steps; i++) {
            int rgb = colors[i % colors.length];
            ribbon(buf, m, at[i - 1], wide[i - 1], at[i], wide[i], shade(strain > 0.0F ? mix(rgb, 16722466, 0.6F * strain) : rgb, light));
         }
      }
   }

   private static void knot(BufferBuilder buf, Matrix4f m, Vec3 cam, Vec3 at, Vec3 toward, int rgb, double near, double far) {
      Vec3 run = toward.subtract(at);
      double length = run.length();
      if (!(length < far + 0.05)) {
         Vec3 along = run.scale(1.0 / length);
         Vec3 a = at.add(along.scale(near));
         Vec3 b = at.add(along.scale(far));
         Vec3 wa = across(cam, a, along).scale(halfWidth(cam, a) * 2.1);
         Vec3 wb = across(cam, b, along).scale(halfWidth(cam, b) * 2.1);
         Vec3 view = a.subtract(cam);
         double dist = view.length();
         Vec3 lift = dist < 1.0E-4 ? Vec3.ZERO : view.scale(-0.012 / dist);
         ribbon(buf, m, a.add(lift), wa, b.add(lift), wb, shade(rgb, 0.9F));
      }
   }
}
