package megamountain.client;

import com.mojang.blaze3d.platform.InputConstants.Type;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import megamountain.ClientState;
import megamountain.Hand;
import megamountain.Net;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;

public final class TeamView {
   public static final String CATEGORY = "key.categories.megamountain";
   public static final KeyMapping PING = new KeyMapping("key.megamountain.ping", Type.MOUSE, 2, "key.categories.megamountain");
   public static final KeyMapping OFFER = new KeyMapping("key.megamountain.offer_hand", Type.KEYSYM, 71, "key.categories.megamountain");
   private static final int DOUBLE_CLICK = 7;
   private static final int[] COLOR = new int[]{16765498, 16729656};
   private static final int[] CORE = new int[]{16774850, 16767444};
   private static final int RIM = 1315085;
   private static int lastPing = -100;
   private static int lastGrab = -100;
   private static int grabFrom = -1;

   static void tick(Minecraft mc, LocalPlayer p) {
      Hand.links.keySet().removeIf(id -> !(mc.level.getEntity(id) instanceof Player));
      long now = System.currentTimeMillis();
      Hand.marks.values().removeIf(mx -> now - mx.born > 12000L);

      for (Hand.Mark m : Hand.marks.values()) {
         if (m.fresh) {
            m.fresh = false;
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, m.kind == 1 ? 0.75F : 1.5F));
         }
      }

      while (PING.consumeClick()) {
         ping(mc, p);
      }

      while (OFFER.consumeClick()) {
         if (!p.isSpectator() && Hand.pull == null) {
            PacketDistributor.sendToServer(new Net.HandAsk(0, -1));
         }
      }

      grabFrom = -1;
      double best = Double.MAX_VALUE;
      if (Hand.pull == null && !p.isSpectator()) {
         for (Hand.Link l : Hand.links.values()) {
            if (l.state == 1) {
               Entity to = mc.level.getEntity(l.helper);
               if (to instanceof Player) {
                  Player h = (Player)to;
                  if (Hand.reach(h, p) && h.distanceToSqr(p) < best) {
                     Vec3 tox = TeamAnim.shoulders(h, 1.0F).subtract(p.getEyePosition()).normalize();
                     if (p.getMainHandItem().isEmpty() || p.getViewVector(1.0F).dot(tox) > 0.8) {
                        best = h.distanceToSqr(p);
                        grabFrom = l.helper;
                     }
                  }
               }
            }
         }
      }

      TeamAnim.tick(mc.level);
   }

   private static void ping(Minecraft mc, LocalPlayer p) {
      if (!p.isSpectator() && p.isAlive()) {
         double range = Mth.clamp((double)mc.options.getEffectiveRenderDistance() * 16.0, 64.0, 256.0);
         Vec3 eye = p.getEyePosition();
         Vec3 look = p.getViewVector(1.0F);
         BlockHitResult block = p.level().clip(new ClipContext(eye, eye.add(look.scale(range)), Block.OUTLINE, Fluid.NONE, p));
         double reach = block.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? range : block.getLocation().distanceTo(eye);
         Vec3 end = eye.add(look.scale(reach));
         EntityHitResult entity = ProjectileUtil.getEntityHitResult(
            p, eye, end, p.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0), e -> !e.isSpectator() && e.isPickable(), reach * reach
         );
         Vec3 at = entity != null ? entity.getLocation() : (block.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? null : block.getLocation());
         if (at != null) {
            int kind = p.tickCount - lastPing <= 7 ? 1 : 0;
            lastPing = p.tickCount;
            PacketDistributor.sendToServer(new Net.Ping(at.x, at.y, at.z, kind));
         }
      }
   }

   @SubscribeEvent(
      priority = EventPriority.HIGH
   )
   public void onClick(InteractionKeyMappingTriggered event) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer p = mc.player;
      if (p != null) {
         if (event.isPickBlock()) {
            if (!p.isCreative() && PING.getKey().equals(mc.options.keyPickItem.getKey())) {
               event.setCanceled(true);
               event.setSwingHand(false);
            }
         } else if (event.isUseItem() && event.getHand() == InteractionHand.MAIN_HAND && grabFrom >= 0 && Hand.pull == null) {
            if (p.tickCount - lastGrab >= 10 || p.tickCount < lastGrab) {
               lastGrab = p.tickCount;
               PacketDistributor.sendToServer(new Net.HandAsk(1, grabFrom));
            }

            event.setCanceled(true);
            event.setSwingHand(false);
         }
      }
   }

   @SubscribeEvent(
      priority = EventPriority.LOWEST
   )
   public void onInput(MovementInputUpdateEvent event) {
      if (event.getEntity() instanceof LocalPlayer p) {
         Hand.Link own = Hand.links.get(p.getId());
         boolean hauled = Hand.pull != null;
         if (hauled || own != null && own.state == 2) {
            event.getInput().forwardImpulse = 0.0F;
            event.getInput().leftImpulse = 0.0F;
            event.getInput().up = false;
            event.getInput().down = false;
            event.getInput().left = false;
            event.getInput().right = false;
            event.getInput().jumping = false;
            if (hauled) {
               event.getInput().shiftKeyDown = false;
            }
         }
      }
   }

   @SubscribeEvent
   public void onLevel(RenderLevelStageEvent event) {
      Minecraft mc = Minecraft.getInstance();
      if (event.getStage() == Stage.AFTER_PARTICLES && mc.player != null && mc.level != null && !Hand.marks.isEmpty() && !mc.options.hideGui) {
         marks(mc, event.getCamera());
      }
   }

   private static float fade(float age, double dist) {
      return Mth.clamp(12.0F - age, 0.0F, 1.0F) * (float)Mth.clamp((dist - 0.8) / 1.7, 0.0, 1.0);
   }

   private static void rhombus(BufferBuilder buf, Matrix4f m, float cx, float cy, float size, int rgb, float alpha) {
      int color = (int)(Mth.clamp(alpha, 0.0F, 1.0F) * 255.0F) << 24 | rgb;
      buf.addVertex(m, cx, cy + size, 0.0F).setColor(color);
      buf.addVertex(m, cx + size * 0.72F, cy, 0.0F).setColor(color);
      buf.addVertex(m, cx, cy - size, 0.0F).setColor(color);
      buf.addVertex(m, cx - size * 0.72F, cy, 0.0F).setColor(color);
   }

   private static void marks(Minecraft mc, Camera camera) {
      Vec3 cam = camera.getPosition();
      long now = System.currentTimeMillis();
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      RenderSystem.disableDepthTest();
      RenderSystem.depthMask(false);
      RenderSystem.disableCull();
      RenderSystem.setShader(GameRenderer::getPositionColorShader);
      BufferBuilder buf = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

      for (Hand.Mark mark : Hand.marks.values()) {
         float age = (float)(now - mark.born) / 1000.0F;
         Vec3 rel = mark.at.subtract(cam);
         float alpha = fade(age, rel.length());
         float size = (float)Math.max(0.05, rel.length() * 0.03);
         int rgb = COLOR[mark.kind & 1];
         float pop = 1.0F + 0.6F * (float)Math.pow((double)Math.max(0.0F, 1.0F - age / 0.3F), 2.0);
         if (mark.kind == 1) {
            pop += 0.12F * Mth.sin(age * 9.0F);
         }

         Matrix4f m = new Matrix4f().translation((float)rel.x, (float)rel.y, (float)rel.z).rotate(camera.rotation()).scale(size);
         float stem = 0.07F;
         int top = (int)(alpha * 230.0F) << 24 | rgb;
         int foot = (int)(alpha * 120.0F) << 24 | rgb;
         buf.addVertex(m, -stem, 0.0F, 0.0F).setColor(foot);
         buf.addVertex(m, stem, 0.0F, 0.0F).setColor(foot);
         buf.addVertex(m, stem, 1.1F, 0.0F).setColor(top);
         buf.addVertex(m, -stem, 1.1F, 0.0F).setColor(top);
         rhombus(buf, m, 0.0F, 0.0F, 0.22F, 1315085, alpha * 0.8F);
         rhombus(buf, m, 0.0F, 0.0F, 0.14F, rgb, alpha);
         if (age < 0.6F) {
            float k = age / 0.6F;
            rhombus(buf, m, 0.0F, 2.0F, 1.0F + 2.2F * k, rgb, alpha * 0.35F * (1.0F - k));
         }

         rhombus(buf, m, 0.0F, 2.0F, 1.22F * pop, 1315085, alpha * 0.85F);
         rhombus(buf, m, 0.0F, 2.0F, 1.0F * pop, rgb, alpha);
         rhombus(buf, m, 0.0F, 2.0F, 0.42F * pop, CORE[mark.kind & 1], alpha);
      }

      MeshData mesh = buf.build();
      if (mesh != null) {
         BufferUploader.drawWithShader(mesh);
      }

      Font font = mc.font;
      BufferSource buffers = mc.renderBuffers().bufferSource();

      for (Hand.Mark mark : Hand.marks.values()) {
         Vec3 relx = mark.at.subtract(cam);
         double dist = relx.length();
         float alphax = fade((float)(now - mark.born) / 1000.0F, dist);
         if (alphax > 0.1F) {
            float sizex = (float)Math.max(0.05, dist * 0.03);
            String label = mark.name + "  " + (int)Math.round(dist) + " m";
            float scale = sizex * 0.1F;
            Matrix4f m = new Matrix4f().translation((float)relx.x, (float)relx.y, (float)relx.z).rotate(camera.rotation()).scale(scale, -scale, scale);
            int color = (int)(alphax * 255.0F) << 24 | (mark.kind == 1 ? 16757932 : 16777215);
            int back = (int)(alphax * 110.0F) << 24;
            font.drawInBatch(label, (float)(-font.width(label)) / 2.0F, -44.0F, color, false, m, buffers, DisplayMode.SEE_THROUGH, back, 15728880);
         }
      }

      buffers.endBatch();
      RenderSystem.depthMask(true);
      RenderSystem.enableDepthTest();
      RenderSystem.enableCull();
      RenderSystem.disableBlend();
   }

   static boolean firstPerson(LocalPlayer p) {
      if (Hand.pull == null && !Hand.links.containsKey(p.getId())) {
         Hand.Mark mark = Hand.marks.get(p.getId());
         return mark != null && TeamAnim.pointing(System.currentTimeMillis() - mark.born) > 0.0F;
      } else {
         return true;
      }
   }

   static Vec3 firstPersonHand(LocalPlayer p, int arm, float partial) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return null;
      } else {
         int main = TeamAnim.mainArm(p);
         Hand.Link own = Hand.links.get(p.getId());
         Hand.Link by = Hand.pull;
         Vec3 target = null;
         float out = 1.0F;
         if (by != null) {
            if (arm == main && mc.level.getEntity(by.helper) instanceof Player helper) {
               target = TeamAnim.clasp(helper, p, partial);
            }
         } else if (own != null) {
            if (own.state == 2) {
               if (mc.level.getEntity(own.other) instanceof Player climber) {
                  target = TeamAnim.clasp(p, climber, partial);
                  float heave = Mth.sin(((float)p.tickCount + partial) * 0.7F) * 0.5F + 0.5F;
                  out = 1.0F - 0.2F * (arm == main ? heave : 1.0F - heave);
               }
            } else if (arm == main) {
               target = TeamAnim.offered(p, partial);
               out = 0.5F + 0.5F * Mth.clamp((float)(System.currentTimeMillis() - own.since) / 250.0F, 0.0F, 1.0F);
            }
         } else if (arm == main) {
            Hand.Mark mark = Hand.marks.get(p.getId());
            float k = mark == null ? 0.0F : TeamAnim.pointing(System.currentTimeMillis() - mark.born);
            if (k > 0.0F) {
               target = mark.at;
               out = 0.45F + 0.55F * k;
            }
         }

         if (target == null) {
            return null;
         } else {
            Camera camera = mc.gameRenderer.getMainCamera();
            Vec3 shoulder = camera.getPosition()
               .add(new Vec3(camera.getLeftVector()).scale(arm == 0 ? 0.42F : -0.42F))
               .add(new Vec3(camera.getUpVector()).scale(-0.5))
               .add(new Vec3(camera.getLookVector()).scale(0.4F));
            Vec3 to = target.subtract(shoulder);
            double len = to.length();
            return len < 1.0E-4 ? null : shoulder.add(to.scale(Math.min(len, 0.8) * (double)out / len));
         }
      }
   }

   static void drawHud(GuiGraphics g, DeltaTracker delta) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer p = mc.player;
      if (p != null && mc.level != null && !mc.options.hideGui && !p.isSpectator()) {
         Hand.Link own = Hand.links.get(p.getId());
         Component text = null;
         int color = 16777215;
         if (Hand.pull == null) {
            if (own != null && own.state == 1) {
               text = Component.translatable("hud.megamountain.hand_offering", OFFER.getTranslatedKeyMessage());
            } else if (own == null && grabFrom >= 0 && mc.level.getEntity(grabFrom) instanceof Player helper) {
               text = Component.translatable("hud.megamountain.hand_take", mc.options.keyUse.getTranslatedKeyMessage(), helper.getDisplayName());
               color = 10223498;
            } else if (own == null && ClientState.ropeEnd && ClientState.team.containsKey(p.getId())) {
               text = Component.translatable("hud.megamountain.rope_end");
               color = 16747114;
            }
         }

         if (text != null) {
            g.drawCenteredString(mc.font, text, g.guiWidth() / 2, g.guiHeight() / 2 + 18, color);
         }
      }
   }
}
