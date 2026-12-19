package megamountain.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import megamountain.Anchor;
import megamountain.ClientState;
import megamountain.Climbing;
import megamountain.ModItems;
import megamountain.MountainEvents;
import megamountain.Net;
import megamountain.Peril;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Plane;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;

public final class ClimbView {
   private static final ResourceLocation JACKET = ClientSetup.id("textures/models/armor/down_jacket_layer_1.png");
   private static final double SHOWN = 7.0;
   private static final double ROPE_WIDTH = 0.022;
   private static final float FP_WIDE = 0.42F;
   private static final float FP_LOW = 0.5F;
   private static final float FP_BACK = 0.4F;
   private static final float FP_THIN = 0.72F;
   private final List<Anchor> near = new ArrayList<>();
   private Anchor aim;
   private double range = 7.0;
   private final boolean[] held = new boolean[2];
   private final int[] clickTick = new int[]{-1, -1};
   private final boolean[] clickResult = new boolean[2];

   private static boolean active(LocalPlayer p) {
      return !p.isSpectator() && (ClientState.grip[0] != null || ClientState.grip[1] != null || Climbing.canStart(p));
   }

   void tick(Minecraft mc, LocalPlayer p) {
      if (!p.isAlive()) {
         Climbing.releaseAll();
      }

      for (int arm = 0; arm < 2; arm++) {
         if ((ClientState.gripDirty & 1 << arm) != 0 || p.tickCount % 20 == 0 && ClientState.grip[arm] != null) {
            PacketDistributor.sendToServer(new Net.Grip(arm, ClientState.grip[arm]));
         }
      }

      ClientState.gripDirty = 0;
      this.held[0] = mc.options.keyAttack.isDown();
      this.held[1] = mc.options.keyUse.isDown();
      if (!active(p)) {
         this.near.clear();
         this.aim = null;
      } else {
         Level level = p.level();
         this.aim = Anchor.aimed(level, p.getEyePosition(), p.getLookAngle(), 3.5);
         boolean keen = ClientState.grip[0] != null || ClientState.grip[1] != null || MountainEvents.holdsAxe(p);
         double shown = (!keen && !ClientState.on ? 3.0 : 7.0) - Math.floor(4.0 * (double)Peril.whiteout());
         if (p.tickCount % (keen ? 4 : 8) == 0 || shown != this.range) {
            this.range = shown;
            this.near.clear();
            Vec3 eye = p.getEyePosition();
            BlockPos c = BlockPos.containing(eye);
            MutableBlockPos pos = new MutableBlockPos();
            int r = Mth.ceil(shown);

            for (int dx = -r; dx <= r; dx++) {
               for (int dy = -r; dy <= r; dy++) {
                  for (int dz = -r; dz <= r; dz++) {
                     pos.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                     if (!level.getBlockState(pos).isAir()) {
                        for (Direction face : Plane.HORIZONTAL) {
                           int kind = Anchor.kind(level, pos, face);
                           if (kind != 0 && Climbing.usable(p, kind)) {
                              for (int slot = 0; slot < 2; slot++) {
                                 Anchor a = Anchor.get(level, pos, face, slot);
                                 if (a != null && !Climbing.broken(level, a) && a.point().distanceToSqr(eye) < shown * shown) {
                                    this.near.add(a);
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @SubscribeEvent
   public void onClick(InteractionKeyMappingTriggered event) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer p = mc.player;
      if (p != null) {
         int arm;
         if (event.isAttack()) {
            arm = 0;
         } else {
            if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) {
               return;
            }

            arm = 1;
         }

         if (this.clickTick[arm] != p.tickCount) {
            this.clickTick[arm] = p.tickCount;
            boolean fight = Climbing.hands(p) == 0 && mc.hitResult != null && mc.hitResult.getType() == Type.ENTITY;
            this.clickResult[arm] = !fight && Climbing.click(p, arm, !this.held[arm]);
         }

         if (this.clickResult[arm]) {
            event.setCanceled(true);
            event.setSwingHand(false);
         }
      }
   }

   @SubscribeEvent
   public void onInput(MovementInputUpdateEvent event) {
      if (event.getEntity() instanceof LocalPlayer p && Climbing.hands(p) > 0) {
         ClientState.climbForward = event.getInput().forwardImpulse;
         ClientState.climbStrafe = event.getInput().leftImpulse;
         if (!p.onGround()) {
            event.getInput().forwardImpulse = 0.0F;
            event.getInput().leftImpulse = 0.0F;
         }

         return;
      }

      ClientState.climbForward = 0.0F;
      ClientState.climbStrafe = 0.0F;
   }

   @SubscribeEvent
   public void onHand(RenderHandEvent event) {
      LocalPlayer p = Minecraft.getInstance().player;
      if (p != null) {
         int arm = Climbing.arm(p, event.getHand());
         if (ClientState.grip[arm] != null || TeamView.firstPersonHand(p, arm, event.getPartialTick()) != null) {
            event.setCanceled(true);
         }
      }
   }

   @SubscribeEvent
   public void onPlayer(Pre event) {
      PlayerModel<AbstractClientPlayer> model = event.getRenderer().getModel();
      model.leftArm.yScale = 1.0F;
      model.rightArm.yScale = 1.0F;
      model.leftLeg.yScale = 1.0F;
      model.rightLeg.yScale = 1.0F;
   }

   @SubscribeEvent
   public void onLevel(RenderLevelStageEvent event) {
      Minecraft mc = Minecraft.getInstance();
      LocalPlayer p = mc.player;
      if (p != null && mc.level != null) {
         Vec3 cam = event.getCamera().getPosition();
         float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
         if (event.getStage() == Stage.AFTER_ENTITIES) {
            RopeView.draw(mc, cam, partial);
            if (mc.options.getCameraType().isFirstPerson() && (Climbing.hands(p) > 0 || TeamView.firstPerson(p))) {
               arms(mc, p, event.getCamera(), partial);
            }
         } else if (event.getStage() == Stage.AFTER_PARTICLES && !this.near.isEmpty() && !mc.options.hideGui) {
            this.marks(p, cam, partial);
         }
      }
   }

   private static void quad(BufferBuilder buf, Matrix4f m, Vec3 at, Direction face, float u0, float v0, float u1, float v1, int color) {
      Direction side = face.getClockWise();
      float sx = (float)side.getStepX();
      float sz = (float)side.getStepZ();
      float x = (float)at.x;
      float y = (float)at.y;
      float z = (float)at.z;
      buf.addVertex(m, x + sx * u0, y + v0, z + sz * u0).setColor(color);
      buf.addVertex(m, x + sx * u1, y + v0, z + sz * u1).setColor(color);
      buf.addVertex(m, x + sx * u1, y + v1, z + sz * u1).setColor(color);
      buf.addVertex(m, x + sx * u0, y + v1, z + sz * u0).setColor(color);
   }

   private void marks(LocalPlayer p, Vec3 cam, float partial) {
      Vec3 shoulder = Climbing.shoulder(p);
      Vec3 eye = p.getEyePosition(partial);
      PoseStack pose = new PoseStack();
      pose.translate(-cam.x, -cam.y, -cam.z);
      Matrix4f m = pose.last().pose();
      RenderSystem.enableBlend();
      RenderSystem.defaultBlendFunc();
      RenderSystem.enableDepthTest();
      RenderSystem.depthMask(false);
      RenderSystem.disableCull();
      RenderSystem.setShader(GameRenderer::getPositionColorShader);
      BufferBuilder buf = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

      for (Anchor a : this.near) {
         Vec3 at = a.point();
         boolean reach = shoulder.distanceTo(at) <= 1.5;
         boolean aimed = a.equals(this.aim);
         boolean gripped = a.equals(ClientState.grip[0]) || a.equals(ClientState.grip[1]);
         float fade = Mth.clamp((float)((this.range - at.distanceTo(eye)) / 1.2), 0.0F, 1.0F);
         float alpha = (gripped ? 1.0F : (aimed ? 0.95F : (reach ? 0.9F : 0.4F))) * fade;
         boolean loose = a.life(p.level()) > 0;
         int rgb = gripped
            ? (loose ? 16756874 : 16777215)
            : (aimed && reach ? (loose ? 14714442 : 16761402) : (aimed ? 16743014 : (loose ? 13214330 : 9431551)));
         int color = (int)(alpha * 255.0F) << 24 | rgb;
         float r = aimed && reach ? 0.085F : 0.065F;
         float t = aimed && reach ? 0.022F : 0.016F;
         if (gripped) {
            quad(buf, m, at, a.face(), -r, -r, r, r, color);
         } else {
            if (loose) {
               quad(buf, m, at, a.face(), -r, r - t, -r * 0.3F, r, color);
               quad(buf, m, at, a.face(), r * 0.3F, r - t, r, r, color);
            } else {
               quad(buf, m, at, a.face(), -r, r - t, r, r, color);
            }

            quad(buf, m, at, a.face(), -r, -r, -r + t, r - t, color);
            quad(buf, m, at, a.face(), r - t, -r, r, r - t, color);
            quad(buf, m, at, a.face(), -r + t, -r, -r * 0.35F, -r + t, color);
            quad(buf, m, at, a.face(), r * 0.35F, -r, r - t, -r + t, color);
         }
      }

      MeshData mesh = buf.build();
      if (mesh != null) {
         BufferUploader.drawWithShader(mesh);
      }

      RenderSystem.depthMask(true);
      RenderSystem.enableCull();
      RenderSystem.disableBlend();
   }

   private static void part(ModelPart part, PoseStack pose, MultiBufferSource buffers, RenderType type, int light) {
      PartPose saved = part.storePose();
      boolean visible = part.visible;
      float scale = part.yScale;
      part.setPos(0.0F, 0.0F, 0.0F);
      part.setRotation(0.0F, 0.0F, 0.0F);
      part.yScale = 1.0F;
      part.visible = true;
      part.render(pose, buffers.getBuffer(type), light, OverlayTexture.NO_OVERLAY);
      part.loadPose(saved);
      part.yScale = scale;
      part.visible = visible;
   }

   private static void arms(Minecraft mc, LocalPlayer p, Camera camera, float partial) {
      if (mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer renderer) {
         Vec3 var28 = camera.getPosition();
         PlayerModel model = renderer.getModel();
         BufferSource buffers = mc.renderBuffers().bufferSource();
         ResourceLocation skin = p.getSkin().texture();
         int light = LevelRenderer.getLightColor(p.level(), BlockPos.containing(p.getEyePosition(partial)));
         ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
         HumanoidModel jacket = null;
         if (chest.is(ModItems.DOWN_JACKET.get())
            && IClientItemExtensions.of(chest).getGenericArmorModel(p, chest, EquipmentSlot.CHEST, model) instanceof HumanoidModel<?> h) {
            jacket = h;
         }

         Vec3 side = new Vec3(camera.getLeftVector());
         Vec3 up = new Vec3(camera.getUpVector());
         Vec3 look = new Vec3(camera.getLookVector());
         PoseStack pose = new PoseStack();

         for (int arm = 0; arm < 2; arm++) {
            Vec3 hand = ClimbAnim.hand(p, arm, partial);
            boolean gripping = hand != null;
            if (!gripping) {
               hand = TeamView.firstPersonHand(p, arm, partial);
            }

            if (hand != null) {
               boolean left = arm == 0;
               Vec3 shoulder = var28.add(side.scale(left ? 0.42F : -0.42F)).add(up.scale(-0.5)).add(look.scale(0.4F));
               Vec3 to = hand.subtract(shoulder);
               double flat = Math.sqrt(to.x * to.x + to.z * to.z);
               float stretch = (float)(to.length() / 0.625);
               pose.pushPose();
               pose.translate(shoulder.x - var28.x, shoulder.y - var28.y, shoulder.z - var28.z);
               pose.mulPose(Axis.YP.rotation((float)Math.atan2(to.x, to.z)));
               pose.mulPose(Axis.XP.rotation((float)Math.atan2(flat, to.y)));
               pose.mulPose(Axis.YP.rotationDegrees(left ? -90.0F : 90.0F));
               pose.scale(0.72F, stretch, 0.72F);
               pose.translate(left ? -0.0625F : 0.0625F, 0.0F, 0.0F);
               part(left ? model.leftArm : model.rightArm, pose, buffers, RenderType.entitySolid(skin), light);
               part(left ? model.leftSleeve : model.rightSleeve, pose, buffers, RenderType.entityTranslucent(skin), light);
               if (jacket != null) {
                  part(left ? jacket.leftArm : jacket.rightArm, pose, buffers, RenderType.armorCutoutNoCull(JACKET), light);
               }

               pose.popPose();
               ItemStack held = p.getItemInHand(Climbing.hand(p, arm));
               if (gripping && held.is(ModItems.ICE_AXE.get())) {
                  Anchor grip = ClientState.grip[arm];
                  Direction face = grip.face();
                  Vec3 tip = hand.add((double)(-face.getStepX()) * 0.32, 0.36, (double)(-face.getStepZ()) * 0.32);
                  pose.pushPose();
                  pose.translate(tip.x - var28.x, tip.y - var28.y, tip.z - var28.z);
                  pose.mulPose(Axis.YP.rotation((float)Math.atan2((double)(-face.getStepZ()), (double)face.getStepX())));
                  pose.scale(0.72F, 0.72F, 0.72F);
                  pose.translate(0.442F, -0.3F, 0.0F);
                  pose.mulPose(Axis.ZP.rotationDegrees(45.0F));
                  mc.getItemRenderer().renderStatic(held, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, p.level(), p.getId() + arm);
                  pose.popPose();
               }
            }
         }

         buffers.endBatch();
      }
   }
}
