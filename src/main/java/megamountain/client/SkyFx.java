package megamountain.client;

import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import megamountain.atmos.Air;
import megamountain.atmos.Sky;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

/**
 * Light in the sky that only certain air makes: the halo of ice cloud ahead of a front, the bow in rain that the sun
 * has found, the pink belt opposite a low sun, aurora and meteors on a clear night. Drawn on the sky dome, additively,
 * behind the terrain; each fades with the cloud that would hide it.
 */
final class SkyFx {
   private static final float R = 100.0F;
   private static final float DEG = (float) (Math.PI / 180.0);
   private static final float[][] BOW = new float[][]{
      {0.45F, 0.2F, 0.75F}, {0.2F, 0.35F, 0.95F}, {0.15F, 0.8F, 0.75F}, {0.25F, 0.9F, 0.25F}, {0.95F, 0.9F, 0.2F}, {1.0F, 0.55F, 0.15F}, {1.0F, 0.2F, 0.15F}
   };
   private static final float[] RED = new float[]{1.0F, 0.75F, 0.6F};
   private static final float[] WHITE = new float[]{0.95F, 0.97F, 1.0F};
   private static final int METEORS = 6;
   private static final Vector3f[] meteorAt = new Vector3f[METEORS];
   private static final Vector3f[] meteorDir = new Vector3f[METEORS];
   private static final int[] meteorAge = new int[METEORS];
   private static final int[] meteorLife = new int[METEORS];
   private static final Vector3f U = new Vector3f();
   private static final Vector3f V = new Vector3f();
   private static final Vector3f P = new Vector3f();
   private static final Vector3f Q = new Vector3f();

   private SkyFx() {
   }

   private static float smooth(float v) {
      v = Mth.clamp(v, 0.0F, 1.0F);
      return v * v * (3.0F - 2.0F * v);
   }

   static void tick(RandomSource r) {
      for (int i = 0; i < METEORS; i++) {
         if (meteorAt[i] != null && ++meteorAge[i] > meteorLife[i]) {
            meteorAt[i] = null;
         }
      }

      float rate = Air.sky.meteors * Air.presence * (1.0F - Air.overcast);
      if (rate > 0.02F && r.nextFloat() < rate * 0.07F) {
         for (int i = 0; i < METEORS; i++) {
            if (meteorAt[i] == null) {
               // all of a shower's meteors run away from one point of the sky
               Vector3f radiant = new Vector3f(0.35F, 0.75F, -0.55F).normalize();
               float az = r.nextFloat() * 6.2831855F;
               float el = (0.25F + r.nextFloat() * 0.75F) * 1.4F;
               Vector3f at = new Vector3f(Mth.cos(az) * Mth.cos(el), Mth.sin(el), Mth.sin(az) * Mth.cos(el));
               Vector3f dir = new Vector3f(at).sub(radiant);
               dir.sub(new Vector3f(at).mul(dir.dot(at)));
               if (dir.lengthSquared() > 0.01F) {
                  meteorAt[i] = at;
                  meteorDir[i] = dir.normalize();
                  meteorAge[i] = 0;
                  meteorLife[i] = 8 + r.nextInt(12);
               }
               break;
            }
         }
      }
   }

   /** Two unit vectors square to an axis; the first one is level, which is what places sundogs beside the sun. */
   private static void basis(Vector3f axis) {
      U.set(axis.z, 0.0F, -axis.x);
      if (U.lengthSquared() < 1.0E-4F) {
         U.set(1.0F, 0.0F, 0.0F);
      }

      U.normalize();
      axis.cross(U, V);
   }

   private static Vector3f cone(Vector3f axis, float half, float around, Vector3f out) {
      float s = Mth.sin(half);
      float c = Mth.cos(half);
      float cu = Mth.cos(around) * s;
      float cv = Mth.sin(around) * s;
      return out.set((axis.x * c + U.x * cu + V.x * cv) * R, (axis.y * c + U.y * cu + V.y * cv) * R, (axis.z * c + U.z * cu + V.z * cv) * R);
   }

   private static Vector3f dome(float azimuth, float elevation) {
      return P.set(Mth.cos(azimuth) * Mth.cos(elevation) * R, Mth.sin(elevation) * R, Mth.sin(azimuth) * Mth.cos(elevation) * R);
   }

   private static void put(BufferBuilder bb, Vector3f p, float[] c, float a) {
      bb.addVertex(p.x, p.y, p.z).setColor(c[0], c[1], c[2], a);
   }

   /** A band of a circle around an axis, between two half-angles, coloured at each edge; only what is above the horizon. */
   private static void ring(BufferBuilder bb, Vector3f axis, float in, float out, float[] ci, float ai, float[] co, float ao, int steps) {
      for (int i = 0; i < steps; i++) {
         float a0 = (float)i / (float)steps * 6.2831855F;
         float a1 = (float)(i + 1) / (float)steps * 6.2831855F;
         float y0 = cone(axis, out, a0, P).y;
         float y1 = cone(axis, out, a1, P).y;
         if (!(y0 < -2.0F) || !(y1 < -2.0F)) {
            float h0 = smooth(y0 / 6.0F + 0.4F);
            float h1 = smooth(y1 / 6.0F + 0.4F);
            put(bb, cone(axis, in, a0, P), ci, ai * h0);
            put(bb, cone(axis, out, a0, P), co, ao * h0);
            put(bb, cone(axis, out, a1, P), co, ao * h1);
            put(bb, cone(axis, in, a1, P), ci, ai * h1);
         }
      }
   }

   private static void halo(BufferBuilder bb, Vector3f axis, float alpha, int detail, boolean dogs) {
      basis(axis);
      int steps = 24 + detail * 16;
      ring(bb, axis, 21.3F * DEG, 22.1F * DEG, RED, 0.0F, RED, alpha, steps);
      ring(bb, axis, 22.1F * DEG, 23.0F * DEG, RED, alpha, WHITE, alpha * 0.7F, steps);
      ring(bb, axis, 23.0F * DEG, 26.5F * DEG, WHITE, alpha * 0.7F, WHITE, 0.0F, steps);
      if (dogs) {
         // sundogs: bright knots on the halo, level with a low sun; four triangles around a bright centre
         float bright = Math.min(1.0F, alpha * 2.4F);

         for (int side = 0; side < 2; side++) {
            float around = side == 0 ? 0.0F : (float) Math.PI;
            float[] half = new float[]{22.4F * DEG, 20.6F * DEG, 22.4F * DEG, 26.0F * DEG};
            float[] turn = new float[]{around - 0.09F, around, around + 0.09F, around};

            for (int k = 0; k < 4; k++) {
               int n = (k + 1) % 4;
               put(bb, cone(axis, 22.4F * DEG, around, P), RED, bright);
               put(bb, cone(axis, half[k], turn[k], Q), RED, 0.0F);
               put(bb, cone(axis, half[n], turn[n], Q), RED, 0.0F);
               put(bb, Q, RED, 0.0F);
            }
         }
      }
   }

   static void render(Matrix4f modelView, float partial) {
      if (Air.active() && Settings.sky()) {
         Sky s = Air.sky;
         int detail = Settings.skyDetail();
         float open = (1.0F - Air.overcast) * (1.0F - Air.murk) * Air.presence;
         float time = (float)Air.ticks + partial;
         Vector3f sun = new Vector3f(Light.sunDir);
         Vector3f anti = new Vector3f(sun).negate();
         BufferBuilder bb = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
         // ice cloud between the eye and the light bends it by 22 degrees
         float ice = Math.max(s.cirrus, s.tempAt((double)s.deckTop) < -15.0F ? s.highCover * (1.0F - s.highCover) * 2.0F : 0.0F) * (1.0F - s.highCover * 0.8F);
         float sunHalo = ice * smooth((Light.sun + 0.02F) / 0.15F) * (1.0F - Air.murk) * Air.presence * 0.34F;
         if (sunHalo > 0.01F) {
            halo(bb, sun, sunHalo, detail, detail >= 2 && Light.sun < 0.6F);
         }

         float moonHalo = ice * Light.moon * smooth((-Light.sun - 0.1F) / 0.15F) * (1.0F - Air.murk) * Air.presence * 0.2F;
         if (moonHalo > 0.01F) {
            halo(bb, anti, moonHalo, detail, false);
         }

         // a bow needs rain in front and the sun behind and below 42 degrees
         float bow = Air.moist * smooth(Light.sun / 0.08F) * smooth((0.67F - Light.sun) / 0.1F) * (1.0F - Air.overcast * 0.85F) * Air.presence * 0.3F;
         if (bow > 0.01F) {
            basis(anti);
            int steps = 32 + detail * 16;

            for (int i = 0; i < 7; i++) {
               float in = (40.3F + (float)i * 0.3F) * DEG;
               float a = bow * (i == 0 || i == 6 ? 0.6F : 1.0F);
               ring(bb, anti, in, in + 0.3F * DEG, BOW[i], a, BOW[Math.min(6, i + 1)], a, steps);
            }

            if (detail >= 3) {
               // the second bow is wider, fainter and the other way round
               for (int i = 0; i < 7; i++) {
                  float in = (50.5F + (float)i * 0.45F) * DEG;
                  ring(bb, anti, in, in + 0.45F * DEG, BOW[6 - i], bow * 0.3F, BOW[Math.max(0, 5 - i)], bow * 0.3F, steps);
               }
            }
         }

         // opposite a sun on the horizon the last red light lies on the air itself
         float belt = Light.glow * open * 0.34F;
         if (belt > 0.01F) {
            float az = (float)Math.atan2((double)anti.z, (double)anti.x);
            int steps = 12 + detail * 4;
            float[] shadow = new float[]{0.35F, 0.4F, 0.7F};
            float[] pink = new float[]{1.0F, 0.5F, 0.55F};

            for (int i = 0; i < steps; i++) {
               float f0 = (float)i / (float)steps * 2.0F - 1.0F;
               float f1 = (float)(i + 1) / (float)steps * 2.0F - 1.0F;
               float a0 = belt * (1.0F - f0 * f0);
               float a1 = belt * (1.0F - f1 * f1);
               float z0 = az + f0 * 1.5F;
               float z1 = az + f1 * 1.5F;
               put(bb, dome(z0, 2.0F * DEG), shadow, a0 * 0.5F);
               put(bb, dome(z0, 8.0F * DEG), pink, a0);
               put(bb, dome(z1, 8.0F * DEG), pink, a1);
               put(bb, dome(z1, 2.0F * DEG), shadow, a1 * 0.5F);
               put(bb, dome(z0, 8.0F * DEG), pink, a0);
               put(bb, dome(z0, 20.0F * DEG), pink, 0.0F);
               put(bb, dome(z1, 20.0F * DEG), pink, 0.0F);
               put(bb, dome(z1, 8.0F * DEG), pink, a1);
            }
         }

         float aurora = s.aurora * open;
         if (aurora > 0.02F) {
            int curtains = 1 + detail;
            float[] green = new float[]{0.25F, 1.0F, 0.55F};
            float[] violet = new float[]{0.55F, 0.2F, 0.85F};

            for (int c = 0; c < curtains; c++) {
               float phase = (float)c * 2.4F;
               int steps = 20 + detail * 8;
               float tall = (13.0F + 5.0F * Mth.sin(phase + time * 0.004F)) * DEG;

               for (int i = 0; i < steps; i++) {
                  float f0 = (float)i / (float)steps;
                  float f1 = (float)(i + 1) / (float)steps;
                  // spread around north, which is -z
                  float z0 = -1.5707964F + (f0 - 0.5F) * 2.2F;
                  float z1 = -1.5707964F + (f1 - 0.5F) * 2.2F;
                  float b0 = (11.0F + (float)c * 7.0F + 4.0F * Mth.sin(f0 * 9.0F + time * 0.011F + phase)) * DEG;
                  float b1 = (11.0F + (float)c * 7.0F + 4.0F * Mth.sin(f1 * 9.0F + time * 0.011F + phase)) * DEG;
                  float r0 = 0.45F + 0.55F * Mth.sin(f0 * 41.0F + time * 0.05F + phase) * Mth.sin(f0 * 13.0F - time * 0.017F);
                  float r1 = 0.45F + 0.55F * Mth.sin(f1 * 41.0F + time * 0.05F + phase) * Mth.sin(f1 * 13.0F - time * 0.017F);
                  float a0 = aurora * 0.42F * Math.max(0.0F, r0) * (float)Math.sin((double)f0 * Math.PI);
                  float a1 = aurora * 0.42F * Math.max(0.0F, r1) * (float)Math.sin((double)f1 * Math.PI);
                  put(bb, dome(z0, b0), green, a0);
                  put(bb, dome(z0, b0 + tall), violet, 0.0F);
                  put(bb, dome(z1, b1 + tall), violet, 0.0F);
                  put(bb, dome(z1, b1), green, a1);
               }
            }
         }

         for (int i = 0; i < METEORS; i++) {
            Vector3f at = meteorAt[i];
            if (at != null && open > 0.05F) {
               float life = ((float)meteorAge[i] + partial) / (float)meteorLife[i];
               float a = open * (float)Math.sin((double)Mth.clamp(life, 0.0F, 1.0F) * Math.PI);
               Vector3f d = meteorDir[i];
               float head = 0.02F + life * 0.3F;
               float tail = Math.max(0.0F, head - 0.14F);
               Vector3f side = new Vector3f(at).cross(d).normalize().mul(0.25F);
               Vector3f h = new Vector3f(at).add(d.x * head, d.y * head, d.z * head).normalize().mul(R);
               Vector3f t = new Vector3f(at).add(d.x * tail, d.y * tail, d.z * tail).normalize().mul(R);
               bb.addVertex(h.x - side.x, h.y - side.y, h.z - side.z).setColor(1.0F, 1.0F, 0.9F, a);
               bb.addVertex(h.x + side.x, h.y + side.y, h.z + side.z).setColor(1.0F, 1.0F, 0.9F, a);
               bb.addVertex(t.x, t.y, t.z).setColor(0.7F, 0.8F, 1.0F, 0.0F);
               bb.addVertex(t.x, t.y, t.z).setColor(0.7F, 0.8F, 1.0F, 0.0F);
            }
         }

         MeshData mesh = bb.build();
         if (mesh != null) {
            Matrix4fStack mv = RenderSystem.getModelViewStack();
            mv.pushMatrix();
            mv.set(modelView);
            RenderSystem.applyModelViewMatrix();
            RenderSystem.enableBlend();
            RenderSystem.blendFunc(SourceFactor.SRC_ALPHA, DestFactor.ONE);
            RenderSystem.disableCull();
            RenderSystem.depthMask(false);
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            BufferUploader.drawWithShader(mesh);
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            mv.popMatrix();
            RenderSystem.applyModelViewMatrix();
         }
      }
   }
}
