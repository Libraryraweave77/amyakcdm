package megamountain.mixin;

import megamountain.atmos.Air;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The mountain draws what falls on it; vanilla's rain columns and splashes would only be a second, wrong weather. */
@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
   @Inject(method = "renderSnowAndRain", at = @At("HEAD"), cancellable = true, require = 0)
   private void megamountain$noRain(LightTexture light, float partial, double x, double y, double z, CallbackInfo ci) {
      if (Air.hideVanillaRain) {
         ci.cancel();
      }
   }

   @Inject(method = "tickRain", at = @At("HEAD"), cancellable = true, require = 0)
   private void megamountain$noSplash(Camera camera, CallbackInfo ci) {
      if (Air.hideVanillaRain) {
         ci.cancel();
      }
   }
}
