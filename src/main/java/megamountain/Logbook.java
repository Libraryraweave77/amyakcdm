package megamountain;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import java.util.function.Consumer;
import megamountain.shape.Mountain;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component.Serializer;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedData.Factory;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class Logbook {
   public static final int ASCENT = 0;
   public static final int NO_RETURN = 1;
   public static final int LOST = 2;
   public static final int RETREAT = 3;
   public static final int DIED = 4;
   private static final int AWAY = 60;
   private static final int KEPT = 300;
   private static final long TOGETHER = 6000L;
   private static final ChatFormatting[] GRADE = new ChatFormatting[]{
      ChatFormatting.GREEN, ChatFormatting.YELLOW, ChatFormatting.GOLD, ChatFormatting.RED, ChatFormatting.DARK_RED
   };
   private static final ChatFormatting[] ENDED = new ChatFormatting[]{
      ChatFormatting.GOLD, ChatFormatting.GOLD, ChatFormatting.RED, ChatFormatting.YELLOW, ChatFormatting.RED
   };
   private static final WeakHashMap<ServerPlayer, Logbook.Seen> SEEN = new WeakHashMap<>();
   public static Consumer<Logbook.Page> opener = page -> {
   };

   public static void register(RegisterPayloadHandlersEvent event) {
      event.registrar("1").playToClient(Logbook.Page.TYPE, Logbook.Page.CODEC, (payload, ctx) -> opener.accept(payload));
   }

   private static CompoundTag attempt(ServerPlayer p) {
      CompoundTag root = MountainEvents.saved(p);
      return root.contains("attempt") ? root.getCompound("attempt") : null;
   }

   private static long day(ServerPlayer p) {
      return p.serverLevel().getDayTime() / 24000L + 1L;
   }

   private static CompoundTag begin(ServerPlayer p, Mountain m, boolean base) {
      CompoundTag a = new CompoundTag();
      a.putLong("seed", m.seed);
      a.putString("kind", m.character());
      a.putInt("grade", m.peril.grade());
      a.putInt("peak", m.peakY);
      a.putInt("x", m.sx);
      a.putInt("z", m.sz);
      a.putInt("baseY", m.camps.get(0).y());
      a.putInt("campY", m.camps.get(1).y());
      a.putBoolean("base", base);
      a.putInt("high", (int)p.getY());
      a.putInt("diff", Config.difficulty().ordinal());
      a.putLong("day", day(p));
      return a;
   }

   static void tick(ServerPlayer p, MountainEvents.State s, Mountain m, boolean inBase) {
      CompoundTag root = MountainEvents.saved(p);
      CompoundTag a = attempt(p);
      Logbook.Seen seen = SEEN.computeIfAbsent(p, k -> new Logbook.Seen());
      long clock = p.serverLevel().getDayTime();
      long dt = clock - seen.clock;
      dt = seen.clock >= 0L && dt > 0L && dt <= 30000L ? dt : 20L;
      boolean carried = seen.clock >= 0L && (Math.hypot(p.getX() - seen.x, p.getZ() - seen.z) > 150.0 || p.getY() - seen.y > 48.0);
      seen.clock = clock;
      seen.x = p.getX();
      seen.y = p.getY();
      seen.z = p.getZ();
      if (a != null && (m == null || m.seed != a.getLong("seed"))) {
         int away = a.getInt("away") + 1;
         a.putInt("away", away);
         if (m == null && away <= 60) {
            return;
         }

         end(p, a, a.contains("summit") ? 1 : 3);
         a = null;
      }

      if (m != null) {
         boolean aided = p.isCreative() || p.isSpectator() || carried;
         if (a == null) {
            a = begin(p, m, inBase);
            root.put("attempt", a);
         }

         a.remove("away");
         if (aided && !a.getBoolean("void")) {
            a.putBoolean("void", true);
            if (carried && !inBase) {
               p.displayClientMessage(Component.translatable("message.megamountain.log.void").withStyle(ChatFormatting.GRAY), false);
            }
         }

         a.putLong("ticks", a.getLong("ticks") + dt);
         a.putInt("high", Math.max(a.getInt("high"), (int)p.getY()));
         a.putInt("diff", Math.min(a.getInt("diff"), Config.difficulty().ordinal()));
         if (MountainEvents.onRope(p)) {
            a.putBoolean("ropes", true);
         }

         if (Math.hypot(p.getX() - (double)m.sx - 0.5, p.getZ() - (double)m.sz - 0.5) <= 7.0 && p.getY() >= (double)(m.peakY - 3)) {
            summit(p, m);
         }

         if (inBase) {
            if (a.contains("summit")) {
               end(p, a, 0);
            } else if (a.getInt("high") >= a.getInt("campY")) {
               end(p, a, 3);
            }

            root.put("attempt", begin(p, m, true));
         }
      }
   }

   public static void summit(ServerPlayer p, Mountain m) {
      CompoundTag a = attempt(p);
      if (a != null && a.getLong("seed") == m.seed && !a.contains("summit") && !a.getBoolean("void") && !p.isCreative() && !p.isSpectator()) {
         MountainEvents.State s = MountainEvents.stateOf(p);
         int others = 0;

         for (ServerPlayer q : p.server.getPlayerList().getPlayers()) {
            if (q != p && !q.isSpectator() && q.level() == p.level() && MountainEvents.stateOf(q).mountain == m) {
               others++;
            }
         }

         a.putLong("summit", a.getLong("ticks"));
         a.putLong("day", day(p));
         a.putInt("high", m.peakY);
         a.putInt("party", others);
         a.putInt("weather", (s.weather == null ? Weather.at(m, p.serverLevel().getGameTime()) : s.weather).ordinal());
         a.putBoolean("first", Logbook.Records.of(p.server).summit(p, a));
         MutableComponent style = style(a, false);
         if (a.getBoolean("first")) {
            style.append(", ").append(Component.translatable("log.megamountain.first"));
         }

         p.server
            .getPlayerList()
            .broadcastSystemMessage(
               Component.translatable("message.megamountain.log.summit", p.getDisplayName(), peak(a), grade(a.getInt("grade")), toSummit(a), style)
                  .withStyle(ChatFormatting.GOLD),
               false
            );
      }
   }

   static void oxygen(ServerPlayer p) {
      CompoundTag a = attempt(p);
      if (a != null) {
         a.putBoolean("oxygen", true);
      }
   }

   static void count(ServerPlayer p, String what) {
      CompoundTag a = attempt(p);
      if (a != null && !p.isCreative() && !p.isSpectator()) {
         a.putInt(what, a.getInt(what) + 1);
      }
   }

   private static void end(ServerPlayer p, CompoundTag a, int type) {
      CompoundTag root = MountainEvents.saved(p);
      root.remove("attempt");
      boolean summit = a.contains("summit");
      if (!a.getBoolean("void") && (summit || a.getInt("high") >= (type == 4 ? a.getInt("baseY") + 12 : a.getInt("campY")))) {
         a.remove("away");
         a.putInt("type", type);
         if (!summit) {
            a.putLong("day", day(p));
         }

         ListTag log = root.getList("log", 10);
         log.add(a);

         while (log.size() > 300) {
            log.remove(0);
         }

         root.put("log", log);
         if (type == 0) {
            p.displayClientMessage(Component.translatable("message.megamountain.log.complete", time(a.getLong("ticks"))).withStyle(ChatFormatting.GREEN), false);
            p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);
            if (!a.getBoolean("oxygen")) {
               MountainEvents.award(p, "no_oxygen");
            }

            if (a.getInt("grade") >= 5) {
               MountainEvents.award(p, "extreme");
            }
         } else if (type == 3) {
            p.displayClientMessage(Component.translatable("message.megamountain.log.retreat", a.getInt("high")).withStyle(ChatFormatting.YELLOW), false);
         }
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public void onDeath(LivingDeathEvent event) {
      if (event.getEntity() instanceof ServerPlayer p) {
         CompoundTag a = attempt(p);
         if (a != null) {
            a.putInt("at", (int)p.getY());
            a.putString("cause", Serializer.toJson(event.getSource().getLocalizedDeathMessage(p), p.registryAccess()));
            end(p, a, a.contains("summit") ? 2 : 4);
         }
      }
   }

   @SubscribeEvent
   public void onCommands(RegisterCommandsEvent event) {
      LiteralArgumentBuilder<CommandSourceStack> log = Commands.literal("log")
         .executes(ctx -> print(ctx.getSource(), ctx.getSource().getPlayerOrException()))
         .then(Commands.argument("player", EntityArgument.player()).executes(ctx -> print(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"))));
      event.getDispatcher().register(Commands.literal("megamountain").then(log).then(Commands.literal("records").executes(ctx -> records(ctx.getSource()))));
   }

   private static int print(CommandSourceStack src, ServerPlayer p) {
      for (Component line : lines(page(p).data(), p.registryAccess())) {
         src.sendSuccess(() -> line, false);
      }

      return 1;
   }

   private static int records(CommandSourceStack src) {
      for (Component line : Logbook.Records.of(src.getServer()).lines()) {
         src.sendSuccess(() -> line, false);
      }

      return 1;
   }

   private static Logbook.Page page(ServerPlayer p) {
      CompoundTag data = new CompoundTag();
      data.putString("name", p.getGameProfile().getName());
      data.put("log", MountainEvents.saved(p).getList("log", 10).copy());
      return new Logbook.Page(data);
   }

   public static void open(ServerPlayer p) {
      PacketDistributor.sendToPlayer(p, page(p));
   }

   static Component grade(int grade) {
      int g = Math.max(1, Math.min(5, grade));
      return Component.translatable("grade.megamountain." + g).withStyle(GRADE[g - 1]);
   }

   private static Component peak(CompoundTag e) {
      return Component.translatable("log.megamountain.peak", Component.translatable(e.getString("kind")), e.getInt("peak"), e.getInt("x"), e.getInt("z"));
   }

   static Component time(long ticks) {
      long hours = ticks / 1000L;
      return hours >= 24L
         ? Component.translatable("log.megamountain.time_days", hours / 24L, hours % 24L)
         : Component.translatable("log.megamountain.time_hours", hours, ticks % 1000L * 60L / 1000L);
   }

   private static Component toSummit(CompoundTag e) {
      return Component.translatable(e.getBoolean("base") ? "log.megamountain.to_summit" : "log.megamountain.to_summit_other", time(e.getLong("summit")));
   }

   private static MutableComponent oxygen(boolean used) {
      return Component.translatable(used ? "log.megamountain.oxygen.yes" : "log.megamountain.oxygen.no");
   }

   private static MutableComponent style(CompoundTag e, boolean full) {
      MutableComponent out = Component.empty().append(oxygen(e.getBoolean("oxygen")));
      out.append(", ").append(Component.translatable(e.getBoolean("ropes") ? "log.megamountain.ropes.yes" : "log.megamountain.ropes.no"));
      if (e.contains("party")) {
         int others = e.getInt("party");
         out.append(", ").append(others == 0 ? Component.translatable("log.megamountain.solo") : Component.translatable("log.megamountain.party", others));
      }

      if (full) {
         Config.Difficulty[] all = Config.Difficulty.values();
         String d = all[Math.max(0, Math.min(all.length - 1, e.getInt("diff")))].name().toLowerCase();
         out.append(", ").append(Component.translatable("log.megamountain.difficulty", Component.translatable("difficulty.megamountain." + d)));
      }

      return out;
   }

   private static void entry(CompoundTag e, Provider registries, List<Component> out) {
      int type = Math.max(0, Math.min(4, e.getInt("type")));
      boolean summit = e.contains("summit");
      MutableComponent head = Component.translatable(
         "log.megamountain.head",
         e.getLong("day"),
         Component.translatable("log.megamountain.type." + type).withStyle(ENDED[type], ChatFormatting.BOLD),
         peak(e),
         grade(e.getInt("grade"))
      );
      if (e.getBoolean("first")) {
         head.append(" ").append(Component.translatable("log.megamountain.first_mark").withStyle(ChatFormatting.AQUA));
      }

      out.add(head);
      MutableComponent times = Component.empty();
      if (summit) {
         times.append(toSummit(e));
         if (type == 0) {
            times.append(". ").append(Component.translatable("log.megamountain.round_trip", time(e.getLong("ticks"))));
         }
      } else {
         times.append(Component.translatable("log.megamountain.high_point", e.getInt("high"), e.getInt("peak"), time(e.getLong("ticks"))));
      }

      out.add(Component.literal("  ").append(times).withStyle(ChatFormatting.WHITE));
      if (e.contains("cause")) {
         Component cause;
         try {
            cause = Serializer.fromJson(e.getString("cause"), registries);
         } catch (RuntimeException var9) {
            cause = null;
         }

         out.add(
            Component.literal("  ")
               .append(Component.translatable("log.megamountain.died_at", e.getInt("at"), cause == null ? Component.literal("?") : cause))
               .withStyle(ChatFormatting.RED)
         );
      }

      out.add(Component.literal("  ").append(style(e, true)).withStyle(ChatFormatting.GRAY));
      MutableComponent cond = Component.empty();
      if (summit && e.contains("weather")) {
         Weather[] all = Weather.values();
         cond.append(Component.translatable("log.megamountain.weather", all[Math.max(0, Math.min(all.length - 1, e.getInt("weather")))].text())).append(". ");
      }

      cond.append(Component.translatable("log.megamountain.harm", e.getInt("falls"), e.getInt("injuries")));
      out.add(Component.literal("  ").append(cond).withStyle(ChatFormatting.GRAY));
   }

   public static List<Component> lines(CompoundTag data, Provider registries) {
      List<Component> out = new ArrayList<>();
      ListTag log = data.getList("log", 10);
      out.add(Component.translatable("log.megamountain.title", data.getString("name")).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
      if (log.isEmpty()) {
         out.add(Component.translatable("log.megamountain.empty").withStyle(ChatFormatting.GRAY));
         return out;
      } else {
         int summits = 0;
         int clean = 0;
         int highest = 0;
         int hardest = 0;
         int retreats = 0;
         int deaths = 0;
         int firsts = 0;
         Map<String, Integer> kinds = new LinkedHashMap<>();

         for (int i = 0; i < log.size(); i++) {
            CompoundTag e = log.getCompound(i);
            int type = e.getInt("type");
            if (e.contains("summit")) {
               summits++;
               clean += e.getBoolean("oxygen") ? 0 : 1;
               highest = Math.max(highest, e.getInt("peak"));
               hardest = Math.max(hardest, e.getInt("grade"));
               firsts += e.getBoolean("first") ? 1 : 0;
               kinds.merge(e.getString("kind"), 1, Integer::sum);
            }

            retreats += type == 3 ? 1 : 0;
            deaths += type != 2 && type != 4 ? 0 : 1;
         }

         out.add(Component.translatable("log.megamountain.attempts", log.size(), summits, retreats, deaths).withStyle(ChatFormatting.YELLOW));
         if (summits > 0) {
            out.add(Component.translatable("log.megamountain.totals", clean, firsts, highest, grade(hardest)).withStyle(ChatFormatting.YELLOW));
            MutableComponent list = Component.empty();

            for (Entry<String, Integer> k : kinds.entrySet()) {
               if (!list.getSiblings().isEmpty()) {
                  list.append(", ");
               }

               list.append(Component.translatable(k.getKey())).append(" ×" + k.getValue());
            }

            out.add(Component.translatable("log.megamountain.kinds", list).withStyle(ChatFormatting.YELLOW));
         }

         for (int i = log.size() - 1; i >= 0; i--) {
            out.add(Component.empty());
            entry(log.getCompound(i), registries, out);
         }

         return out;
      }
   }

   public static record Page(CompoundTag data) implements CustomPacketPayload {
      public static final Type<Logbook.Page> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("megamountain", "log"));
      public static final StreamCodec<RegistryFriendlyByteBuf, Logbook.Page> CODEC = StreamCodec.of((buf, p) -> buf.writeNbt(p.data), buf -> {
         CompoundTag t = buf.readNbt();
         return new Logbook.Page(t == null ? new CompoundTag() : t);
      });

      @Override
      public Type<Logbook.Page> type() {
         return TYPE;
      }
   }

   public static final class Records extends SavedData {
      private final Map<Long, CompoundTag> peaks = new TreeMap<>();

      static Logbook.Records of(MinecraftServer server) {
         ServerLevel level = server.overworld();
         return level.getDataStorage().computeIfAbsent(new Factory<>(Logbook.Records::new, Logbook.Records::load, null), "megamountain_records");
      }

      private static Logbook.Records load(CompoundTag tag, Provider registries) {
         Logbook.Records r = new Logbook.Records();
         ListTag list = tag.getList("peaks", 10);

         for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            r.peaks.put(t.getLong("seed"), t);
         }

         return r;
      }

      @Override
      public CompoundTag save(CompoundTag tag, Provider registries) {
         ListTag list = new ListTag();
         list.addAll(this.peaks.values());
         tag.put("peaks", list);
         return tag;
      }

      boolean summit(ServerPlayer p, CompoundTag a) {
         String name = p.getGameProfile().getName();
         long now = p.serverLevel().getGameTime();
         CompoundTag t = this.peaks.computeIfAbsent(a.getLong("seed"), k -> {
            CompoundTag made = new CompoundTag();
            made.putLong("seed", k);

            for (String key : new String[]{"kind", "grade", "peak", "x", "z"}) {
               made.put(key, a.get(key).copy());
            }

            made.putLong("firstDay", a.getLong("day"));
            made.putLong("firstAt", now);
            made.put("first", new ListTag());
            return made;
         });
         ListTag first = t.getList("first", 8);
         boolean isFirst = false;
         if (Math.abs(now - t.getLong("firstAt")) <= 6000L && !first.contains(StringTag.valueOf(name)) && !t.getCompound("climbers").contains(name)) {
            first.add(StringTag.valueOf(name));
            t.put("first", first);
            isFirst = true;
         }

         CompoundTag climbers = t.getCompound("climbers");
         climbers.putInt(name, climbers.getInt(name) + 1);
         t.put("climbers", climbers);
         long ticks = a.getLong("summit");
         if (a.getBoolean("base") && (!t.contains("fastTicks") || ticks < t.getLong("fastTicks"))) {
            t.putLong("fastTicks", ticks);
            t.putString("fastName", name);
            t.putLong("fastDay", a.getLong("day"));
            t.putBoolean("fastOxygen", a.getBoolean("oxygen"));
         }

         this.setDirty();
         return isFirst;
      }

      List<Component> lines() {
         List<Component> out = new ArrayList<>();
         out.add(Component.translatable("command.megamountain.records.title").withStyle(ChatFormatting.GOLD));
         if (this.peaks.isEmpty()) {
            out.add(Component.translatable("command.megamountain.records.none").withStyle(ChatFormatting.GRAY));
         }

         for (CompoundTag t : this.peaks.values()) {
            out.add(
               Component.translatable("command.megamountain.records.peak", Logbook.peak(t), Logbook.grade(t.getInt("grade"))).withStyle(ChatFormatting.YELLOW)
            );
            ListTag first = t.getList("first", 8);
            StringBuilder names = new StringBuilder();

            for (int i = 0; i < first.size(); i++) {
               names.append(i > 0 ? ", " : "").append(first.getString(i));
            }

            out.add(Component.literal("  ").append(Component.translatable("command.megamountain.records.first", names.toString(), t.getLong("firstDay"))));
            if (t.contains("fastTicks")) {
               out.add(
                  Component.literal("  ")
                     .append(
                        Component.translatable(
                           "command.megamountain.records.fastest",
                           t.getString("fastName"),
                           Logbook.time(t.getLong("fastTicks")),
                           t.getLong("fastDay"),
                           Logbook.oxygen(t.getBoolean("fastOxygen"))
                        )
                     )
               );
            }

            CompoundTag climbers = t.getCompound("climbers");
            StringBuilder all = new StringBuilder();

            for (String name : new TreeSet<>(climbers.getAllKeys())) {
               all.append(all.length() > 0 ? ", " : "").append(name);
               if (climbers.getInt(name) > 1) {
                  all.append(" ×").append(climbers.getInt(name));
               }
            }

            out.add(
               Component.literal("  ").append(Component.translatable("command.megamountain.records.climbers", all.toString())).withStyle(ChatFormatting.GRAY)
            );
         }

         return out;
      }
   }

   private static final class Seen {
      long clock = -1L;
      double x;
      double y;
      double z;
   }
}
