package megamountain;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Team {
   public static final double BOOST = 0.62;
   private static final Map<UUID, UUID> MATES = new HashMap<>();
   private static final Map<UUID, Long> BUSY = new HashMap<>();

   public static ServerPlayer mate(ServerPlayer p) {
      UUID id = MATES.get(p.getUUID());
      return id == null ? null : p.server.getPlayerList().getPlayer(id);
   }

   static boolean braced(ServerPlayer p) {
      if (p.isAlive() && !p.isSpectator()) {
         MountainEvents.State s = MountainEvents.stateOf(p);
         return p.onGround() && !Falls.sliding(p) || s.grip[0] != null || s.grip[1] != null;
      } else {
         return false;
      }
   }

   static ServerPlayer belayer(ServerPlayer p) {
      ServerPlayer m = mate(p);
      return m != null && m.level() == p.level() && braced(m) && Belay.waist(p).distanceTo(Belay.waist(m)) <= 46.0 ? m : null;
   }

   static void say(ServerPlayer p, String key, ChatFormatting color, Object... args) {
      p.displayClientMessage(Component.translatable(key, args).withStyle(color), true);
   }

   static boolean ready(ServerPlayer p) {
      Long until = BUSY.get(p.getUUID());
      return until == null || p.level().getGameTime() >= until;
   }

   static void rest(ServerPlayer p, int ticks) {
      BUSY.put(p.getUUID(), p.level().getGameTime() + (long)ticks);
   }

   static boolean spent(ServerPlayer p, float need) {
      MountainEvents.State s = MountainEvents.stateOf(p);
      return !p.isCreative() && (s.exhausted || s.stamina < need);
   }

   private static void untie(ServerPlayer p, String key) {
      UUID id = MATES.remove(p.getUUID());
      if (id != null) {
         MATES.remove(id);
         ServerPlayer m = p.server.getPlayerList().getPlayer(id);
         if (key != null) {
            say(p, key, ChatFormatting.YELLOW);
            if (m != null) {
               say(m, key, ChatFormatting.YELLOW);
            }
         }
      }
   }

   private static void tie(ServerPlayer h, ServerPlayer t) {
      if (t.getUUID().equals(MATES.get(h.getUUID()))) {
         untie(h, "message.megamountain.team_untied");
         h.level().playSound(null, h.blockPosition(), ModSounds.ROPE_UNCOIL.get(), SoundSource.PLAYERS, 0.8F, 1.2F);
      } else {
         untie(h, "message.megamountain.team_untied");
         untie(t, "message.megamountain.team_untied");
         MATES.put(h.getUUID(), t.getUUID());
         MATES.put(t.getUUID(), h.getUUID());
         say(h, "message.megamountain.team_tied", ChatFormatting.GREEN, t.getDisplayName());
         say(t, "message.megamountain.team_tied", ChatFormatting.GREEN, h.getDisplayName());
         h.level().playSound(null, t.blockPosition(), ModSounds.ROPE_ANCHOR.get(), SoundSource.PLAYERS, 1.0F, 0.9F);
         MountainEvents.award(h, "rope_team");
         MountainEvents.award(t, "rope_team");
      }
   }

   static void tick(ServerPlayer p, MountainEvents.State s) {
      if (p.tickCount % 2 == 0 && Falls.sliding(p)) {
         grab(p, null);
      }

      if (p.tickCount % 10 == 0) {
         UUID id = MATES.get(p.getUUID());
         ServerPlayer m = mate(p);
         if (id != null) {
            if (m == null || !m.isAlive() || !p.isAlive() || m.level() != p.level()) {
               untie(p, "message.megamountain.team_untied");
               m = null;
            } else if (!Belay.ownsRope(p) && !Belay.ownsRope(m)) {
               untie(p, "message.megamountain.team_no_rope");
               m = null;
            } else if (Belay.waist(p).distanceTo(Belay.waist(m)) > 44.0) {
               untie(p, "message.megamountain.rope_out");
               m = null;
            }
         }

         int sig = m == null ? -1 : m.getId();
         if (sig != s.sentTeam || p.tickCount % 40 == 0 && sig != -1) {
            s.sentTeam = sig;
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Net.Team(p.getId(), sig));
         }
      }
   }

   static void held(ServerPlayer belayer, ServerPlayer faller, float speed) {
      boolean set = belayer.isShiftKeyDown() || Climbing.hands(belayer) > 0;
      MountainEvents.spend(belayer, (4.0F + 8.0F * speed) * (set ? 0.5F : 1.0F));
      say(belayer, "message.megamountain.team_held", ChatFormatting.GREEN, faller.getDisplayName());
      say(faller, "message.megamountain.team_caught", ChatFormatting.GREEN, belayer.getDisplayName());
      if (speed > 1.2F && !set && !belayer.isCreative()) {
         Vec3 pull = Belay.waist(faller).subtract(Belay.waist(belayer));
         double flat = Math.hypot(pull.x, pull.z);
         if (flat > 0.5) {
            double k = Math.min(0.9, 0.35 * (double)speed) / flat;
            belayer.push(pull.x * k, 0.1, pull.z * k);
            belayer.hurtMarked = true;
         }

         Falls.trip(belayer, "message.megamountain.team_pulled_off");
      }
   }

   private static boolean grab(ServerPlayer slider, ServerPlayer by) {
      ServerPlayer h = by;
      if (by == null) {
         for (Player other : slider.level().players()) {
            if (other instanceof ServerPlayer o && o != slider && o.isShiftKeyDown() && o.distanceToSqr(slider) < 5.0) {
               h = o;
               break;
            }
         }
      }

      if (h != null && h.onGround() && !Falls.sliding(h) && h.isAlive() && !h.isSpectator() && !spent(h, 10.0F)) {
         Falls.stopSlide(slider);
         MountainEvents.spend(h, 10.0F);
         h.level().playSound(null, slider.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1.0F, 0.7F);
         say(h, "message.megamountain.team_grabbed", ChatFormatting.GREEN, slider.getDisplayName());
         say(slider, "message.megamountain.team_grabbed_by", ChatFormatting.GREEN, h.getDisplayName());
         return true;
      } else {
         return false;
      }
   }

   static Vec3 landing(ServerPlayer h, ServerPlayer t) {
      Vec3 best = h.position();
      double bestDist = Double.MAX_VALUE;
      AABB box = t.getDimensions(Pose.STANDING).makeBoundingBox(Vec3.ZERO);

      for (int dx = -1; dx <= 1; dx++) {
         for (int dz = -1; dz <= 1; dz++) {
            if (dx != 0 || dz != 0) {
               Vec3 spot = new Vec3(Math.floor(h.getX()) + 0.5 + (double)dx, h.getY(), Math.floor(h.getZ()) + 0.5 + (double)dz);
               double d = spot.distanceToSqr(t.position());
               if (d < bestDist && h.level().noCollision(t, box.move(spot)) && !h.level().noCollision(t, box.move(spot.add(0.0, -0.3, 0.0)))) {
                  best = spot;
                  bestDist = d;
               }
            }
         }
      }

      return best;
   }

   @SubscribeEvent
   public void onInteract(EntityInteract event) {
      if (event.getHand() == InteractionHand.MAIN_HAND && event.getTarget() instanceof Player target && !target.isSpectator()) {
         boolean rope = event.getItemStack().is(ModItems.CLIMBING_ROPE.get());
         if ((rope || event.getItemStack().isEmpty()) && event.getEntity() instanceof ServerPlayer h && target instanceof ServerPlayer t) {
            boolean done;
            if (rope) {
               tie(h, t);
               done = true;
            } else if (Falls.sliding(t)) {
               done = grab(t, h);
            } else {
               done = Hand.offerTo(h, t);
               if (!done && h.onGround() && t.onGround() && Falls.tend(t)) {
                  say(h, "message.megamountain.team_tended", ChatFormatting.GREEN, t.getDisplayName());
                  say(t, "message.megamountain.team_tended_by", ChatFormatting.GREEN, h.getDisplayName());
                  h.level().playSound(null, t.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1.0F, 1.2F);
                  done = true;
               }
            }

            if (done) {
               h.swing(InteractionHand.MAIN_HAND, true);
               event.setCancellationResult(InteractionResult.SUCCESS);
               event.setCanceled(true);
            }
         }
      }
   }

   private static Player booster(Player p) {
      for (Player other : p.level().players()) {
         if (other != p
            && other.isShiftKeyDown()
            && other.onGround()
            && !other.isSpectator()
            && Math.abs(other.getY() - p.getY()) < 0.6
            && Math.hypot(other.getX() - p.getX(), other.getZ() - p.getZ()) < 1.3) {
            return other;
         }
      }

      return null;
   }

   @SubscribeEvent
   public void onJump(LivingJumpEvent event) {
      if (event.getEntity() instanceof Player p && !p.isShiftKeyDown() && !p.isSpectator()) {
         Player b = booster(p);
         if (b != null) {
            if (b instanceof ServerPlayer sb && p instanceof ServerPlayer sp) {
               if (spent(sb, 8.0F) || !ready(sb)) {
                  return;
               }

               rest(sb, 10);
               MountainEvents.spend(sb, 6.0F);
               say(sb, "message.megamountain.team_boosted", ChatFormatting.GREEN, sp.getDisplayName());
               say(sp, "message.megamountain.team_boosted_by", ChatFormatting.GREEN, sb.getDisplayName());
               sb.level().playSound(null, sb.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.8F, 1.0F);
            }

            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, Math.max(v.y, 0.62), v.z);
         }
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGH
   )
   public void onFall(LivingFallEvent event) {
      if (event.getEntity() instanceof ServerPlayer p && !(event.getDistance() < 3.0F) && !p.isCreative()) {
         for (Player other : p.level().players()) {
            if (other instanceof ServerPlayer o
               && o != p
               && o.isShiftKeyDown()
               && braced(o)
               && Math.abs(o.getY() - p.getY()) < 1.6
               && Math.hypot(o.getX() - p.getX(), o.getZ() - p.getZ()) < 2.5
               && !spent(o, 10.0F)) {
               event.setDamageMultiplier(event.getDamageMultiplier() * 0.4F);
               MountainEvents.spend(o, Math.min(25.0F, 4.0F + event.getDistance()));
               say(o, "message.megamountain.team_spotted", ChatFormatting.GREEN, p.getDisplayName());
               say(p, "message.megamountain.team_spotted_by", ChatFormatting.GREEN, o.getDisplayName());
               return;
            }
         }
      }
   }

   static boolean supported(ServerPlayer p) {
      for (Player other : p.level().players()) {
         if (other != p && other.isAlive() && !other.isSpectator() && other.distanceToSqr(p) < 6.25) {
            return true;
         }
      }

      return false;
   }

   @SubscribeEvent
   public void onStopped(ServerStoppedEvent event) {
      Hand.clear();
   }

   @SubscribeEvent
   public void onLogout(PlayerLoggedOutEvent event) {
      if (event.getEntity() instanceof ServerPlayer p) {
         untie(p, "message.megamountain.team_untied");
         BUSY.remove(p.getUUID());
         Hand.forget(p);
      }
   }
}
