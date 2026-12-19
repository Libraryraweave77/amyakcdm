package megamountain.client;

import java.util.function.Supplier;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance.Attenuation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

public class LoopSound extends AbstractTickableSoundInstance {
   private final Supplier<Float> target;

   public LoopSound(SoundEvent sound, SoundSource source, Supplier<Float> target) {
      super(sound, source, SoundInstance.createUnseededRandom());
      this.target = target;
      this.looping = true;
      this.delay = 0;
      this.volume = 0.001F;
      this.relative = true;
      this.attenuation = Attenuation.NONE;
   }

   @Override
   public boolean canStartSilent() {
      return true;
   }

   @Override
   public void tick() {
      Float want = this.target.get();
      if (want == null) {
         this.volume -= 0.02F;
         if (this.volume <= 0.001F) {
            this.stop();
         }
      } else {
         this.volume = this.volume + (want - this.volume) * 0.06F;
      }
   }

   public boolean done() {
      return this.isStopped();
   }
}
