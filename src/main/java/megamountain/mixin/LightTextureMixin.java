package megamountain.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import megamountain.client.Light;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.LightTexture;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Colours the light map: the one place where daylight, storm light and moonlight can differ without a shader. */
@Mixin(LightTexture.class)
public abstract class LightTextureMixin {
   @WrapOperation(
      method = "updateLightTexture",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/renderer/DimensionSpecialEffects;adjustLightmapColors(Lnet/minecraft/client/multiplayer/ClientLevel;FFFFIILorg/joml/Vector3f;)V"
      ),
      require = 0
   )
   private void megamountain$light(
      DimensionSpecialEffects effects,
      ClientLevel level,
      float partial,
      float skyDarken,
      float blockRed,
      float skyLight,
      int block,
      int sky,
      Vector3f colors,
      Operation<Void> original
   ) {
      original.call(effects, level, partial, skyDarken, blockRed, skyLight, block, sky, colors);
      Light.tint(block, sky, colors);
   }
}
