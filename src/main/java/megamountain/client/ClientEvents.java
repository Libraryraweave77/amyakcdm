package megamountain.client;

import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Locale;
import megamountain.ClientState;
import megamountain.Climbing;
import megamountain.Hand;
import megamountain.Load;
import megamountain.ModBlocks;
import megamountain.ModItems;
import megamountain.ModSounds;
import megamountain.MountainEvents;
import megamountain.Peril;
import megamountain.Weather;
import megamountain.atmos.Air;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.material.FogType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.Clone;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles;
import net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor;
import net.neoforged.neoforge.client.event.ViewportEvent.RenderFog;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

public class ClientEvents {
   private static final ResourceLocation HUD = ClientSetup.id("textures/gui/hud.png");
   private static final ResourceLocation VIGNETTE = ClientSetup.id("textures/gui/vignette.png");
   public static final net.minecraft.client.KeyMapping WIPE = new net.minecraft.client.KeyMapping(
      "key.megamountain.wipe_goggles", com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM, 66, "key.categories.megamountain"
   );
   private LoopSound windLoop;
   private LoopSound stormLoop;
   private LoopSound breathLoop;
   final ClimbView climbView = new ClimbView();
   private int heartbeatIn;
   private int pantIn;
   private int slideIn;
   private static float kick;
   private static boolean hasAltimeter;
   private static float pulse;
   private static final String[] INJURY = new String[]{"hud.megamountain.injury_leg", "hud.megamountain.injury_arm", "hud.megamountain.injury_head"};

   @SubscribeEvent
   public void onLogout(LoggingOut event) {
      ClientState.reset();
      Air.reset();
      Lens.reset();
      Ambience.reset();
      this.windLoop = this.stormLoop = this.breathLoop = null;
   }

   @SubscribeEvent
   public void onClone(Clone event) {
      Hand.reset();
      ClientState.sliding = false;
      ClientState.slidePosed = false;
      ClientState.arrest = false;
   }

   @SubscribeEvent
   public void onFallInput(MovementInputUpdateEvent event) {
      Input in = event.getInput();
      if (ClientState.sliding) {
         ClientState.arrest = in.shiftKeyDown;
         in.shiftKeyDown = false;
         in.jumping = false;
         in.up = in.down = in.left = in.right = false;
         in.forwardImpulse = 0.0F;
         in.leftImpulse = 0.0F;
      } else {
         ClientState.arrest = false;
         if (ClientState.injury[0] > 0 && !event.getEntity().getAbilities().flying) {
            in.forwardImpulse = Math.min(in.forwardImpulse, 0.79F);
         }
      }
   }

   private void falling(ClientLevel level, LocalPlayer player) {
      if (ClientState.injury[0] > 0 && player.isSprinting() && !player.getAbilities().flying && !player.isInWater()) {
         player.setSprinting(false);
      }

      if (ClientState.sliding && ClientState.slideKind <= 2 && player.onGround()) {
         RandomSource r = level.random;
         double speed = Math.hypot(ClientState.slideVx, ClientState.slideVz);

         for (int i = 0; i < 2 + (int)(speed * 10.0); i++) {
            level.addParticle(
               ModBlocks.SPINDRIFT.get(),
               player.getX() + (r.nextDouble() - 0.5) * 1.2,
               player.getY() + 0.1 + r.nextDouble() * 0.5,
               player.getZ() + (r.nextDouble() - 0.5) * 1.2,
               ClientState.slideVx * 0.5,
               0.04 + r.nextDouble() * 0.08,
               ClientState.slideVz * 0.5
            );
         }
      }
   }

   @SubscribeEvent
   public void onClientTick(Post event) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && mc.level != null && !mc.isPaused()) {
         ClientLevel level = mc.level;
         ClientState.tick(player.getY(), level.canSeeSky(BlockPos.containing(player.getEyePosition())));
         Air.tick(player.getEyeY(), ClientState.exposed, Air.rawRain);
         Light.tick(level, player.getEyePosition());
         Weatherfall.tick(mc, level, player);
         SkyFx.tick(level.random);
         Lens.tick(mc, player);
         ClimbBody.tick(mc, level);
         Ambience.tick(mc, player);

         while (WIPE.consumeClick()) {
            Lens.wipe(mc, player);
         }

         ClientState.jumpHeld = mc.options.keyJump.isDown();
         this.abseil(level, player);
         this.sounds(mc, player);
         this.snow(mc, level, player);
         this.climbView.tick(mc, player);
         TeamView.tick(mc, player);
         this.climbing(level, player);
         this.legs(level);
         this.slide(level, player);
         this.falling(level, player);
         kick = Math.max(0.0F, kick - 0.25F);
         if (player.tickCount % 20 == 0) {
            hasAltimeter = player.getInventory().contains(new ItemStack(ModItems.ALTIMETER.get()));
         }

         pulse = Math.max(0.0F, pulse - 0.06F);
      }
   }

   private static boolean breathing(LocalPlayer p) {
      return ClientState.on && ClientState.zone >= 2 && ModItems.maskHasOxygen(p.getItemBySlot(EquipmentSlot.HEAD));
   }

   private void sounds(Minecraft mc, LocalPlayer player) {
      if (ClientState.on) {
         if (this.windLoop == null || this.windLoop.done()) {
            this.windLoop = new LoopSound(
               ModSounds.WIND.get(),
               SoundSource.WEATHER,
               () -> ClientState.on ? Math.max(0.0F, ClientState.wind - 0.12F) * (1.0F - ClientState.fog * 0.6F) * (ClientState.exposed ? 1.0F : 0.45F) : null
            );
            mc.getSoundManager().play(this.windLoop);
         }

         if (this.stormLoop == null || this.stormLoop.done()) {
            this.stormLoop = new LoopSound(
               ModSounds.BLIZZARD.get(),
               SoundSource.WEATHER,
               () -> ClientState.on ? (ClientState.weather() == Weather.BLIZZARD ? ClientState.fog : 0.0F) * (ClientState.exposed ? 1.0F : 0.5F) : null
            );
            mc.getSoundManager().play(this.stormLoop);
         }
      }

      if (breathing(player) && (this.breathLoop == null || this.breathLoop.done())) {
         this.breathLoop = new LoopSound(ModSounds.OXYGEN_BREATHE.get(), SoundSource.PLAYERS, () -> {
            LocalPlayer p = Minecraft.getInstance().player;
            return p != null && breathing(p) ? 0.55F : null;
         });
         mc.getSoundManager().play(this.breathLoop);
      }

      if ((ClientState.exhausted || ClientState.stamina < 25.0F) && !player.isCreative() && --this.pantIn <= 0) {
         this.pantIn = ClientState.exhausted ? 26 : 34;
         mc.getSoundManager()
            .play(SimpleSoundInstance.forUI(ModSounds.PANT.get(), 0.95F + player.getRandom().nextFloat() * 0.1F, ClientState.exhausted ? 0.8F : 0.45F));
      }

      MobEffectInstance sick = player.getEffect(ModItems.ALTITUDE_SICKNESS);
      if (sick != null && --this.heartbeatIn <= 0) {
         this.heartbeatIn = sick.getAmplifier() > 0 ? 15 : 24;
         pulse = 1.0F;
         mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.HEARTBEAT.get(), 1.0F, sick.getAmplifier() > 0 ? 0.9F : 0.55F));
      }
   }

   private void snow(Minecraft mc, ClientLevel level, LocalPlayer player) {
      if (ClientState.on && !(player.getY() < 190.0)) {
         Weather w = ClientState.weather();
         // the mountain's own air draws what falls; only the ground drift of a dry gale is still made here
         boolean own = Air.presence > 0.5F && Settings.precipitation();
         int count = own ? (w == Weather.WIND ? 5 : 0) : (w == Weather.BLIZZARD ? 46 : (w == Weather.SNOW ? 16 : (w == Weather.WIND ? 5 : 0)));
         if (count != 0) {
            RandomSource r = level.random;
            double speed = w == Weather.BLIZZARD ? 0.85 : (w == Weather.SNOW ? 0.12 : 0.55);
            double fall = w == Weather.SNOW ? -0.11 : (w == Weather.BLIZZARD ? -0.07 : -0.01);
            double vx = Math.cos((double)ClientState.angle) * speed;
            double vz = Math.sin((double)ClientState.angle) * speed;
            MutableBlockPos pos = new MutableBlockPos();

            for (int i = 0; i < count; i++) {
               double x = player.getX() + (r.nextDouble() - 0.5) * 26.0 - vx * 9.0;
               double z = player.getZ() + (r.nextDouble() - 0.5) * 26.0 - vz * 9.0;
               pos.set(x, 0.0, z);
               int ground = level.getHeight(Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
               double y = w == Weather.WIND ? (double)ground + 0.1 + r.nextDouble() * 1.2 : player.getY() - 3.0 + r.nextDouble() * 11.0;
               if (!(y < (double)ground) && !(Math.abs(y - player.getY()) > 14.0)) {
                  level.addParticle(ModBlocks.SPINDRIFT.get(), x, y, z, vx * (0.8 + r.nextDouble() * 0.4), fall, vz * (0.8 + r.nextDouble() * 0.4));
               }
            }
         }
      }
   }

   private void abseil(ClientLevel level, LocalPlayer player) {
      if (!player.onGround() && !(player.getDeltaMovement().y > -0.3) && MountainEvents.onRope(player)) {
         if (--this.slideIn <= 0) {
            this.slideIn = 9;
            level.playLocalSound(
               player.getX(),
               player.getY() + 1.0,
               player.getZ(),
               ModSounds.ROPE_SLIDE.get(),
               SoundSource.PLAYERS,
               0.6F,
               0.9F + level.random.nextFloat() * 0.2F,
               false
            );
         }

         level.addParticle(ParticleTypes.WHITE_ASH, player.getX(), player.getY() + 1.3, player.getZ(), 0.0, 0.05, 0.0);
      } else {
         this.slideIn = 0;
      }
   }

   private void climbing(ClientLevel level, LocalPlayer player) {
      int mode = ClientState.climbMode;
      Direction dir = Climbing.wall(player);
      if (dir != null && (mode == 2 || mode == 5) && player.tickCount % 8 == 0 && player.getItemBySlot(EquipmentSlot.FEET).is(ModItems.CRAMPON_BOOTS.get())) {
         BlockPos wall = BlockPos.containing(player.getX() + (double)dir.getStepX() * 0.55, player.getY() + 0.2, player.getZ() + (double)dir.getStepZ() * 0.55);
         BlockState state = level.getBlockState(wall);
         if (!state.getCollisionShape(level, wall).isEmpty()) {
            double x = player.getX() + (double)dir.getStepX() * 0.36;
            double y = player.getY() + 0.2;
            double z = player.getZ() + (double)dir.getStepZ() * 0.36;

            for (int i = 0; i < 5; i++) {
               level.addParticle(
                  new BlockParticleOption(ParticleTypes.BLOCK, state),
                  x + (level.random.nextDouble() - 0.5) * 0.3,
                  y + (level.random.nextDouble() - 0.5) * 0.2,
                  z + (level.random.nextDouble() - 0.5) * 0.3,
                  (double)(-dir.getStepX()) * 0.08,
                  0.05,
                  (double)(-dir.getStepZ()) * 0.08
               );
            }

            level.playLocalSound(x, y, z, ModSounds.CRAMPON_KICK.get(), SoundSource.PLAYERS, 0.7F, 0.9F + level.random.nextFloat() * 0.2F, false);
            kick = 0.6F;
         }
      }
   }

   private void legs(ClientLevel level) {
      for (AbstractClientPlayer p : level.players()) {
         ClimbAnim.body(p);
         if (!p.onGround() && Math.abs(p.getY() - p.yo) > 0.01 && p.getY() - p.yo > -0.3 && MountainEvents.onRope(p)) {
            p.walkAnimation.update(1.0F, 0.5F);
         }
      }
   }

   private void slide(ClientLevel level, LocalPlayer player) {
      if (ClientState.slide > 0) {
         RandomSource r = level.random;
         double vx = (double)ClientState.slideX * 1.5;
         double vz = (double)ClientState.slideZ * 1.5;

         for (int i = 0; i < 70; i++) {
            double x = player.getX() + (r.nextDouble() - 0.5) * 22.0 - vx * 6.0;
            double z = player.getZ() + (r.nextDouble() - 0.5) * 22.0 - vz * 6.0;
            double y = player.getY() - 1.0 + r.nextDouble() * 5.0;
            level.addParticle(
               i % 6 == 0 ? ParticleTypes.CLOUD : ModBlocks.SPINDRIFT.get(),
               x,
               y,
               z,
               vx * (0.7 + r.nextDouble() * 0.6),
               -0.05 + r.nextDouble() * 0.1,
               vz * (0.7 + r.nextDouble() * 0.6)
            );
         }
      }
   }

   @SubscribeEvent
   public void onFog(RenderFog event) {
      this.fog(event);
      Light.fogNear = event.getNearPlaneDistance();
      Light.fogFar = event.getFarPlaneDistance();
   }

   private void fog(RenderFog event) {
      // once the mountain's air is present it decides the view; the coarse storm fog only covers the way in and out
      float murk = Settings.fog() ? Air.murk : 0.0F;
      float f = ClientState.fog * (1.0F - (Settings.fog() ? Air.presence : 0.0F));
      float white = Peril.whiteout();
      float haze = Settings.fog() ? Math.max(0.0F, Air.sky.humidity - 0.3F) * Air.presence : 0.0F;
      if ((!(f < 0.01F) || !(white < 0.01F) || !(murk < 0.01F) || !(haze < 0.01F)) && event.getType() == FogType.NONE) {
         float limit = ClientState.weather() == Weather.BLIZZARD ? 22.0F : 70.0F;
         float far = Mth.lerp(f, event.getFarPlaneDistance(), Math.min(event.getFarPlaneDistance(), limit));
         far = Math.min(far, (float)(Math.pow(5.0, (double)white) * Math.pow((double)Math.max(5.0F, event.getFarPlaneDistance()), (double)(1.0F - white))));
         far = Math.min(far, (float)(Math.pow(13.0, (double)murk) * Math.pow((double)Math.max(13.0F, event.getFarPlaneDistance()), (double)(1.0F - murk))));
         event.setFarPlaneDistance(far);
         float near = Mth.lerp(Math.max(Math.max(f, murk), white), event.getNearPlaneDistance(), far * 0.08F * (1.0F - white));
         // damp air has depth: far ridges pale one behind the other instead of standing sharp to the horizon
         event.setNearPlaneDistance(near * (1.0F - 0.75F * haze));
         event.setCanceled(true);
      }
   }

   @SubscribeEvent
   public void onStage(net.neoforged.neoforge.client.event.RenderLevelStageEvent event) {
      float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
      if (event.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_SKY) {
         SkyFx.render(event.getModelViewMatrix(), partial);
      } else if (event.getStage() == net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_WEATHER) {
         Clouds.render(event.getCamera(), event.getModelViewMatrix(), partial);
      }
   }

   @SubscribeEvent
   public void onCameraDistance(net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent event) {
      event.setDistance(ClimbBody.cameraDistance(event.getDistance(), ClimbAnim.partial()));
   }

   @SubscribeEvent
   public void onFogColor(ComputeFogColor event) {
      float f = ClientState.fog * (1.0F - (Settings.fog() ? Air.presence : 0.0F));
      float white = Peril.whiteout();
      ClientLevel level = Minecraft.getInstance().level;
      float murk = Settings.fog() ? Air.murk : 0.0F;
      if (level != null && Air.active() && Settings.fog()) {
         // cloud seen from inside has the colour of cloud at this hour, and a low sun reddens the whole air
         float k = Math.min(1.0F, murk * 1.3F);
         float glow = Light.glow * Air.presence * 0.2F * (1.0F - k);
         event.setRed(Mth.lerp(k, event.getRed(), (Light.top.x + Light.under.x) * 0.5F) + glow * 0.5F);
         event.setGreen(Mth.lerp(k, event.getGreen(), (Light.top.y + Light.under.y) * 0.5F) + glow * 0.12F);
         event.setBlue(Mth.lerp(k, event.getBlue(), (Light.top.z + Light.under.z) * 0.5F));
      }

      if ((!(f < 0.01F) || !(white < 0.01F)) && level != null) {
         float day = level.getSkyDarken((float)event.getPartialTick());
         event.setRed(Mth.lerp(white, Mth.lerp(f, event.getRed(), 0.8F * day), 0.93F * day));
         event.setGreen(Mth.lerp(white, Mth.lerp(f, event.getGreen(), 0.84F * day), 0.95F * day));
         event.setBlue(Mth.lerp(white, Mth.lerp(f, event.getBlue(), 0.9F * day), 0.97F * day));
      }

      Light.fog.set(event.getRed(), event.getGreen(), event.getBlue());
   }

   @SubscribeEvent
   public void onCamera(ComputeCameraAngles event) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player != null) {
         float t = (float)player.tickCount + (float)event.getPartialTick();
         if (ClientState.shake > 0) {
            float k = ClientState.shakeStrength * Math.min(1.0F, (float)ClientState.shake / 15.0F);
            event.setPitch(event.getPitch() + Mth.sin(t * 2.9F) * k);
            event.setYaw(event.getYaw() + Mth.sin(t * 2.3F + 1.0F) * k * 0.7F);
            event.setRoll(event.getRoll() + Mth.sin(t * 1.7F) * k * 0.8F);
         }

         if (ClientState.sliding) {
            float v = (float)Math.min(1.2, Math.hypot(ClientState.slideVx, ClientState.slideVz));
            float dig = ClientState.arrest ? 1.6F : 0.6F;
            event.setRoll(event.getRoll() + Mth.sin(t * 0.9F) * (4.0F + 20.0F * v) + Mth.sin(t * 3.1F) * dig * (0.5F + 2.0F * v));
            event.setPitch(event.getPitch() + Mth.sin(t * 1.3F + 1.0F) * (1.5F + 7.0F * v) + Mth.sin(t * 4.7F) * dig);
         }

         if (ClientState.injury[2] > 0) {
            float k = Math.min(1.0F, (float)ClientState.injury[2] / 30.0F);
            event.setRoll(event.getRoll() + (Mth.sin(t * 0.05F) * 2.5F + Mth.sin(t * 0.13F)) * k);
            event.setPitch(event.getPitch() + Mth.sin(t * 0.07F + 2.0F) * 1.2F * k);
         }

         event.setRoll(event.getRoll() + ClimbAnim.sway(player, (float)event.getPartialTick()));
         if (Air.active() && Air.exposed && Air.wind > 0.55F) {
            // a gale leans on the body: the view is never quite still
            float push = (Air.wind - 0.55F) * 1.6F;
            event.setRoll(event.getRoll() + (Mth.sin(t * 0.31F) + Mth.sin(t * 0.83F + 2.0F) * 0.5F) * push);
            event.setYaw(event.getYaw() + Mth.sin(t * 0.47F + 1.0F) * push * 0.5F);
         }

         if (kick > 0.0F) {
            event.setPitch(event.getPitch() + kick * 0.9F);
         }

         MobEffectInstance sick = player.getEffect(ModItems.ALTITUDE_SICKNESS);
         if (sick != null) {
            float amount = 1.2F + (float)sick.getAmplifier() * 1.6F;
            event.setRoll(event.getRoll() + Mth.sin(t * 0.045F) * amount + Mth.sin(t * 0.11F) * amount * 0.3F);
            event.setPitch(event.getPitch() + Mth.sin(t * 0.06F + 1.0F) * amount * 0.35F);
         }
      }
   }

   private static void tint(GuiGraphics g, float red, float green, float blue, float alpha) {
      if (!(alpha <= 0.004F)) {
         RenderSystem.enableBlend();
         g.setColor(red, green, blue, Math.min(1.0F, alpha));
         g.blit(VIGNETTE, 0, 0, g.guiWidth(), g.guiHeight(), 0.0F, 0.0F, 256, 256, 256, 256);
         g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
         RenderSystem.disableBlend();
      }
   }

   static void drawScreenEffects(GuiGraphics g, DeltaTracker delta) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null) {
         float t = (float)player.tickCount + delta.getGameTimeDeltaPartialTick(false);
         Lens.draw(g, delta.getGameTimeDeltaPartialTick(false));
         if (Air.murk > 0.5F && ClientState.exposed && Settings.fog()) {
            tint(g, Light.top.x, Light.top.y, Light.top.z, (Air.murk - 0.5F) * 0.6F);
         }

         if (player.hasEffect(ModItems.SNOW_BLINDNESS)) {
            float glare = 0.3F + 0.1F * Mth.sin(t * 0.08F);
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), (int)(glare * 255.0F) << 24 | 16777215);
            tint(g, 1.0F, 1.0F, 0.94F, 0.95F);
         }

         MobEffectInstance sick = player.getEffect(ModItems.ALTITUDE_SICKNESS);
         if (sick != null) {
            tint(g, 0.05F, 0.0F, 0.08F, (0.35F + 0.25F * (float)sick.getAmplifier()) * (0.7F + 0.5F * pulse));
         }

         MobEffectInstance frost = player.getEffect(ModItems.FROSTBITE);
         if (frost != null) {
            tint(g, 0.72F, 0.88F, 1.0F, 0.25F + 0.15F * (float)frost.getAmplifier());
         }

         if (ClientState.slide > 0 && ClientState.exposed) {
            float a = 0.6F * Math.min(1.0F, Math.min((float)ClientState.slide / 25.0F, (float)(110 - ClientState.slide) / 8.0F));
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), (int)(Math.max(0.0F, a) * 255.0F) << 24 | 16054267);
         }

         if (ClientState.sliding && ClientState.slideKind <= 2) {
            tint(g, 0.9F, 0.93F, 0.97F, (float)Math.min(0.5, Math.hypot(ClientState.slideVx, ClientState.slideVz) * 0.7));
         }

         if (ClientState.injury[2] > 0) {
            float k = Math.min(1.0F, (float)ClientState.injury[2] / 30.0F);
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), (int)(k * (40.0F + 28.0F * Mth.sin(t * 0.045F))) << 24 | 1052696);
            tint(g, 0.0F, 0.0F, 0.0F, k * (0.55F + 0.25F * Mth.sin(t * 0.09F)));
         }

         if (ClientState.exhausted || ClientState.stamina < 25.0F) {
            float low = ClientState.exhausted ? 1.0F : 1.0F - ClientState.stamina / 25.0F;
            tint(g, 0.0F, 0.0F, 0.0F, low * (0.45F + 0.15F * Mth.sin(t * 0.35F)));
         }

         if (ClientState.fog > 0.5F && ClientState.exposed) {
            tint(g, 0.9F, 0.93F, 0.97F, (ClientState.fog - 0.5F) * 0.7F);
         }

         if (Peril.whiteout() > 0.4F) {
            tint(g, 0.95F, 0.96F, 0.98F, (Peril.whiteout() - 0.4F) * 0.5F);
         }
      }
   }

   @SubscribeEvent
   public void onTooltip(ItemTooltipEvent event) {
      ItemStack stack = event.getItemStack();
      float w = Load.weight(stack);
      if (w >= 1.0F || w > 0.0F && BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals("megamountain")) {
         event.getToolTip()
            .add(Component.translatable("tooltip.megamountain.weight", String.format(Locale.ROOT, "%.1f", w)).withStyle(ChatFormatting.DARK_GRAY));
      }
   }

   private static void drawLoad(GuiGraphics g, int x, int y, float alpha) {
      float burden = Load.burden(ClientState.load, ClientState.limit);
      if (ClientState.load >= 0.5F) {
         Component text = Component.translatable("hud.megamountain.load", Math.round(ClientState.load), Math.round(ClientState.limit));
         int rgb = burden <= 0.0F ? 10528944 : (burden < 0.5F ? 16175202 : 16744544);
         Font font = Minecraft.getInstance().font;
         g.drawString(font, text, x - 6 - font.width(text), y - 2, (int)(alpha * 255.0F) << 24 | rgb, true);
      }
   }

   private static void drawFalls(GuiGraphics g, Minecraft mc, LocalPlayer player) {
      Font font = mc.font;
      if (ClientState.sliding) {
         Component key = mc.options.keyShift.getTranslatedKeyMessage();
         boolean axe = MountainEvents.holdsAxe(player);
         Component title = Component.translatable("hud.megamountain.sliding");
         Component hint = Component.translatable(
            !axe ? "hud.megamountain.arrest_no_axe" : (ClientState.arrest ? "hud.megamountain.arresting" : "hud.megamountain.arrest"), key
         );
         int y = g.guiHeight() / 2 + 22;
         g.drawString(font, title, (g.guiWidth() - font.width(title)) / 2, y, player.tickCount / 4 % 2 == 0 ? -44992 : -12096, true);
         g.drawString(font, hint, (g.guiWidth() - font.width(hint)) / 2, y + 12, !axe ? -32672 : (ClientState.arrest ? -6299488 : -602014), true);
      }

      if (!player.isCreative() && !player.isSpectator()) {
         int y = g.guiHeight() - 14;

         for (int i = 2; i >= 0; i--) {
            int left = ClientState.injury[i];
            if (left > 0) {
               Component text = Component.translatable(INJURY[i], String.format("%d:%02d", left / 60, left % 60));
               g.drawString(font, text, g.guiWidth() - 5 - font.width(text), y, i == 2 ? -3628801 : -32672, true);
               y -= 11;
            }
         }
      }
   }

   private static void drawStamina(GuiGraphics g, LocalPlayer player) {
      float alpha = ClientState.staminaAlpha;
      alpha = Math.max(alpha, ClientState.waterAlpha);
      if (Load.burden(ClientState.load, ClientState.limit) > 0.0F) {
         alpha = 1.0F;
      }

      if (!(alpha < 0.03F) && !player.isCreative() && !player.isSpectator()) {
         int w = 82;
         int x = g.guiWidth() / 2 - w / 2;
         int y = g.guiHeight() - 61;
         float v = Math.max(0.0F, Math.min(1.0F, ClientState.staminaShown / 100.0F));
         boolean blink = ClientState.exhausted && player.tickCount / 5 % 2 == 0;
         int a = (int)(alpha * 255.0F) << 24;
         int soft = (int)(alpha * 170.0F) << 24;
         int top = v > 0.5F ? 9429896 : (v > 0.25F ? 16174946 : 16022382);
         int bottom = v > 0.5F ? 4103750 : (v > 0.25F ? 13208350 : 11545130);
         RenderSystem.enableBlend();
         g.fill(x - 2, y - 2, x + w + 2, y + 6, soft | (ClientState.resting > 0 ? 3043214 : 790290));
         g.fill(x - 1, y - 1, x + w + 1, y + 5, a | 2304046);
         int fill = Math.round((float)w * v);
         if (fill > 0 && !blink) {
            g.fillGradient(x, y, x + fill, y + 4, a | top, a | bottom);
            g.fill(x, y, x + fill, y + 1, soft | 16777215);
         }

         g.fill(x + w / 4, y, x + w / 4 + 1, y + 4, soft | 790290);
         int capX = x + Math.round((float)w * Math.max(0.2F, Math.min(1.0F, ClientState.cap / 100.0F)));
         if (capX < x + w) {
            for (int i = capX; i < x + w; i++) {
               if ((i & 1) == 0) {
                  g.fill(i, y, i + 1, y + 4, soft | 7107712);
               }
            }

            g.fill(capX, y - 1, capX + 1, y + 5, a | 13160150);
         }

         float wa = ClientState.waterAlpha;
         if (wa > 0.03F) {
            int wA = (int)(alpha * wa * 255.0F) << 24;
            float wv = Math.max(0.0F, Math.min(1.0F, ClientState.water / 100.0F));
            g.fill(x - 1, y + 6, x + w + 1, y + 9, wA | 2304046);
            if (!(wv < 0.25F) || player.tickCount / 8 % 2 != 0) {
               g.fill(x, y + 7, x + Math.round((float)w * wv), y + 8, wA | 5224176);
            }
         }

         drawLoad(g, x, y, alpha);
         if (ClientState.resting > 0) {
            Component var10002 = Component.translatable(ClientState.resting == 2 ? "hud.megamountain.resting_rope" : "hud.megamountain.resting_piton");
            g.drawString(Minecraft.getInstance().font, var10002, x + w + 6, y - 2, a | 10478847, true);
         } else if (ClientState.exhausted) {
            g.drawString(Minecraft.getInstance().font, Component.translatable("hud.megamountain.exhausted"), x + w + 6, y - 2, a | 16744576, true);
         }

         RenderSystem.disableBlend();
      }
   }

   static void drawHud(GuiGraphics g, DeltaTracker delta) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer player = mc.player;
      if (player != null && !mc.options.hideGui) {
         drawStamina(g, player);
         drawFalls(g, mc, player);
         if (ClientState.on) {
            ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
            boolean mask = ModItems.isMask(head);
            if (hasAltimeter || mask) {
               int x = 6;
               int y = 6;
               RenderSystem.enableBlend();
               if (hasAltimeter) {
                  Weather w = ClientState.weather();
                  boolean air = Air.active();
                  g.fill(x - 3, y - 3, x + 128, y + (air ? 60 : 49), 1712329752);
                  g.blit(HUD, x, y, (float)w.ordinal() * 12.0F, 0.0F, 12, 12, 64, 64);
                  g.drawString(mc.font, w.text(), x + 16, y + 2, w == Weather.BLIZZARD ? 16740464 : (w == Weather.CLEAR ? 12120240 : 16769162), true);
                  Component zone = Component.translatable(
                     ClientState.zone >= 3
                        ? "hud.megamountain.zone.death"
                        : (
                           ClientState.zone == 2
                              ? "hud.megamountain.zone.thin"
                              : (ClientState.zone == 1 ? "hud.megamountain.zone.snowline" : "hud.megamountain.zone.lower")
                        )
                  );
                  g.drawString(
                     mc.font,
                     Component.translatable("hud.megamountain.altitude_zone", player.getBlockY(), ClientState.peakY, zone),
                     x,
                     y + 16,
                     ClientState.zone >= 3 ? 16748688 : 16777215,
                     true
                  );
                  int risk = Math.max(0, Math.min(2, ClientState.risk));
                  g.drawString(
                     mc.font,
                     Component.translatable(
                        ClientState.sheltered ? "hud.megamountain.avalanche_sheltered" : "hud.megamountain.avalanche",
                        Component.translatable(MountainEvents.RISK[risk])
                     ),
                     x,
                     y + 27,
                     risk == 2 ? 16740464 : (risk == 1 ? 16769162 : 12120240),
                     true
                  );
                  boolean over = player.getBlockY() > ClientState.accOk;
                  g.drawString(
                     mc.font, Component.translatable("hud.megamountain.acclimatized_to", ClientState.accOk), x, y + 38, over ? 16756848 : 12120240, true
                  );
                  if (air) {
                     // the instrument also reads the air: temperature, pressure and wind where the wearer stands
                     g.drawString(
                        mc.font,
                        Component.translatable(
                           "hud.megamountain.air",
                           Math.round(Air.temp),
                           Math.round(Air.sky.pressureAt(player.getY())),
                           Math.round(Air.wind * 100.0F)
                        ),
                        x,
                        y + 49,
                        Air.temp < -15.0F ? 10478847 : 12578815,
                        true
                     );
                     y += 11;
                  }

                  y += 56;
               }

               if (mask) {
                  float left = 1.0F - (float)head.getDamageValue() / (float)Math.max(1, head.getMaxDamage() - 1);
                  boolean low = left < 0.15F;
                  g.blit(HUD, x, y - 2, 48.0F, 0.0F, 12, 12, 64, 64);
                  g.blit(HUD, x + 14, y, 0.0F, 16.0F, 52, 7, 64, 64);
                  int width = Math.round(50.0F * Math.max(0.0F, Math.min(1.0F, left)));
                  if (width > 0 && (!low || player.tickCount / 6 % 2 != 0)) {
                     g.blit(HUD, x + 15, y + 1, 0.0F, low ? 30.0F : 24.0F, width, 5, 64, 64);
                  }

                  int seconds = Math.max(0, head.getMaxDamage() - 1 - head.getDamageValue());
                  g.drawString(mc.font, String.format("%d:%02d", seconds / 60, seconds % 60), x + 70, y, low ? 16740464 : 12578815, true);
               }

               RenderSystem.disableBlend();
            }
         }
      }
   }
}
