package megamountain.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import megamountain.atmos.Air;
import megamountain.atmos.Sky;
import megamountain.shape.Noise;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

/**
 * The cloud the mountain stands in, built from flat sheets stacked between the deck's base and top. Each sheet is depth
 * tested against the terrain, so ridges cut through it and a summit above the deck looks down on a white sea; standing
 * inside it is the fog's business, and the sheets nearest the eye fade out to leave that to it.
 */
final class Clouds {
   private static final int SIZE = 128;
   private static final int CELLS = 10;
   private static final ResourceLocation[] COVER = new ResourceLocation[3];
   private static ResourceLocation puff;

   private Clouds() {
   }

   private static float smooth(float v) {
      v = Mth.clamp(v, 0.0F, 1.0F);
      return v * v * (3.0F - 2.0F * v);
   }

   /** Noise that repeats at the edge of the texture, normalised to 0..1. */
   private static float[] field(long seed, double scale) {
      float[] v = new float[SIZE * SIZE];
      float min = Float.MAX_VALUE;
      float max = -Float.MAX_VALUE;

      for (int y = 0; y < SIZE; y++) {
         for (int x = 0; x < SIZE; x++) {
            double a = Noise.fbm(seed, (double)x / scale, (double)y / scale, 4);
            double b = Noise.fbm(seed, (double)(x - SIZE) / scale, (double)y / scale, 4);
            double c = Noise.fbm(seed, (double)(x - SIZE) / scale, (double)(y - SIZE) / scale, 4);
            double d = Noise.fbm(seed, (double)x / scale, (double)(y - SIZE) / scale, 4);
            double fx = (double)x / (double)SIZE;
            double fy = (double)y / (double)SIZE;
            float n = (float)(a * (1.0 - fx) * (1.0 - fy) + b * fx * (1.0 - fy) + c * fx * fy + d * (1.0 - fx) * fy);
            v[y * SIZE + x] = n;
            min = Math.min(min, n);
            max = Math.max(max, n);
         }
      }

      for (int i = 0; i < v.length; i++) {
         v[i] = (v[i] - min) / Math.max(1.0E-4F, max - min);
      }

      return v;
   }

   private static ResourceLocation upload(String name, NativeImage image) {
      DynamicTexture tex = new DynamicTexture(image);
      tex.setFilter(true, false);
      ResourceLocation id = ClientSetup.id("dynamic/" + name);
      Minecraft.getInstance().getTextureManager().register(id, tex);
      return id;
   }

   private static void build() {
      float[] v = field(91L, 26.0);
      float[] cut = new float[]{0.6F, 0.42F, 0.14F};

      for (int k = 0; k < 3; k++) {
         NativeImage image = new NativeImage(SIZE, SIZE, false);

         for (int i = 0; i < v.length; i++) {
            int a = (int)(smooth((v[i] - cut[k]) / 0.24F) * 255.0F);
            image.setPixelRGBA(i % SIZE, i / SIZE, a << 24 | 16777215);
         }

         COVER[k] = upload("cloud_" + k, image);
      }

      NativeImage image = new NativeImage(64, 64, false);

      for (int y = 0; y < 64; y++) {
         for (int x = 0; x < 64; x++) {
            float d = (float)Math.hypot((double)x - 31.5, (double)y - 31.5) / 31.5F;
            float n = 0.55F + 0.45F * (float)Noise.fbm(17L, (double)x / 9.0, (double)y / 9.0, 3);
            int a = (int)(smooth(1.0F - d) * Mth.clamp(n, 0.0F, 1.0F) * 255.0F);
            image.setPixelRGBA(x, y, a << 24 | 16777215);
         }
      }

      puff = upload("cloud_puff", image);
   }

   private static void sheet(ResourceLocation tex, Vec3 cam, float y, float range, float alpha, Vector3f color, double offU, double offV, float scaleU, float scaleV) {
      if (!(alpha < 0.012F)) {
         RenderSystem.setShaderTexture(0, tex);
         BufferBuilder bb = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
         double bu = (cam.x + offU) / (double)scaleU;
         double bv = (cam.z + offV) / (double)scaleV;
         bu -= Math.floor(bu);
         bv -= Math.floor(bv);
         float step = range * 2.0F / (float)CELLS;
         float dy = (float)((double)y - cam.y);
         // a deck too far above or below to be drawn at all is drawn at the limit of sight instead, in the same order
         float reach = Minecraft.getInstance().gameRenderer.getDepthFar() * 0.42F;
         if (Math.abs(dy) > reach) {
            dy = Math.signum(dy) * (reach + (Math.abs(dy) - reach) * 0.04F);
         }

         for (int i = 0; i < CELLS; i++) {
            for (int j = 0; j < CELLS; j++) {
               for (int k = 0; k < 4; k++) {
                  float x = -range + (float)(i + (k == 1 || k == 2 ? 1 : 0)) * step;
                  float z = -range + (float)(j + (k >= 2 ? 1 : 0)) * step;
                  float d = Math.min(1.0F, (float)Math.sqrt((double)(x * x + z * z)) / range);
                  float fade = smooth((1.0F - d) * 1.5F);
                  // far cloud takes the colour of the air in front of it, so the deck has no edge
                  float dist = (float)Math.sqrt((double)(x * x + z * z + dy * dy));
                  float air = Math.max(d * d * 0.85F, 0.55F * Mth.clamp((dist - Light.fogNear) / Math.max(1.0F, Light.fogFar - Light.fogNear), 0.0F, 1.0F));
                  bb.addVertex(x, dy, z).setUv((float)(bu + (double)(x / scaleU)), (float)(bv + (double)(z / scaleV))).setColor(Mth.lerp(air, color.x, Light.fog.x), Mth.lerp(air, color.y, Light.fog.y), Mth.lerp(air, color.z, Light.fog.z), alpha * fade);
               }
            }
         }

         MeshData mesh = bb.build();
         if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
         }
      }
   }

   /** Draws a layer through the two coverage textures either side of its cover, so cover changes without a pop. */
   private static void layer(Vec3 cam, float y, float range, float alpha, float cover, Vector3f color, double offU, double offV, float scaleU, float scaleV) {
      float f = Mth.clamp(cover, 0.0F, 1.0F) * 2.0F;
      int lo = Math.min(1, (int)f);
      float k = f - (float)lo;
      float thin = smooth(cover / 0.2F);
      sheet(COVER[lo], cam, y, range, alpha * (1.0F - k) * thin, color, offU, offV, scaleU, scaleV);
      sheet(COVER[lo + 1], cam, y, range, alpha * k, color, offU, offV, scaleU, scaleV);
   }

   static void render(Camera camera, org.joml.Matrix4f modelView, float partial) {
      Minecraft mc = Minecraft.getInstance();
      if (Air.active() && Settings.clouds() && mc.level != null) {
         if (puff == null) {
            build();
         }

         Sky s = Air.sky;
         Vec3 cam = camera.getPosition();
         float far = mc.gameRenderer.getDepthFar() * 0.9F;
         float range = Math.min((float)Settings.range(), far);
         float presence = Air.presence;
         Matrix4fStack mv = RenderSystem.getModelViewStack();
         mv.pushMatrix();
         mv.set(modelView);
         RenderSystem.applyModelViewMatrix();
         RenderSystem.enableBlend();
         RenderSystem.defaultBlendFunc();
         RenderSystem.disableCull();
         RenderSystem.enableDepthTest();
         RenderSystem.depthMask(false);
         RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
         RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
         double t = ((double)Air.ticks + (double)partial) * (0.04 + (double)s.wind * 0.3);
         double du = -Math.cos((double)s.windAngle) * t;
         double dv = -Math.sin((double)s.windAngle) * t;
         // high cloud first: it is behind everything else
         float highY = Math.max(s.deckTop + 160.0F, (float)s.peakY + 130.0F);
         float streak = s.cirrus * (1.0F - s.highCover);
         float highAlpha = Math.max(s.highCover * 0.8F, s.cirrus * 0.42F) * presence * smooth(Math.abs(highY - (float)cam.y) / 30.0F);
         Vector3f highColor = new Vector3f(Light.top).lerp(Light.under, cam.y < (double)highY ? s.highCover * 0.8F : 0.0F);
         layer(
            cam,
            highY,
            Math.min(range * 1.8F, far),
            highAlpha,
            Math.max(s.highCover, s.cirrus * 0.45F),
            highColor,
            du * 1.6 + 400.0,
            dv * 1.6 + 250.0,
            Mth.lerp(streak, 620.0F, 1500.0F),
            Mth.lerp(streak, 620.0F, 280.0F)
         );
         int n = Settings.sheets();
         float thick = Math.max(1.0F, s.deckTop - s.deckBase);
         float each = (1.0F - (float)Math.pow(0.07, 1.0 / (double)n)) * presence;
         if (s.deckCover > 0.03F) {
            // back to front: from below, the highest sheet is the farthest; from above, the lowest
            for (int pass = 0; pass < 2; pass++) {
               for (int q = 0; q < n; q++) {
                  int i = pass == 0 ? n - 1 - q : q;
                  float y = s.deckBase + ((float)i + 0.5F) / (float)n * thick;
                  boolean above = (double)y > cam.y;
                  if (above == (pass == 0)) {
                     float near = smooth((Math.abs(y - (float)cam.y) - 2.0F) / 12.0F);
                     // the body of the deck is darker than its sunlit top
                     float depth = 1.0F - 0.3F * (1.0F - ((float)i + 0.5F) / (float)n) * s.deckCover;
                     Vector3f color = new Vector3f(above ? Light.under : Light.top).mul(above ? 1.0F : depth);
                     layer(
                        cam,
                        y,
                        range,
                        each * near,
                        s.deckCover,
                        color,
                        du * (0.8 + 0.07 * (double)i) + (double)i * 53.7,
                        dv * (0.8 + 0.07 * (double)i) + (double)i * 91.3,
                        380.0F,
                        380.0F
                     );
                  }
               }
            }
         }

         banner(camera, cam, s, far, partial);
         RenderSystem.depthMask(true);
         RenderSystem.enableCull();
         RenderSystem.disableBlend();
         mv.popMatrix();
         RenderSystem.applyModelViewMatrix();
      }
   }

   /** Wind forced over a summit condenses in its lee: a plume that streams from the top and never leaves it. */
   private static void banner(Camera camera, Vec3 cam, Sky s, float far, float partial) {
      float k = smooth((s.wind - 0.35F) / 0.3F) * smooth((s.humidity - 0.25F) / 0.3F) * smooth(((float)s.peakY - s.deckTop) / 40.0F + 0.5F) * Air.presence;
      double dx = (double)s.cx - cam.x;
      double dy = (double)s.peakY - cam.y;
      double dz = (double)s.cz - cam.z;
      if (!(k < 0.03F) && !(dx * dx + dy * dy + dz * dz > (double)(far * far))) {
         RenderSystem.setShaderTexture(0, puff);
         BufferBuilder bb = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
         Vector3f left = camera.getLeftVector();
         Vector3f up = camera.getUpVector();
         float wx = Mth.cos(s.windAngle);
         float wz = Mth.sin(s.windAngle);
         float time = (float)Air.ticks + partial;

         for (int i = 7; i >= 0; i--) {
            float gap = 20.0F + s.wind * 14.0F;
            float along = 8.0F + ((float)i + time * (0.3F + s.wind) / gap % 1.0F) * gap;
            float size = 16.0F + along * 0.42F;
            float a = 0.5F * k * smooth(1.0F - along / 230.0F) * smooth(along / 20.0F);
            float px = (float)dx + wx * along + Mth.sin(time * 0.01F + (float)i) * 4.0F;
            float py = (float)dy - 10.0F + along * 0.06F + Mth.sin(time * 0.013F + (float)i * 2.1F) * 3.0F;
            float pz = (float)dz + wz * along + Mth.cos(time * 0.011F + (float)i) * 4.0F;

            for (int c = 0; c < 4; c++) {
               float sx = c == 0 || c == 3 ? -size : size;
               float sy = c < 2 ? -size * 0.6F : size * 0.6F;
               bb.addVertex(px + left.x * sx + up.x * sy, py + left.y * sx + up.y * sy, pz + left.z * sx + up.z * sy)
                  .setUv(c == 0 || c == 3 ? 0.0F : 1.0F, c < 2 ? 1.0F : 0.0F)
                  .setColor(Light.top.x, Light.top.y, Light.top.z, a);
            }
         }

         MeshData mesh = bb.build();
         if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
         }
      }
   }
}
