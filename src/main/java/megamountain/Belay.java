package megamountain;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Belay {
   private static final String RUNNERS = "megamountain_runners";
   private static final int PIECES = 6;
   public static final double SLACK = 1.0;
   public static final double ROPE = 40.0;

   private Belay() {
   }

   public static Vec3 point(BlockPos pos) {
      return Vec3.atCenterOf(pos);
   }

   public static Vec3 waist(Player p) {
      return p.position().add(0.0, 0.9, 0.0);
   }

   private static boolean here(Player p, CompoundTag data) {
      return data.contains("megamountain_anchor") && p.level().dimension().location().toString().equals(data.getString("megamountain_anchor_dim"));
   }

   public static List<BlockPos> chain(Player p) {
      List<BlockPos> out = new ArrayList<>();
      CompoundTag data = p.getPersistentData();
      if (here(p, data)) {
         out.add(BlockPos.of(data.getLong("megamountain_anchor")));

         for (long l : data.getLongArray("megamountain_runners")) {
            out.add(BlockPos.of(l));
         }
      }

      return out;
   }

   private static void store(Player p, List<BlockPos> chain) {
      CompoundTag data = p.getPersistentData();
      if (chain.isEmpty()) {
         data.remove("megamountain_anchor");
         data.remove("megamountain_runners");
      } else {
         data.putLong("megamountain_anchor", chain.get(0).asLong());
         data.putString("megamountain_anchor_dim", p.level().dimension().location().toString());
         data.putLongArray("megamountain_runners", chain.subList(1, Math.min(chain.size(), 6)).stream().mapToLong(BlockPos::asLong).toArray());
      }
   }

   public static void clip(Player p, BlockPos pos) {
      List<BlockPos> chain = chain(p);
      chain.remove(pos);
      chain.add(0, pos.immutable());
      store(p, chain);
      if (p instanceof ServerPlayer sp) {
         sync(sp);
      }
   }

   public static void sync(ServerPlayer p) {
      PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Net.Belay(p.getId(), hasRope(p) ? chain(p) : List.of()));
   }

   public static boolean ownsRope(Player p) {
      return p.getInventory().hasAnyMatching(stack -> stack.is(ModItems.CLIMBING_ROPE.get()));
   }

   public static boolean hasRope(Player p) {
      boolean var10000;
      if (ownsRope(p)) {
         var10000 = true;
      } else {
         if (p instanceof ServerPlayer sp && Team.mate(sp) != null && ownsRope(Team.mate(sp))) {
            return true;
         }

         var10000 = false;
      }

      return var10000;
   }

   private static boolean wear(ServerPlayer p, int amount) {
      for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
         ItemStack stack = p.getInventory().getItem(i);
         if (stack.is(ModItems.CLIMBING_ROPE.get())) {
            stack.setDamageValue(stack.getDamageValue() + amount);
            if (stack.getDamageValue() >= stack.getMaxDamage()) {
               stack.shrink(1);
            }

            return true;
         }
      }

      return false;
   }

   private static boolean holds(Level level, BlockPos pos) {
      BlockState st = level.getBlockState(pos);
      return !level.isLoaded(pos)
         || st.is(ModBlocks.PITON.get())
         || st.is(BlockTags.FENCES)
         || st.is(BlockTags.WALLS)
         || !st.isAir() && !st.is(BlockTags.REPLACEABLE);
   }

   public static double weakness(Level level, BlockPos piton) {
      BlockState st = level.getBlockState(piton);
      if (!st.is(ModBlocks.PITON.get())) {
         return 0.0;
      } else {
         Direction out = st.getValue(ModBlocks.PitonBlock.FACING);
         BlockPos rock = piton.relative(out.getOpposite());
         int kind = Anchor.surfaceKind(level, rock);
         double weak = Mth.clamp((0.35 - Anchor.soundness(rock)) * 2.5, 0.0, 0.85);
         return kind == 1 ? weak : Math.min(0.9, weak + 0.35);
      }
   }

   static void tick(ServerPlayer p, MountainEvents.State s) {
      if (s.hung > 0) {
         s.hung--;
         p.resetFallDistance();
         p.connection.aboveGroundTickCount = 0;
         if (p.onGround()) {
            s.hung = 0;
         }
      }

      // a piton left well below protects nothing and only keeps the rope away from the partner: let go of it
      int release = Config.SPEC.isLoaded() ? Config.PITON_RELEASE.get() : 3;
      if (release > 0 && p.tickCount % 5 == 0 && s.hung == 0 && !Falls.sliding(p)) {
         List<BlockPos> chain = chain(p);
         if (chain.removeIf(pos -> p.getY() >= (double)(pos.getY() + release) && p.level().getBlockState(pos).is(ModBlocks.PITON.get()))) {
            store(p, chain);
            s.sentBelay = hasRope(p) ? chain.hashCode() : 0;
            sync(p);
            p.level().playSound(null, p.blockPosition(), ModSounds.ROPE_UNCOIL.get(), SoundSource.PLAYERS, 0.5F, 1.4F);
            p.displayClientMessage(Component.translatable("message.megamountain.unclipped").withStyle(ChatFormatting.YELLOW), true);
         }
      }

      if (p.tickCount % 10 == 0) {
         List<BlockPos> chain = chain(p);
         if (!chain.isEmpty()) {
            boolean changed = chain.removeIf(pos -> !holds(p.level(), pos));
            if (!chain.isEmpty() && waist(p).distanceTo(point(chain.get(0))) > 44.0) {
               chain.clear();
               changed = true;
               p.displayClientMessage(Component.translatable("message.megamountain.rope_out").withStyle(ChatFormatting.YELLOW), true);
            }

            if (changed) {
               store(p, chain);
            }
         }

         int sig = hasRope(p) ? chain.hashCode() : 0;
         if (sig != s.sentBelay || p.tickCount % 40 == 0 && sig != 0) {
            s.sentBelay = sig;
            sync(p);
         }
      }
   }

   static void caught(Player player, Net.Catch msg) {
      if (player instanceof ServerPlayer p && (!p.onGround() || Falls.sliding(p)) && hasRope(p)) {
         List<BlockPos> chain = chain(p);
         MountainEvents.State s = MountainEvents.stateOf(p);
         ServerPlayer belayer = chain.isEmpty() ? Team.belayer(p) : null;
         if (chain.isEmpty() ? belayer != null : !(waist(p).distanceTo(point(chain.get(0))) > 46.0)) {
            boolean fresh = s.hung == 0;
            s.hung = 30;
            p.resetFallDistance();
            float speed = Mth.clamp(msg.speed(), 0.0F, 4.0F);
            if (fresh && !(speed < 0.3F)) {
               ServerLevel level = p.serverLevel();
               if (!wear(p, speed > 1.3F ? 2 : 1) && Team.mate(p) != null) {
                  wear(Team.mate(p), speed > 1.3F ? 2 : 1);
               }

               MountainEvents.spend(p, 8.0F + 12.0F * speed);
               if (speed > 1.0F && !p.isCreative()) {
                  p.hurt(p.damageSources().fall(), (speed - 1.0F) * 5.0F * Config.harm());
                  p.hurtMarked = false;
                  Falls.hardCatch(p, speed);
               }

               if (belayer != null) {
                  level.playSound(null, p.blockPosition(), ModSounds.ROPE_CATCH.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
                  Team.held(belayer, p, speed);
               } else {
                  BlockPos top = chain.get(0);
                  double pull = weakness(level, top) * Mth.clamp((double)speed, 0.5, 1.6);
                  if (pull > 0.0 && p.getRandom().nextDouble() < pull) {
                     BlockState st = level.getBlockState(top);
                     Vec3 at = point(top);
                     level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), at.x, at.y, at.z, 14, 0.15, 0.15, 0.15, 0.05);
                     level.destroyBlock(top, true);
                     level.playSound(null, top, SoundEvents.CHAIN_BREAK, SoundSource.PLAYERS, 1.2F, 0.7F);
                     chain.remove(0);
                     store(p, chain);
                     s.hung = 0;
                     s.sentBelay = chain.hashCode();
                     sync(p);
                     p.displayClientMessage(Component.translatable("message.megamountain.piton_ripped").withStyle(ChatFormatting.RED), true);
                  } else {
                     level.playSound(null, p.blockPosition(), ModSounds.ROPE_CATCH.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
                     p.displayClientMessage(Component.translatable("message.megamountain.rope_caught").withStyle(ChatFormatting.GREEN), true);
                  }
               }
            }
         }
      }
   }

   public static boolean local(Player p, boolean jump) {
      List<BlockPos> chain = ClientState.belay.get(p.getId());
      if (chain != null && !chain.isEmpty()) {
         ClientState.ropeEnd = false;
         ClientState.ropeMate = null;
         BlockPos top = chain.get(0);
         Vec3 a = point(top);
         Vec3 w = waist(p);
         // clipped to the rock, the rope still runs to the partner and is no longer than it was
         Integer id = ClientState.team.get(p.getId());
         if (id != null && p.level().getEntity(id) instanceof Player mate && mate.isAlive()) {
            leash(p, waist(mate), w);
         }

         boolean changed = !top.equals(ClientState.ropeTop);
         boolean ripped = changed && ClientState.ropeTop != null && ClientState.hung;
         if (ripped) {
            ClientState.ropeLen = ClientState.ropeLen + point(ClientState.ropeTop).distanceTo(a);
            ClientState.hung = false;
         }

         ClientState.ropeTop = top;
         boolean secure = secure(p);
         if (secure || changed && !ripped) {
            ClientState.ropeLen = w.distanceTo(a) + 1.0;
            ClientState.hung = false;
            if (secure) {
               return false;
            }
         }

         return ClientState.ropeLen > 40.0 ? false : taut(p, a, w, jump, 0.05);
      } else {
         ClientState.ropeTop = null;
         return partner(p, jump);
      }
   }

   private static boolean secure(Player p) {
      return p.onGround() && !ClientState.sliding
         || Climbing.hands(p) > 0
         || p.isInWater()
         || p.getAbilities().flying
         || p.isFallFlying()
         || p.isPassenger()
         || p.isSpectator()
         || MountainEvents.onRope(p);
   }

   private static boolean partner(Player p, boolean jump) {
      Integer id = ClientState.team.get(p.getId());
      if (id != null && p.level().getEntity(id) instanceof Player mate && mate.isAlive()) {
         Vec3 a = waist(mate);
         Vec3 w = waist(p);
         if (!id.equals(ClientState.ropeMate)) {
            // the rope has just come onto this partner (tied in, or unclipped from a piton): the length measured to
            // whatever held it before means nothing here, and using it would throw the climber across the gap
            ClientState.ropeMate = id;
            ClientState.ropeLen = Math.min(40.0, w.distanceTo(a) + 1.0);
            ClientState.hung = false;
         }

         boolean braced = mate.onGround() || Climbing.hands(mate) > 0;
         if (!secure(p) && braced) {
            return ClientState.ropeLen <= 40.0 && w.distanceTo(a) <= 41.0 && taut(p, a, w, jump, 0.09);
         } else {
            double out = leash(p, a, w);
            ClientState.ropeLen = Math.min(40.0, out + 1.0);
            ClientState.hung = false;
            return false;
         }
      } else {
         ClientState.ropeEnd = false;
         ClientState.ropeMate = null;
         ClientState.hung = false;
         return false;
      }
   }

   /**
    * The end of the rope to the partner stops a climber going further out, on foot or on the wall, so the team is never
    * pulled far enough apart to come untied. Returns the rope paid out.
    */
   private static double leash(Player p, Vec3 a, Vec3 w) {
      double out = w.distanceTo(a);
      ClientState.ropeEnd = out > 39.0;
      if (out > 40.0 && !p.isSpectator() && !p.isPassenger()) {
         Vec3 v = p.getDeltaMovement();
         double flat = Math.hypot(w.x - a.x, w.z - a.z);
         if (p.onGround() || p.isInWater()) {
            if (flat > 0.01) {
               double ax = (w.x - a.x) / flat;
               double az = (w.z - a.z) / flat;
               double pull = Math.max(0.0, v.x * ax + v.z * az) + Math.min(0.35, (out - 40.0) * 0.6);
               p.setDeltaMovement(v.x - ax * pull, v.y, v.z - az * pull);
            }
         } else if (Climbing.hands(p) > 0) {
            Vec3 dir = w.subtract(a).scale(1.0 / out);
            double away = v.dot(dir);
            if (away > 0.0) {
               p.setDeltaMovement(v.subtract(dir.scale(away)));
            }
         }
      }

      return out;
   }

   private static boolean taut(Player p, Vec3 a, Vec3 w, boolean jump, double haul) {
      double out = w.distanceTo(a);
      if (out > ClientState.ropeLen + 1.5) {
         // already far past the end of the rope: the anchor moved or was swapped under us. Pay out, never snap back
         ClientState.ropeLen = out;
         if (out > 40.0) {
            ClientState.hung = false;
            return false;
         }
      }

      Vec3 v = p.getDeltaMovement();
      Vec3 next = w.add(v);
      if (next.distanceTo(a) <= ClientState.ropeLen) {
         if (ClientState.hung && w.distanceTo(a) < ClientState.ropeLen - 0.6) {
            ClientState.hung = false;
         }

         return ClientState.hung;
      } else {
         Vec3 dir = next.subtract(a).normalize();
         double radial = v.dot(dir);
         if (!ClientState.hung || p.tickCount % 15 == 0) {
            PacketDistributor.sendToServer(new Net.Catch(ClientState.hung ? 0.0F : (float)Math.max(0.0, radial)));
         }

         ClientState.hung = true;
         if (p.isShiftKeyDown()) {
            ClientState.ropeLen = Math.min(40.0, ClientState.ropeLen + 0.14);
         } else if (jump) {
            ClientState.ropeLen = Math.max(1.2, ClientState.ropeLen - haul);
         }

         Vec3 to = a.add(dir.scale(ClientState.ropeLen)).subtract(w);
         p.setDeltaMovement(to.x * 0.97, to.y, to.z * 0.97);
         p.resetFallDistance();
         return true;
      }
   }
}
