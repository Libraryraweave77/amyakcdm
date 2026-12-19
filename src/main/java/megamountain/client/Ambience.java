package megamountain.client;

import megamountain.ClientState;
import megamountain.atmos.Air;
import megamountain.atmos.Sky;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * What the air sounds like where the listener stands: rain below the freezing level, the thin high roar of wind on an
 * exposed ridge, far thunder inside a storm. Cloud and falling snow swallow sound, so everything is quieter in murk.
 */
final class Ambience {
   private static LoopSound rain;
   private static LoopSound high;
   private static int thunderIn = 400;

   private Ambience() {
   }

   static void reset() {
      rain = high = null;
   }

   private static float hush() {
      return 1.0F - Air.murk * 0.45F;
   }

   static void tick(Minecraft mc, LocalPlayer player) {
      if (Air.active()) {
         if ((rain == null || rain.done()) && Settings.weatherVolume() > 0.0F) {
            rain = new LoopSound(SoundEvents.WEATHER_RAIN, SoundSource.WEATHER, () -> {
               if (!Air.active()) {
                  return null;
               } else {
                  float wet = Air.kind == Sky.RAIN ? 1.0F : (Air.kind == Sky.SLEET ? 0.6F : 0.0F);
                  return Air.precip * wet * (Air.exposed ? 0.7F : 0.28F) * Settings.weatherVolume();
               }
            });
            mc.getSoundManager().play(rain);
         }

         if ((high == null || high.done()) && Settings.ambienceVolume() > 0.0F) {
            high = new LoopSound(SoundEvents.ELYTRA_FLYING, SoundSource.AMBIENT, () -> {
               if (!Air.active()) {
                  return null;
               } else {
                  // only above the snowline does the wind have this empty, tearing note
                  float alt = ClientState.zone >= 1 ? 0.5F + 0.25F * (float)Math.min(2, ClientState.zone - 1) : 0.0F;
                  return Math.max(0.0F, Air.wind - 0.3F) * alt * (Air.exposed ? 0.5F : 0.12F) * hush() * Settings.ambienceVolume();
               }
            });
            mc.getSoundManager().play(high);
         }

         if (Air.sky.storm > 0.45F && --thunderIn <= 0) {
            thunderIn = 500 + player.getRandom().nextInt(700);
            mc.getSoundManager()
               .play(
                  SimpleSoundInstance.forUI(
                     SoundEvents.LIGHTNING_BOLT_THUNDER, 0.5F + player.getRandom().nextFloat() * 0.2F, 0.3F * Air.sky.storm * hush() * Settings.weatherVolume()
                  )
               );
         }
      }
   }
}
