package megamountain;

import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Falls {
   public static final int ICE = 0;
   public static final int SNOW = 1;
   public static final int POWDER = 2;
   public static final int SCREE = 3;
   public static final int ROCK = 4;
   public static final int SOFT = 5;
   public static final int LEG = 0;
   public static final int ARM = 1;
   public static final int HEAD = 2;
   public static final int SLIDING = 0;
   public static final int ENDED = 1;
   public static final int ARRESTED = 2;
   public static final int IMPACT = 3;
   private static final double[] FRICTION = new double[]{0.05, 0.3, 0.5, 0.55, 0.62, 0.75};
   private static final double[] BITE = new double[]{0.03, 0.045, 0.045, 0.02, 0.008, 0.03};
   private static final double[] HEELS = new double[]{0.0, 0.004, 0.01, 0.004, 0.0, 0.004};
   private static final float[] ABRASION = new float[]{1.0F, 0.3F, 0.0F, 2.0F, 2.5F, 1.5F};
   private static final float[] LANDING = new float[]{1.0F, 0.6F, 0.35F, 0.9F, 1.2F, 1.0F};
   private static final WeakHashMap<ServerPlayer, Falls.Fall> FALLS = new WeakHashMap<>();

   static Falls.Fall of(ServerPlayer p) {
      Falls.Fall f = FALLS.computeIfAbsent(p, k -> new Falls.Fall());
      if (!f.loaded) {
         Injuries.load(f.body, MountainEvents.saved(p));
         f.x = f.secX = p.getX();
         f.z = f.secZ = p.getZ();
         f.loaded = true;
      }

      return f;
   }

   private static boolean on() {
      return Config.SPEC.isLoaded() && Config.FALLS.get();
   }

   static int kind(BlockState st) {
      if (st.is(Blocks.POWDER_SNOW)) {
         return 2;
      } else if (st.is(Blocks.SNOW)) {
         return st.getValue(SnowLayerBlock.LAYERS) >= 3 ? 2 : 1;
      } else if (st.is(Blocks.SNOW_BLOCK)) {
         return 1;
      } else if (MountainEvents.icy(st) || st.is(Blocks.FROSTED_ICE)) {
         return 0;
      } else if (!st.is(Blocks.GRAVEL) && !st.is(BlockTags.SAND)) {
         return !st.is(BlockTags.DIRT) && !st.is(BlockTags.LEAVES) && !st.is(BlockTags.WOOL) && !st.is(Blocks.HAY_BLOCK) ? 4 : 5;
      } else {
         return 3;
      }
   }

   static BlockState support(Level level, Entity e) {
      BlockState feet = level.getBlockState(BlockPos.containing(e.getX(), e.getY() + 0.05, e.getZ()));
      if (!feet.is(Blocks.SNOW) && !feet.is(Blocks.POWDER_SNOW)) {
         BlockState on = level.getBlockState(e.getOnPos());
         if (!on.isAir()) {
            return on;
         } else {
            for (double down = 0.2; down < 2.0; down += 0.9) {
               BlockState st = level.getBlockState(BlockPos.containing(e.getX(), e.getY() - down, e.getZ()));
               if (!st.isAir()) {
                  return st;
               }
            }

            return feet;
         }
      } else {
         return feet;
      }
   }

   private static double height(Level level, MutableBlockPos pos, double x, double y, double z) {
      int base = Mth.floor(y);

      for (int by = base + 2; by >= base - 5; by--) {
         pos.set(Mth.floor(x), by, Mth.floor(z));
         VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
         if (!shape.isEmpty()) {
            return Math.min(3.0, (double)by + shape.max(Axis.Y) - y);
         }
      }

      return -5.0;
   }

   public static Falls.Ground ground(Level level, Entity e) {
      Falls.Ground g = new Falls.Ground();
      MutableBlockPos pos = new MutableBlockPos();
      double x = e.getX();
      double y = e.getY();
      double z = e.getZ();
      double gx = (height(level, pos, x + 1.0, y, z) - height(level, pos, x - 1.0, y, z)) / 4.0
         + (height(level, pos, x + 2.0, y, z) - height(level, pos, x - 2.0, y, z)) / 8.0;
      double gz = (height(level, pos, x, y, z + 1.0) - height(level, pos, x, y, z - 1.0)) / 4.0
         + (height(level, pos, x, y, z + 2.0) - height(level, pos, x, y, z - 2.0)) / 8.0;
      g.steep = Math.hypot(gx, gz);
      if (g.steep > 0.01) {
         g.dx = -gx / g.steep;
         g.dz = -gz / g.steep;
      }

      g.state = support(level, e);
      g.kind = kind(g.state);
      return g;
   }

   public static boolean slides(Falls.Ground g) {
      return g.steep > FRICTION[g.kind] + 0.15;
   }

   private static double pull(Falls.Ground g, double speed) {
      double cos = 1.0 / Math.sqrt(1.0 + g.steep * g.steep);
      double sin = g.steep * cos;
      return 0.04 * (sin - FRICTION[g.kind] * cos) * cos - (g.kind == 0 ? 0.001 : 0.004) - 0.01 * speed * speed;
   }

   private static double brake(Player p, int kind, double speed) {
      double bite = MountainEvents.holdsAxe(p) ? BITE[kind] : HEELS[kind];
      if (ClientState.exhausted || ClientState.stamina < 3.0F) {
         bite *= 0.35;
      }

      return bite / (1.0 + speed * speed * 4.0);
   }

   public static void local(Player p) {
      if (!ClientState.sliding) {
         if (ClientState.slidePosed) {
            p.setForcedPose(null);
            ClientState.slidePosed = false;
         }
      } else if (p.isAlive()
         && !p.isSpectator()
         && !p.getAbilities().flying
         && !p.isFallFlying()
         && !p.isInWater()
         && !p.isPassenger()
         && !ClientState.hung
         && !MountainEvents.onRope(p)
         && ++ClientState.slideAge <= 1800) {
         Climbing.releaseAll();
         p.setForcedPose(Pose.SWIMMING);
         ClientState.slidePosed = true;
         double vx = ClientState.slideVx;
         double vz = ClientState.slideVz;
         double speed = Math.hypot(vx, vz);
         double vy = p.getDeltaMovement().y;
         boolean arrest = ClientState.arrest;
         Falls.Ground g = ground(p.level(), p);
         double moved = Math.hypot(p.getX() - p.xo, p.getZ() - p.zo);
         ClientState.slideStill = moved < 0.02 ? ClientState.slideStill + 1 : 0;
         if (ClientState.slideAge > 2 && p.horizontalCollision && moved < speed - 0.05) {
            float lost = (float)(speed - moved);
            if (lost > 0.2F) {
               PacketDistributor.sendToServer(new Net.SlideReport(3, lost, arrest));
            }

            vx = (p.getX() - p.xo) * 0.6;
            vz = (p.getZ() - p.zo) * 0.6;
            speed = Math.hypot(vx, vz);
         }

         boolean contact = p.onGround() || !g.state.isAir() && vy <= 0.05;
         if (contact) {
            if (ClientState.slideAir > 8) {
               speed *= 0.7;
            }

            ClientState.slideAir = 0;
            ClientState.slideKind = g.kind;
            double ux = speed > 0.001 ? vx / speed : g.dx;
            double uz = speed > 0.001 ? vz / speed : g.dz;
            if (g.steep > 0.05) {
               ux = ux * 0.8 + g.dx * 0.2;
               uz = uz * 0.8 + g.dz * 0.2;
               double n = Math.hypot(ux, uz);
               if (n > 0.001) {
                  ux /= n;
                  uz /= n;
               }
            }

            speed = Math.min(1.4, speed + pull(g, speed) - (arrest ? brake(p, g.kind, speed) : 0.0));
            if (speed <= 0.03 || ClientState.slideStill > 12) {
               stop(p, arrest && MountainEvents.holdsAxe(p) ? 2 : 1);
               return;
            }

            vx = ux * speed;
            vz = uz * speed;
            vy = Math.min(vy, -speed * Math.min(g.steep, 2.0) - 0.08);
         } else {
            ClientState.slideAir++;
            if (ClientState.slideStill > 40) {
               stop(p, 1);
               return;
            }
         }

         ClientState.slideVx = vx;
         ClientState.slideVz = vz;
         p.setDeltaMovement(vx, vy, vz);
         if (ClientState.slideAge % 5 == 0) {
            PacketDistributor.sendToServer(new Net.SlideReport(0, (float)speed, arrest));
         }
      } else {
         stop(p, 1);
      }
   }

   private static void stop(Player p, int state) {
      ClientState.sliding = false;
      ClientState.slidePosed = false;
      ClientState.arrest = false;
      p.setForcedPose(null);
      PacketDistributor.sendToServer(new Net.SlideReport(state, 0.0F, false));
   }

   private static void hurt(ServerPlayer p, float amount) {
      p.hurt(MountainEvents.source(p.serverLevel(), "slide"), amount);
      p.hurtMarked = false;
   }

   static void start(ServerPlayer p, Falls.Fall f, double dx, double dz, float speed, String message) {
      f.sliding = 60;
      f.age = 0;
      Logbook.count(p, "falls");
      f.arrest = false;
      f.speed = speed;
      p.setForcedPose(Pose.SWIMMING);
      PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Net.Slide(p.getId(), true, (float)(dx * (double)speed), (float)(dz * (double)speed)));
      p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.PLAYER_SMALL_FALL, SoundSource.PLAYERS, 1.0F, 0.8F);
      p.displayClientMessage(Component.translatable(message).withStyle(ChatFormatting.RED), true);
   }

   static boolean tripped(ServerPlayer p) {
      Falls.Fall f = of(p);
      return f.safe > 0 || f.sliding > 0;
   }

   static boolean warn(ServerPlayer p) {
      Falls.Fall f = of(p);
      if (f.wobble > 0) {
         f.wobble = 0;
         return false;
      } else {
         f.wobble = 5;
         f.told = 20;
         p.playNotifySound(SoundEvents.GRAVEL_STEP, SoundSource.PLAYERS, 1.0F, 0.5F);
         p.displayClientMessage(Component.translatable("message.megamountain.footing_warn").withStyle(ChatFormatting.GOLD), true);
         return true;
      }
   }

   static boolean trip(ServerPlayer p, String message) {
      Falls.Fall f = of(p);
      f.safe = 6;
      Falls.Ground g = ground(p.level(), p);
      if (on() && !p.isCreative() && !p.isSpectator() && slides(g)) {
         start(p, f, g.dx, g.dz, 0.18F, message);
         return true;
      } else {
         return false;
      }
   }

   private static void end(ServerPlayer p, Falls.Fall f) {
      f.sliding = 0;
      f.arrest = false;
      f.safe = Math.max(f.safe, 5);
      p.setForcedPose(null);
      PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Net.Slide(p.getId(), false, 0.0F, 0.0F));
   }

   static void stopSlide(ServerPlayer p) {
      Falls.Fall f = of(p);
      if (f.sliding > 0) {
         end(p, f);
      }
   }

   static boolean tend(ServerPlayer p) {
      return Injuries.treat(p, of(p).body, false);
   }

   /** A first aid kit used on oneself. */
   static boolean firstAid(ServerPlayer p) {
      return Injuries.treat(p, of(p).body, true);
   }

   static boolean sliding(Player p) {
      if (p instanceof ServerPlayer sp && of(sp).sliding > 0) {
         return true;
      }

      return false;
   }

   static void report(Player player, Net.SlideReport msg) {
      if (player instanceof ServerPlayer p) {
         Falls.Fall f = of(p);
         if (f.sliding <= 0) {
            if (msg.state() == 0) {
               PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Net.Slide(p.getId(), false, 0.0F, 0.0F));
            }
         } else {
            switch (msg.state()) {
               case 0:
                  f.sliding = 40;
                  f.arrest = msg.arrest();
                  break;
               case 1:
               default:
                  p.displayClientMessage(Component.translatable("message.megamountain.slide_over").withStyle(ChatFormatting.GRAY), true);
                  end(p, f);
                  break;
               case 2:
                  if (MountainEvents.holdsAxe(p)) {
                     MountainEvents.spend(p, 6.0F);
                     p.level().playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.AXE_STRIKE.get(), SoundSource.PLAYERS, 1.0F, 0.8F);
                     p.displayClientMessage(Component.translatable("message.megamountain.arrested").withStyle(ChatFormatting.GREEN), true);
                  }

                  end(p, f);
                  break;
               case 3:
                  f.sliding = 40;
                  float lost = Mth.clamp(msg.value(), 0.0F, f.speed + 0.1F);
                  if (p.tickCount - f.impactAt >= 8 && lost >= 0.2F) {
                     f.impactAt = p.tickCount;
                     boolean helmet = ModItems.isHelmet(p.getItemBySlot(EquipmentSlot.HEAD));
                     float harm = Config.harm();
                     RandomSource r = p.getRandom();
                     p.level()
                        .playSound(
                           null,
                           p.getX(),
                           p.getY(),
                           p.getZ(),
                           lost > 0.5F ? SoundEvents.PLAYER_BIG_FALL : SoundEvents.PLAYER_SMALL_FALL,
                           SoundSource.PLAYERS,
                           1.0F,
                           0.9F
                        );
                     if (lost > 0.45F) {
                        // thrown against something mid-slide, the body arrives any way up
                        Injuries.hit(p, f.body, r.nextBoolean() ? Injuries.LEGS : Injuries.ARMS, (double)((lost - 0.35F) * 0.9F * harm), (double)lost * 0.8);
                        Injuries.hit(p, f.body, Injuries.CHEST, (double)((lost - 0.5F) * 0.7F * harm), (double)lost * 0.7);
                        Injuries.hit(p, f.body, Injuries.HEAD, (double)((lost - 0.45F) * 0.8F * harm * (helmet ? 0.3F : 1.0F)), (double)lost * 0.75);
                        Injuries.cut(p, f.body, ABRASION[kind(support(p.level(), p))] * lost * 12.0F);
                     }

                     hurt(p, (lost - 0.15F) * 10.0F * harm * (helmet ? 0.8F : 1.0F));
                  }
            }
         }
      }
   }

   static void hardCatch(ServerPlayer p, float speed) {
      if (speed > 1.2F) {
         Falls.Fall f = of(p);
         Logbook.count(p, "falls");
         float harm = Config.harm();
         boolean helmet = ModItems.isHelmet(p.getItemBySlot(EquipmentSlot.HEAD));
         // the rope stops the fall through the harness: ribs and back, or a limb swung into the wall
         double force = (double)(speed - 1.0F) * 0.45;
         Injuries.hit(p, f.body, p.getRandom().nextInt(3) == 0 ? Injuries.LEGS : Injuries.ARMS, (double)((speed - 1.1F) * 0.5F * harm), force);
         Injuries.hit(p, f.body, Injuries.CHEST, (double)((speed - 1.2F) * 0.45F * harm), force);
         Injuries.hit(p, f.body, Injuries.HEAD, (double)((speed - 1.3F) * 0.4F * harm * (helmet ? 0.3F : 1.0F)), force);
      }
   }

   static float strain(ServerPlayer p) {
      return Injuries.strain(of(p).body);
   }

   static float cap(ServerPlayer p) {
      return Injuries.cap(of(p).body);
   }

   private static boolean inTent(ServerPlayer p) {
      MutableBlockPos pos = new MutableBlockPos();
      BlockPos c = p.blockPosition();

      for (int dx = -2; dx <= 2; dx++) {
         for (int dy = 0; dy <= 2; dy++) {
            for (int dz = -2; dz <= 2; dz++) {
               BlockState st = p.level().getBlockState(pos.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz));
               if (st.is(ModBlocks.TENT.get()) || st.is(ModBlocks.TENT_WALL.get())) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private static void heal(ServerPlayer p, Falls.Fall f) {
      boolean still = Math.hypot(p.getX() - f.secX, p.getZ() - f.secZ) < 0.6 && p.onGround();
      f.secX = p.getX();
      f.secZ = p.getZ();
      if (f.safe > 0) {
         f.safe--;
      }

      if (f.wobble > 0) {
         f.wobble--;
      }

      if (f.told > 0) {
         f.told--;
      }

      if (!on()) {
         Injuries.clear(f.body);
         Injuries.apply(p, f.body);
      } else if (Injuries.any(f.body)) {
         float rate = p.isSleeping() ? 8.0F : (still && inTent(p) ? 3.0F : (still && !p.level().canSeeSky(p.blockPosition().above()) ? 2.0F : 1.0F));
         Injuries.second(p, f.body, rate, still);
      } else {
         Injuries.apply(p, f.body);
      }
   }

   private static BlockState touching(ServerPlayer p) {
      Level level = p.level();
      MutableBlockPos pos = new MutableBlockPos();

      for (Direction d : Plane.HORIZONTAL) {
         pos.set(Mth.floor(p.getX() + (double)d.getStepX() * 0.6), Mth.floor(p.getY() + 0.5), Mth.floor(p.getZ() + (double)d.getStepZ() * 0.6));
         BlockState st = level.getBlockState(pos);
         if (!st.getCollisionShape(level, pos).isEmpty()) {
            return st;
         }
      }

      return null;
   }

   static void tick(ServerPlayer p, MountainEvents.State s) {
      Falls.Fall f = of(p);
      boolean exempt = !on() || p.isCreative() || p.isSpectator() || !p.isAlive();
      ServerLevel level = p.serverLevel();
      if (f.sliding > 0) {
         f.age++;
         if (--f.sliding > 0 && !exempt) {
            f.speed = (float)Math.max(Math.min(2.0, Math.hypot(p.getX() - f.x, p.getZ() - f.z)), (double)(f.speed * 0.9F));
            p.connection.aboveGroundTickCount = 0;
            BlockState st = support(level, p);
            if (!st.isAir()) {
               int kind = kind(st);
               if (f.age % 2 == 0) {
                  level.sendParticles(
                     new BlockParticleOption(ParticleTypes.BLOCK, st), p.getX(), p.getY() + 0.15, p.getZ(), 2 + (int)(f.speed * 12.0F), 0.25, 0.05, 0.25, 0.05
                  );
                  if (kind <= 2) {
                     level.sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 0.2, p.getZ(), 1 + (int)(f.speed * 8.0F), 0.3, 0.1, 0.3, 0.03);
                  }
               }

               if (f.age % 6 == 0) {
                  level.playSound(
                     null,
                     p.getX(),
                     p.getY(),
                     p.getZ(),
                     st.getSoundType().getStepSound(),
                     SoundSource.PLAYERS,
                     Math.min(1.5F, 0.5F + f.speed * 1.5F),
                     0.5F + p.getRandom().nextFloat() * 0.2F
                  );
               }

               if (f.arrest && f.age % 7 == 0) {
                  level.playSound(
                     null,
                     p.getX(),
                     p.getY(),
                     p.getZ(),
                     MountainEvents.holdsAxe(p) ? ModSounds.AXE_STRIKE.get() : st.getSoundType().getHitSound(),
                     SoundSource.PLAYERS,
                     0.7F,
                     0.6F + p.getRandom().nextFloat() * 0.2F
                  );
                  level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), p.getX(), p.getY() + 0.3, p.getZ(), 8, 0.15, 0.1, 0.15, 0.1);
               }

               if (f.age % 10 == 0) {
                  float dmg = (f.speed - 0.15F) * ABRASION[kind] * Config.harm();
                  if (dmg >= 0.5F) {
                     hurt(p, dmg);
                     if (ABRASION[kind] >= 1.5F) {
                        Injuries.cut(p, f.body, dmg * 5.0F);
                     }
                  }
               }
            }

            if (f.arrest && MountainEvents.holdsAxe(p)) {
               MountainEvents.spend(p, 0.5F);
            }
         } else {
            end(p, f);
         }
      } else if (!exempt
         && s.mountain != null
         && !p.onGround()
         && p.fallDistance > 3.0F
         && s.hung == 0
         && !p.isFallFlying()
         && !p.isInWater()
         && p.tickCount - f.scrapeAt >= 6) {
         BlockState wall = touching(p);
         if (wall != null) {
            f.scrapeAt = p.tickCount;
            // the faster the fall, the harder the wall: past a certain speed a strike sends the body spinning
            double speed = Math.max(0.0, s.tickY - p.getY());
            float hard = (float)Mth.clamp((speed - 0.7) / 1.6, 0.0, 1.0);
            float harm = Config.harm();
            boolean strike = hard > 0.15F && p.tickCount - f.struckAt > 30;
            float dmg = (0.25F + (strike ? 1.5F * hard : 0.0F)) * ABRASION[kind(wall)] * harm;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, wall), p.getX(), p.getY() + 0.8, p.getZ(), 6 + (int)(hard * 10.0F), 0.2, 0.3, 0.2, 0.05);
            level.playSound(null, p.getX(), p.getY(), p.getZ(), wall.getSoundType().getHitSound(), SoundSource.PLAYERS, 0.8F + hard * 0.4F, 0.6F);
            if (dmg >= 0.25F) {
               hurt(p, dmg);
            }

            if (strike) {
               f.struckAt = p.tickCount;
               if (f.tumble <= 0) {
                  p.displayClientMessage(Component.translatable("message.megamountain.fall_struck").withStyle(ChatFormatting.RED), true);
               }

               f.tumble = 50;
               PacketDistributor.sendToPlayer(p, new Net.Tumble(50));
               boolean helmet = ModItems.isHelmet(p.getItemBySlot(EquipmentSlot.HEAD));
               Injuries.hit(p, f.body, p.getRandom().nextBoolean() ? Injuries.ARMS : Injuries.LEGS, (double)(hard * 0.35F * harm), (double)hard * 0.9);
               Injuries.hit(p, f.body, Injuries.CHEST, (double)(hard * 0.2F * harm), (double)hard * 0.8);
               Injuries.hit(p, f.body, Injuries.HEAD, (double)(hard * 0.2F * harm * (helmet ? 0.3F : 1.0F)), (double)hard * 0.8);
               Injuries.cut(p, f.body, ABRASION[kind(wall)] * (3.0F + hard * 8.0F));
            }
         }
      }

      if (f.tumble > 0 && (--f.tumble == 0 || p.onGround() && p.fallDistance <= 0.0F || p.isInWater())) {
         f.tumble = 0;
      }

      f.x = p.getX();
      f.z = p.getZ();
      if (!p.onGround() && !p.isInWater() && !p.isPassenger() && f.air < 100) {
         f.air++;
      }

      if (p.tickCount % 20 == 0) {
         heal(p, f);
      }
   }

   static void slip(ServerPlayer p, MountainEvents.State s, boolean crampons) {
      Falls.Fall f = of(p);
      int air = f.air;
      f.air = 0;
      if (f.safe <= 0 && f.sliding <= 0 && p.onGround() && !(s.moved < 0.5) && !(s.moved > 12.0) && !p.isPassenger() && !p.isInWater() && !p.isSleeping()) {
         Falls.Ground g = ground(p.level(), p);
         boolean axe = MountainEvents.holdsAxe(p);
         boolean wet = s.exposed && (s.weather == Weather.BLIZZARD || s.weather == Weather.SNOW || p.level().isRainingAt(p.blockPosition().above()));
         boolean hurried = p.isSprinting() || air >= 5;
         boolean careful = p.isShiftKeyDown();
         double steep = g.steep;
         String message = "message.megamountain.slip_fall";
         double chance;
         switch (g.kind) {
            case 0:
               chance = 0.1 + 0.25 * Math.min(1.0, steep);
               if (crampons) {
                  chance = steep < 0.6 ? 0.0 : chance * 0.05;
               } else {
                  message = "message.megamountain.slip_ice";
               }

               chance *= (axe ? 0.5 : 1.0) * (careful ? 0.15 : (hurried ? 2.5 : 1.0));
               break;
            case 1:
            case 2:
               chance = steep < 0.5 ? 0.0 : Math.min(0.1, 0.02 + 0.08 * (steep - 0.5));
               if (!crampons && !axe) {
                  message = "message.megamountain.slip_snow";
               }

               chance *= (g.kind == 2 ? 0.5 : 1.0) * (crampons ? 0.1 : 1.0) * (axe ? 0.4 : 1.0) * (careful ? 0.15 : (hurried ? 2.5 : 1.0));
               break;
            case 3:
               chance = steep < 0.5 ? 0.0 : 0.03 * (axe ? 0.8 : 1.0) * (careful ? 0.05 : (hurried ? 1.0 : 0.3));
               message = "message.megamountain.slip_scree";
               break;
            default:
               if (wet) {
                  chance = steep < 0.6 ? 0.0 : 0.025 * (crampons ? 0.6 : 1.0) * (careful ? 0.05 : (hurried ? 1.0 : 0.3));
                  message = "message.megamountain.slip_wet";
               } else {
                  chance = steep >= 0.8 && hurried && !careful ? 0.015 : 0.0;
               }
         }

         if (!(chance <= 0.0)) {
            if (steep > 0.4 && s.mvx * g.dx + s.mvz * g.dz > 0.5) {
               Vec3 look = p.getLookAngle();
               double out = look.x * g.dx + look.z * g.dz;
               chance *= out > 0.3 ? 1.8 : (out < -0.3 ? 0.7 : 1.3);
            }

            chance *= s.exhausted ? 3.0 : (s.stamina < 30.0F ? 1.8 : 1.0);
            chance *= 1.0 + 1.5 * (double)s.burden;
            chance *= !s.exposed ? 1.0 : (s.weather == Weather.BLIZZARD ? 2.0 : (s.weather == Weather.WIND ? 1.4 : 1.0));
            chance *= Injuries.footing(f.body);
            chance = Math.min(0.6, chance * (double)Config.hazard());
            if (chance >= 0.02 && f.told == 0) {
               f.told = 20;
               p.displayClientMessage(Component.translatable("message.megamountain.footing_poor").withStyle(ChatFormatting.YELLOW), true);
            }

            if (!(p.getRandom().nextDouble() >= chance) && !warn(p)) {
               f.safe = 6;
               if (on() && slides(g)) {
                  start(p, f, g.dx, g.dz, 0.18F, message);
               } else {
                  double dx = steep > 0.15 ? g.dx : s.mvx;
                  double dz = steep > 0.15 ? g.dz : s.mvz;
                  p.setDeltaMovement(dx * 0.55, 0.12, dz * 0.55);
                  p.hurtMarked = true;
                  p.playNotifySound(SoundEvents.GLASS_STEP, SoundSource.PLAYERS, 1.0F, 0.6F);
                  p.displayClientMessage(Component.translatable(message).withStyle(ChatFormatting.YELLOW), true);
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void onFall(LivingFallEvent event) {
      if (event.getEntity() instanceof ServerPlayer p && on() && !p.isCreative() && !p.isSpectator() && !(event.getDistance() < 2.0F)) {
         MountainEvents.State s = MountainEvents.stateOf(p);
         if (s.mountain != null) {
            Falls.Fall f = of(p);
            Falls.Ground g = ground(p.level(), p);
            float dist = event.getDistance();
            boolean helmet = ModItems.isHelmet(p.getItemBySlot(EquipmentSlot.HEAD));
            boolean glancing = slides(g);
            double cos = 1.0 / Math.sqrt(1.0 + g.steep * g.steep);
            float mult = event.getDamageMultiplier() * LANDING[g.kind] * (float)Math.sqrt((double)Config.harm());
            if (glancing) {
               mult *= (float)Math.max(0.55, cos);
            }

            if (helmet && dist >= 5.0F) {
               mult *= 0.8F;
            }

            // out of control the body lands any way up, and takes it worse than on its feet
            boolean tumbling = f.tumble > 0;
            if (tumbling) {
               mult *= 1.2F;
            }

            event.setDamageMultiplier(mult);
            float hit = (dist - 3.0F) * mult;
            float harm = Config.harm();
            if (hit >= 2.5F) {
               if (hit >= 4.0F) {
                  Logbook.count(p, "falls");
               }

               float skull = harm * (helmet ? 0.3F : 1.0F);
               if (tumbling) {
                  Injuries.hit(p, f.body, p.getRandom().nextBoolean() ? Injuries.ARMS : Injuries.LEGS, (double)((hit - 2.0F) * 0.1F * harm), (double)(hit - 2.0F) / 10.0);
                  Injuries.hit(p, f.body, Injuries.CHEST, (double)((hit - 3.0F) * 0.1F * harm), (double)(hit - 3.0F) / 10.0 + 0.15);
                  Injuries.hit(p, f.body, Injuries.HEAD, (double)((hit - 3.0F) * 0.11F * skull), (double)(hit - 3.0F) / 10.0 + 0.2);
               } else {
                  // feet first: the legs take it, both if it is hard enough, then the arms thrown out to break the fall
                  double legs = (double)(hit - 2.0F) / 9.0;
                  if (Injuries.hit(p, f.body, Injuries.LEGS, (double)((hit - 2.0F) * 0.11F * harm), legs) && hit >= 7.0F) {
                     Injuries.hit(p, f.body, Injuries.LEGS, (double)((hit - 6.0F) * 0.1F * harm), legs * 0.8);
                  }

                  Injuries.hit(p, f.body, Injuries.ARMS, (double)((hit - 4.0F) * 0.06F * harm), (double)(hit - 4.0F) / 11.0 + 0.15);
                  Injuries.hit(p, f.body, Injuries.CHEST, (double)((hit - 6.0F) * 0.06F * harm), (double)(hit - 6.0F) / 10.0 + 0.2);
                  Injuries.hit(p, f.body, Injuries.HEAD, (double)((hit - 5.0F) * 0.07F * skull), (double)(hit - 5.0F) / 10.0 + 0.25);
               }

               if (g.kind >= 3) {
                  Injuries.cut(p, f.body, (hit - 2.0F) * ABRASION[g.kind] * 2.5F);
               }
            }

            f.tumble = 0;

            if (glancing && dist >= 3.0F && f.sliding <= 0) {
               start(p, f, g.dx, g.dz, (float)Mth.clamp(0.25 * Math.sqrt((double)dist) * g.steep * cos, 0.2, 0.8), "message.megamountain.fall_tumble");
            } else if (g.kind <= 2 && dist >= 6.0F && f.sliding <= 0) {
               p.displayClientMessage(Component.translatable("message.megamountain.fall_snow").withStyle(ChatFormatting.GRAY), true);
            }
         }
      }
   }

   @SubscribeEvent
   public void onHit(Post event) {
      if (event.getEntity() instanceof ServerPlayer p
         && event.getSource().getDirectEntity() != null
         && event.getNewDamage() >= 2.0F
         && on()
         && p.isAlive()
         && !p.isCreative()
         && !p.isSpectator()
         && p.onGround()
         && MountainEvents.stateOf(p).mountain != null) {
         Falls.Fall f = of(p);
         Falls.Ground g = ground(p.level(), p);
         if (f.sliding <= 0 && g.steep > 0.5 && slides(g) && p.getRandom().nextFloat() < 0.6F) {
            start(p, f, g.dx, g.dz, 0.25F, "message.megamountain.fall_knocked");
         }
      }
   }

   @SubscribeEvent
   public void onWake(PlayerWakeUpEvent event) {
      if (event.getEntity() instanceof ServerPlayer p && p.isSleepingLongEnough()) {
         Injuries.rest(of(p).body, 300.0F);
      }
   }

   @SubscribeEvent
   public void onRespawn(PlayerRespawnEvent event) {
      if (event.getEntity() instanceof ServerPlayer p && !event.isEndConquered()) {
         Injuries.forget(p);
         FALLS.remove(p);
      }
   }

   static final class Fall {
      boolean loaded;
      int sliding;
      int age;
      boolean arrest;
      float speed;
      double x;
      double z;
      double secX;
      double secZ;
      int impactAt;
      int scrapeAt;
      int safe;
      int wobble;
      int told;
      int air;
      /** Ticks left out of control in the air after striking the wall. */
      int tumble;
      int struckAt = -100;
      final Injuries.Body body = new Injuries.Body();
   }

   public static final class Ground {
      public double steep;
      public double dx;
      public double dz;
      public int kind = 4;
      public BlockState state = Blocks.AIR.defaultBlockState();
   }
}
