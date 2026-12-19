package megamountain.mixin;

import megamountain.atmos.Air;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** On a mountain the client's sky follows the mountain's weather; the server's levels are never touched. */
@Mixin(Level.class)
public abstract class LevelMixin {
   @Shadow
   @Final
   public boolean isClientSide;

   @Inject(method = "getRainLevel", at = @At("RETURN"), cancellable = true)
   private void megamountain$rain(float partial, CallbackInfoReturnable<Float> cir) {
      if (this.isClientSide) {
         Air.rawRain = cir.getReturnValueF();
         float o = Air.rainOverride;
         if (o >= 0.0F) {
            cir.setReturnValue(o);
         }
      }
   }

   @Inject(method = "getThunderLevel", at = @At("RETURN"), cancellable = true)
   private void megamountain$thunder(float partial, CallbackInfoReturnable<Float> cir) {
      if (this.isClientSide) {
         float o = Air.thunderOverride;
         if (o >= 0.0F) {
            cir.setReturnValue(o * Math.max(0.0F, Air.rainOverride));
         }
      }
   }
}
