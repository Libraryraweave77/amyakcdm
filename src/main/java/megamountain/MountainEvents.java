package megamountain;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.WeakHashMap;
import megamountain.shape.Mountain;
import megamountain.shape.Mountains;
import megamountain.shape.Noise;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent.Action;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent.Post;
import net.neoforged.neoforge.network.PacketDistributor;

public class MountainEvents {
   private static final int SNOWLINE = 250;
   public static final int STRIKE_TICKS = 7;
   private static final String[] COMPASS = new String[]{
      "compass.megamountain.north",
      "compass.megamountain.north_east",
      "compass.megamountain.east",
      "compass.megamountain.south_east",
      "compass.megamountain.south",
      "compass.megamountain.south_west",
      "compass.megamountain.west",
      "compass.megamountain.north_west"
   };
   private static final WeakHashMap<ServerPlayer, MountainEvents.State> states = new WeakHashMap<>();
   public static final String[] RISK = new String[]{"risk.megamountain.low", "risk.megamountain.considerable", "risk.megamountain.high"};
   private static final String[] GUIDE = new String[]{
      "guide.megamountain.1",
      "guide.megamountain.2",
      "guide.megamountain.3",
      "guide.megamountain.4",
      "guide.megamountain.5",
      "guide.megamountain.6",
      "guide.megamountain.7",
      "guide.megamountain.8",
      "guide.megamountain.9",
      "guide.megamountain.10",
      "guide.megamountain.log",
      "guide.megamountain.team",
      "guide.megamountain.signals"
   };

   private static Component duration(long seconds) {
      return Component.translatable("message.megamountain.duration", seconds / 60L, seconds % 60L);
   }

   private static MountainEvents.Site site(Mountain m, int x, int z, int y) {
      MountainEvents.Site t = new MountainEvents.Site();
      Mountain.Col c = new Mountain.Col();
      m.column(x + 5, z, c);
      double e = (double)c.top;
      m.column(x - 5, z, c);
      double w = (double)c.top;
      m.column(x, z + 5, c);
      double s = (double)c.top;
      m.column(x, z - 5, c);
      double n = (double)c.top;
      double gx = e - w;
      double gz = s - n;
      double g = Math.hypot(gx, gz);
      t.steep = g / 10.0;
      if (g > 0.01) {
         t.dx = -gx / g;
         t.dz = -gz / g;
      }

      for (int[] d : new int[][]{{4, 0}, {-4, 0}, {0, 4}, {0, -4}, {6, 6}, {-6, 6}, {6, -6}, {-6, -6}, {9, 0}, {-9, 0}, {0, 9}, {0, -9}}) {
         m.column(x + d[0], z + d[1], c);
         t.cliff = Math.max(t.cliff, c.top - y);
      }

      m.column(x, z, t.col);
      return t;
   }

   static DamageSource source(ServerLevel level, String name) {
      return new DamageSource(
         level.registryAccess()
            .registryOrThrow(Registries.DAMAGE_TYPE)
            .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath("megamountain", name)))
      );
   }

   static CompoundTag saved(ServerPlayer p) {
      CompoundTag root = p.getPersistentData();
      if (!root.contains("PlayerPersisted")) {
         root.put("PlayerPersisted", new CompoundTag());
      }

      CompoundTag keep = root.getCompound("PlayerPersisted");
      if (!keep.contains("megamountain")) {
         keep.put("megamountain", new CompoundTag());
      }

      return keep.getCompound("megamountain");
   }

   static MountainEvents.State stateOf(ServerPlayer p) {
      return state(p);
   }

   private static MountainEvents.State state(ServerPlayer p) {
      MountainEvents.State s = states.computeIfAbsent(p, k -> new MountainEvents.State());
      if (!s.loaded) {
         CompoundTag t = saved(p);
         s.acc = t.getFloat("acc");
         s.high = t.getFloat("high");
         s.fatigue = t.getFloat("fatigue");
         s.water = t.contains("water") ? t.getFloat("water") : 100.0F;
         s.loaded = true;
      }

      return s;
   }

   private static void save(ServerPlayer p, MountainEvents.State s) {
      CompoundTag t = saved(p);
      t.putFloat("acc", s.acc);
      t.putFloat("high", s.high);
      t.putFloat("fatigue", s.fatigue);
      t.putFloat("water", s.water);
   }

   private static int thinY(Mountain m) {
      return (m.camps.get(3).y() + m.camps.get(4).y()) / 2;
   }

   private static int snowline(Mountain m) {
      return 250 + m.snowOffset;
   }

   static megamountain.atmos.Sky sky(ServerLevel level, Mountain m, long time) {
      return megamountain.atmos.Sky.compute(
         m,
         snowline(m),
         time,
         level.getDayTime() % 24000L,
         level.getRainLevel(1.0F),
         level.getThunderLevel(1.0F),
         Config.weatherMode(level),
         new megamountain.atmos.Sky()
      );
   }

   /** The air where the caller stands, in numbers: what the altimeter cannot say. */
   private static int air(CommandSourceStack source) {
      ServerLevel level = source.getLevel();
      Vec3 at = source.getPosition();
      Mountain m = level.dimension() == Level.OVERWORLD
         ? Mountains.at(level.getSeed(), (int)at.x, (int)at.z, level.getMaxBuildHeight(), Config.params())
         : null;
      if (m == null) {
         source.sendFailure(Component.translatable("command.megamountain.air_none"));
         return 0;
      } else {
         megamountain.atmos.Sky s = sky(level, m, level.getGameTime());
         String[] kind = new String[]{"rain", "sleet", "snow"};
         source.sendSuccess(
            () -> Component.translatable(
               "command.megamountain.air",
               String.format("%.1f", s.tempAt(at.y)),
               Math.round(s.pressureAt(at.y)),
               Math.round(s.humidity * 100.0F),
               Math.round(s.windAt(at.y) * 100.0F),
               Math.round(s.deckBase),
               Math.round(s.deckTop),
               Math.round(s.deckCover * 100.0F),
               Component.translatable("command.megamountain.air_" + (s.precipAt(at.y) > 0.02F ? kind[s.precipKind(at.y)] : "dry")),
               Config.WeatherMode.values()[s.mode].name()
            ),
            false
         );
         return 1;
      }
   }

   public static void drink(LivingEntity entity, float amount) {
      if (entity instanceof ServerPlayer p) {
         MountainEvents.State s = state(p);
         s.water = Math.min(100.0F, s.water + amount);
      }
   }

   public static void spend(ServerPlayer p, float stamina) {
      MountainEvents.State s = state(p);
      if (!p.isCreative()) {
         s.stamina = Math.max(1.0F, s.stamina - stamina);
      }
   }

   public static void bivouac(ServerPlayer p) {
      MountainEvents.State s = state(p);
      if (s.mountain != null && p.getY() > (double)snowline(s.mountain)) {
         award(p, "bivouac");
      }
   }

   public static void summited(ServerPlayer p, Mountain m) {
      saved(p).putLong("summit", m.seed);
      Logbook.summit(p, m);
      p.displayClientMessage(Component.translatable("message.megamountain.summit_halfway").withStyle(ChatFormatting.GOLD), false);
   }

   public static boolean holdsAxe(Player p) {
      return p.getMainHandItem().is(ModItems.ICE_AXE.get()) || p.getOffhandItem().is(ModItems.ICE_AXE.get());
   }

   static Anchor[] grips(Player p) {
      return p instanceof ServerPlayer sp ? state(sp).grip : null;
   }

   private static void syncGrips(ServerPlayer p, MountainEvents.State s, boolean self) {
      Net.GripSync msg = new Net.GripSync(p.getId(), s.grip[0], s.grip[1]);
      if (self) {
         PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, msg);
      } else {
         PacketDistributor.sendToPlayersTrackingEntity(p, msg);
      }
   }

   static void grip(Player player, Net.Grip msg) {
      if (player instanceof ServerPlayer p) {
         MountainEvents.State s = state(p);
         Anchor a = msg.anchor();
         if (a == null) {
            s.grip[msg.arm()] = null;
            syncGrips(p, s, false);
         } else if (s.exhausted
            || p.isSpectator()
            || Climbing.broken(p.level(), a)
            || !p.level().isLoaded(a.pos())
            || !a.exists(p.level())
            || !Climbing.usable(p, msg.arm(), a.kind(p.level()))
            || Climbing.shoulder(p).distanceTo(a.point()) > 3.0) {
            s.grip[msg.arm()] = null;
            syncGrips(p, s, true);
         } else if (!a.equals(s.grip[msg.arm()])) {
            s.grip[msg.arm()] = a;
            InteractionHand hand = Climbing.hand(p, msg.arm());
            ItemStack held = p.getItemInHand(hand);
            boolean pick = held.is(ModItems.ICE_AXE.get());
            Vec3 at = a.point();
            p.level()
               .playSound(
                  p,
                  at.x,
                  at.y,
                  at.z,
                  pick ? ModSounds.AXE_STRIKE.get() : SoundEvents.STONE_HIT,
                  SoundSource.PLAYERS,
                  pick ? 0.7F : 0.4F,
                  0.9F + p.getRandom().nextFloat() * 0.2F
               );
            if (pick && ++s.strikes % 6 == 0) {
               held.hurtAndBreak(1, p, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
            }

            if (Config.STAMINA.get() && !p.onGround()) {
               spend(p, 0.8F * Config.drain());
            }

            syncGrips(p, s, false);
         }
      }
   }

   private static boolean ropeAt(Level level, BlockPos pos) {
      BlockState st = level.getBlockState(pos);
      return st.is(ModBlocks.FIXED_ROPE.get()) || st.is(ModBlocks.PITON.get()) && level.getBlockState(pos.below()).is(ModBlocks.FIXED_ROPE.get());
   }

   public static boolean onRope(Player p) {
      if (!p.getAbilities().flying && !p.isSpectator() && !p.isInWater()) {
         BlockPos feet = BlockPos.containing(p.getX(), p.getY() + 0.05, p.getZ());
         return ropeAt(p.level(), feet) || ropeAt(p.level(), feet.above()) || ropeAt(p.level(), feet.below());
      } else {
         return false;
      }
   }

   private static boolean rope(Player p, boolean exhausted) {
      if (!onRope(p)) {
         return false;
      } else {
         p.resetFallDistance();
         boolean up = !exhausted && (p.horizontalCollision || p.level().isClientSide && ClientState.jumpHeld);
         if (p.onGround() && !up) {
            return false;
         } else {
            Vec3 v = p.getDeltaMovement();
            p.setDeltaMovement(v.x, p.isShiftKeyDown() ? 0.0 : (up ? 0.16 : -0.42), v.z);
            return true;
         }
      }
   }

   private static void climb(ServerPlayer p, MountainEvents.State s) {
      boolean held = s.grip[0] != null || s.grip[1] != null;
      if (held) {
         boolean changed = false;

         for (int arm = 0; arm < 2; arm++) {
            Anchor a = s.grip[arm];
            if (a != null
               && (
                  s.exhausted
                     || p.tickCount % 10 == arm
                        && (!a.exists(p.level()) || !Climbing.usable(p, arm, a.kind(p.level())) || Climbing.shoulder(p).distanceTo(a.point()) > 3.5)
               )) {
               s.grip[arm] = null;
               changed = true;
            }
         }

         int hands = (s.grip[0] != null ? 1 : 0) + (s.grip[1] != null ? 1 : 0);
         boolean wet = s.exposed && (s.weather == Weather.BLIZZARD || s.weather == Weather.SNOW || p.level().isRainingAt(p.blockPosition().above()));

         for (int armx = 0; armx < 2; armx++) {
            Anchor a = s.grip[armx];
            if (a == null || !a.equals(s.loadOn[armx])) {
               s.loadOn[armx] = a;
               s.load[armx] = 0.0F;
            }

            int life = a != null && !p.onGround() ? a.life(p.level()) : 0;
            if (life > 0) {
               float before = s.load[armx];
               s.load[armx] = s.load[armx] + (hands >= 2 ? 1.0F : 2.2F) * (wet ? 1.5F : 1.0F);
               Vec3 at = a.point();
               ServerLevel level = p.serverLevel();
               BlockState st = level.getBlockState(a.pos());
               if (s.load[armx] >= (float)life) {
                  level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), at.x, at.y, at.z, 16, 0.08, 0.08, 0.08, 0.06);
                  level.playSound(null, at.x, at.y, at.z, st.getSoundType().getBreakSound(), SoundSource.BLOCKS, 0.9F, 1.3F);
                  Climbing.breakHold(level, a);
                  PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Net.HoldBroke(a));
                  p.displayClientMessage(Component.translatable("message.megamountain.hold_broke").withStyle(ChatFormatting.RED), true);
                  s.grip[armx] = null;
                  changed = true;
                  hands--;
               } else if (s.load[armx] >= (float)life * 0.45F && (before < (float)life * 0.45F || p.tickCount % 7 == 0)) {
                  level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), at.x, at.y, at.z, 3, 0.05, 0.05, 0.05, 0.02);
                  level.playSound(null, at.x, at.y, at.z, st.getSoundType().getHitSound(), SoundSource.BLOCKS, 0.7F, 0.6F + p.getRandom().nextFloat() * 0.3F);
               }
            }
         }

         if (changed || p.tickCount % 40 == 0) {
            syncGrips(p, s, changed);
         }

         held = s.grip[0] != null || s.grip[1] != null;
      }

      if (rope(p, s.exhausted)) {
         p.connection.aboveGroundTickCount = 0;
      } else if (held) {
         p.setDeltaMovement(Vec3.ZERO);
         if (!p.onGround()) {
            p.resetFallDistance();
            p.connection.aboveGroundTickCount = 0;
         }
      }
   }

   private static void climbLocal(Player p) {
      if (Hand.localPull(p)) {
         Climbing.releaseAll();
         ClientState.hung = false;
         ClientState.climbMode = 0;
      } else {
         int mode = 0;
         if (rope(p, ClientState.exhausted)) {
            Climbing.releaseAll();
         } else {
            mode = Climbing.steer(p, ClientState.stamina, ClientState.jumpHeld);
         }

         Belay.local(p, ClientState.jumpHeld);
         Falls.local(p);
         Freefall.local(p);
         ClientState.climbMode = mode;
      }
   }

   @SubscribeEvent
   public void onPlayerTick(Post event) {
      Player p = event.getEntity();
      if (p instanceof ServerPlayer player) {
         MountainEvents.State s = state(player);
         climb(player, s);
         Belay.tick(player, s);
         Team.tick(player, s);
         Hand.tick(player);
         Load.tick(player, s);
         Falls.tick(player, s);
         this.stamina(player, s);
         if (player.tickCount % 20 == 0) {
            this.refresh(player, s);
         }

         if (s.mountain != null) {
            ServerLevel level = player.serverLevel();
            if (s.cold > 0) {
               int step = 2 + (player.tickCount % Math.max(1, 12 >> s.cold) == 0 ? 1 : 0);
               player.setTicksFrozen(Math.min(player.getTicksRequiredToFreeze() + 2, player.getTicksFrozen() + step));
            }
         }
      } else if (p.isLocalPlayer()) {
         climbLocal(p);
      }
   }

   private static boolean nearPiton(ServerPlayer p) {
      MutableBlockPos pos = new MutableBlockPos();
      BlockPos c = p.blockPosition();

      for (int dx = -1; dx <= 1; dx++) {
         for (int dy = -1; dy <= 2; dy++) {
            for (int dz = -1; dz <= 1; dz++) {
               if (p.level().getBlockState(pos.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz)).is(ModBlocks.PITON.get())) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private void stamina(ServerPlayer p, MountainEvents.State s) {
      double dy = p.getY() - s.tickY;
      s.tickY = p.getY();
      float cap = 100.0F;
      if (Config.STAMINA.get() && !p.isCreative() && !p.isSpectator()) {
         boolean roped = !p.onGround() && onRope(p);
         int hands = (s.grip[0] != null ? 1 : 0) + (s.grip[1] != null ? 1 : 0);
         boolean wall = !roped && !p.onGround() && hands > 0;
         boolean storm = s.mountain != null && s.weather == Weather.BLIZZARD && s.exposed;
         float strain = 1.0F
            + (s.onOxygen ? 0.0F : 0.5F * (float)s.thin)
            + (storm ? 0.4F : 0.0F)
            + (s.cold >= 2 ? 0.3F : 0.0F)
            + (p.hasEffect(ModItems.ALTITUDE_SICKNESS) ? 0.25F : 0.0F);
         cap = Math.min(Math.min(100.0F - s.fatigue * 0.6F, s.water < 25.0F ? 60.0F : 100.0F), Falls.cap(p));
         float recover = (1.0F - s.fatigue / 200.0F) * (s.water < 25.0F ? 0.5F : 1.0F);
         float heavy = (1.0F + 0.8F * s.burden) * Falls.strain(p);
         s.resting = 0;
         float change;
         if (roped) {
            if (dy > 0.02) {
               change = -0.07F * strain * heavy * Config.drain();
               s.worked = true;
            } else if (dy > -0.02) {
               change = 0.2F / strain * recover;
               s.resting = 2;
            } else {
               change = 0.05F;
            }
         } else if (!wall) {
            if (!p.onGround() && !p.isInWater() && !p.isPassenger() && !p.isSleeping()) {
               change = 0.08F;
            } else if (p.isSprinting() && s.thin > 0 && !s.onOxygen) {
               change = -0.12F * (float)s.thin;
            } else {
               change = (p.isSprinting() ? 0.2F : 0.45F) / strain * recover * (p.getFoodData().getFoodLevel() <= 6 ? 0.5F : 1.0F);
            }
         } else {
            float hold = hands >= 2 ? 0.035F : 0.11F;
            if (wearing(p, EquipmentSlot.FEET, ModItems.CRAMPON_BOOTS.get())) {
               hold *= 0.7F;
            }

            for (int arm = 0; arm < 2; arm++) {
               if (s.grip[arm] != null && !p.getItemInHand(Climbing.hand(p, arm)).is(ModItems.ICE_AXE.get())) {
                  hold *= 1.3F;
               }
            }

            if (dy > 0.02) {
               change = -(hold + 0.12F) * strain * heavy * Config.drain();
               p.causeFoodExhaustion(0.012F);
               s.worked = true;
            } else if (hands >= 2 && nearPiton(p)) {
               s.resting = 1;
               change = 0.32F / strain * recover;
            } else {
               change = -(hold + (dy < -0.02 ? 0.02F : 0.0F)) * strain * heavy * Config.drain();
            }
         }

         s.stamina = Math.max(0.0F, Math.min(Math.max(cap, 20.0F), s.stamina + change));
         if (s.stamina <= 0.0F && !s.exhausted) {
            s.exhausted = true;
            p.level().playSound(null, p.blockPosition(), ModSounds.PANT.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            p.displayClientMessage(
               Component.translatable(wall ? "message.megamountain.arms_out" : "message.megamountain.spent").withStyle(ChatFormatting.RED), true
            );
         }

         if (s.exhausted && s.stamina >= Math.min(30.0F, cap * 0.6F)) {
            s.exhausted = false;
         }

         if (s.exhausted && p.tickCount % 20 == 0) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, false, false));
         }
      } else {
         s.stamina = 100.0F;
         s.exhausted = false;
         s.resting = 0;
      }

      cap = Math.max(cap, 20.0F);
      if (p.tickCount % 4 == 0
         && (
            Math.abs(s.stamina - s.sentStamina) > 0.4F
               || s.exhausted != s.sentExhausted
               || s.resting != s.sentResting
               || Math.abs(cap - s.sentCap) > 0.5F
               || Math.abs(s.water - s.sentWater) > 0.5F
               || Math.abs(s.carried - s.sentLoad) > 0.2F
               || s.limit != s.sentLimit
         )) {
         s.sentStamina = s.stamina;
         s.sentExhausted = s.exhausted;
         s.sentResting = s.resting;
         s.sentCap = cap;
         s.sentWater = s.water;
         s.sentLoad = s.carried;
         s.sentLimit = s.limit;
         PacketDistributor.sendToPlayer(p, new Net.Vitals(s.stamina, s.exhausted, s.resting, cap, s.water, s.carried, s.limit));
      }
   }

   static boolean snowy(BlockState st) {
      return st.is(Blocks.SNOW_BLOCK) || st.is(Blocks.POWDER_SNOW) || st.is(Blocks.SNOW);
   }

   static boolean icy(BlockState st) {
      return st.is(Blocks.ICE) || st.is(Blocks.PACKED_ICE) || st.is(Blocks.BLUE_ICE);
   }

   private boolean startAvalanche(ServerPlayer p, MountainEvents.State s, MountainEvents.Site t) {
      double dx = t.dx;
      double dz = t.dz;
      if (t.steep < 0.05) {
         double a = p.getRandom().nextDouble() * Math.PI * 2.0;
         dx = Math.cos(a);
         dz = Math.sin(a);
      }

      if (!Hazards.avalanche(p.serverLevel(), p, dx, dz)) {
         return false;
      } else {
         s.cooldown = 90;
         return true;
      }
   }

   private boolean startRockfall(ServerPlayer p, MountainEvents.State s, boolean ice) {
      boolean started = Hazards.rockfall(p.serverLevel(), p, s.mountain, ice);
      s.cooldown = started ? 40 : 20;
      return started;
   }

   @SubscribeEvent
   public void onLevelTick(net.neoforged.neoforge.event.tick.LevelTickEvent.Post event) {
      if (event.getLevel() instanceof ServerLevel level) {
         Hazards.tick(level);
      }
   }

   @SubscribeEvent
   public void onServerStopped(ServerStoppedEvent event) {
      Hazards.clear();
   }

   private void hazards(ServerPlayer player, MountainEvents.State s, ServerLevel level, Mountain m, Weather w, long time) {
      MountainEvents.Site t = site(m, player.getBlockX(), player.getBlockZ(), player.getBlockY());
      Weather before = Weather.at(m, time - 6000L);
      int fresh = before == Weather.BLIZZARD ? 2 : (before == Weather.SNOW ? 1 : 0);
      int now = w == Weather.BLIZZARD ? 2 : (w == Weather.SNOW ? 1 : 0);
      s.risk = Math.min(2, Math.max(now, fresh) + (w == Weather.WIND && fresh > 0 ? 1 : 0));
      if (s.cooldown > 0) {
         s.cooldown--;
      }

      if (Config.HAZARDS.get() && !player.isCreative() && !player.isSpectator() && (player.onGround() || Climbing.hands(player) > 0)) {
         double y = player.getY();
         RandomSource r = player.getRandom();
         BlockPos feet = player.blockPosition();
         BlockState under = level.getBlockState(BlockPos.containing(player.getX(), y - 0.2, player.getZ()));
         boolean crampons = wearing(player, EquipmentSlot.FEET, ModItems.CRAMPON_BOOTS.get());
         double moved = s.moved;
         double mvx = s.mvx;
         double mvz = s.mvz;
         if (t.col.crev > 0
            && t.col.lid
            && !(under.getBlock() instanceof LadderBridgeBlock)
            && Math.abs(feet.getY() - t.col.lidY) <= 1
            && moved > 0.3
            && r.nextInt(crampons ? 3 : 2) == 0) {
            boolean broke = false;

            for (int dx = -1; dx <= 1; dx++) {
               for (int dz = -1; dz <= 1; dz++) {
                  for (int dy = -1; dy <= 0; dy++) {
                     BlockPos pos = feet.offset(dx, dy, dz);
                     if (level.getBlockState(pos).is(Blocks.POWDER_SNOW)) {
                        level.destroyBlock(pos, false);
                        broke = true;
                     }
                  }
               }
            }

            if (broke) {
               level.playSound(null, feet, ModSounds.WHUMPF.get(), SoundSource.AMBIENT, 1.0F, 1.0F);
               PacketDistributor.sendToPlayer(player, new Net.Cue(3, 0.0F, 0.0F));
               player.displayClientMessage(Component.translatable("message.megamountain.snow_bridge").withStyle(ChatFormatting.RED), true);
               return;
            }
         }

         if (s.cooldown < 80) {
            Falls.slip(player, s, crampons);
         }

         if (s.cooldown <= 0 && s.exposed && !Hazards.avalancheNear(player)) {
            if (y > (double)(snowline(m) + 10)
               && t.steep >= 0.45
               && t.steep <= 1.45
               && (snowy(under) || snowy(level.getBlockState(feet)))
               && r.nextInt(Peril.odds(s.risk == 2 ? 140 : (s.risk == 1 ? 480 : 2600), m.peril.avalanche())) == 0) {
               this.startAvalanche(player, s, t);
            } else {
               long clock = level.getDayTime() % 24000L;
               boolean sunOnFace = clock > 3500L && clock < 11500L;
               if ((t.col.serac || t.col.glacier && t.cliff >= 6) && y > (double)(snowline(m) - 20)) {
                  if (r.nextInt(Peril.odds(sunOnFace ? 220 : 900, m.peril.icefall())) == 0) {
                     this.startRockfall(player, s, true);
                  }
               } else if (t.cliff >= 9
                  && y > 150.0
                  && r.nextInt(Peril.odds((sunOnFace ? 420 : 1500) / (w != Weather.BLIZZARD && w != Weather.WIND ? 1 : 2), m.peril.rockfall())) == 0) {
                  this.startRockfall(player, s, false);
               }
            }
         }
      }
   }

   private static boolean wearing(ServerPlayer p, EquipmentSlot slot, Item item) {
      return p.getItemBySlot(slot).is(item);
   }

   private static boolean nearFire(ServerLevel level, BlockPos c) {
      MutableBlockPos pos = new MutableBlockPos();

      for (int dx = -4; dx <= 4; dx++) {
         for (int dy = -2; dy <= 2; dy++) {
            for (int dz = -4; dz <= 4; dz++) {
               BlockState st = level.getBlockState(pos.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz));
               if (st.getBlock() instanceof CampfireBlock && st.getValue(CampfireBlock.LIT) || st.is(ModBlocks.STOVE.get())) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private void refresh(ServerPlayer player, MountainEvents.State s) {
      ServerLevel level = player.serverLevel();
      Mountain m = level.dimension() == Level.OVERWORLD
         ? Mountains.at(level.getSeed(), player.getBlockX(), player.getBlockZ(), level.getMaxBuildHeight(), Config.params())
         : null;
      Peril.tick(player, m);
      if (m == null) {
         if (s.synced) {
            PacketDistributor.sendToPlayer(player, Net.MountainSync.OFF);
         }

         s.synced = false;
         s.mountain = null;
         s.cold = 0;
         s.glare = 0;
         s.thin = 0;
         s.onOxygen = false;
         s.hypoxia = 0;
         s.risk = 0;
         s.water = Math.min(100.0F, s.water + 1.0F);
         s.fatigue = Math.max(0.0F, s.fatigue - 0.25F);
         s.acc = Math.max(0.0F, s.acc - 0.02F);
         s.high = s.acc;
         s.worked = false;
         Logbook.tick(player, s, null, false);
         if (player.tickCount % 100 == 0) {
            save(player, s);
         }
      } else {
         long time = level.getGameTime();
         Weather w = Weather.at(m, time);
         double y = player.getY();
         int zone = y >= (double)m.deathZoneY ? 3 : (y >= (double)thinY(m) ? 2 : (y > (double)snowline(m) ? 1 : 0));
         if (y > 200.0 && player.getRandom().nextInt(420) == 0) {
            player.playNotifySound(ModSounds.RUMBLE.get(), SoundSource.AMBIENT, 0.9F, 0.85F + player.getRandom().nextFloat() * 0.3F);
         }

         if (s.mountain == m && s.weather != w && y > 110.0) {
            player.displayClientMessage(
               Component.translatable("message.megamountain.weather_changing", w.text())
                  .withStyle(w == Weather.BLIZZARD ? ChatFormatting.RED : (w == Weather.CLEAR ? ChatFormatting.GREEN : ChatFormatting.YELLOW)),
               false
            );
         }

         s.mountain = m;
         s.weather = w;
         s.exposed = level.canSeeSky(player.blockPosition().above());
         boolean vulnerable = !player.isCreative() && !player.isSpectator();
         s.moved = Math.hypot(player.getX() - s.secX, player.getZ() - s.secZ);
         s.mvx = s.moved > 0.01 ? (player.getX() - s.secX) / s.moved : 0.0;
         s.mvz = s.moved > 0.01 ? (player.getZ() - s.secZ) / s.moved : 0.0;
         s.secX = player.getX();
         s.secZ = player.getZ();
         this.hazards(player, s, level, m, w, time);
         PacketDistributor.sendToPlayer(
            player, new Net.MountainSync(true, w.ordinal(), (float)Weather.windAngle(m, time), zone, m.peakY, s.risk, !s.exposed, s.accOk)
         );
         PacketDistributor.sendToPlayer(player, new Net.SkySync(sky(level, m, time)));
         s.synced = true;
         long slot = time / 6000L;
         long left = 6000L - time % 6000L;
         if (y > 150.0 && left <= 1200L && s.warnedSlot != slot && w != Weather.BLIZZARD && Weather.at(m, time + left) == Weather.BLIZZARD) {
            s.warnedSlot = slot;
            player.playNotifySound(ModSounds.STORM_FRONT.get(), SoundSource.WEATHER, 1.0F, 1.0F);
            player.displayClientMessage(Component.translatable("message.megamountain.storm_front").withStyle(ChatFormatting.RED), false);
         }

         if (w == Weather.BLIZZARD && y > (double)snowline(m)) {
            if (s.wasExposed && !s.exposed) {
               player.displayClientMessage(Component.translatable("message.megamountain.storm_over").withStyle(ChatFormatting.GREEN), true);
               award(player, "shelter");
            } else if (s.exposed && vulnerable && player.tickCount / 20 % 30 == 0) {
               player.displayClientMessage(Component.translatable("message.megamountain.whiteout").withStyle(ChatFormatting.RED), true);
            }
         }

         s.wasExposed = s.exposed;
         boolean inCamp = false;
         boolean inBase = false;

         for (int i = 0; i < m.camps.size() - 1; i++) {
            Mountain.Camp camp = m.camps.get(i);
            if (Math.abs(y - (double)camp.y()) < 12.0
               && Math.hypot(player.getX() - (double)camp.x(), player.getZ() - (double)camp.z()) < (double)(camp.radius() + 8)) {
               inCamp = true;
               if (i == 0) {
                  inBase = true;
                  award(player, "base_camp");
                  CompoundTag kept = saved(player);
                  if (kept.contains("summit") && kept.getLong("summit") == m.seed) {
                     kept.remove("summit");
                     player.giveExperienceLevels(15);
                     level.playSound(null, player.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
                     if (award(player, "descent")) {
                        level.getServer()
                           .getPlayerList()
                           .broadcastSystemMessage(
                              Component.translatable("message.megamountain.descent_broadcast", player.getDisplayName()).withStyle(ChatFormatting.GOLD), false
                           );
                     }
                  }
               }
            }
         }

         Logbook.tick(player, s, m, inBase);
         double campI = (double)m.camps.get(1).y();
         double tol = Math.max(60.0, (double)m.deathZoneY - campI) * 0.15;
         if ((double)s.acc < campI) {
            s.acc = (float)campI;
         }

         s.high = Math.max(Math.max(s.high, s.acc), (float)Math.min(y, (double)m.deathZoneY));
         boolean resting = inCamp || player.isSleeping() || !s.exposed && s.moved < 0.6 && player.onGround();
         s.gaining = false;
         if (resting) {
            boolean sleptLow = (double)s.high > y + 15.0;
            double target = Math.min((double)m.deathZoneY, sleptLow ? (double)s.high : y);
            if (target > (double)s.acc + 0.5) {
               s.acc = (float)Math.min(target, (double)s.acc + (sleptLow ? 2.0 : 0.8) * (double)(player.isSleeping() ? 6 : 1) / (double)Config.drain());
               s.gaining = true;
            }
         } else if (y > (double)s.acc) {
            s.acc = (float)Math.min(Math.min(y, (double)m.deathZoneY), (double)s.acc + 0.12);
         }

         if (s.gaining) {
            player.addEffect(new MobEffectInstance(ModItems.ACCLIMATIZED, 60, 0, false, false, true));
         }

         s.accOk = (int)((double)s.acc + tol);
         int thin = y >= (double)m.deathZoneY ? 2 : (y >= (double)thinY(m) ? 1 : 0);
         double deficit = y - (double)s.acc;
         int sick = y < campI + tol ? 0 : (deficit > tol * 2.5 ? 2 : (deficit > tol ? 1 : 0));
         if (thin == 2) {
            sick = Math.max(sick, 1);
            award(player, "base_camp");
            award(player, "death_zone");
         }

         ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
         int level2 = 0;
         if ((sick > 0 || thin > 0) && vulnerable && Config.THIN_AIR.get()) {
            if (ModItems.maskHasOxygen(head)) {
               head.setDamageValue(head.getDamageValue() + 1);
               Logbook.oxygen(player);
               if (!ModItems.maskHasOxygen(head)) {
                  player.playNotifySound(ModSounds.OXYGEN_ALARM.get(), SoundSource.PLAYERS, 1.0F, 0.8F);
                  player.displayClientMessage(Component.translatable("message.megamountain.oxygen_out").withStyle(ChatFormatting.RED), false);
               } else if (head.getMaxDamage() - head.getDamageValue() == 120) {
                  player.playNotifySound(ModSounds.OXYGEN_ALARM.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
                  player.displayClientMessage(Component.translatable("message.megamountain.oxygen_low").withStyle(ChatFormatting.YELLOW), true);
               }
            } else if (sick > 0) {
               level2 = sick;
               player.addEffect(new MobEffectInstance(ModItems.ALTITUDE_SICKNESS, 120, sick - 1, false, false, true));
               player.causeFoodExhaustion(0.15F * (float)sick);
               if (sick >= 2) {
                  if (player.tickCount % 120 == 0) {
                     player.hurt(player.damageSources().generic(), 1.0F);
                  }

                  if (player.tickCount % 600 == 0) {
                     player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0, false, false, false));
                  }
               }

               if (player.tickCount % 200 == 0) {
                  player.displayClientMessage(
                     Component.translatable(
                           thin == 2 ? "message.megamountain.cannot_breathe" : (sick >= 2 ? "message.megamountain.too_fast" : "message.megamountain.thin_air")
                        )
                        .withStyle(ChatFormatting.AQUA),
                     true
                  );
               }
            }
         }

         s.thin = level2;
         s.onOxygen = ModItems.maskHasOxygen(head);
         boolean starving = level2 > 0 && (thin == 2 || level2 == 2);
         if (!starving) {
            s.hypoxia = Math.max(0, s.hypoxia - (thin == 0 ? 6 : 3));
         } else {
            s.hypoxia = Math.min(420, s.hypoxia + (thin == 2 && level2 == 2 ? 3 : 1));
         }

         if (level2 > 0 && s.hypoxia > 150) {
            boolean edema = s.hypoxia > 260;
            long sec = (long)(player.tickCount / 20);
            player.addEffect(new MobEffectInstance(ModItems.ALTITUDE_SICKNESS, 120, edema ? 2 : 1, false, false, true));
            if (sec % (long)(edema ? 2 : 5) == 0L) {
               player.hurt(source(level, "hypoxia"), (edema ? 2.0F : 1.0F) * Config.harm());
            }

            if (edema && sec % 12L == 0L) {
               player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 70, 0, false, false, false));
               player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200, 0, false, false, false));
            }

            if (sec % 8L == 0L) {
               player.displayClientMessage(
                  Component.translatable(edema ? "message.megamountain.edema" : "message.megamountain.hypoxia").withStyle(ChatFormatting.RED), true
               );
            }
         }

         int cold = 0;
         if (y > (double)snowline(m) && vulnerable && Config.COLD.get()) {
            int need = (level.isDay() ? 0 : 1) + (w == Weather.SNOW ? 1 : (w == Weather.BLIZZARD ? 3 : 0)) + (thin == 2 ? 1 : 0) + Peril.chill(m);
            if (!s.exposed) {
               need -= 2;
            }

            if (need > 0 && nearFire(level, player.blockPosition())) {
               need = 0;
            }

            int insulation = (wearing(player, EquipmentSlot.CHEST, ModItems.DOWN_JACKET.get()) ? 1 : 0)
               + (wearing(player, EquipmentSlot.LEGS, ModItems.DOWN_TROUSERS.get()) ? 1 : 0)
               + (wearing(player, EquipmentSlot.FEET, ModItems.CRAMPON_BOOTS.get()) ? 1 : 0)
               + (player.hasEffect(ModItems.WARMTH) ? 1 : 0);
            cold = Math.max(0, Math.min(3, need - insulation));
            if (cold > 0) {
               player.addEffect(new MobEffectInstance(ModItems.FROSTBITE, 60, cold - 1, false, false, true));
            }
         }

         s.cold = cold;
         if (cold > 0 && player.isFullyFrozen()) {
            s.frozen++;
            if (s.frozen % 2 == 0) {
               player.hurt(source(level, "hypothermia"), Math.min(4.0F, 1.0F + (float)(s.frozen / 20)) * Config.harm());
            }

            if (s.frozen == 6) {
               player.displayClientMessage(Component.translatable("message.megamountain.hypothermia").withStyle(ChatFormatting.RED), true);
            }
         } else {
            s.frozen = Math.max(0, s.frozen - 2);
         }

         if (vulnerable && y > 150.0) {
            float work = (s.worked ? 0.1F : (s.moved > 1.0 ? 0.03F : 0.0F)) * (1.0F + 0.5F * (float)s.thin) * Config.drain();
            s.fatigue = Math.max(0.0F, Math.min(100.0F, s.fatigue + (resting ? -0.25F : work)));
            s.water = Math.max(0.0F, s.water - (0.035F + (s.worked ? 0.05F : 0.0F) + 0.03F * (float)thin) * Config.drain());
            long secx = (long)(player.tickCount / 20);
            if (s.water < 25.0F && secx % 45L == 0L) {
               player.displayClientMessage(Component.translatable("message.megamountain.dehydrated").withStyle(ChatFormatting.AQUA), true);
            } else if (s.fatigue > 75.0F && secx % 60L == 0L) {
               player.displayClientMessage(Component.translatable("message.megamountain.worn_out").withStyle(ChatFormatting.YELLOW), true);
            }
         }

         s.worked = false;
         save(player, s);
         boolean eyes = ModItems.shadesEyes(head);
         if (y > (double)snowline(m) && s.exposed && level.isDay() && vulnerable && !eyes && (w == Weather.CLEAR || w == Weather.WIND) && Config.WEATHER.get()) {
            s.glare = Math.min(90, s.glare + 1);
            if (s.glare >= 45) {
               player.addEffect(new MobEffectInstance(ModItems.SNOW_BLINDNESS, 100, 0, false, false, true));
               if (s.glare % 15 == 0) {
                  player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0, false, false, false));
               }
            }
         } else {
            s.glare = Math.max(0, s.glare - 3);
         }

         if (Config.WEATHER.get() && s.exposed && !(y < 200.0) && vulnerable) {
            if ((w == Weather.WIND || w == Weather.BLIZZARD) && --s.gustIn <= 0) {
               s.gustIn = 3 + player.getRandom().nextInt(6);
               double a = Weather.windAngle(m, time) + (player.getRandom().nextDouble() - 0.5) * 0.6;
               double force = (w == Weather.BLIZZARD ? 0.65 : 0.3) * Math.min(1.0, 0.4 + (y - 200.0) / 500.0);
               if (wearing(player, EquipmentSlot.FEET, ModItems.CRAMPON_BOOTS.get())) {
                  force *= 0.5;
               }

               if (player.isShiftKeyDown()) {
                  force *= 0.4;
               }

               player.playNotifySound(
                  ModSounds.GUST.get(), SoundSource.WEATHER, w == Weather.BLIZZARD ? 1.0F : 0.7F, 0.85F + player.getRandom().nextFloat() * 0.3F
               );
               player.push(Math.cos(a) * force, 0.03, Math.sin(a) * force);
               player.hurtMarked = true;
            }

            if (w == Weather.BLIZZARD && thin == 2 && player.getRandom().nextInt(45) == 0) {
               int lx = player.getBlockX() + player.getRandom().nextInt(41) - 20;
               int lz = player.getBlockZ() + player.getRandom().nextInt(41) - 20;
               LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
               if (bolt != null && Math.hypot((double)lx - player.getX(), (double)lz - player.getZ()) > 8.0) {
                  bolt.moveTo((double)lx + 0.5, (double)level.getHeight(Types.MOTION_BLOCKING, lx, lz), (double)lz + 0.5);
                  level.addFreshEntity(bolt);
               }
            }
         }
      }
   }

   public static boolean award(ServerPlayer player, String name) {
      AdvancementHolder adv = player.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath("megamountain", name));
      if (adv == null) {
         return false;
      } else {
         AdvancementProgress progress = player.getAdvancements().getOrStartProgress(adv);
         if (progress.isDone()) {
            return false;
         } else {
            for (String criterion : progress.getRemainingCriteria()) {
               player.getAdvancements().award(adv, criterion);
            }

            return true;
         }
      }
   }

   public static void report(ServerPlayer player) {
      ServerLevel level = player.serverLevel();
      Mountain m = level.dimension() == Level.OVERWORLD
         ? Mountains.at(level.getSeed(), player.getBlockX(), player.getBlockZ(), level.getMaxBuildHeight(), Config.params())
         : null;
      int y = player.getBlockY();
      if (m == null) {
         player.displayClientMessage(Component.translatable("message.megamountain.report.no_mountain", y), false);
      } else {
         long time = level.getGameTime();
         Weather now = Weather.at(m, time);
         Weather next = Weather.at(m, time + 6000L);
         long left = (6000L - time % 6000L) / 20L;
         Component zone = Component.translatable(
            y >= m.deathZoneY
               ? "message.megamountain.report.zone.death"
               : (
                  y >= thinY(m)
                     ? "message.megamountain.report.zone.thin"
                     : (y > snowline(m) ? "message.megamountain.report.zone.snow" : "message.megamountain.report.zone.lower")
               )
         );
         player.displayClientMessage(Component.translatable("message.megamountain.report.altitude", y, m.peakY, zone).withStyle(ChatFormatting.GOLD), false);
         player.displayClientMessage(Peril.report(m), false);
         player.displayClientMessage(Component.translatable("message.megamountain.report.weather", now.text(), duration(left), next.text()), false);
         MountainEvents.State st = state(player);
         player.displayClientMessage(
            Component.translatable("message.megamountain.report.body", st.accOk, (int)st.water, (int)st.fatigue)
               .withStyle(y > st.accOk ? ChatFormatting.YELLOW : ChatFormatting.GREEN),
            false
         );
         Weather before = Weather.at(m, time - 6000L);
         int fresh = before == Weather.BLIZZARD ? 2 : (before == Weather.SNOW ? 1 : 0);
         int snowing = now == Weather.BLIZZARD ? 2 : (now == Weather.SNOW ? 1 : 0);
         int risk = Math.min(2, Math.max(snowing, fresh) + (now == Weather.WIND && fresh > 0 ? 1 : 0));
         player.displayClientMessage(
            Component.translatable("message.megamountain.report.avalanche", Component.translatable(RISK[risk]))
               .withStyle(risk == 2 ? ChatFormatting.RED : (risk == 1 ? ChatFormatting.YELLOW : ChatFormatting.GREEN)),
            false
         );
         Mountain.Cave shelter = nearestCave(m, player.getX(), player.getY(), player.getZ());
         if (shelter != null) {
            double sx = (double)shelter.x() - player.getX();
            double sz = (double)shelter.z() - player.getZ();
            int sdir = Math.floorMod((int)Math.round(Math.atan2(sx, -sz) / (Math.PI / 4)), 8);
            player.displayClientMessage(
               Component.translatable(
                     shelter.y() >= y ? "message.megamountain.report.shelter_up" : "message.megamountain.report.shelter_down",
                     (int)Math.hypot(sx, sz),
                     Component.translatable(COMPASS[sdir]),
                     Math.abs(shelter.y() - y)
                  )
                  .withStyle(ChatFormatting.GRAY),
               false
            );
         }

         for (Mountain.Camp camp : m.camps) {
            if (camp.y() > y + 3) {
               double dx = (double)camp.x() - player.getX();
               double dz = (double)camp.z() - player.getZ();
               int dir = Math.floorMod((int)Math.round(Math.atan2(dx, -dz) / (Math.PI / 4)), 8);
               player.displayClientMessage(
                  Component.translatable(
                        "message.megamountain.report.next", Names.camp(camp), (int)Math.hypot(dx, dz), Component.translatable(COMPASS[dir]), camp.y() - y
                     )
                     .withStyle(ChatFormatting.GRAY),
                  false
               );
               break;
            }
         }
      }
   }

   public static void forecast(ServerPlayer player, BlockPos pos) {
      ServerLevel level = player.serverLevel();
      level.playSound(null, pos, ModSounds.RADIO.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
      Mountain m = level.dimension() == Level.OVERWORLD
         ? Mountains.at(level.getSeed(), pos.getX(), pos.getZ(), level.getMaxBuildHeight(), Config.params())
         : null;
      if (m == null) {
         player.displayClientMessage(Component.translatable("message.megamountain.forecast.static"), false);
      } else {
         long time = level.getGameTime();
         long slot = time / 6000L;
         long left = (6000L - time % 6000L) / 20L;
         player.displayClientMessage(Component.translatable("message.megamountain.forecast.title").withStyle(ChatFormatting.GOLD), false);
         Component best = null;

         for (int k = 0; k < 6; k++) {
            Weather w = Weather.at(m, time + (long)k * 6000L);
            boolean unsure = k >= 3;
            if (unsure) {
               long h = Noise.hash(m.seed + 4242L, (int)(slot + (long)k), (int)slot);
               if ((h >>> 8) % 100L < 30L) {
                  w = Weather.values()[(w.ordinal() + ((h >>> 20 & 1L) == 0L ? 1 : 3)) % 4];
               }
            }

            long mins = (left + (long)(k - 1) * 300L + 30L) / 60L;
            Component when = k == 0
               ? Component.translatable("message.megamountain.forecast.now", duration(left))
               : Component.translatable("message.megamountain.forecast.in", mins);
            if (best == null && k > 0 && w == Weather.CLEAR) {
               best = Component.translatable(unsure ? "message.megamountain.forecast.best_uncertain" : "message.megamountain.forecast.best", mins);
            }

            player.displayClientMessage(
               Component.translatable(unsure ? "message.megamountain.forecast.line_probably" : "message.megamountain.forecast.line", when, w.text())
                  .withStyle(w == Weather.BLIZZARD ? ChatFormatting.RED : (w == Weather.CLEAR ? ChatFormatting.GREEN : ChatFormatting.YELLOW)),
               false
            );
         }

         player.displayClientMessage(
            (best == null
                  ? Component.translatable("message.megamountain.forecast.none")
                  : Component.translatable("message.megamountain.forecast.next_clear", best))
               .withStyle(ChatFormatting.GRAY),
            false
         );
      }
   }

   @SubscribeEvent
   public void onDamage(LivingIncomingDamageEvent event) {
      if (event.getEntity() instanceof Player p
         && event.getSource().is(DamageTypeTags.DAMAGES_HELMET)
         && ModItems.isHelmet(p.getItemBySlot(EquipmentSlot.HEAD))) {
         event.setAmount(event.getAmount() * 0.3F);
      }
   }

   @SubscribeEvent
   public void onFinishUse(Finish event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         ItemStack var6 = event.getItem();
         MountainEvents.State s = state(player);
         if (var6.getItem() instanceof PotionItem) {
            s.water = Math.min(100.0F, s.water + 35.0F);
         } else if (var6.is(Items.MILK_BUCKET)
            || var6.is(Items.MUSHROOM_STEW)
            || var6.is(Items.RABBIT_STEW)
            || var6.is(Items.BEETROOT_SOUP)
            || var6.is(Items.HONEY_BOTTLE)) {
            s.water = Math.min(100.0F, s.water + 20.0F);
         }

         FoodProperties food = var6.getFoodProperties(player);
         if (food != null && s.mountain != null && !(player.getY() < (double)snowline(s.mountain))) {
            if (nearFire(player.serverLevel(), player.blockPosition())) {
               player.addEffect(new MobEffectInstance(ModItems.WARMTH, 1200, 0));
            } else if (player.getY() >= (double)thinY(s.mountain)) {
               player.getFoodData().setFoodLevel(Math.max(0, player.getFoodData().getFoodLevel() - Math.max(1, food.nutrition() / 3)));
               player.displayClientMessage(Component.translatable("message.megamountain.cold_food").withStyle(ChatFormatting.GRAY), true);
            }
         }
      }
   }

   @SubscribeEvent
   public void onWake(PlayerWakeUpEvent event) {
      if (event.getEntity() instanceof ServerPlayer player && player.isSleepingLongEnough()) {
         MountainEvents.State s = state(player);
         s.fatigue = 0.0F;
         if (s.mountain != null) {
            double target = Math.min((double)s.mountain.deathZoneY, Math.max((double)s.high, player.getY()));
            if (target > (double)s.acc) {
               s.acc = s.acc + (float)((target - (double)s.acc) * 0.6);
            }

            double tol = (double)Math.max(60, s.mountain.deathZoneY - s.mountain.camps.get(1).y()) * 0.15;
            player.displayClientMessage(
               Component.translatable("message.megamountain.wake_rested", (int)((double)s.acc + tol)).withStyle(ChatFormatting.GREEN), false
            );
         }

         save(player, s);
      }
   }

   @SubscribeEvent
   public void onRespawn(PlayerRespawnEvent event) {
      if (event.getEntity() instanceof ServerPlayer player && !event.isEndConquered()) {
         CompoundTag t = saved(player);
         t.putFloat("fatigue", 0.0F);
         t.putFloat("water", 100.0F);
         t.remove("summit");
         states.remove(player);
      }
   }

   private static Mountain.Cave nearestCave(Mountain m, double x, double y, double z) {
      Mountain.Cave best = null;
      double bestD = Double.MAX_VALUE;

      for (Mountain.Cave cave : m.caves()) {
         double d = Math.hypot((double)cave.x() - x, (double)cave.z() - z) + Math.abs((double)cave.y() - y) * 2.0;
         if (d < bestD) {
            bestD = d;
            best = cave;
         }
      }

      return best;
   }

   private int trigger(CommandSourceStack src, String what) throws CommandSyntaxException {
      ServerPlayer player = src.getPlayerOrException();
      MountainEvents.State s = state(player);
      if (s.mountain == null) {
         src.sendFailure(Component.translatable("command.megamountain.not_on_mountain"));
         return 0;
      } else {
         boolean started = switch (what) {
            case "avalanche" -> this.startAvalanche(player, s, site(s.mountain, player.getBlockX(), player.getBlockZ(), player.getBlockY()));
            case "rockfall" -> this.startRockfall(player, s, false);
            default -> this.startRockfall(player, s, true);
         };
         if (!started) {
            src.sendFailure(Component.translatable("command.megamountain.nothing_to_fall"));
            return 0;
         } else {
            return 1;
         }
      }
   }

   @SubscribeEvent
   public void onCommands(RegisterCommandsEvent event) {
      LiteralArgumentBuilder<CommandSourceStack> difficulty = Commands.literal("difficulty")
         .executes(
            ctx -> {
               ctx.getSource()
                  .sendSuccess(
                     () -> Component.translatable(
                           "command.megamountain.difficulty", Component.translatable("difficulty.megamountain." + Config.difficulty().name().toLowerCase())
                        ),
                     false
                  );
               return 1;
            }
         );

      for (Config.Difficulty d : Config.Difficulty.values()) {
         difficulty.then(
            Commands.literal(d.name().toLowerCase())
               .requires(s -> s.hasPermission(2))
               .executes(
                  ctx -> {
                     Config.DIFFICULTY.set(d);
                     Config.SPEC.save();
                     ctx.getSource()
                        .sendSuccess(
                           () -> Component.translatable(
                                 "command.megamountain.difficulty_set", Component.translatable("difficulty.megamountain." + d.name().toLowerCase())
                              ),
                           true
                        );
                     return 1;
                  }
               )
         );
      }

      LiteralArgumentBuilder<CommandSourceStack> trigger = Commands.literal("trigger").requires(s -> s.hasPermission(2));

      for (String what : new String[]{"avalanche", "rockfall", "icefall"}) {
         trigger.then(Commands.literal(what).executes(ctx -> this.trigger(ctx.getSource(), what)));
      }

      LiteralArgumentBuilder<CommandSourceStack> weather = Commands.literal("weather").requires(s -> s.hasPermission(2));

      for (Weather w : Weather.values()) {
         weather.then(Commands.literal(w.name().toLowerCase()).executes(ctx -> {
            Weather.force(w, ctx.getSource().getLevel().getGameTime() + 6000L);
            ctx.getSource().sendSuccess(() -> Component.translatable("command.megamountain.weather_set", w.text()), true);
            return 1;
         }));
      }

      LiteralArgumentBuilder<CommandSourceStack> skyEvents = Commands.literal("sky").requires(s -> s.hasPermission(2));
      String[] kinds = new String[]{"none", "aurora", "meteors"};

      for (int i = 0; i < kinds.length; i++) {
         int kind = i;
         skyEvents.then(Commands.literal(kinds[i]).executes(ctx -> {
            megamountain.atmos.Sky.forceEvent(kind, ctx.getSource().getLevel().getGameTime() + 6000L);
            ctx.getSource().sendSuccess(() -> Component.translatable("command.megamountain.sky_" + kinds[kind]), true);
            return 1;
         }));
      }

      event.getDispatcher()
         .register(
            Commands.literal("megamountain")
               .then(Peril.locate())
               .then(weather)
               .then(skyEvents)
               .then(Commands.literal("air").executes(ctx -> air(ctx.getSource())))
               .then(trigger)
               .then(difficulty)
               .then(Commands.literal("guide").executes(ctx -> {
                  for (String line : GUIDE) {
                     ctx.getSource().sendSuccess(() -> Component.literal("- ").append(Component.translatable(line)).withStyle(ChatFormatting.GRAY), false);
                  }

                  Peril.guide(ctx.getSource());
                  return 1;
               }))
               .then(
                  Commands.literal("tp")
                     .requires(s -> s.hasPermission(2))
                     .then(Commands.literal("base").executes(ctx -> teleport(ctx.getSource(), 0)))
                     .then(Commands.literal("camp1").executes(ctx -> teleport(ctx.getSource(), 1)))
                     .then(Commands.literal("camp2").executes(ctx -> teleport(ctx.getSource(), 2)))
                     .then(Commands.literal("camp3").executes(ctx -> teleport(ctx.getSource(), 3)))
                     .then(Commands.literal("camp4").executes(ctx -> teleport(ctx.getSource(), 4)))
                     .then(Commands.literal("balcony").executes(ctx -> teleport(ctx.getSource(), 5)))
                     .then(Commands.literal("summit").executes(ctx -> teleport(ctx.getSource(), -1)))
                     .then(
                        Commands.literal("direct")
                           .executes(
                              ctx -> {
                                 ServerPlayer player = ctx.getSource().getPlayerOrException();
                                 Mountain m = nearest(ctx.getSource());
                                 if (m != null && !m.faceCamps.isEmpty()) {
                                    Mountain.Camp stop = m.faceCamps.get(0);

                                    for (Mountain.Camp k : m.faceCamps) {
                                       if ((double)k.y() > player.getY() + 3.0) {
                                          stop = k;
                                          break;
                                       }
                                    }

                                    Mountain.Camp to = stop;
                                    player.teleportTo(
                                       ctx.getSource().getServer().overworld(),
                                       (double)to.x() + 0.5,
                                       (double)(to.y() + 1),
                                       (double)to.z() + 0.5,
                                       player.getYRot(),
                                       player.getXRot()
                                    );
                                    ctx.getSource().sendSuccess(() -> Component.translatable("command.megamountain.teleported", Names.camp(to), to.y()), true);
                                    return 1;
                                 } else {
                                    ctx.getSource().sendFailure(Component.translatable("command.megamountain.no_route"));
                                    return 0;
                                 }
                              }
                           )
                     )
                     .then(
                        Commands.literal("shelter")
                           .executes(
                              ctx -> {
                                 ServerPlayer player = ctx.getSource().getPlayerOrException();
                                 Mountain m = nearest(ctx.getSource());
                                 Mountain.Cave cave = m == null ? null : nearestCave(m, player.getX(), player.getY(), player.getZ());
                                 if (cave == null) {
                                    ctx.getSource().sendFailure(Component.translatable("command.megamountain.no_shelter"));
                                    return 0;
                                 } else {
                                    player.teleportTo(
                                       ctx.getSource().getServer().overworld(),
                                       (double)cave.chamberX() + 1.5,
                                       (double)(cave.chamberY() + 1),
                                       (double)cave.chamberZ() + 0.5,
                                       player.getYRot(),
                                       player.getXRot()
                                    );
                                    ctx.getSource()
                                       .sendSuccess(() -> Component.translatable("command.megamountain.teleported_shelter", cave.x(), cave.y(), cave.z()), true);
                                    return 1;
                                 }
                              }
                           )
                     )
               )
         );
   }

   private static Mountain nearest(CommandSourceStack src) {
      ServerLevel level = src.getServer().overworld();
      return Mountains.nearest(level.getSeed(), (int)src.getPosition().x, (int)src.getPosition().z, level.getMaxBuildHeight(), Config.params(), 3);
   }

   static int locate(CommandSourceStack src, int kind) {
      Mountain m = kind < 0 ? nearest(src) : Peril.nearest(src, kind);
      if (m == null) {
         src.sendFailure(
            kind < 0
               ? Component.translatable("command.megamountain.no_mountain")
               : Component.translatable("command.megamountain.locate_none", Peril.kind(kind))
         );
         return 0;
      } else {
         Mountain.Camp base = m.camps.get(0);
         int dist = (int)Math.hypot((double)m.sx - src.getPosition().x, (double)m.sz - src.getPosition().z);
         String tp = "/tp @s " + base.x() + " " + (base.y() + 1) + " " + base.z();
         src.sendSuccess(
            () -> Component.translatable("command.megamountain.locate", Names.character(m), Names.palette(m), m.sx, m.peakY, m.sz, dist)
                  .append(CommonComponents.SPACE)
                  .append(
                     Component.translatable("command.megamountain.locate_base", base.x(), base.y() + 1, base.z())
                        .withStyle(s -> s.withColor(ChatFormatting.GREEN).withClickEvent(new ClickEvent(Action.SUGGEST_COMMAND, tp)))
                  ),
            false
         );
         src.sendSuccess(() -> Peril.brief(m), false);
         return 1;
      }
   }

   private static int teleport(CommandSourceStack src, int campIndex) throws CommandSyntaxException {
      ServerPlayer player = src.getPlayerOrException();
      Mountain m = nearest(src);
      if (m == null) {
         src.sendFailure(Component.translatable("command.megamountain.no_mountain"));
         return 0;
      } else {
         Mountain.Camp camp = m.camps.get(campIndex < 0 ? m.camps.size() - 1 : campIndex);
         boolean summit = campIndex < 0;
         player.teleportTo(
            src.getServer().overworld(),
            (double)camp.x() + (summit ? 1.5 : 0.5),
            (double)(camp.y() + 1),
            (double)camp.z() + (summit ? 2.5 : 0.5),
            player.getYRot(),
            player.getXRot()
         );
         src.sendSuccess(() -> Component.translatable("command.megamountain.teleported", Names.camp(camp), camp.y()), true);
         return 1;
      }
   }

   private static final class Site {
      final Mountain.Col col = new Mountain.Col();
      double dx;
      double dz;
      double steep;
      int cliff;
   }

   static final class State {
      Mountain mountain;
      Weather weather;
      boolean exposed;
      int cold;
      int glare;
      int gustIn = 4;
      int strikes;
      int thin;
      double tickY;
      double secX;
      double secZ;
      boolean synced;
      boolean onOxygen;
      boolean wasExposed = true;
      float stamina = 100.0F;
      float sentStamina = -1.0F;
      boolean exhausted;
      boolean sentExhausted;
      int resting;
      int sentResting;
      float acc;
      float high;
      float fatigue;
      float water = 100.0F;
      float sentCap = -1.0F;
      float sentWater = -1.0F;
      double moved;
      double mvx;
      double mvz;
      boolean loaded;
      boolean worked;
      boolean gaining;
      int accOk;
      int hypoxia;
      int frozen;
      int risk;
      int cooldown = 30;
      long warnedSlot = -1L;
      final Anchor[] grip = new Anchor[2];
      final Anchor[] loadOn = new Anchor[2];
      final float[] load = new float[2];
      int hung;
      int sentBelay;
      int sentTeam = -1;
      float carried;
      float limit = 18.0F;
      float burden;
      float sentLoad;
      float sentLimit;
      boolean pack;
   }
}
