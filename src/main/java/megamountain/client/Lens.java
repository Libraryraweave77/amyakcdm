package megamountain.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import megamountain.ClientState;
import megamountain.ModItems;
import megamountain.atmos.Air;
import megamountain.atmos.Sky;
import megamountain.shape.Noise;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * The lens of worn goggles. Breath fogs it when the wearer works in cold damp air and the wind is not carrying the
 * damp away; fog and meltwater freeze onto it; rain beads and runs; driven snow packs on from the windward side. A
 * wipe clears most of it. Nothing here exists without goggles on the head.
 */
final class Lens {
   private static final int W = 96;
   private static final int H = 54;
   private static final int DROPS = 28;
   private static float fog;
   private static float frost;
   private static float snow;
   private static float drawnFog = -1.0F;
   private static float drawnFrost;
   private static float drawnSnow;
   private static float windSide;
   private static int wipe;
   private static int wipeWait;
   private static boolean wasExposed = true;
   private static boolean worn;
   private static final float[] dropX = new float[DROPS];
   private static final float[] dropY = new float[DROPS];
   private static final float[] dropR = new float[DROPS];
   private static final float[] dropV = new float[DROPS];
   private static final float[] trail = new float[DROPS];
   private static float[] fine;
   private static float[] coarse;
   private static NativeImage image;
   private static DynamicTexture texture;
   private static ResourceLocation id;
   private static ResourceLocation dropId;

   private Lens() {
   }

   private static float smooth(float v) {
      v = Mth.clamp(v, 0.0F, 1.0F);
      return v * v * (3.0F - 2.0F * v);
   }

   static boolean wears(LocalPlayer player) {
      ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
      return head.is(ModItems.GLACIER_GOGGLES.get()) || head.is(ModItems.CLIMBING_HELMET.get());
   }

   static void reset() {
      fog = frost = snow = 0.0F;
      wipe = 0;

      for (int i = 0; i < DROPS; i++) {
         dropR[i] = 0.0F;
      }
   }

   static void tick(Minecraft mc, LocalPlayer player) {
      worn = Settings.lens() && wears(player);
      if (!worn) {
         // goggles in the pack are dry goggles
         reset();
         wasExposed = Air.exposed;
      } else {
         RandomSource r = player.getRandom();
         boolean mountain = Air.active();
         boolean out = Air.exposed;
         boolean rainHere = !mountain && player.level().isRainingAt(player.blockPosition().above());
         float temp = mountain ? Air.temp : 12.0F;
         float falling = mountain ? (out ? Air.precip : 0.0F) : (rainHere ? 0.5F : 0.0F);
         int kind = mountain ? Air.kind : Sky.RAIN;
         float wind = mountain ? Air.wind : 0.1F;
         float damp = mountain ? Math.max(Air.sky.humidity, Air.cloud) : 0.5F;
         float cold = Mth.clamp((5.0F - temp) / 14.0F, 0.0F, 1.0F);
         Vec3 move = player.getDeltaMovement();
         float speed = (float)Math.hypot(move.x, move.z);
         float work = 0.1F
            + (player.isSprinting() ? 0.55F : 0.0F)
            + (ClimbAnim.climbing(player) ? 0.7F : 0.0F)
            + (1.0F - Mth.clamp(ClientState.stamina / 100.0F, 0.0F, 1.0F)) * 0.5F;
         // air moving over the lens carries the damp off; standing still out of the wind is how goggles fog
         float vent = 0.05F + wind * 0.9F + speed * 2.2F;
         fog += work * cold * (0.4F + 0.6F * damp) * 0.0011F - fog * vent * 0.012F;
         if (wasExposed && !out && temp < 0.0F) {
            // stepping out of the cold into still air
            fog += 0.3F;
         }

         wasExposed = out;
         if (temp < -9.0F) {
            float feed = Math.max(0.0F, fog - 0.3F) * 0.8F + snow * 0.5F + (mountain ? Air.cloud * 0.6F : 0.0F);
            float grow = feed * Mth.clamp(-temp / 25.0F, 0.2F, 1.0F) * 0.0016F;
            frost += grow;
            fog -= grow * 0.6F;
         } else if (temp > -2.0F) {
            frost -= 0.004F;
         }

         // rime needs feeding: in dry air it slowly goes again, and only a damp lens keeps it
         frost -= 0.0007F * (1.0F - damp);

         Vec3 look = player.getViewVector(1.0F);
         float wx = mountain ? Mth.cos(Air.sky.windAngle) : 0.0F;
         float wz = mountain ? Mth.sin(Air.sky.windAngle) : 0.0F;
         float into = Mth.clamp((float)(-(look.x * (double)wx + look.z * (double)wz)), 0.0F, 1.0F);
         // which side of the face the wind is on: wind from the wearer's right drives things left across the lens
         windSide += ((float)(look.x * (double)wz - look.z * (double)wx) * wind - windSide) * 0.1F;
         if (falling > 0.0F && kind != Sky.RAIN) {
            snow += falling * (0.25F + 0.75F * into * wind) * (kind == Sky.SNOW ? 0.0026F : 0.0012F);
         }

         float melt = temp > 0.5F ? Math.min(snow, 0.004F) : 0.0F;
         snow -= melt;
         float wet = (kind != Sky.SNOW ? falling * (0.35F + 0.4F * (float)Math.max(0.0, look.y)) : 0.0F) + melt * 40.0F + (fog > 0.85F ? 0.03F : 0.0F);
         if (r.nextFloat() < wet) {
            for (int i = 0; i < DROPS; i++) {
               if (dropR[i] <= 0.0F) {
                  dropX[i] = r.nextFloat();
                  dropY[i] = r.nextFloat() * 0.8F;
                  dropR[i] = 0.006F + r.nextFloat() * 0.012F;
                  dropV[i] = 0.0F;
                  trail[i] = 0.0F;
                  break;
               }
            }
         }

         for (int i = 0; i < DROPS; i++) {
            if (dropR[i] > 0.0F) {
               if (temp < -5.0F) {
                  // a bead freezes where it sits and becomes part of the rime
                  dropR[i] -= 0.0006F;
                  frost += 0.0004F;
               } else {
                  // a big bead runs, a small one sits until it has gathered enough
                  dropR[i] += wet * 0.0002F;
                  float pull = Math.max(0.0F, dropR[i] - 0.009F) * 2.2F;
                  dropV[i] += (pull - dropV[i]) * 0.2F;
                  dropY[i] += dropV[i];
                  dropX[i] += windSide * 0.004F * (0.3F + dropV[i] * 40.0F);
                  trail[i] = Math.min(0.12F, trail[i] + dropV[i]);
                  dropR[i] -= 0.00004F + dropV[i] * 0.004F;
               }

               if (dropY[i] > 1.05F || dropX[i] < -0.05F || dropX[i] > 1.05F) {
                  dropR[i] = 0.0F;
               }
            }
         }

         if (wipeWait > 0) {
            wipeWait--;
         }

         if (wipe > 0 && --wipe == 5) {
            fog *= 0.08F;
            snow = 0.0F;
            frost *= 0.4F;

            for (int i = 0; i < DROPS; i++) {
               dropR[i] = 0.0F;
            }
         }

         fog = Mth.clamp(fog, 0.0F, 1.0F);
         frost = Mth.clamp(frost, 0.0F, 1.0F);
         snow = Mth.clamp(snow, 0.0F, 1.0F);
      }
   }

   /** The wearer drags a glove across the lens. */
   static void wipe(Minecraft mc, LocalPlayer player) {
      if (worn && wipe == 0 && wipeWait == 0) {
         wipe = 10;
         wipeWait = 24;
         player.swing(InteractionHand.MAIN_HAND);
         mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.WOOL_HIT, 1.5F, 0.5F));
      }
   }

   static float fogging() {
      return fog;
   }

   private static void paint() {
      Minecraft mc = Minecraft.getInstance();
      if (image == null) {
         image = new NativeImage(W, H, false);
         texture = new DynamicTexture(image);
         id = ClientSetup.id("dynamic/lens");
         mc.getTextureManager().register(id, texture);
         fine = new float[W * H];
         coarse = new float[W * H];

         for (int i = 0; i < W * H; i++) {
            double x = (double)(i % W);
            double y = (double)(i / W);
            // rime grows as feathers: fold the noise so it has ridges
            fine[i] = 1.0F - Math.abs((float)Noise.fbm(5L, x / 5.0, y / 5.0, 3));
            coarse[i] = 0.5F + 0.5F * (float)Noise.fbm(6L, x / 17.0, y / 17.0, 2);
         }

         NativeImage drop = new NativeImage(16, 16, false);

         for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
               float dx = ((float)x - 7.5F) / 7.5F;
               float dy = ((float)y - 7.5F) / 7.5F;
               float d = (float)Math.sqrt((double)(dx * dx + dy * dy));
               // a bead is a lens: dark where it bends the light away at the top, a bright point low on one side
               float rim = smooth((d - 0.55F) / 0.4F) * smooth((1.0F - d) / 0.12F);
               float spark = smooth(1.0F - (float)Math.hypot((double)(dx + 0.3F), (double)(dy - 0.35F)) / 0.4F);
               float shade = rim * (dy < 0.0F ? 0.25F : 0.8F);
               int v = (int)(Mth.clamp(0.72F + shade * 0.1F + spark, 0.0F, 1.0F) * 255.0F);
               int a = (int)(Mth.clamp(rim * 0.3F + spark * 0.8F + (d < 1.0F ? 0.05F : 0.0F), 0.0F, 1.0F) * 255.0F);
               drop.setPixelRGBA(x, y, a << 24 | v << 16 | v << 8 | v);
            }
         }

         DynamicTexture dropTex = new DynamicTexture(drop);
         dropTex.setFilter(true, false);
         dropId = ClientSetup.id("dynamic/lens_drop");
         mc.getTextureManager().register(dropId, dropTex);
      }

      if (!(Math.abs(fog - drawnFog) < 0.008F) || !(Math.abs(frost - drawnFrost) < 0.008F) || !(Math.abs(snow - drawnSnow) < 0.008F)) {
         drawnFog = fog;
         drawnFrost = frost;
         drawnSnow = snow;

         for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
               int i = y * W + x;
               float nx = ((float)x + 0.5F) / (float)W * 2.0F - 1.0F;
               float ny = ((float)y + 0.5F) / (float)H * 2.0F - 1.0F;
               // 0 in the middle of the view, 1 at the frame
               float e = Math.max(Math.max(Math.abs(nx), Math.abs(ny)), (float)Math.sqrt((double)(nx * nx + ny * ny)) * 0.8F);
               // fog creeps in from the frame, where the lens is coldest; the middle goes last
               float fa = smooth((fog * 1.45F - (1.0F - e) * 0.95F - 0.18F + (coarse[i] - 0.5F) * 0.3F) / 0.4F) * 0.6F;
               float ra = smooth((frost * 1.6F - (1.0F - e) - 0.3F + (fine[i] - 0.6F) * 0.7F) / 0.18F) * 0.85F;
               // snow packs on from below and from the edge
               float bed = Math.max(e, 0.35F + (ny + 1.0F) * 0.3F);
               float sa = smooth((snow * 1.5F - (1.0F - bed) * 1.1F - 0.25F + (coarse[i] - 0.5F) * 0.45F) / 0.12F) * 0.96F;
               float a = fa;
               float cr = 0.84F;
               float cg = 0.89F;
               float cb = 0.94F;
               if (ra > 0.0F) {
                  float o = ra + a * (1.0F - ra);
                  float k = ra / Math.max(1.0E-4F, o);
                  cr = Mth.lerp(k, cr, 0.9F + 0.1F * fine[i]);
                  cg = Mth.lerp(k, cg, 0.95F + 0.05F * fine[i]);
                  cb = Mth.lerp(k, cb, 1.0F);
                  a = o;
               }

               if (sa > 0.0F) {
                  float o = sa + a * (1.0F - sa);
                  float k = sa / Math.max(1.0E-4F, o);
                  float lit = 0.9F + 0.1F * coarse[i];
                  cr = Mth.lerp(k, cr, lit);
                  cg = Mth.lerp(k, cg, lit);
                  cb = Mth.lerp(k, cb, Math.min(1.0F, lit + 0.03F));
                  a = o;
               }

               image.setPixelRGBA(x, y, (int)(a * 255.0F) << 24 | (int)(cb * 255.0F) << 16 | (int)(cg * 255.0F) << 8 | (int)(cr * 255.0F));
            }
         }

         texture.upload();
         texture.setFilter(true, false);
      }
   }

   static void draw(GuiGraphics g, float partial) {
      if (worn && (fog > 0.01F || frost > 0.01F || snow > 0.01F || wipe > 0 || dropsLive())) {
         paint();
         int w = g.guiWidth();
         int h = g.guiHeight();
         // what lies on the lens is lit by the day like everything else
         float lit = 0.55F + 0.45F * Math.max(Light.day, 0.25F * Light.moon);
         RenderSystem.enableBlend();
         g.setColor(lit, lit, lit, 1.0F);
         g.blit(id, 0, 0, w, h, 0.0F, 0.0F, W, H, W, H);

         for (int i = 0; i < DROPS; i++) {
            if (dropR[i] > 0.0F) {
               int r = Math.max(2, Math.round(dropR[i] * (float)w));
               int x = Math.round(dropX[i] * (float)w);
               int y = Math.round((dropY[i] + dropV[i] * partial) * (float)h);
               int tail = Math.round(trail[i] * (float)h);
               if (tail > 1) {
                  g.fillGradient(x - 1, y - tail, x + 1, y, 16777215, 687865855);
               }

               g.blit(dropId, x - r, y - r, r * 2, r * 2, 0.0F, 0.0F, 16, 16, 16, 16);
            }
         }

         g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
         if (wipe > 0) {
            // the glove: a soft dark band crossing the view
            float p = 1.0F - ((float)wipe - partial) / 10.0F;
            int x = Math.round((p * 1.5F - 0.25F) * (float)w);
            int band = w / 4;
            g.fill(x - band, 0, x, h, 1344348194);
            g.fill(x - band / 6, 0, x, h, 1681011234);
         }

         RenderSystem.disableBlend();
      }
   }

   private static boolean dropsLive() {
      for (int i = 0; i < DROPS; i++) {
         if (dropR[i] > 0.0F) {
            return true;
         }
      }

      return false;
   }
}
