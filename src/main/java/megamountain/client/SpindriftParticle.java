package megamountain.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

public class SpindriftParticle extends TextureSheetParticle {
   private final float peakAlpha;

   protected SpindriftParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites) {
      super(level, x, y, z);
      this.xd = vx;
      this.yd = vy;
      this.zd = vz;
      this.lifetime = 24 + this.random.nextInt(24);
      this.quadSize = 0.06F + this.random.nextFloat() * 0.07F;
      this.peakAlpha = 0.55F + this.random.nextFloat() * 0.4F;
      this.alpha = 0.0F;
      this.roll = this.oRoll = (float)Math.atan2(vy, Math.sqrt(vx * vx + vz * vz)) * -1.0F;
      this.pickSprite(sprites);
   }

   @Override
   public void tick() {
      this.xo = this.x;
      this.yo = this.y;
      this.zo = this.z;
      if (this.age++ < this.lifetime && !this.onGround) {
         float life = (float)this.age / (float)this.lifetime;
         this.alpha = this.peakAlpha * Math.min(1.0F, Math.min(life * 6.0F, (1.0F - life) * 4.0F));
         this.xd = this.xd + (double)((this.random.nextFloat() - 0.5F) * 0.02F);
         this.zd = this.zd + (double)((this.random.nextFloat() - 0.5F) * 0.02F);
         this.move(this.xd, this.yd, this.zd);
      } else {
         this.remove();
      }
   }

   @Override
   public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
   }

   public static class Provider implements ParticleProvider<SimpleParticleType> {
      private final SpriteSet sprites;

      public Provider(SpriteSet sprites) {
         this.sprites = sprites;
      }

      public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
         return new SpindriftParticle(level, x, y, z, vx, vy, vz, this.sprites);
      }
   }
}
