package megamountain;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Hand {
   public static final int NONE = 0;
   public static final int OFFER = 1;
   public static final int PULL = 2;
   public static final double REACH_DOWN = 4.5;
   public static final double REACH_OUT = 3.5;
   public static final int PING_LIFE_MS = 12000;
   public static final int POINT_MS = 1400;
   private static final int OFFER_TICKS = 200;
   private static final double PING_RANGE = 320.0;
   private static final Map<UUID, Hand.Offer> OFFERS = new HashMap<>();
   private static final Map<UUID, long[]> PINGED = new HashMap<>();
   public static final Map<Integer, Hand.Link> links = new ConcurrentHashMap<>();
   public static final Map<Integer, Hand.Mark> marks = new ConcurrentHashMap<>();
   public static volatile Hand.Link pull;
   public static int pullAge;
   public static Vec3 pullFrom;

   private Hand() {
   }

   public static boolean reach(Player h, Player t) {
      double drop = h.getY() - t.getY();
      return h != t && t.isAlive() && !t.isSpectator() && drop >= 0.5 && drop <= 4.5 && Math.hypot(h.getX() - t.getX(), h.getZ() - t.getZ()) <= 3.5;
   }

   static void ping(Player player, Net.Ping msg) {
      if (player instanceof ServerPlayer p && p.isAlive() && !p.isSpectator()) {
         Vec3 at = new Vec3(msg.x(), msg.y(), msg.z());
         if (Double.isFinite(at.x) && Double.isFinite(at.y) && Double.isFinite(at.z) && !(at.distanceToSqr(p.position()) > 102400.0)) {
            long now = p.level().getGameTime();
            long[] sent = PINGED.computeIfAbsent(p.getUUID(), k -> new long[]{now - 100L, now - 100L, 0L});
            if (now - sent[1] >= 40L || now < sent[1]) {
               sent[1] = now;
               sent[2] = 0L;
            }

            if ((now - sent[0] >= 2L || now < sent[0]) && sent[2] < 4L) {
               sent[0] = now;
               sent[2]++;
               Net.Pinged out = new Net.Pinged(p.getId(), p.getName().getString(), at.x, at.y, at.z, msg.kind());

               for (ServerPlayer o : p.serverLevel().players()) {
                  PacketDistributor.sendToPlayer(o, out);
               }
            }
         }
      }
   }

   static void ask(Player player, Net.HandAsk msg) {
      if (player instanceof ServerPlayer p) {
         if (msg.action() == 0) {
            begin(p, true);
         } else if (msg.action() == 1) {
            grab(p, msg.other());
         }
      }
   }

   static boolean offerTo(ServerPlayer h, ServerPlayer t) {
      if (reach(h, t) && !(h.getY() - t.getY() < 0.75)) {
         begin(h, false);
         return true;
      } else {
         return false;
      }
   }

   private static void begin(ServerPlayer h, boolean toggle) {
      Hand.Offer o = OFFERS.get(h.getUUID());
      long now = h.level().getGameTime();
      if (o != null) {
         if (o.state == 1) {
            if (toggle) {
               end(h, o, "message.megamountain.hand_withdrawn");
               Team.rest(h, 10);
            } else {
               o.until = now + 200L;
            }
         }
      } else if (h.isAlive() && !h.isSpectator() && pulling(h.getUUID()) == null) {
         if (!h.onGround() || Falls.sliding(h)) {
            Team.say(h, "message.megamountain.team_footing", ChatFormatting.YELLOW);
         } else if (Team.spent(h, 15.0F)) {
            Team.say(h, "message.megamountain.team_tired", ChatFormatting.YELLOW);
         } else if (Team.ready(h)) {
            o = new Hand.Offer();
            o.post = h.position();
            o.until = now + 200L;
            OFFERS.put(h.getUUID(), o);
            sync(h, o, null);
            h.level().playSound(null, h.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 0.7F, 1.3F);
            Team.say(h, "message.megamountain.hand_offered", ChatFormatting.GREEN);
         }
      }
   }

   private static UUID pulling(UUID target) {
      for (Entry<UUID, Hand.Offer> e : OFFERS.entrySet()) {
         if (e.getValue().state == 2 && target.equals(e.getValue().target)) {
            return e.getKey();
         }
      }

      return null;
   }

   private static void grab(ServerPlayer t, int helperId) {
      if (t.level().getEntity(helperId) instanceof ServerPlayer h) {
         Hand.Offer o = OFFERS.get(h.getUUID());
         if (o != null && o.state == 1 && reach(h, t) && pulling(t.getUUID()) == null) {
            if (!h.onGround() || Falls.sliding(h)) {
               end(h, o, "message.megamountain.team_footing");
            } else if (Team.spent(h, 15.0F)) {
               end(h, o, "message.megamountain.team_tired");
               Team.say(t, "message.megamountain.hand_too_tired", ChatFormatting.YELLOW, h.getDisplayName());
            } else {
               Hand.Offer own = OFFERS.get(t.getUUID());
               if (own != null) {
                  if (own.state == 2) {
                     return;
                  }

                  end(t, own, null);
               }

               MountainEvents.State ts = MountainEvents.stateOf(t);
               o.state = 2;
               o.target = t.getUUID();
               o.post = h.position();
               o.to = Team.landing(h, t);
               o.ticks = Mth.clamp((int)Math.round(10.0 + t.position().distanceTo(o.to) * 7.0), 16, 44);
               o.age = 0;
               MountainEvents.spend(h, 12.0F + 8.0F * ts.burden);
               Falls.stopSlide(t);
               ts.hung = 0;
               t.stopRiding();
               PacketDistributor.sendToPlayer(t, new Net.Lifted());
               sync(h, o, t);
               h.level().playSound(null, h.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1.0F, 0.8F);
               Team.say(h, "message.megamountain.hand_hauling", ChatFormatting.GREEN, t.getDisplayName());
               Team.say(t, "message.megamountain.hand_taken", ChatFormatting.GREEN, h.getDisplayName());
            }
         }
      }
   }

   static void tick(ServerPlayer p) {
      Hand.Offer o = OFFERS.get(p.getUUID());
      if (o != null) {
         double slack = o.state == 2 ? 1.44 : 0.64;
         if (!p.isAlive() || p.isSpectator() || Falls.sliding(p) || p.position().distanceToSqr(o.post) > slack) {
            end(p, o, o.state == 2 ? "message.megamountain.hand_lost" : null);
         } else if (o.state == 1) {
            if (p.level().getGameTime() > o.until) {
               end(p, o, "message.megamountain.hand_withdrawn");
            } else if (p.tickCount % 40 == 0) {
               sync(p, o, null);
            }
         } else {
            ServerPlayer t = p.server.getPlayerList().getPlayer(o.target);
            if (t != null && t.isAlive() && t.level() == p.level()) {
               o.age++;
               t.resetFallDistance();
               t.connection.aboveGroundTickCount = 0;
               MountainEvents.stateOf(t).hung = 0;
               Falls.stopSlide(t);
               if (o.age >= o.ticks + 4 + Math.min(20, t.connection.latency() / 50)) {
                  if (t.position().distanceToSqr(o.to) > 1.0) {
                     t.teleportTo(o.to.x, o.to.y, o.to.z);
                     t.setDeltaMovement(Vec3.ZERO);
                  }

                  Team.rest(p, 20);
                  Team.say(p, "message.megamountain.team_pulled", ChatFormatting.GREEN, t.getDisplayName());
                  Team.say(t, "message.megamountain.team_pulled_by", ChatFormatting.GREEN, p.getDisplayName());
                  MountainEvents.award(p, "helping_hand");
                  end(p, o, null);
               }
            } else {
               end(p, o, null);
            }
         }
      }
   }

   private static void sync(ServerPlayer h, Hand.Offer o, ServerPlayer also) {
      int other = -1;
      if (o.state == 2) {
         ServerPlayer var5 = h.server.getPlayerList().getPlayer(o.target);
         if (var5 instanceof ServerPlayer) {
            other = var5.getId();
         }
      }

      Net.HandSync out = new Net.HandSync(h.getId(), o.state, other, o.to.x, o.to.y, o.to.z, o.ticks);
      PacketDistributor.sendToPlayersTrackingEntityAndSelf(h, out);
      if (also != null) {
         PacketDistributor.sendToPlayer(also, out);
      }
   }

   private static void end(ServerPlayer h, Hand.Offer o, String key) {
      OFFERS.remove(h.getUUID());
      ServerPlayer t = o.target == null ? null : h.server.getPlayerList().getPlayer(o.target);
      Net.HandSync out = new Net.HandSync(h.getId(), 0, -1, 0.0, 0.0, 0.0, 0);
      PacketDistributor.sendToPlayersTrackingEntityAndSelf(h, out);
      if (t != null) {
         PacketDistributor.sendToPlayer(t, out);
      }

      if (key != null) {
         Team.say(h, key, ChatFormatting.YELLOW);
         if (t != null && o.state == 2) {
            Team.say(t, key, ChatFormatting.YELLOW);
         }
      }
   }

   static void clear() {
      OFFERS.clear();
      PINGED.clear();
   }

   static void forget(ServerPlayer p) {
      PINGED.remove(p.getUUID());
      Hand.Offer o = OFFERS.get(p.getUUID());
      if (o != null) {
         end(p, o, null);
      }

      UUID by = pulling(p.getUUID());
      if (by != null) {
         ServerPlayer h = p.server.getPlayerList().getPlayer(by);
         if (h != null) {
            end(h, OFFERS.get(by), "message.megamountain.hand_lost");
         } else {
            OFFERS.remove(by);
         }
      }
   }

   public static void apply(Net.Pinged p) {
      marks.put(p.entity(), new Hand.Mark(p.name(), new Vec3(p.x(), p.y(), p.z()), p.kind()));
   }

   public static void apply(Net.HandSync p, Player local) {
      Hand.Link mine = pull;
      if (p.state() == 0) {
         links.remove(p.entity());
         if (mine != null && mine.helper == p.entity()) {
            pull = null;
         }
      } else {
         Hand.Link old = links.get(p.entity());
         if (old == null || old.state != p.state() || old.other != p.other()) {
            Hand.Link l = new Hand.Link(p.entity(), p.state(), p.other(), new Vec3(p.x(), p.y(), p.z()), p.ticks());
            links.put(p.entity(), l);
            if (l.state == 2 && local != null && l.other == local.getId()) {
               pullAge = 0;
               pullFrom = local.position();
               pull = l;
            }
         }
      }
   }

   public static void reset() {
      links.clear();
      marks.clear();
      pull = null;
   }

   public static Hand.Link pulledBy(int entity) {
      for (Hand.Link l : links.values()) {
         if (l.state == 2 && l.other == entity) {
            return l;
         }
      }

      return null;
   }

   private static double smooth(double v) {
      v = Mth.clamp(v, 0.0, 1.0);
      return v * v * (3.0 - 2.0 * v);
   }

   public static boolean localPull(Player p) {
      Hand.Link l = pull;
      if (l == null) {
         return false;
      } else if (p.isAlive() && pullFrom != null && pullAge <= l.ticks + 8 && p.level().getEntity(l.helper) instanceof Player) {
         pullAge++;
         double u = Math.min(1.0, ((double)pullAge + 1.0) / (double)l.ticks);
         double across = smooth(u);
         double y = Mth.lerp(smooth(u / 0.7), pullFrom.y, l.to.y + 0.2) - 0.2 * smooth((u - 0.8) / 0.2);
         Vec3 step = new Vec3(Mth.lerp(across, pullFrom.x, l.to.x), y, Mth.lerp(across, pullFrom.z, l.to.z)).subtract(p.position());
         double len = step.length();
         if (len > 0.42) {
            step = step.scale(0.42 / len);
         }

         p.setDeltaMovement(step);
         p.resetFallDistance();
         return true;
      } else {
         pull = null;
         return false;
      }
   }

   public static final class Link {
      public final int helper;
      public final int state;
      public final int other;
      public final Vec3 to;
      public final int ticks;
      public final long since = System.currentTimeMillis();

      Link(int helper, int state, int other, Vec3 to, int ticks) {
         this.helper = helper;
         this.state = state;
         this.other = other;
         this.to = to;
         this.ticks = ticks;
      }
   }

   public static final class Mark {
      public final String name;
      public final Vec3 at;
      public final int kind;
      public final long born = System.currentTimeMillis();
      public volatile boolean fresh = true;

      Mark(String name, Vec3 at, int kind) {
         this.name = name;
         this.at = at;
         this.kind = kind;
      }
   }

   private static final class Offer {
      int state = 1;
      UUID target;
      Vec3 post;
      Vec3 to = Vec3.ZERO;
      long until;
      int ticks;
      int age;
   }
}
