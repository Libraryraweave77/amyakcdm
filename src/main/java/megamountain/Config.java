package megamountain;

import megamountain.shape.Mountains;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.Builder;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.EnumValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;

public final class Config {
   private static final Builder B = new Builder();
   public static final DoubleValue CHANCE = B.comment("Chance that a 4096x4096 block region contains a mega mountain.")
      .defineInRange("mountainChance", 0.65, 0.0, 1.0);
   public static final IntValue MIN_PEAK = B.comment("Lowest summit altitude (Y). The overworld build limit shipped with this mod is Y=1536.")
      .defineInRange("minPeakY", 800, 300, 1990);
   public static final IntValue MAX_PEAK = B.comment("Highest summit altitude (Y). Summits are always kept below the world's build limit.")
      .defineInRange("maxPeakY", 1450, 300, 1990);
   public static final BooleanValue NEAR_ORIGIN = B.comment("Always place a mountain in the region x 0..4095, z 0..4095 so one is close to spawn.")
      .define("guaranteeNearOrigin", true);
   public static final BooleanValue THIN_AIR = B.comment("Thin air: altitude sickness above Camp III unless acclimatized or wearing an Oxygen Mask.")
      .define("thinAir", true);
   public static final BooleanValue COLD = B.comment("Cold: players above the snowline freeze at night, in snowfall and in the death zone without insulation.")
      .define("cold", true);
   public static final BooleanValue WEATHER = B.comment("Mountain weather hazards: wind gusts, blizzard lightning and snow blindness.")
      .define("weatherHazards", true);
   public static final BooleanValue STAMINA = B.comment(
         "Stamina: climbing tires the arms, faster in thin air and storms. Rest on the ground or hanging beside a Piton."
      )
      .define("stamina", true);
   public static final BooleanValue ENCUMBRANCE = B.comment(
         "Encumbrance: a load over 18 kg (36 kg with a Hiking Backpack) tires the arms faster on a wall and slows walking on a mountain."
      )
      .define("encumbrance", true);
   public static final BooleanValue HAZARDS = B.comment("Objective hazards: avalanches, rockfall, falling ice, collapsing snow bridges and slips on bare ice.")
      .define("objectiveHazards", true);
   public static final BooleanValue FALLS = B.comment(
         "Falls: a slip on steep ground becomes a slide that has to be stopped with the axe, landings are as hard as the ground, and hard ones leave injuries."
      )
      .define("falls", true);
   public static final EnumValue<Config.Difficulty> DIFFICULTY = B.comment(
         "How hard the mountain is: CASUAL, STANDARD or EXPEDITION. Also set in game with /megamountain difficulty."
      )
      .defineEnum("difficulty", Config.Difficulty.STANDARD);
   public static final EnumValue<Config.WeatherMode> WEATHER_MODE = B.comment(
         "Who owns the weather on a mountain. MEGAMOUNTAINS_ONLY: the mountain's own weather replaces vanilla rain and thunder there.",
         "VANILLA_COMPATIBLE: vanilla rain and thunder feed the mountain's weather and both are shown.",
         "VANILLA_ONLY: no mountain sky, clouds or precipitation; only the 1.15 hazards and their fog remain.",
         "Away from mountains vanilla weather is never touched."
      )
      .defineEnum("weatherMode", Config.WeatherMode.MEGAMOUNTAINS_ONLY);
   public static final ModConfigSpec.ConfigValue<String> WEATHER_DIMENSION = B.comment(
         "The only dimension in which mountain weather runs. Mountains generate in the overworld."
      )
      .define("weatherDimension", "minecraft:overworld");
   public static final IntValue PITON_RELEASE = B.comment(
         "The rope unclips itself from a Piton once the climber's feet are this many blocks above it, so the next Piton or the partner takes over. 0 keeps it clipped."
      )
      .defineInRange("pitonReleaseHeight", 3, 0, 40);
   public static final IntValue RADIO_RANGE = B.comment(
         "How far, in blocks, a walkie-talkie carries with nothing in the way. Mountain between two sets and bad weather shorten it. Voice needs Simple Voice Chat."
      )
      .defineInRange("radioRange", 1000, 50, 10000);
   public static final ModConfigSpec SPEC = B.build();
   private static final Mountains.Params DEFAULT = new Mountains.Params(0.65, 800, 1450, true);

   private Config() {
   }

   public static Config.Difficulty difficulty() {
      return SPEC.isLoaded() ? DIFFICULTY.get() : Config.Difficulty.STANDARD;
   }

   public static float hazard() {
      return difficulty().hazard;
   }

   public static float drain() {
      return difficulty().drain;
   }

   public static float harm() {
      return difficulty().harm;
   }

   public static Mountains.Params params() {
      return !SPEC.isLoaded() ? DEFAULT : new Mountains.Params(CHANCE.get(), MIN_PEAK.get(), MAX_PEAK.get(), NEAR_ORIGIN.get());
   }

   /** Weather mode as sent to clients: 0 mountain only, 1 with vanilla, 2 vanilla only. */
   public static int weatherMode(net.minecraft.world.level.Level level) {
      if (!SPEC.isLoaded()) {
         return 0;
      } else {
         return level.dimension().location().toString().equals(WEATHER_DIMENSION.get()) ? WEATHER_MODE.get().ordinal() : 2;
      }
   }

   public static enum WeatherMode {
      MEGAMOUNTAINS_ONLY,
      VANILLA_COMPATIBLE,
      VANILLA_ONLY;
   }

   public static enum Difficulty {
      CASUAL(0.4F, 0.6F, 0.6F),
      STANDARD(1.0F, 1.0F, 1.0F),
      EXPEDITION(1.8F, 1.35F, 1.5F);

      public final float hazard;
      public final float drain;
      public final float harm;

      private Difficulty(float hazard, float drain, float harm) {
         this.hazard = hazard;
         this.drain = drain;
         this.harm = harm;
      }
   }
}
