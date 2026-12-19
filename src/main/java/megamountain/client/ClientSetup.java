package megamountain.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Supplier;
import megamountain.ClientState;
import megamountain.Climbing;
import megamountain.Logbook;
import megamountain.ModBlocks;
import megamountain.ModItems;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.HumanoidModel.ArmPose;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.resources.PlayerSkin.Model;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.common.NeoForge;

public final class ClientSetup {
   private static final ClientSetup.Gear JACKET = new ClientSetup.Gear("down_jacket", ArmorModels::down_jacket, false, null);
   private static final ClientSetup.Gear TROUSERS = new ClientSetup.Gear("down_trousers", ArmorModels::down_trousers, false, null);
   private static final ClientSetup.Gear BOOTS = new ClientSetup.Gear("crampon_boots", ArmorModels::crampon_boots, false, null);
   private static final ClientSetup.Gear GOGGLES = new ClientSetup.Gear("glacier_goggles", ArmorModels::glacier_goggles, false, "goggles_overlay");
   private static final ClientSetup.Gear MASK = new ClientSetup.Gear("oxygen_mask", ArmorModels::oxygen_mask, true, "mask_overlay");
   private static final ClientSetup.Gear HELMET = new ClientSetup.Gear("climbing_helmet", ArmorModels::climbing_helmet, false, "goggles_overlay");
   private static final ClientSetup.Gear EXPEDITION = new ClientSetup.Gear("expedition_helmet", ArmorModels::expedition_helmet, true, "mask_overlay");
   private static final ClientSetup.Gear[] GEAR = new ClientSetup.Gear[]{JACKET, TROUSERS, BOOTS, GOGGLES, MASK, HELMET, EXPEDITION};

   private ClientSetup() {
   }

   static ResourceLocation id(String path) {
      return ResourceLocation.fromNamespaceAndPath("megamountain", path);
   }

   public static void init(IEventBus bus, net.neoforged.fml.ModContainer container) {
      container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, Settings.SPEC);
      container.registerExtensionPoint(
         net.neoforged.neoforge.client.gui.IConfigScreenFactory.class, (net.neoforged.neoforge.client.gui.IConfigScreenFactory)net.neoforged.neoforge.client.gui.ConfigurationScreen::new
      );
      Logbook.opener = LogScreen::open;
      bus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions e) -> {
         for (ClientSetup.Gear g : GEAR) {
            e.registerLayerDefinition(g.layer, g.definition);
         }

         e.registerLayerDefinition(PackLayer.LAYER, PackLayer::definition);
      });
      bus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.AddLayers e) -> {
         for (ClientSetup.Gear g : GEAR) {
            g.model = null;
         }

         for (Model skin : e.getSkins()) {
            if (e.getSkin(skin) instanceof PlayerRenderer r) {
               r.addLayer(new PackLayer(r, e.getEntityModels().bakeLayer(PackLayer.LAYER)));
            }
         }
      });
      bus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(ModBlocks.SUMMIT_FLAG_ENTITY.get(), FlagRenderer::new));
      bus.addListener((net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent e) -> {
         e.registerSpriteSet(ModBlocks.SPINDRIFT.get(), SpindriftParticle.Provider::new);
         e.registerSpriteSet(ModBlocks.RAIN.get(), s -> new AirParticle.Provider(s, AirParticle.RAIN));
         e.registerSpriteSet(ModBlocks.MIST.get(), s -> new AirParticle.Provider(s, AirParticle.MIST));
         e.registerSpriteSet(ModBlocks.BREATH.get(), s -> new AirParticle.Provider(s, AirParticle.BREATH));
         e.registerSpriteSet(ModBlocks.GLINT.get(), s -> new AirParticle.Provider(s, AirParticle.GLINT));
      });
      bus.addListener((net.neoforged.neoforge.client.event.RegisterGuiLayersEvent e) -> {
         e.registerBelowAll(id("screen_effects"), ClientEvents::drawScreenEffects);
         e.registerAboveAll(id("expedition_hud"), ClientEvents::drawHud);
         e.registerAboveAll(id("team_hud"), TeamView::drawHud);
      });
      bus.addListener(
         (net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) -> {
            e.registerItem(JACKET, ModItems.DOWN_JACKET.get());
            e.registerItem(TROUSERS, ModItems.DOWN_TROUSERS.get());
            e.registerItem(BOOTS, ModItems.CRAMPON_BOOTS.get());
            e.registerItem(GOGGLES, ModItems.GLACIER_GOGGLES.get());
            e.registerItem(MASK, ModItems.OXYGEN_MASK.get());
            e.registerItem(HELMET, ModItems.CLIMBING_HELMET.get());
            e.registerItem(EXPEDITION, ModItems.EXPEDITION_HELMET.get());
            e.registerItem(
               new IClientItemExtensions() {
                  @Override
                  public boolean applyForgeHandTransform(
                     PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partialTick, float equip, float swing
                  ) {
                     if (player.isUsingItem() && player.getUseItem() == stack) {
                        float t = (float)(40 - player.getUseItemRemainingTicks()) + partialTick;
                        float phase = t % 8.0F / 8.0F;
                        float dig = (float)Math.sin((double)phase * Math.PI);
                        float toss = Math.max(0.0F, phase - 0.6F) / 0.4F;
                        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                        pose.translate((float)side * 0.52F, -0.5F - dig * 0.12F + toss * 0.2F, -0.74F - dig * 0.18F);
                        pose.mulPose(Axis.XP.rotationDegrees(-25.0F - dig * 35.0F + toss * 60.0F));
                        pose.mulPose(Axis.ZP.rotationDegrees((float)side * toss * 18.0F));
                        return true;
                     } else {
                        return false;
                     }
                  }
               },
               ModItems.SNOW_SHOVEL.get()
            );
            e.registerItem(new IClientItemExtensions() {
               @Override
               public ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                  if (entity instanceof Player p && Climbing.grips(p) != null && Climbing.grips(p)[Climbing.arm(p, hand)] != null) {
                     return ClimbPose.CLIMB.getValue();
                  }

                  return null;
               }
            }, ModItems.ICE_AXE.get());
         }
      );
      bus.addListener(
         (net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) -> e.registerItem(
               new IClientItemExtensions() {
                  @Override
                  public boolean applyForgeHandTransform(
                     PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partialTick, float equip, float swing
                  ) {
                     if (player.isUsingItem() && player.getUseItem() == stack) {
                        float t = (float)(24 - player.getUseItemRemainingTicks()) + partialTick;
                        float phase = (t + 3.0F) % 6.0F / 6.0F;
                        float blow = Math.max(0.0F, 1.0F - phase * 4.0F);
                        float windup = (float)Math.sin((double)(Math.max(0.0F, phase - 0.25F) / 0.75F) * Math.PI);
                        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                        pose.translate((float)side * 0.5F, -0.46F + windup * 0.05F, -0.78F + windup * 0.16F - blow * 0.2F);
                        pose.mulPose(Axis.XP.rotationDegrees(-18.0F + windup * 22.0F - blow * 14.0F));
                        pose.mulPose(Axis.YP.rotationDegrees((float)side * -12.0F));
                        return true;
                     } else {
                        return false;
                     }
                  }
               },
               ModItems.PITON.get()
            )
      );
      bus.addListener(
         (net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) -> e.registerItem(
               new IClientItemExtensions() {
                  // keying the set brings it up beside the mouth; vanilla leaves a tooted item at the bottom of the view
                  @Override
                  public boolean applyForgeHandTransform(
                     PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partialTick, float equip, float swing
                  ) {
                     if (player.isUsingItem() && player.getUseItem() == stack) {
                        float t = Math.min(1.0F, ((float)player.getTicksUsingItem() + partialTick) / 4.0F);
                        t = t * t * (3.0F - 2.0F * t);
                        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
                        pose.translate((float)side * (0.56F - 0.16F * t), -0.52F + 0.1F * t, -0.72F);
                        pose.mulPose(Axis.YP.rotationDegrees((float)side * -14.0F * t));
                        pose.mulPose(Axis.ZP.rotationDegrees((float)side * 7.0F * t));
                        return true;
                     } else {
                        return false;
                     }
                  }
               },
               ModItems.WALKIE_TALKIE.get()
            )
      );
      bus.addListener(
         (net.neoforged.fml.event.lifecycle.FMLClientSetupEvent e) -> e.enqueueWork(() -> ItemProperties.register(ModItems.ALTIMETER.get(), id("altitude"), (stack, level, entity, seed) -> altitudeFraction(entity)))
      );
      bus.addListener((net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent e) -> {
         e.register(TeamView.PING);
         e.register(TeamView.OFFER);
         e.register(ClientEvents.WIPE);
      });
      NeoForge.EVENT_BUS.register(new TeamView());
      ClientEvents events = new ClientEvents();
      NeoForge.EVENT_BUS.register(events);
      NeoForge.EVENT_BUS.register(events.climbView);
   }

   static float altitudeFraction(LivingEntity entity) {
      LivingEntity who = (LivingEntity)(entity != null ? entity : Minecraft.getInstance().player);
      if (who == null) {
         return 0.0F;
      } else {
         double y = who.getY();
         double f = ClientState.on && who instanceof LocalPlayer ? (y - 48.0) / (double)Math.max(1, ClientState.peakY - 48) : (y - 63.0) / 257.0;
         return (float)Math.max(0.0, Math.min(0.999, f));
      }
   }

   private static final class Gear implements IClientItemExtensions {
      final ModelLayerLocation layer;
      final Supplier<LayerDefinition> definition;
      final boolean showBody;
      final ResourceLocation visor;
      HumanoidModel<LivingEntity> model;

      Gear(String name, Supplier<LayerDefinition> definition, boolean showBody, String visor) {
         this.layer = new ModelLayerLocation(ClientSetup.id(name), "main");
         this.definition = definition;
         this.showBody = showBody;
         this.visor = visor == null ? null : ClientSetup.id("textures/gui/" + visor + ".png");
      }

      @Override
      public net.minecraft.client.model.Model getGenericArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
         if (this.model == null) {
            this.model = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(this.layer));
         }

         ClientHooks.copyModelProperties(original, this.model);
         if (this.showBody) {
            this.model.body.visible = true;
         }

         return this.model;
      }

      @Override
      public void renderHelmetOverlay(ItemStack stack, Player player, GuiGraphics g, DeltaTracker delta) {
         if (this.visor != null) {
            RenderSystem.enableBlend();
            g.blit(this.visor, 0, 0, g.guiWidth(), g.guiHeight(), 0.0F, 0.0F, 256, 144, 256, 144);
            RenderSystem.disableBlend();
         }
      }
   }
}
