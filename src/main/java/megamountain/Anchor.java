package megamountain;

import megamountain.shape.Holds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.shapes.CollisionContext;

public record Anchor(BlockPos pos, Direction face, int slot) {
   public static final int NONE = 0;
   public static final int ROCK = 1;
   public static final int ICE = 2;
   public static final int SOFT = 3;

   private static long hash(BlockPos pos, Direction face, int slot) {
      long h = pos.asLong() * -7046029254386353131L + (long)face.get3DDataValue() * -4417276706812531889L + (long)slot * 1609587929392839161L;
      h = (h ^ h >>> 30) * -4658895280553007687L;
      h = (h ^ h >>> 27) * -7723592293110705685L;
      return h ^ h >>> 31;
   }

   private static double unit(long h, int n) {
      return (double)(h >>> n * 16 & 65535L) / 65535.0;
   }

   private static int surface(BlockGetter level, BlockPos pos, Direction face) {
      BlockState st = level.getBlockState(pos);
      if (!st.isAir() && !st.hasBlockEntity() && st.isFaceSturdy(level, pos, face)) {
         BlockPos front = pos.relative(face);
         BlockState f = level.getBlockState(front);
         if (!f.getCollisionShape(level, front).isEmpty() || !f.getFluidState().isEmpty()) {
            return 0;
         } else if (MountainEvents.icy(st)) {
            return 2;
         } else if (st.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
            return 3;
         } else {
            return st.is(BlockTags.MINEABLE_WITH_PICKAXE) ? 1 : 0;
         }
      } else {
         return 0;
      }
   }

   public static int kind(BlockGetter level, BlockPos pos, Direction face) {
      if (face.getAxis().isVertical()) {
         return 0;
      } else {
         int kind = surface(level, pos, face);
         return kind != 0 && (surface(level, pos.above(), face) != 0 || surface(level, pos.below(), face) != 0) ? kind : 0;
      }
   }

   public static Anchor get(BlockGetter level, BlockPos pos, Direction face, int slot) {
      int kind = kind(level, pos, face);
      if (kind == 0) {
         return null;
      } else {
         boolean x = face.getAxis() == Axis.Z;
         double chance = kind == 2 ? 1.0 : (kind == 1 ? Holds.rock(x ? pos.getX() : pos.getZ(), pos.getY(), x ? pos.getZ() : pos.getX()) : 0.6);
         return unit(hash(pos, face, slot), 0) < chance ? new Anchor(pos.immutable(), face, slot) : null;
      }
   }

   public int kind(BlockGetter level) {
      return kind(level, this.pos, this.face);
   }

   public static int surfaceKind(BlockGetter level, BlockPos pos) {
      BlockState st = level.getBlockState(pos);
      if (MountainEvents.icy(st)) {
         return 2;
      } else if (st.is(BlockTags.MINEABLE_WITH_SHOVEL)) {
         return 3;
      } else {
         return st.is(BlockTags.MINEABLE_WITH_PICKAXE) ? 1 : 0;
      }
   }

   public static double soundness(BlockPos pos) {
      return unit(hash(pos, Direction.UP, 2), 1);
   }

   public int life(BlockGetter level) {
      int kind = this.kind(level);
      double share = Peril.loose(level, this.pos, kind);
      double q = unit(hash(this.pos, this.face, this.slot), 3);
      return kind != 0 && q < share ? 50 + (int)(q / share * 90.0) : 0;
   }

   public boolean exists(BlockGetter level) {
      return get(level, this.pos, this.face, this.slot) != null;
   }

   public Vec3 point() {
      long h = hash(this.pos, this.face, this.slot);
      double u = (this.slot == 0 ? -0.25 : 0.25) + (unit(h, 1) - 0.5) * 0.22;
      double v = (unit(h, 2) - 0.5) * 0.54;
      Direction side = this.face.getClockWise();
      return new Vec3(
         (double)this.pos.getX() + 0.5 + (double)this.face.getStepX() * 0.52 + (double)side.getStepX() * u,
         (double)this.pos.getY() + 0.5 + v,
         (double)this.pos.getZ() + 0.5 + (double)this.face.getStepZ() * 0.52 + (double)side.getStepZ() * u
      );
   }

   public static Anchor aimed(Level level, Vec3 eye, Vec3 look, double range) {
      BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(range)), Block.COLLIDER, Fluid.NONE, CollisionContext.empty()));
      if (hit.getType() == Type.BLOCK && !hit.getDirection().getAxis().isVertical()) {
         Direction face = hit.getDirection();
         Direction side = face.getClockWise();
         Anchor best = null;
         double bestDist = 0.2025;

         for (int dy = -1; dy <= 1; dy++) {
            for (int ds = -1; ds <= 1; ds++) {
               BlockPos pos = hit.getBlockPos().offset(side.getStepX() * ds, dy, side.getStepZ() * ds);

               for (int slot = 0; slot < 2; slot++) {
                  Anchor a = get(level, pos, face, slot);
                  if (a != null) {
                     double d = a.point().distanceToSqr(hit.getLocation());
                     if (d < bestDist) {
                        bestDist = d;
                        best = a;
                     }
                  }
               }
            }
         }

         return best;
      } else {
         return null;
      }
   }

   public static void write(FriendlyByteBuf buf, Anchor a) {
      buf.writeBoolean(a != null);
      if (a != null) {
         buf.writeBlockPos(a.pos);
         buf.writeByte(a.face.get3DDataValue());
         buf.writeByte(a.slot);
      }
   }

   public static Anchor read(FriendlyByteBuf buf) {
      if (!buf.readBoolean()) {
         return null;
      } else {
         BlockPos pos = buf.readBlockPos();
         Direction face = Direction.from3DDataValue(buf.readByte());
         return new Anchor(pos, face, buf.readByte() & 1);
      }
   }
}
