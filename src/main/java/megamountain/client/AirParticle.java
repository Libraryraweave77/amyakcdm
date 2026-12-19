package megamountain.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Rain streaks, drifting mist, breath and ice glints: one particle, four behaviours. */
public class AirParticle extends TextureSheetParticle {
   static final int RAIN = 0;
   static final int MIST = 1;
   static final int BREATH = 2;
   static final int GLINT = 3;
   private final int kind;
   private final float peak;
   private final float size;

   protected AirParticle(ClientLevel level, double x, double y, double z, double vx, double vy, double vz, SpriteSet sprites, int kind) {
      super(level, x, y, z);
      this.kind = kind;
      this.xd = vx;
      this.yd = vy;
      this.zd = vz;
      this.pickSprite(sprites);
      this.alpha = 0.0F;
      switch (kind) {
         case RAIN:
            this.lifetime = 16;
            this.size = 0.11F + this.random.nextFloat() * 0.05F;
            this.peak = 0.5F + this.random.nextFloat() * 0.3F;
            // a streak leans the way it travels
            this.roll = this.oRoll = (float)Math.atan2(Math.sqrt(vx * vx + vz * vz), -vy) * (this.random.nextBoolean() ? 0.5F : -0.5F);
            break;
         case MIST:
            this.lifetime = 70 + this.random.nextInt(50);
            this.size = 1.6F + this.random.nextFloat() * 2.2F;
            this.peak = 0.07F + this.random.nextFloat() * 0.07F;
            this.roll = this.oRoll = this.random.nextFloat() * 6.28F;
            this.hasPhysics = false;
            float cloud = Math.max(Light.top.x, 0.2F);
            this.setColor(Math.min(1.0F, cloud), Math.min(1.0F, Math.max(Light.top.y, 0.21F)), Math.min(1.0F, Math.max(Light.top.z, 0.24F)));
            break;
         case BREATH:
            this.lifetime = 16 + this.random.nextInt(8);
            this.size = 0.07F + this.random.nextFloat() * 0.04F;
            this.peak = 0.2F + this.random.nextFloat() * 0.1F;
            this.roll = this.oRoll = this.random.nextFloat() * 6.28F;
            this.hasPhysics = false;
            break;
         default:
            this.lifetime = 5 + this.random.nextInt(7);
            this.size = 0.035F + this.random.nextFloat() * 0.035F;
            this.peak = 0.9F;
            this.hasPhysics = false;
      }

      this.quadSize = this.size;
   }

   @Override
   public void tick() {
      this.xo = this.x;
      this.yo = this.y;
      this.zo = this.z;
      if (this.age++ < this.lifetime && !this.onGround) {
         float life = (float)this.age / (float)this.lifetime;
         switch (this.kind) {
            case RAIN:
               this.alpha = this.peak * Math.min(1.0F, life * 8.0F);
               break;
            case MIST:
               this.alpha = this.peak * Math.min(1.0F, Math.min(life * 4.0F, (1.0F - life) * 3.0F));
               this.quadSize = this.size * (1.0F + life * 0.5F);
               break;
            case BREATH:
               this.alpha = this.peak * (1.0F - life) * Math.min(1.0F, life * 6.0F);
               this.quadSize = this.size * (1.0F + life * 4.5F);
               this.xd *= 0.9;
               this.zd *= 0.9;
               this.yd = this.yd * 0.9 + 0.002;
               break;
            default:
               this.alpha = this.peak * (float)Math.sin((double)life * Math.PI);
         }

         this.move(this.xd, this.yd, this.zd);
      } else {
         this.remove();
      }
   }

   @Override
   protected int getLightColor(float partial) {
      // a glint is the sun itself; it does not sit in the shade of the block it flashes on
      return this.kind == GLINT ? 15728880 : super.getLightColor(partial);
   }

   @Override
   public ParticleRenderType getRenderType() {
      return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
   }

   public static class Provider implements ParticleProvider<SimpleParticleType> {
      private final SpriteSet sprites;
      private final int kind;

      public Provider(SpriteSet sprites, int kind) {
         this.sprites = sprites;
         this.kind = kind;
      }

      public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double vx, double vy, double vz) {
         return new AirParticle(level, x, y, z, vx, vy, vz, this.sprites, this.kind);
      }
   }
}
