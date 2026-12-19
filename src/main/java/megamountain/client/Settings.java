package megamountain.client;

import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.Builder;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.EnumValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

/** Client settings: one quality switch, and under CUSTOM every cost on its own. */
public final class Settings {
   private static final Builder B = new Builder();
   public static final EnumValue<Quality> QUALITY = B.comment(
         "Overall cost of the mountain atmosphere: LOW, MEDIUM, HIGH, ULTRA, or CUSTOM to use the values in the custom section."
      )
      .defineEnum("quality", Quality.HIGH);
   public static final BooleanValue PRECIPITATION;
   public static final BooleanValue CLOUDS;
   public static final BooleanValue FOG;
   public static final BooleanValue LIGHTING;
   public static final BooleanValue SKY;
   public static final BooleanValue LENS;
   public static final BooleanValue BREATH;
   public static final BooleanValue MOTION;
   public static final BooleanValue CLIMB_CAMERA;
   public static final DoubleValue CLIMB_DISTANCE;
   public static final DoubleValue WEATHER_VOLUME;
   public static final DoubleValue AMBIENCE_VOLUME;
   public static final DoubleValue PARTICLES;
   public static final IntValue SHEETS;
   public static final IntValue RANGE;
   public static final IntValue SKY_DETAIL;
   public static final IntValue PARTICLE_CAP;
   public static final ModConfigSpec SPEC;

   static {
      B.push("weather");
      PRECIPITATION = B.comment("Draw the mountain's snow, rain and sleet.").define("precipitation", true);
      CLOUDS = B.comment("Draw the cloud deck, the high cloud and the summit banner.").define("clouds", true);
      FOG = B.comment("Let cloud, snowfall and damp air shorten the view.").define("fog", true);
      LIGHTING = B.comment("Colour the light: storm grey, alpenglow, moonlit snow and passing cloud shadows.").define("lighting", true);
      B.pop();
      B.push("effects");
      SKY = B.comment("Halos, sundogs, rainbows, alpenglow, aurora and meteor showers.").define("skyPhenomena", true);
      LENS = B.comment("Condensation, droplets, frost and snow on worn goggles.").define("goggleLens", true);
      BREATH = B.comment("Visible breath in cold air.").define("breath", true);
      MOTION = B.comment("Small life in the scene: drifting mist, ice glints, meltwater and wind in the leaves.").define("ambientMotion", true);
      CLIMB_CAMERA = B.comment("In third person, pull the camera back while climbing so the whole climber and the holds are in frame.")
         .define("climbCamera", true);
      CLIMB_DISTANCE = B.comment("Third-person camera distance while climbing.").defineInRange("climbCameraDistance", 6.5, 4.0, 12.0);
      B.pop();
      B.push("audio");
      WEATHER_VOLUME = B.comment("Volume of rain, sleet and storm air.").defineInRange("weatherVolume", 1.0, 0.0, 1.0);
      AMBIENCE_VOLUME = B.comment("Volume of high-altitude wind and the quiet inside cloud.").defineInRange("ambienceVolume", 1.0, 0.0, 1.0);
      B.pop();
      B.push("custom");
      PARTICLES = B.comment("Particle density when quality is CUSTOM. 1 is HIGH.").defineInRange("particleDensity", 1.0, 0.0, 2.0);
      SHEETS = B.comment("Sheets the cloud deck is built from when quality is CUSTOM.").defineInRange("cloudSheets", 6, 1, 12);
      RANGE = B.comment("How far clouds are drawn, in blocks, when quality is CUSTOM.").defineInRange("cloudRange", 448, 96, 1024);
      SKY_DETAIL = B.comment("Detail of sky phenomena when quality is CUSTOM: 1 to 3.").defineInRange("skyDetail", 3, 1, 3);
      B.pop();
      B.push("performance");
      PARTICLE_CAP = B.comment("Hard limit on weather particles spawned per tick, whatever the quality.").defineInRange("maxParticlesPerTick", 90, 0, 400);
      B.pop();
      SPEC = B.build();
   }

   private Settings() {
   }

   public static enum Quality {
      LOW(0.35F, 2, 192, 1),
      MEDIUM(0.7F, 4, 320, 2),
      HIGH(1.0F, 6, 448, 3),
      ULTRA(1.5F, 9, 640, 3),
      CUSTOM(1.0F, 6, 448, 3);

      final float particles;
      final int sheets;
      final int range;
      final int sky;

      private Quality(float particles, int sheets, int range, int sky) {
         this.particles = particles;
         this.sheets = sheets;
         this.range = range;
         this.sky = sky;
      }
   }

   private static Quality quality() {
      return SPEC.isLoaded() ? QUALITY.get() : Quality.HIGH;
   }

   private static boolean on(BooleanValue v) {
      return !SPEC.isLoaded() || v.get();
   }

   public static float particles() {
      Quality q = quality();
      return q == Quality.CUSTOM ? PARTICLES.get().floatValue() : q.particles;
   }

   public static int sheets() {
      Quality q = quality();
      return q == Quality.CUSTOM ? SHEETS.get() : q.sheets;
   }

   public static int range() {
      Quality q = quality();
      return q == Quality.CUSTOM ? RANGE.get() : q.range;
   }

   public static int skyDetail() {
      Quality q = quality();
      return q == Quality.CUSTOM ? SKY_DETAIL.get() : q.sky;
   }

   public static int particleCap() {
      return SPEC.isLoaded() ? PARTICLE_CAP.get() : 90;
   }

   public static boolean precipitation() {
      return on(PRECIPITATION);
   }

   public static boolean clouds() {
      return on(CLOUDS);
   }

   public static boolean fog() {
      return on(FOG);
   }

   public static boolean lighting() {
      return on(LIGHTING);
   }

   public static boolean sky() {
      return on(SKY);
   }

   public static boolean lens() {
      return on(LENS);
   }

   public static boolean breath() {
      return on(BREATH);
   }

   public static boolean motion() {
      return on(MOTION);
   }

   public static boolean climbCamera() {
      return on(CLIMB_CAMERA);
   }

   public static float climbDistance() {
      return SPEC.isLoaded() ? CLIMB_DISTANCE.get().floatValue() : 6.5F;
   }

   public static float weatherVolume() {
      return SPEC.isLoaded() ? WEATHER_VOLUME.get().floatValue() : 1.0F;
   }

   public static float ambienceVolume() {
      return SPEC.isLoaded() ? AMBIENCE_VOLUME.get().floatValue() : 1.0F;
   }
}
