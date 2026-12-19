package megamountain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import megamountain.shape.Mountain;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Hazards {
   private static final List<Hazards.Avalanche> AVALANCHES = new ArrayList<>();
   private static final List<Hazards.Rockfall> ROCKFALLS = new ArrayList<>();

   private Hazards() {
   }

   public static void tick(ServerLevel level) {
      AVALANCHES.removeIf(a -> a.level == level && a.tick());
      ROCKFALLS.removeIf(f -> f.level == level && f.tick());
   }

   public static void clear() {
      AVALANCHES.clear();
      ROCKFALLS.clear();
   }

   public static boolean avalancheNear(ServerPlayer p) {
      for (Hazards.Avalanche a : AVALANCHES) {
         if (a.level == p.level() && Math.hypot(p.getX() - a.ox, p.getZ() - a.oz) < 160.0) {
            return true;
         }
      }

      return false;
   }

   private static int surface(ServerLevel level, double x, double z) {
      int bx = Mth.floor(x);
      int bz = Mth.floor(z);
      return level.hasChunk(bx >> 4, bz >> 4) ? level.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) : Integer.MIN_VALUE;
   }

   private static void puff(ServerLevel level, ParticleOptions type, double x, double y, double z, int count, double sx, double sy, double sz, double speed) {
      for (ServerPlayer p : level.players()) {
         if (p.distanceToSqr(x, y, z) < 25600.0) {
            level.sendParticles(p, type, true, x, y, z, count, sx, sy, sz, speed);
         }
      }
   }

   private static void cue(ServerLevel level, double x, double z, double range, int kind, Component message) {
      for (ServerPlayer p : level.players()) {
         if (Math.hypot(p.getX() - x, p.getZ() - z) < range) {
            PacketDistributor.sendToPlayer(p, new Net.Cue(kind, 0.0F, 0.0F));
            if (message != null) {
               p.displayClientMessage(message, true);
            }
         }
      }
   }

   public static boolean avalanche(ServerLevel level, ServerPlayer p, double dx, double dz) {
      if (avalancheNear(p)) {
         return false;
      } else {
         double x = p.getX();
         double z = p.getZ();
         int here = surface(level, x, z);
         double up = 8.0;
         int prev = here;

         for (double d = 2.0; d <= 40.0; d += 2.0) {
            int h = surface(level, x - dx * d, z - dz * d);
            if (h == Integer.MIN_VALUE || h < prev - 3) {
               break;
            }

            if (h >= prev) {
               BlockPos top = BlockPos.containing(x - dx * d, (double)(h - 1), z - dz * d);
               if (d > 8.0 && !MountainEvents.snowy(level.getBlockState(top)) && !MountainEvents.snowy(level.getBlockState(top.above()))) {
                  break;
               }

               up = d;
               prev = h;
            }
         }

         double down = 14.0;
         int[] heights = new int[46];
         heights[0] = here;
         int low = here;

         for (int i = 1; i <= 45; i++) {
            int hx = surface(level, x + dx * (double)i * 2.0, z + dz * (double)i * 2.0);
            if (hx == Integer.MIN_VALUE || hx > low + 3) {
               break;
            }

            low = Math.min(low, hx);
            heights[i] = low;
            down = (double)i * 2.0;
            if (i >= 7 && heights[i - 5] - low < 2) {
               break;
            }
         }

         Hazards.Avalanche a = new Hazards.Avalanche(level, x - dx * up, z - dz * up, dx, dz, up + down);
         int crownY = surface(level, a.ox, a.oz);
         if (crownY != Integer.MIN_VALUE && crownY - low >= 6) {
            AVALANCHES.add(a);
            level.playSound(null, BlockPos.containing(a.ox, (double)crownY, a.oz), ModSounds.AVALANCHE.get(), SoundSource.AMBIENT, 6.0F, 1.0F);
            cue(level, x, z, 80.0, 0, Component.translatable("message.megamountain.avalanche_warning").withStyle(ChatFormatting.RED));

            for (ServerPlayer q : level.players()) {
               if (Math.hypot(q.getX() - x, q.getZ() - z) < 80.0) {
                  a.warned.add(q.getUUID());
               }
            }

            return true;
         } else {
            return false;
         }
      }
   }

   public static boolean rockfall(ServerLevel level, ServerPlayer p, Mountain m, boolean ice) {
      RandomSource r = p.getRandom();
      int px = p.getBlockX();
      int pz = p.getBlockZ();
      int feet = p.getBlockY();
      double best = 0.0;
      int sx = 0;
      int sz = 0;
      int sTop = 0;

      for (int ax = -14; ax <= 14; ax += 2) {
         for (int az = -14; az <= 14; az += 2) {
            int d2 = ax * ax + az * az;
            if (d2 >= 9 && d2 <= 196) {
               int h = surface(level, (double)(px + ax), (double)(pz + az));
               int rise = h - 1 - feet;
               if (h != Integer.MIN_VALUE && rise >= 6) {
                  boolean icy = MountainEvents.icy(level.getBlockState(new BlockPos(px + ax, h - 1, pz + az)));
                  double score = (double)rise - 0.4 * Math.sqrt((double)d2) + r.nextDouble() * 3.0 + (icy == ice ? 4.0 : 0.0);
                  if (score > best) {
                     best = score;
                     sx = px + ax;
                     sz = pz + az;
                     sTop = h - 1;
                  }
               }
            }
         }
      }

      if (best <= 0.0) {
         return false;
      } else {
         double dist = Math.hypot((double)(px - sx), (double)(pz - sz));
         double dx = (double)(px - sx) / dist;
         double dz = (double)(pz - sz) / dist;
         int lx = sx;
         int lz = sz;
         int lTop = sTop;

         for (int i = 1; (double)i < dist - 1.0; i++) {
            int nx = sx + (int)Math.round(dx * (double)i);
            int nz = sz + (int)Math.round(dz * (double)i);
            int top = surface(level, (double)nx, (double)nz) - 1;
            if (top < lTop - 2) {
               break;
            }

            lx = nx;
            lz = nz;
            lTop = top;
         }

         Hazards.Rockfall f = new Hazards.Rockfall(level, m, lx, lTop, lz, dx, dz, new Vec3(p.getX(), p.getY(), p.getZ()), ice);
         ROCKFALLS.add(f);
         level.playSound(null, new BlockPos(lx, lTop, lz), ModSounds.CRACK.get(), SoundSource.AMBIENT, 4.0F, ice ? 1.15F : 0.8F);
         cue(
            level,
            p.getX(),
            p.getZ(),
            40.0,
            2,
            Component.translatable(ice ? "message.megamountain.icefall" : "message.megamountain.rockfall").withStyle(ChatFormatting.RED)
         );
         return true;
      }
   }

   private static final class Avalanche {
      static final int RELEASE = 30;
      static final double SPEED = 0.75;
      static final double BODY = 38.0;
      final ServerLevel level;
      final double ox;
      final double oz;
      final double dx;
      final double dz;
      final double length;
      final Set<UUID> warned = new HashSet<>();
      final Set<UUID> cued = new HashSet<>();
      final Set<UUID> settled = new HashSet<>();
      final Map<UUID, Integer> caught = new HashMap<>();
      int age;

      Avalanche(ServerLevel level, double ox, double oz, double dx, double dz, double length) {
         this.level = level;
         this.ox = ox;
         this.oz = oz;
         this.dx = dx;
         this.dz = dz;
         this.length = length;
      }

      double halfWidth(double along) {
         return 7.0 + 5.0 * Mth.clamp(along / 40.0, 0.0, 1.0);
      }

      double x(double along, double lat) {
         return this.ox + this.dx * along - this.dz * lat;
      }

      double z(double along, double lat) {
         return this.oz + this.dz * along + this.dx * lat;
      }

      void slab(double along, double lat, double speed, boolean deposit) {
         double x = this.x(along, lat);
         double z = this.z(along, lat);
         int y = Hazards.surface(this.level, x, z);
         if (y != Integer.MIN_VALUE) {
            BlockPos pos = BlockPos.containing(x, (double)(y + this.level.random.nextInt(2)), z);
            if (this.level.isEmptyBlock(pos)) {
               FallingBlockEntity slab = FallingBlockEntity.fall(this.level, pos, Blocks.SNOW_BLOCK.defaultBlockState());
               slab.setDeltaMovement(this.dx * speed, 0.12, this.dz * speed);
               slab.dropItem = false;
               if (!deposit) {
                  slab.disableDrop();
               }

               slab.hurtMarked = true;
            }
         }
      }

      boolean tick() {
         this.age++;
         RandomSource r = this.level.random;
         if (this.age <= 30) {
            double reach = this.halfWidth(0.0) * Math.min(1.0, (double)this.age / 18.0);
            if (this.age % 2 == 0) {
               for (int i = 0; i < 4; i++) {
                  double lat = (r.nextDouble() * 2.0 - 1.0) * reach;
                  int y = Hazards.surface(this.level, this.x(0.0, lat), this.z(0.0, lat));
                  if (y != Integer.MIN_VALUE) {
                     Hazards.puff(
                        this.level,
                        new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()),
                        this.x(0.0, lat),
                        (double)y + 0.2,
                        this.z(0.0, lat),
                        8,
                        0.5,
                        0.1,
                        0.5,
                        0.05
                     );
                  }
               }
            }

            if (this.age == 30) {
               int y = Hazards.surface(this.level, this.ox, this.oz);
               this.level.playSound(null, BlockPos.containing(this.ox, (double)y, this.oz), ModSounds.WHUMPF.get(), SoundSource.AMBIENT, 5.0F, 0.8F);

               for (double lat = -reach; lat <= reach; lat += 2.0) {
                  this.slab(1.0, lat, 0.45, false);
               }
            }

            return false;
         } else {
            double run = 0.75 * (double)(this.age - 30);
            double front = Math.min(run, this.length);
            double tail = run - 38.0;
            boolean moving = run <= this.length;
            if (tail >= this.length) {
               this.finish();
               return true;
            } else {
               double w = this.halfWidth(front);
               if (moving) {
                  for (int ix = 0; ix < 10; ix++) {
                     double lat = (r.nextDouble() * 2.0 - 1.0) * w;
                     double along = front - r.nextDouble() * 7.0;
                     double x = this.x(along, lat);
                     double z = this.z(along, lat);
                     int y = Hazards.surface(this.level, x, z);
                     if (y != Integer.MIN_VALUE) {
                        Hazards.puff(this.level, ParticleTypes.SNOWFLAKE, x, (double)y + 1.0, z, 10, 1.5, 1.0, 1.5, 0.18);
                        Hazards.puff(this.level, ModBlocks.SPINDRIFT.get(), x, (double)y + 2.6, z, 3, 1.6, 1.4, 1.6, 0.1);
                        if (ix % 2 == 0) {
                           Hazards.puff(this.level, ParticleTypes.CLOUD, x, (double)y + 1.8, z, 5, 1.5, 1.4, 1.5, 0.1);
                        }
                     }
                  }

                  boolean deposit = front > this.length - 14.0 && r.nextInt(9) == 0;
                  this.slab(front, (r.nextDouble() * 2.0 - 1.0) * w, 0.8, deposit);
                  this.slab(front - 3.0, (r.nextDouble() * 2.0 - 1.0) * w, 0.7, false);
               }

               if (moving || this.age % 3 == 0) {
                  for (int ixx = 0; ixx < 3; ixx++) {
                     double along = Math.max(tail, 0.0) + r.nextDouble() * (front - Math.max(tail, 0.0));
                     double lat = (r.nextDouble() * 2.0 - 1.0) * this.halfWidth(along);
                     int y = Hazards.surface(this.level, this.x(along, lat), this.z(along, lat));
                     if (y != Integer.MIN_VALUE) {
                        Hazards.puff(this.level, ParticleTypes.SNOWFLAKE, this.x(along, lat), (double)y + 0.6, this.z(along, lat), 6, 1.5, 0.5, 1.5, 0.06);
                     }
                  }
               }

               for (ServerPlayer p : this.level.players()) {
                  this.carry(p, front, tail, moving);
               }

               return false;
            }
         }
      }

      void carry(ServerPlayer p, double front, double tail, boolean moving) {
         double rx = p.getX() - this.ox;
         double rz = p.getZ() - this.oz;
         double along = rx * this.dx + rz * this.dz;
         double lat = -rx * this.dz + rz * this.dx;
         double w = this.halfWidth(along);
         UUID id = p.getUUID();
         if (moving && along > front - 4.0 && along < front + 9.0 && Math.abs(lat) < w + 2.0 && this.cued.add(id)) {
            PacketDistributor.sendToPlayer(p, new Net.Cue(1, (float)this.dx, (float)this.dz));
         }

         int ground = Hazards.surface(this.level, p.getX(), p.getZ());
         boolean in = along <= front && along >= Math.max(tail, -3.0) && Math.abs(lat) <= w && Math.abs(p.getY() - (double)ground) < 5.0;
         boolean out = p.isCreative() || p.isSpectator() || !p.isAlive() || !this.level.canSeeSky(p.blockPosition().above());
         if (in && !out) {
            int ticks = this.caught.merge(id, 1, Integer::sum);
            p.connection.aboveGroundTickCount = 0;
            boolean arrest = p.isShiftKeyDown() && MountainEvents.holdsAxe(p);
            if (ticks % 2 == 0) {
               double f = (arrest ? 0.07 : 0.36) * (moving ? 1.0 : 0.3);
               p.setDeltaMovement(this.dx * f, -0.2, this.dz * f);
               p.hurtMarked = true;
            }

            if (moving && ticks % 20 == 10) {
               p.hurt(MountainEvents.source(this.level, "avalanche"), (arrest ? 1.0F : 3.0F) * Config.harm());
            }

            if (arrest && ticks % 20 == 0) {
               p.displayClientMessage(Component.translatable("message.megamountain.self_arrest").withStyle(ChatFormatting.YELLOW), true);
            }
         } else if (this.caught.containsKey(id) && this.settled.add(id)) {
            this.settle(p);
         }
      }

      void settle(ServerPlayer p) {
         if (p.isAlive()) {
            if (this.caught.get(p.getUUID()) >= 15 && (!p.isShiftKeyDown() || !MountainEvents.holdsAxe(p))) {
               for (int dy = 0; dy <= 1; dy++) {
                  BlockPos pos = p.blockPosition().above(dy);
                  if (this.level.getBlockState(pos).canBeReplaced()) {
                     this.level.setBlock(pos, Blocks.POWDER_SNOW.defaultBlockState(), 3);
                  }
               }

               p.setTicksFrozen(p.getTicksRequiredToFreeze());
               p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0, false, false, false));
               p.displayClientMessage(Component.translatable("message.megamountain.buried").withStyle(ChatFormatting.RED), true);
            }

            MountainEvents.award(p, "avalanche");
         }
      }

      void finish() {
         for (ServerPlayer p : this.level.players()) {
            UUID id = p.getUUID();
            if (this.caught.containsKey(id)) {
               if (this.settled.add(id)) {
                  this.settle(p);
               }
            } else if (this.warned.contains(id) && p.isAlive()) {
               p.displayClientMessage(Component.translatable("message.megamountain.avalanche_passed").withStyle(ChatFormatting.GREEN), true);
            }
         }
      }
   }

   private static final class Rockfall {
      static final int DELAY = 22;
      final ServerLevel level;
      final Mountain mountain;
      final int lx;
      final int ly;
      final int lz;
      final double dx;
      final double dz;
      final Vec3 target;
      final boolean ice;
      final List<Hazards.Rockfall.Piece> pieces = new ArrayList<>();
      BlockState material;
      int age;
      int impacts;

      Rockfall(ServerLevel level, Mountain mountain, int lx, int ly, int lz, double dx, double dz, Vec3 target, boolean ice) {
         this.level = level;
         this.mountain = mountain;
         this.lx = lx;
         this.ly = ly;
         this.lz = lz;
         this.dx = dx;
         this.dz = dz;
         this.target = target;
         this.ice = ice;
         this.material = ice ? Blocks.PACKED_ICE.defaultBlockState() : Blocks.STONE.defaultBlockState();

         for (int dy = 0; dy <= 3; dy++) {
            BlockState st = level.getBlockState(new BlockPos(lx, ly - dy, lz));
            if (this.loose(st, new BlockPos(lx, ly - dy, lz))) {
               this.material = st;
               break;
            }
         }
      }

      boolean loose(BlockState st, BlockPos pos) {
         if (st.isCollisionShapeFullBlock(this.level, pos) && !st.hasBlockEntity() && !MountainEvents.snowy(st)) {
            float hard = st.getDestroySpeed(this.level, pos);
            if (hard < 0.0F || hard > 3.0F) {
               return false;
            } else if (this.mountain == null) {
               return false;
            } else {
               Mountain.Col c = new Mountain.Col();
               this.mountain.column(pos.getX(), pos.getZ(), c);
               return c.inside && pos.getY() <= c.top;
            }
         } else {
            return false;
         }
      }

      static double throwSpeed(double height, double distance) {
         double y = 0.0;
         double vy = 0.05;
         double reach = 0.0;
         double drag = 1.0;

         for (int t = 0; t < 200 && y > -height; t++) {
            vy -= 0.04;
            y += vy;
            vy *= 0.98;
            reach += drag;
            drag *= 0.98;
         }

         return Math.min(0.9, distance / Math.max(1.0, reach));
      }

      void launch(BlockPos from, BlockState state, boolean lands) {
         if (this.level.isEmptyBlock(from)) {
            RandomSource r = this.level.random;
            double tx = this.target.x + (r.nextDouble() - 0.5) * 6.0;
            double tz = this.target.z + (r.nextDouble() - 0.5) * 6.0;
            double ddx = tx - ((double)from.getX() + 0.5);
            double ddz = tz - ((double)from.getZ() + 0.5);
            double dist = Math.hypot(ddx, ddz);
            double v = throwSpeed(Math.max(1.0, (double)from.getY() - this.target.y), dist);
            FallingBlockEntity rock = FallingBlockEntity.fall(this.level, from, state);
            rock.setHurtsEntities(2.0F, 9);
            rock.dropItem = false;
            if (!lands) {
               rock.disableDrop();
            }

            rock.setDeltaMovement(dist < 0.01 ? 0.0 : ddx / dist * v, 0.05, dist < 0.01 ? 0.0 : ddz / dist * v);
            rock.hurtMarked = true;
            this.pieces.add(new Hazards.Rockfall.Piece(rock, lands ? 0 : 2));
         }
      }

      void release() {
         RandomSource r = this.level.random;
         int fx = this.lx + (int)Math.round(this.dx * 1.5);
         int fz = this.lz + (int)Math.round(this.dz * 1.5);
         int px = (int)Math.round(-this.dz);
         int pz = (int)Math.round(this.dx);
         int count = 7 + r.nextInt(5);

         for (int lat = -1; lat <= 1; lat++) {
            int cx = this.lx + px * lat;
            int cz = this.lz + pz * lat;
            int top = Hazards.surface(this.level, (double)cx, (double)cz) - 1;

            for (int dy = 0; dy <= 1; dy++) {
               BlockPos pos = new BlockPos(cx, top - dy, cz);
               BlockState st = this.level.getBlockState(pos);
               if (Math.abs(top - this.ly) <= 2 && this.loose(st, pos)) {
                  BlockPos from = new BlockPos(fx + px * lat, top - dy, fz + pz * lat);
                  if (this.level.isEmptyBlock(from)) {
                     this.level.removeBlock(pos, false);
                     this.launch(from, st, r.nextBoolean());
                     count--;
                  }
                  break;
               }
            }
         }

         for (int i = 0; i < count; i++) {
            int lat = r.nextInt(3) - 1;
            this.launch(new BlockPos(fx + px * lat, this.ly - r.nextInt(4), fz + pz * lat), this.material, false);
         }
      }

      boolean tick() {
         this.age++;
         BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, this.material);
         if (this.age < 22) {
            if (this.age % 3 == 0) {
               Hazards.puff(this.level, dust, (double)this.lx + 0.5 + this.dx, (double)this.ly + 0.6, (double)this.lz + 0.5 + this.dz, 10, 0.8, 0.3, 0.8, 0.05);
               Hazards.puff(
                  this.level,
                  ParticleTypes.POOF,
                  (double)this.lx + 0.5 + this.dx,
                  (double)this.ly + 0.8,
                  (double)this.lz + 0.5 + this.dz,
                  2,
                  0.6,
                  0.2,
                  0.6,
                  0.01
               );
            }

            return false;
         } else {
            if (this.age == 22) {
               this.release();
            }

            List<Hazards.Rockfall.Piece> next = new ArrayList<>();

            for (Hazards.Rockfall.Piece piece : this.pieces) {
               FallingBlockEntity e = piece.entity;
               if (e.isAlive()) {
                  if (this.age % 2 == 0) {
                     Hazards.puff(this.level, dust, e.getX(), e.getY() + 0.5, e.getZ(), 2, 0.2, 0.2, 0.2, 0.02);
                  }

                  next.add(piece);
               } else {
                  this.impact(piece, next);
               }
            }

            this.pieces.clear();
            this.pieces.addAll(next);
            return this.pieces.isEmpty() || this.age > 400;
         }
      }

      void impact(Hazards.Rockfall.Piece piece, List<Hazards.Rockfall.Piece> next) {
         FallingBlockEntity e = piece.entity;
         BlockState state = e.getBlockState();
         Hazards.puff(this.level, new BlockParticleOption(ParticleTypes.BLOCK, state), e.getX(), e.getY() + 0.3, e.getZ(), 16, 0.4, 0.3, 0.4, 0.15);
         Hazards.puff(this.level, ParticleTypes.POOF, e.getX(), e.getY() + 0.3, e.getZ(), 3, 0.3, 0.1, 0.3, 0.02);
         if (this.impacts++ % 3 == 0) {
            this.level.playSound(null, e.blockPosition(), ModSounds.ROCKFALL.get(), SoundSource.AMBIENT, 1.4F, this.ice ? 1.2F : 0.9F);
            Hazards.cue(this.level, e.getX(), e.getZ(), 7.0, 3, null);
         }

         Vec3 v = e.getDeltaMovement();
         double speed = Math.hypot(v.x, v.z);
         double bx = speed > 0.02 ? v.x / speed : this.dx;
         double bz = speed > 0.02 ? v.z / speed : this.dz;
         if (piece.bounces > 0) {
            int ahead = Hazards.surface(this.level, e.getX() + bx * 2.5, e.getZ() + bz * 2.5);
            BlockPos from = BlockPos.containing(e.getX() + bx * 1.2, e.getY() + 0.8, e.getZ() + bz * 1.2);
            if (ahead != Integer.MIN_VALUE && e.getY() - (double)ahead >= 1.5 && this.level.isEmptyBlock(from)) {
               FallingBlockEntity rock = FallingBlockEntity.fall(this.level, from, state);
               rock.setHurtsEntities(2.0F, 9);
               rock.dropItem = false;
               rock.disableDrop();
               double keep = Math.max(0.3, speed * 0.6);
               rock.setDeltaMovement(bx * keep, 0.28, bz * keep);
               rock.hurtMarked = true;
               next.add(new Hazards.Rockfall.Piece(rock, piece.bounces - 1));
            }
         }
      }

      private static final class Piece {
         final FallingBlockEntity entity;
         final int bounces;

         Piece(FallingBlockEntity entity, int bounces) {
            this.entity = entity;
            this.bounces = bounces;
         }
      }
   }
}
