package megamountain.client;

import megamountain.ClientState;
import megamountain.ModBlocks;
import megamountain.ModItems;
import megamountain.atmos.Air;
import megamountain.atmos.Sky;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;

/**
 * Everything the air carries past the camera: what falls, the mist of the cloud one stands in, breath, and the small
 * motion of a living slope. All of it is local and budgeted; nothing here is sent anywhere.
 */
final class Weatherfall {
   private static final MutableBlockPos POS = new MutableBlockPos();
   private static float carry;
   private static float mistCarry;

   private Weatherfall() {
   }

   static void tick(Minecraft mc, ClientLevel level, LocalPlayer player) {
      if (Air.active()) {
         float density = Settings.particles();
         int budget = Settings.particleCap();
         Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
         RandomSource r = level.random;
         Sky sky = Air.sky;
         float wind = sky.windAt(cam.y) * Air.gust;
         double wx = Math.cos((double)sky.windAngle);
         double wz = Math.sin((double)sky.windAngle);
         if (Settings.precipitation() && density > 0.0F) {
            budget -= falling(level, cam, r, sky, wind, wx, wz, density, budget);
         }

         if (Settings.motion() && density > 0.0F && budget > 0) {
            mist(level, cam, r, wind, wx, wz, density);
            if (player.tickCount % 2 == 0) {
               surface(level, cam, r, sky, wind, wx, wz);
            }
         }

         if (Settings.breath()) {
            breath(mc, level, player, sky, wind, wx, wz);
         }
      }
   }

   private static int falling(ClientLevel level, Vec3 cam, RandomSource r, Sky sky, float wind, double wx, double wz, float density, int budget) {
      float p = sky.precipAt(cam.y) * Air.presence;
      if (p < 0.01F) {
         carry = 0.0F;
         return 0;
      } else {
         int kind = sky.precipKind(cam.y);
         carry += p * (kind == Sky.SNOW ? 46.0F : (kind == Sky.SLEET ? 36.0F : 30.0F)) * density;
         int count = Math.min((int)carry, budget);
         carry -= (float)(int)carry;

         for (int i = 0; i < count; i++) {
            boolean rain = kind == Sky.RAIN || kind == Sky.SLEET && (i & 1) == 0;
            // snow rides the wind almost flat in a storm; rain only leans
            double speed = rain ? (double)wind * 0.3 : 0.04 + (double)wind * 0.85;
            double fall = rain ? -0.8 - r.nextDouble() * 0.25 : -(0.13 - 0.07 * (double)Math.min(1.0F, wind)) * (0.7 + r.nextDouble() * 0.6);
            double vx = wx * speed;
            double vz = wz * speed;
            double spread = rain ? 18.0 : 26.0;
            double lead = rain ? 3.0 : 9.0;
            double x = cam.x + (r.nextDouble() - 0.5) * spread - vx * lead;
            double z = cam.z + (r.nextDouble() - 0.5) * spread - vz * lead;
            double y = cam.y + (rain ? 2.0 + r.nextDouble() * 8.0 : -3.0 + r.nextDouble() * 11.0);
            POS.set(x, 0.0, z);
            if (!(y < (double)level.getHeight(Types.MOTION_BLOCKING, POS.getX(), POS.getZ()))) {
               level.addParticle(
                  rain ? ModBlocks.RAIN.get() : ModBlocks.SPINDRIFT.get(), x, y, z, vx * (0.8 + r.nextDouble() * 0.4), fall, vz * (0.8 + r.nextDouble() * 0.4)
               );
            }
         }

         return count;
      }
   }

   /** Inside the deck the cloud is not a flat grey: rags of it come past on the wind. */
   private static void mist(ClientLevel level, Vec3 cam, RandomSource r, float wind, double wx, double wz, float density) {
      float thick = Math.max(Air.cloud, Air.murk * 0.6F);
      if (thick > 0.12F) {
         mistCarry += thick * 0.55F * density;
         if (mistCarry >= 1.0F) {
            mistCarry--;
            double v = 0.02 + (double)wind * 0.22;
            double x = cam.x + (r.nextDouble() - 0.5) * 22.0 - wx * v * 30.0;
            double z = cam.z + (r.nextDouble() - 0.5) * 22.0 - wz * v * 30.0;
            double y = cam.y - 3.0 + r.nextDouble() * 8.0;
            POS.set(x, y, z);
            if (level.getBlockState(POS).isAir()) {
               level.addParticle(ModBlocks.MIST.get(), x, y, z, wx * v, (r.nextDouble() - 0.5) * 0.01, wz * v);
            }
         }
      }
   }

   /** One look at one random spot of ground a tick: a glint on sunlit snow, a drip from thawing ice, leaves in a gust. */
   private static void surface(ClientLevel level, Vec3 cam, RandomSource r, Sky sky, float wind, double wx, double wz) {
      double x = cam.x + (r.nextDouble() - 0.5) * 30.0;
      double z = cam.z + (r.nextDouble() - 0.5) * 30.0;
      POS.set(x, 0.0, z);
      int top = level.getHeight(Types.MOTION_BLOCKING, POS.getX(), POS.getZ());
      if (!(Math.abs((double)top - cam.y) > 16.0)) {
         POS.setY(top - 1);
         BlockState state = level.getBlockState(POS);
         boolean sunny = Light.day > 0.6F && Air.overcast < 0.45F && Light.shade < 0.4F;
         float temp = sky.tempAt((double)top);
         if (state.is(BlockTags.SNOW) || state.is(BlockTags.ICE)) {
            if (sunny) {
               level.addParticle(ModBlocks.GLINT.get(), x, (double)top + 0.03, z, 0.0, 0.0, 0.0);
               if (temp > 1.0F && state.is(BlockTags.ICE) && r.nextInt(4) == 0) {
                  level.addParticle(ParticleTypes.FALLING_WATER, x, (double)top + 0.05, z, 0.0, 0.0, 0.0);
               }
            }

            // loose snow lifts off the surface and runs with the wind
            if (wind > 0.45F && state.is(BlockTags.SNOW) && r.nextFloat() < wind) {
               for (int i = 0; i < 3; i++) {
                  level.addParticle(
                     ModBlocks.SPINDRIFT.get(), x + r.nextDouble(), (double)top + 0.1 + r.nextDouble() * 0.4, z + r.nextDouble(), wx * (double)wind * 0.7, 0.02, wz * (double)wind * 0.7
                  );
               }
            }
         } else if (state.is(BlockTags.LEAVES) && wind > 0.35F && r.nextFloat() < wind * 0.5F) {
            level.addParticle(
               new BlockParticleOption(ParticleTypes.FALLING_DUST, state), x, (double)top - 0.2, z, wx * (double)wind * 0.5, -0.02, wz * (double)wind * 0.5
            );
         }

         // diamond dust: in still, very cold, clear air the moisture freezes out as drifting crystals
         if (sunny && sky.tempAt(cam.y) < -16.0F && sky.humidity > 0.3F && wind < 0.4F) {
            level.addParticle(
               ModBlocks.GLINT.get(), cam.x + (r.nextDouble() - 0.5) * 12.0, cam.y + (r.nextDouble() - 0.3) * 6.0, cam.z + (r.nextDouble() - 0.5) * 12.0, 0.0, -0.01, 0.0
            );
         }
      }
   }

   private static void breath(Minecraft mc, ClientLevel level, LocalPlayer local, Sky sky, float wind, double wx, double wz) {
      for (AbstractClientPlayer p : level.players()) {
         if (!(p.distanceToSqr(local) > 576.0) && !p.isSpectator() && !p.isUnderWater() && !(sky.tempAt(p.getY()) > 3.0F)) {
            if (!ModItems.isMask(p.getItemBySlot(EquipmentSlot.HEAD))) {
               boolean hard = p.isSprinting() || ClimbAnim.climbing(p) || p == local && ClientState.stamina < 50.0F;
               int period = hard ? 34 : 70;
               int phase = (p.tickCount + p.getId() * 13) % period;
               if (phase < 6 && (phase & 1) == 0) {
                  boolean first = p == local && mc.options.getCameraType() == CameraType.FIRST_PERSON;
                  Vec3 look = p.getViewVector(1.0F);
                  Vec3 at = p.getEyePosition().add(look.scale(first ? 0.55 : 0.3)).add(0.0, first ? -0.22 : -0.14, 0.0);
                  level.addParticle(
                     ModBlocks.BREATH.get(),
                     at.x,
                     at.y,
                     at.z,
                     look.x * 0.035 + wx * (double)wind * 0.06 + p.getDeltaMovement().x,
                     look.y * 0.02 + 0.004,
                     look.z * 0.035 + wz * (double)wind * 0.06 + p.getDeltaMovement().z
                  );
               }
            }
         }
      }
   }
}
