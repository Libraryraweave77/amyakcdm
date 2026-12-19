package megamountain.client;

import megamountain.atmos.Air;
import megamountain.shape.Noise;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The colour of the hour. Computed once a tick from the sun, the moon and the air, and used three ways: to tint the
 * light map (so terrain itself takes the colour), to colour the clouds, and to colour the fog.
 */
public final class Light {
   /** Height of the sun, -1..1; 0 is the horizon. */
   public static float sun;
   /** 0..1 daylight. */
   public static float day;
   /** 0..1 strength of the low red sun: alpenglow at dusk and dawn. */
   public static float glow;
   /** 0..1 moonlight reaching the ground. */
   public static float moon;
   /** 0..1 a cloud is between this spot and the sun right now. */
   public static float shade;
   private static float storm;
   public static final Vector3f sunDir = new Vector3f(0.0F, 1.0F, 0.0F);
   /** Colour of cloud lit from above and of its underside. */
   public static final Vector3f top = new Vector3f(1.0F, 1.0F, 1.0F);
   public static final Vector3f under = new Vector3f(0.7F, 0.72F, 0.76F);
   /** The fog colour of the last frame: what distance fades to. */
   public static final Vector3f fog = new Vector3f(0.7F, 0.8F, 1.0F);
   public static float fogNear;
   public static float fogFar = 1.0E6F;

   private Light() {
   }

   private static float smooth(float v) {
      v = Mth.clamp(v, 0.0F, 1.0F);
      return v * v * (3.0F - 2.0F * v);
   }

   static void tick(ClientLevel level, Vec3 at) {
      float a = level.getTimeOfDay(1.0F) * (float) (Math.PI * 2.0);
      sunDir.set(-Mth.sin(a), Mth.cos(a), 0.0F);
      sun = sunDir.y;
      day = smooth((sun + 0.12F) / 0.3F);
      float open = 1.0F - Air.overcast;
      glow = smooth((sun + 0.17F) / 0.17F) * smooth((0.3F - sun) / 0.27F) * open;
      moon = (1.0F - day) * level.getMoonBrightness() * (1.0F - Air.overcast * 0.75F);
      storm += (Air.overcast * (0.4F + 0.6F * Air.sky.precip) - storm) * 0.05F;
      // broken cloud drifting on the wind puts this spot in and out of the sun
      float c = Math.max(Air.sky.deckCover * smooth((Air.sky.deckTop - (float)at.y) / 30.0F), Air.sky.highCover);
      float broken = 4.0F * c * (1.0F - c) * day * Air.presence;
      if (broken > 0.02F) {
         double t = (double)Air.ticks * 0.06 * (double)(0.3F + Air.sky.wind);
         double n = Noise.perlin(7L, (at.x - Math.cos((double)Air.sky.windAngle) * t) / 70.0, (at.z - Math.sin((double)Air.sky.windAngle) * t) / 70.0);
         shade += (smooth((float)n * 1.4F + 0.5F) * broken - shade) * 0.08F;
      } else {
         shade *= 0.95F;
      }

      float dusk = glow;
      float night = 0.16F + 0.2F * moon;
      float w = day * (1.0F - 0.35F * storm);
      top.set(Mth.lerp(day, night * 0.75F, w), Mth.lerp(day, night * 0.85F, w), Mth.lerp(day, night * 1.15F, w));
      top.lerp(new Vector3f(1.0F, 0.62F, 0.45F), dusk * 0.75F);
      float u = 0.74F - 0.3F * storm;
      under.set(top.x * u, top.y * u * 1.02F, top.z * u * 1.06F);
      under.lerp(new Vector3f(0.85F, 0.42F, 0.4F), dusk * 0.35F);
   }

   /** Called for every cell of the light map; block is the torch axis, sky the daylight axis, both 0..15. */
   public static void tint(int block, int sky, Vector3f c) {
      if (Air.presence > 0.01F && Settings.lighting()) {
         float w = (float)sky / 15.0F * (1.0F - (float)block / 15.0F * 0.75F) * Air.presence;
         if (w > 0.0F) {
            float l = (c.x + c.y + c.z) / 3.0F;
            float s = storm * w * 0.55F;
            c.set(Mth.lerp(s, c.x, l * 0.84F), Mth.lerp(s, c.y, l * 0.89F), Mth.lerp(s, c.z, l * 0.99F));
            c.mul(1.0F - shade * w * 0.16F);
            float g = glow * w;
            c.set(c.x * (1.0F + g * 0.14F), c.y * (1.0F - g * 0.05F), c.z * (1.0F - g * 0.2F));
            float n = moon * w;
            c.add(n * 0.03F, n * 0.05F, n * 0.1F);
            c.set(Mth.clamp(c.x, 0.0F, 1.0F), Mth.clamp(c.y, 0.0F, 1.0F), Mth.clamp(c.z, 0.0F, 1.0F));
         }
      }
   }
}
