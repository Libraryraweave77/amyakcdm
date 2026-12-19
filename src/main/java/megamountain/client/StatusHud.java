package megamountain.client;

import megamountain.ClientState;
import megamountain.Injuries;
import megamountain.ModItems;
import megamountain.Radio;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * The quiet corner of the screen: a small grey figure whose hurt parts stand out the worse they are, with a line of
 * text for each, and above it what the walkie-talkie is doing. Nothing is drawn for a climber who is whole and silent.
 */
final class StatusHud {
   /** x, y, width, height of each body part within the figure, in the order of Injuries. */
   private static final int[][] SHAPE = new int[][]{{7, 0, 6, 6}, {6, 7, 8, 11}, {2, 7, 3, 12}, {15, 7, 3, 12}, {6, 19, 3, 14}, {11, 19, 3, 14}};
   private static final int[] TONE = new int[]{0x8A8A8A, 0xB0B0B0, 0xD6D6D6, 0xFFFFFF};
   private static final float[] WEIGHT = new float[]{0.3F, 0.6F, 0.8F, 1.0F};
   private static float shown;
   private static float radio;

   private StatusHud() {
   }

   private static int color(int rgb, float alpha) {
      return Mth.clamp((int)(alpha * 255.0F), 0, 255) << 24 | rgb;
   }

   static void draw(GuiGraphics g, Minecraft mc, LocalPlayer player) {
      int bottom = injuries(g, mc, player);
      walkie(g, mc, player, bottom);
   }

   /** @return the y above which the corner is still free */
   private static int injuries(GuiGraphics g, Minecraft mc, LocalPlayer player) {
      boolean any = ClientState.bleed > 0;

      for (int i = 0; i < Injuries.PARTS; i++) {
         any |= ClientState.grade[i] > 0;
      }

      shown += ((any && !player.isCreative() && !player.isSpectator() ? 1.0F : 0.0F) - shown) * 0.08F;
      if (shown < 0.03F) {
         return g.guiHeight() - 4;
      } else {
         Font font = mc.font;
         float pulse = 0.82F + 0.18F * Mth.sin((float)player.tickCount * 0.25F);
         int x0 = g.guiWidth() - 26;
         int y0 = g.guiHeight() - 40;
         g.fill(x0 - 3, y0 - 3, x0 + 23, y0 + 36, color(0x101010, 0.22F * shown));

         for (int i = 0; i < Injuries.PARTS; i++) {
            int[] s = SHAPE[i];
            int grade = ClientState.grade[i];
            float a = WEIGHT[grade] * (grade == Injuries.BREAK ? pulse : 1.0F) * shown;
            int x = x0 + s[0];
            int y = y0 + s[1];
            g.fill(x, y, x + s[2], y + s[3], color(TONE[grade], a));
            if (grade == Injuries.BREAK) {
               // the break itself: a dark line across the part
               g.fill(x, y + s[3] / 2, x + s[2], y + s[3] / 2 + 1, color(0x181818, 0.9F * shown));
            }

            if (grade > 0 && (ClientState.treated & 1 << i) != 0) {
               // strapping
               g.fill(x, y + 2, x + s[2], y + 3, color(0x4A4A4A, 0.9F * shown));
               g.fill(x, y + s[3] - 3, x + s[2], y + s[3] - 2, color(0x4A4A4A, 0.9F * shown));
            }
         }

         // above the figure, clear of the hotbar and the hearts
         int line = y0 - 12;
         if (ClientState.bleed > 0) {
            float drip = 0.6F + 0.4F * Mth.sin((float)player.tickCount * 0.4F);
            g.fill(x0, y0, x0 + 2, y0 + 1, color(0xE8E8E8, drip * shown));
            g.fill(x0 - 1, y0 + 1, x0 + 3, y0 + 4, color(0xE8E8E8, drip * shown));
         }

         g.pose().pushPose();
         g.pose().scale(0.75F, 0.75F, 1.0F);
         if (ClientState.bleed > 0) {
            line = text(g, font, Component.translatable("hud.megamountain.bleeding"), g.guiWidth() - 4, line, color(0xE0E0E0, shown));
         }

         for (int grade = Injuries.BREAK; grade >= Injuries.BRUISE; grade--) {
            for (int i = 0; i < Injuries.PARTS; i++) {
               if (ClientState.grade[i] == grade) {
                  int left = ClientState.part[i];
                  Component name = Injuries.name(i, grade);
                  Component text = Component.translatable(
                     (ClientState.treated & 1 << i) != 0 ? "hud.megamountain.injury_treated" : "hud.megamountain.injury",
                     name,
                     String.format("%d:%02d", left / 60, left % 60)
                  );
                  line = text(g, font, text, g.guiWidth() - 4, line, color(grade == Injuries.BREAK ? 0xD8D8D8 : (grade == Injuries.SPRAIN ? 0xB4B4B4 : 0x969696), shown));
               }
            }
         }

         g.pose().popPose();
         return line + 7;
      }
   }

   /** Draws one right-aligned line at three-quarter size (the pose is already scaled) and returns the y of the next one up. */
   private static int text(GuiGraphics g, Font font, Component text, int right, int y, int color) {
      if ((color >>> 24) > 8) {
         g.drawString(font, text, (int)((float)right / 0.75F) - font.width(text), (int)((float)y / 0.75F), color, true);
      }

      return y - 9;
   }

   private static void walkie(GuiGraphics g, Minecraft mc, LocalPlayer player, int bottom) {
      ItemStack held = player.getMainHandItem().is(ModItems.WALKIE_TALKIE.get())
         ? player.getMainHandItem()
         : (player.getOffhandItem().is(ModItems.WALKIE_TALKIE.get()) ? player.getOffhandItem() : ItemStack.EMPTY);
      int state = ClientState.radioState;
      boolean show = state != Radio.IDLE || !held.isEmpty();
      radio += ((show ? 1.0F : 0.0F) - radio) * 0.15F;
      if (radio >= 0.03F && (show || state != Radio.IDLE)) {
         Font font = mc.font;
         int channel = state != Radio.IDLE || held.isEmpty() ? ClientState.radioChannel : Radio.channel(held);
         Component text = switch (state) {
            case Radio.TX -> Component.translatable("hud.megamountain.radio_tx", channel);
            case Radio.RX -> Component.translatable("hud.megamountain.radio_rx", channel, ClientState.radioFrom);
            case Radio.BUSY -> Component.translatable("hud.megamountain.radio_busy", channel);
            case Radio.NO_VOICE -> Component.translatable("hud.megamountain.radio_no_voice", channel);
            default -> Component.translatable(
               "hud.megamountain.radio_idle", channel, held.isEmpty() ? 0 : 100 - held.getDamageValue() * 100 / (Radio.CHARGE - 1)
            );
         };
         int right = g.guiWidth() - 5;
         int y = bottom - 10;
         boolean live = state == Radio.TX || state == Radio.RX;
         float a = radio * (state == Radio.TX ? 0.75F + 0.25F * Mth.sin((float)player.tickCount * 0.5F) : 1.0F);
         if (state == Radio.RX) {
            // signal: four bars, as many lit as get through
            int bars = Mth.clamp(Mth.ceil((float)ClientState.radioSignal / 25.0F), 1, 4);

            for (int i = 0; i < 4; i++) {
               int h = 2 + i * 2;
               g.fill(right - 15 + i * 4, y + 8 - h, right - 12 + i * 4, y + 8, color(i < bars ? 0xE0E0E0 : 0x606060, (i < bars ? 0.95F : 0.5F) * radio));
            }

            right -= 20;
         }

         g.drawString(font, text, right - font.width(text), y, color(live ? 0xE0E0E0 : 0xA0A0A0, a), true);
      }
   }
}
