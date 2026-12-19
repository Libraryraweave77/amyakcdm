package megamountain.atmos;

import megamountain.ClientState;
import net.minecraft.util.Mth;

/**
 * What the local player stands in. Fed by the server's {@link Sky} once a second, eased every tick, and reduced to the
 * handful of numbers the renderers, the lens and the sound loops ask for. Holds no client classes, so the payload
 * handler can live in common code.
 */
public final class Air {
   private static final Sky goal = new Sky();
   public static final Sky sky = new Sky();
   private static boolean has;
   /** 0..1: how much of the mountain's own air applies; eases in on arrival and out on leaving. */
   public static float presence;
   public static float temp = 10.0F;
   public static float cloud;
   public static float precip;
   public static int kind;
   public static float wind;
   public static float gust;
   public static float overcast;
   /** 0..1: how much the air itself hides. */
   public static float murk;
   /** Rain seen recently enough for a bow to stand in it. */
   public static float moist;
   public static boolean exposed;
   public static long ticks;
   /** Read by the Level mixin on the client; below zero means vanilla weather is left alone. */
   public static volatile float rainOverride = -1.0F;
   public static volatile float thunderOverride = -1.0F;
   /** True while the mountain draws its own precipitation and vanilla's must not be drawn on top. */
   public static volatile boolean hideVanillaRain;
   public static volatile float rawRain;
   public static volatile float rawThunder;
   private static float vanillaRain;

   private Air() {
   }

   public static void apply(Sky s) {
      goal.copy(s);
      if (!has) {
         sky.copy(s);
         has = true;
      }
   }

   public static void reset() {
      has = false;
      presence = 0.0F;
      cloud = precip = murk = moist = overcast = 0.0F;
      rainOverride = thunderOverride = -1.0F;
      hideVanillaRain = false;
   }

   public static boolean active() {
      return presence > 0.01F;
   }

   /** @param rain vanilla rain level as the server sent it, before any override */
   public static void tick(double y, boolean sees, float rain) {
      ticks++;
      exposed = sees;
      vanillaRain = rain;
      boolean on = ClientState.on && has && goal.mode != 2;
      if (!ClientState.on) {
         has = false;
      }

      presence = Mth.clamp(presence + (on ? 0.02F : -0.02F), 0.0F, 1.0F);
      if (presence <= 0.0F) {
         rainOverride = thunderOverride = -1.0F;
         hideVanillaRain = false;
         cloud = precip = murk = overcast = 0.0F;
         moist *= 0.99F;
         return;
      }

      sky.ease(goal, 0.03F);
      float t = (float)ticks;
      gust = 0.75F + 0.25F * Mth.sin(t * 0.071F) + 0.2F * Mth.sin(t * 0.193F + 1.7F) * sky.wind;
      temp = sky.tempAt(y) + (sees ? 0.0F : 3.0F);
      cloud = sky.inCloud(y) * presence;
      precip = sky.precipAt(y) * presence;
      kind = sky.precipKind(y);
      wind = sky.windAt(y) * gust * (sees ? 1.0F : 0.3F);
      overcast = sky.overcastAt(y) * presence;
      float falling = precip * (kind == Sky.SNOW ? 0.5F + 0.45F * sky.wind : 0.3F);
      float haze = Math.max(0.0F, sky.humidity - 0.6F) * 0.25F;
      float goalMurk = Math.max(cloud * 0.93F, Math.max(falling, haze * presence)) * (sees ? 1.0F : 0.45F);
      murk += (goalMurk - murk) * 0.05F;
      moist = Math.max(moist * 0.9992F, kind == Sky.RAIN ? Math.min(1.0F, precip * 2.5F) : 0.0F);
      // the mountain's sky replaces or joins vanilla's: the closed share darkens the world the way rain would
      float mine = overcast * (0.55F + 0.45F * sky.precip);
      float want = sky.mode == 0 ? mine : Math.max(mine, rain);
      rainOverride = Mth.lerp(presence, rain, want);
      thunderOverride = sky.mode == 0 ? sky.storm * presence : -1.0F;
      hideVanillaRain = sky.mode == 0 || precip > 0.02F;
   }

   public static float vanillaRain() {
      return vanillaRain;
   }
}
