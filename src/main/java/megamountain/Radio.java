package megamountain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import megamountain.shape.Mountain;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Walkie-talkies. Voice is carried by Simple Voice Chat when it is installed (see megamountain.radio.VoicePlugin); this
 * class decides who hears whom and how well.
 *
 * <p>A set is half-duplex: hold use to key it, and while keyed it hears nothing. A channel carries one voice at a
 * time, so whoever keys up second is refused until the first lets go. How well a voice arrives depends on distance,
 * on how much mountain stands between the two sets, and on the weather; and a battery lasts less in a storm.
 */
public final class Radio {
   public static final int IDLE = 0;
   public static final int TX = 1;
   public static final int RX = 2;
   public static final int BUSY = 3;
   public static final int NO_VOICE = 4;
   public static final int CHANNELS = 8;
   /** Battery, as item durability. */
   public static final int CHARGE = 1200;
   public static final int TONE_ROGER = 0;
   public static final int TONE_BUSY = 1;
   public static final int TONE_KEY = 2;
   /** Below this nothing intelligible gets through and the squelch stays shut. */
   private static final float SQUELCH = 0.06F;
   /** Routes as the voice thread reads them: who is keyed, and where each voice goes. */
   public static volatile Map<UUID, Link[]> routes = Map.of();
   /** Set by the voice chat plugin when it loads. */
   public static volatile Voice voice;
   private static final Map<UUID, Integer> keyed = new HashMap<>();
   private static final Set<UUID> refused = new HashSet<>();
   private static final Map<UUID, Integer> sent = new HashMap<>();
   private static int clock;

   public interface Voice {
      void tone(ServerPlayer to, int tone);
   }

   /**
    * One listener of one voice. {@code speaker} is a bystander who hears it from the set of the climber standing at
    * the given place rather than from a set of their own.
    */
   public record Link(UUID to, float quality, boolean speaker, double x, double y, double z) {
   }

   private record Unit(ServerPlayer player, ItemStack stack, int channel, boolean keying) {
   }

   public static int channel(ItemStack stack) {
      CustomData data = stack.get(DataComponents.CUSTOM_DATA);
      return data == null ? 1 : Mth.clamp(data.copyTag().getInt("channel"), 1, CHANNELS);
   }

   public static void channel(ItemStack stack, int channel) {
      CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("channel", channel));
   }

   public static boolean charged(ItemStack stack) {
      return stack.getDamageValue() < CHARGE - 1;
   }

   private static void drain(ItemStack stack, int amount) {
      stack.setDamageValue(Math.min(CHARGE - 1, stack.getDamageValue() + amount));
   }

   private static boolean walkie(ItemStack stack) {
      return stack.is(ModItems.WALKIE_TALKIE.get());
   }

   /** The set a climber is using: the one in hand, else the first live one they carry. */
   private static ItemStack carried(Player p) {
      if (p.isUsingItem() && walkie(p.getUseItem())) {
         return p.getUseItem();
      } else {
         ItemStack found = ItemStack.EMPTY;
         if (walkie(p.getMainHandItem())) {
            found = p.getMainHandItem();
         } else if (walkie(p.getOffhandItem())) {
            found = p.getOffhandItem();
         }

         for (int i = 0; i < p.getInventory().getContainerSize() && (found.isEmpty() || !charged(found)); i++) {
            ItemStack stack = p.getInventory().getItem(i);
            if (walkie(stack) && (found.isEmpty() || charged(stack))) {
               found = stack;
            }
         }

         return found;
      }
   }

   private static double weather(ServerPlayer p) {
      MountainEvents.State s = MountainEvents.stateOf(p);
      return s.mountain != null && s.exposed ? (s.weather == Weather.BLIZZARD ? 0.55 : (s.weather == Weather.SNOW ? 0.8 : 1.0)) : 1.0;
   }

   /** 0..1: how much of a voice sent from {@code a} arrives at {@code b}. */
   static float quality(ServerPlayer a, ServerPlayer b) {
      if (a.level() != b.level()) {
         return 0.0F;
      } else {
         double range = Config.SPEC.isLoaded() ? (double)Config.RADIO_RANGE.get() : 1000.0;
         double d = a.position().distanceTo(b.position());
         if (d >= range) {
            return 0.0F;
         } else {
            double q = 1.0 - d / range * (d / range);
            Mountain m = MountainEvents.stateOf(a).mountain;
            if (m != null && m == MountainEvents.stateOf(b).mountain && d > 24.0) {
               // radio goes in straight lines: every stretch of the path that runs through the mountain costs signal
               Mountain.Col c = new Mountain.Col();
               int blocked = 0;

               for (int i = 1; i < 12; i++) {
                  double t = (double)i / 12.0;
                  m.column(Mth.floor(Mth.lerp(t, a.getX(), b.getX())), Mth.floor(Mth.lerp(t, a.getZ(), b.getZ())), c);
                  if ((double)c.top > Mth.lerp(t, a.getY(), b.getY()) + 3.0) {
                     blocked++;
                  }
               }

               q *= Math.pow(0.78, (double)blocked);
            }

            return (float)(q * Math.min(weather(a), weather(b)));
         }
      }
   }

   private static void send(ServerPlayer p, int state, int channel, float quality, String from) {
      int signal = Math.round(quality * 20.0F) * 5;
      int sig = ((state * 16 + channel) * 128 + signal) * 31 + from.hashCode();
      Integer was = sent.put(p.getUUID(), sig);
      if (was == null || was != sig) {
         PacketDistributor.sendToPlayer(p, new Net.Radio(state, channel, signal, from));
      }
   }

   private static void tone(ServerPlayer p, int tone) {
      Voice v = voice;
      if (v != null && p != null) {
         v.tone(p, tone);
      }
   }

   @SubscribeEvent
   public void onServerTick(ServerTickEvent.Post event) {
      if (++clock % 4 == 0) {
         MinecraftServer server = event.getServer();
         List<Unit> units = new ArrayList<>();
         Map<UUID, Unit> byId = new HashMap<>();

         for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            ItemStack stack = p.isAlive() && !p.isSpectator() ? carried(p) : ItemStack.EMPTY;
            if (stack.isEmpty() || !charged(stack)) {
               if (sent.containsKey(p.getUUID())) {
                  send(p, IDLE, 0, 0.0F, "");
               }
            } else {
               Unit u = new Unit(p, stack, channel(stack), p.isUsingItem() && p.getUseItem() == stack);
               units.add(u);
               byId.put(p.getUUID(), u);
            }
         }

         // those already talking keep the channel; whoever keys up within reach of one of them is refused
         List<Unit> talkers = new ArrayList<>();

         for (Unit u : units) {
            Integer on = keyed.get(u.player.getUUID());
            if (u.keying && on != null && on == u.channel) {
               talkers.add(u);
            }
         }

         boolean live = voice != null;

         for (Unit u : units) {
            UUID id = u.player.getUUID();
            if (u.keying && !talkers.contains(u)) {
               boolean free = live;

               for (Unit t : talkers) {
                  free &= t.channel != u.channel || quality(t.player, u.player) <= SQUELCH;
               }

               if (free) {
                  talkers.add(u);
                  refused.remove(id);
                  tone(u.player, TONE_KEY);
               } else if (refused.add(id)) {
                  tone(u.player, TONE_BUSY);
               }
            } else if (!u.keying) {
               refused.remove(id);
            }
         }

         Map<UUID, Link[]> old = routes;
         Map<UUID, Link[]> next = new HashMap<>();
         Map<UUID, Unit> hears = new HashMap<>();
         Map<UUID, Float> best = new HashMap<>();
         Map<UUID, Integer> now = new HashMap<>();

         for (Unit t : talkers) {
            UUID id = t.player.getUUID();
            now.put(id, t.channel);
            List<Link> links = new ArrayList<>();
            Set<UUID> reached = new HashSet<>();
            reached.add(id);

            for (Unit r : units) {
               if (r != t && r.channel == t.channel && !talkers.contains(r)) {
                  float q = quality(t.player, r.player);
                  if (q > SQUELCH) {
                     UUID to = r.player.getUUID();
                     links.add(new Link(to, q, false, 0.0, 0.0, 0.0));
                     reached.add(to);
                     if (q > best.getOrDefault(to, 0.0F)) {
                        best.put(to, q);
                        hears.put(to, t);
                     }
                  }
               }
            }

            // the set's small speaker carries a few steps: those beside a listener hear it too
            for (Link l : List.copyOf(links)) {
               ServerPlayer r = byId.get(l.to).player;

               for (ServerPlayer near : r.serverLevel().players()) {
                  if (near.distanceToSqr(r) < 36.0 && reached.add(near.getUUID())) {
                     links.add(new Link(near.getUUID(), l.quality, true, r.getX(), r.getEyeY() - 0.4, r.getZ()));
                  }
               }
            }

            next.put(id, links.toArray(new Link[0]));
         }

         routes = Map.copyOf(next);

         // the click and hiss when a voice lets go of the channel
         for (Map.Entry<UUID, Integer> e : keyed.entrySet()) {
            if (!now.containsKey(e.getKey())) {
               tone(server.getPlayerList().getPlayer(e.getKey()), TONE_ROGER);
               Link[] links = old.get(e.getKey());
               if (links != null) {
                  for (Link l : links) {
                     if (!l.speaker) {
                        tone(server.getPlayerList().getPlayer(l.to), TONE_ROGER);
                     }
                  }
               }
            }
         }

         keyed.clear();
         keyed.putAll(now);
         boolean second = clock % 20 == 0;

         for (Unit u : units) {
            UUID id = u.player.getUUID();
            Unit from = hears.get(id);
            int state = now.containsKey(id) ? TX : (u.keying ? (live ? BUSY : NO_VOICE) : (from != null ? RX : IDLE));
            send(u.player, state, u.channel, state == RX ? best.get(id) : 0.0F, from != null && state == RX ? from.player.getGameProfile().getName() : "");
            if (second && !u.player.isCreative()) {
               // lithium hates the cold: out in a storm a battery gives half of what it holds
               int cold = weather(u.player) < 1.0 ? 2 : 1;
               if (state == TX) {
                  drain(u.stack, 4 * cold);
               } else if (state == RX) {
                  drain(u.stack, cold);
               } else if (clock % 600 == 0) {
                  drain(u.stack, cold);
               }
            }
         }

         sent.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
      }
   }

   @SubscribeEvent
   public void onStopped(ServerStoppedEvent event) {
      routes = Map.of();
      keyed.clear();
      refused.clear();
      sent.clear();
   }
}
