package megamountain.client;

import java.util.ArrayList;
import java.util.List;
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
 * The quiet corner of the screen, in greys only. A card with a small figure whose hurt parts stand out the worse they
 * are, and beside it one row per injury: how bad, what, how long, and a bar that runs down as it heals. Above it a
 * second card for the walkie-talkie. Nothing is drawn for a climber who is whole and whose set is put away and silent.
 */
final class StatusHud {
   /** x, y, width, height of each body part within the figure, in the order of Injuries; then neck and feet. */
   private static final int[][] SHAPE = new int[][]{
      {7, 0, 6, 6}, {5, 7, 10, 12}, {1, 7, 3, 13}, {16, 7, 3, 13}, {5, 20, 4, 15}, {11, 20, 4, 15}
   };
   private static final int[][] FEET = new int[][]{{4, 35, 5, 2}, {11, 35, 5, 2}};
   private static final int FIGURE_W = 20;
   private static final int FIGURE_H = 37;
   private static final int[] TONE = new int[]{0x6C6C6C, 0xA8A8A8, 0xD2D2D2, 0xFFFFFF};
   private static final float[] WEIGHT = new float[]{0.5F, 0.8F, 0.92F, 1.0F};
   private static final int CARD = 0x0C0C10;
   private static final float SMALL = 0.75F;
   private static final int ROW = 11;
   private static float shown;
   private static float radio;
   /** What the cards last showed, so that they fade out with their content instead of emptying first. */
   private static final int[] lastGrade = new int[Injuries.PARTS];
   private static Component lastRadio = Component.empty();

   private StatusHud() {
   }

   private record Row(Component name, String time, float left, int grade, boolean dressed) {
   }

   private static int color(int rgb, float alpha) {
      return Mth.clamp((int)(alpha * 255.0F), 0, 255) << 24 | rgb;
   }

   private static void card(GuiGraphics g, int x0, int y0, int x1, int y1, float alpha) {
      g.fill(x0, y0, x1, y1, color(CARD, 0.46F * alpha));
      g.fill(x0, y0, x1, y0 + 1, color(0xFFFFFF, 0.16F * alpha));
      g.fill(x0, y1 - 1, x1, y1, color(0x000000, 0.3F * alpha));
   }

   /** Text at three-quarter size with its left edge at x. */
   private static void small(GuiGraphics g, Font font, Component text, int x, int y, int color) {
      if (color >>> 24 > 8) {
         g.pose().pushPose();
         g.pose().translate((float)x, (float)y, 0.0F);
         g.pose().scale(SMALL, SMALL, 1.0F);
         g.drawString(font, text, 0, 0, color, true);
         g.pose().popPose();
      }
   }

   private static int width(Font font, Component text) {
      return Mth.ceil((float)font.width(text) * SMALL);
   }

   static void draw(GuiGraphics g, Minecraft mc, LocalPlayer player) {
      int top = injuries(g, mc, player);
      walkie(g, mc, player, top);
   }

   /** @return the y above which the corner is still free */
   private static int injuries(GuiGraphics g, Minecraft mc, LocalPlayer player) {
      boolean any = ClientState.bleed > 0;

      for (int i = 0; i < Injuries.PARTS; i++) {
         any |= ClientState.grade[i] > 0;
      }

      any &= !player.isCreative() && !player.isSpectator();
      shown += ((any ? 1.0F : 0.0F) - shown) * 0.1F;
      if (any) {
         System.arraycopy(ClientState.grade, 0, lastGrade, 0, Injuries.PARTS);
      }

      int bottom = g.guiHeight() - 4;
      if (shown < 0.03F) {
         return bottom;
      } else {
         Font font = mc.font;
         float a = shown;
         List<Row> rows = new ArrayList<>();

         for (int grade = Injuries.BREAK; grade >= Injuries.BRUISE; grade--) {
            for (int i = 0; i < Injuries.PARTS; i++) {
               if (ClientState.grade[i] == grade) {
                  int left = ClientState.part[i];
                  rows.add(
                     new Row(
                        Injuries.name(i, grade),
                        String.format("%d:%02d", left / 60, left % 60),
                        Mth.clamp((float)left / Injuries.span(i, grade), 0.0F, 1.0F),
                        grade,
                        (ClientState.treated & 1 << i) != 0
                     )
                  );
               }
            }
         }

         if (ClientState.bleed > 0) {
            rows.add(
               new Row(
                  Component.translatable("hud.megamountain.bleeding"),
                  String.format("0:%02d", Math.min(59, ClientState.bleed)),
                  Mth.clamp((float)ClientState.bleed / 60.0F, 0.0F, 1.0F),
                  0,
                  false
               )
            );
         }

         int names = 0;
         int times = 0;

         for (Row r : rows) {
            names = Math.max(names, width(font, r.name) + (r.dressed ? 7 : 0));
            times = Math.max(times, width(font, Component.literal(r.time)));
         }

         // pips, name, time; then the figure
         int list = rows.isEmpty() ? 0 : 12 + names + 6 + times + 6;
         int height = Math.max(FIGURE_H + 8, rows.size() * ROW + 7);
         int right = g.guiWidth() - 4;
         int left = right - list - FIGURE_W - 10;
         if (left < g.guiWidth() / 2 + 95) {
            // too wide to sit beside the hotbar: stand on it instead
            bottom = g.guiHeight() - 26;
         }

         int top = bottom - height;
         card(g, left, top, right, bottom, a);
         figure(g, player, right - FIGURE_W - 5, bottom - FIGURE_H - 4, a);
         if (!rows.isEmpty()) {
            g.fill(right - FIGURE_W - 10, top + 4, right - FIGURE_W - 9, bottom - 4, color(0xFFFFFF, 0.1F * a));
         }

         int x = left + 5;
         int y = bottom - 5 - rows.size() * ROW + 1;
         int end = right - FIGURE_W - 15;

         for (Row r : rows) {
            float pulse = r.grade == Injuries.BREAK || r.grade == 0 ? 0.8F + 0.2F * Mth.sin((float)player.tickCount * 0.25F) : 1.0F;
            if (r.grade == 0) {
               // a drop
               g.fill(x + 3, y, x + 4, y + 2, color(0xE8E8E8, pulse * a));
               g.fill(x + 2, y + 2, x + 5, y + 5, color(0xE8E8E8, pulse * a));
               g.fill(x + 3, y + 5, x + 4, y + 6, color(0xE8E8E8, pulse * a));
            } else {
               // how bad: one to three pips
               for (int i = 0; i < 3; i++) {
                  boolean lit = i < r.grade;
                  g.fill(x + i * 3, y + 2, x + i * 3 + 2, y + 5, color(lit ? TONE[r.grade] : 0x505050, (lit ? pulse : 0.6F) * a));
               }
            }

            int ink = r.grade == Injuries.BREAK || r.grade == 0 ? 0xF0F0F0 : (r.grade == Injuries.SPRAIN ? 0xC4C4C4 : 0x9C9C9C);
            small(g, font, r.name, x + 12, y, color(ink, a));
            if (r.dressed) {
               // dressed: a small cross after the name
               int cx = x + 12 + width(font, r.name) + 2;
               g.fill(cx + 1, y + 1, cx + 2, y + 6, color(0xB8B8B8, a));
               g.fill(cx - 1, y + 3, cx + 4, y + 4, color(0xB8B8B8, a));
            }

            Component time = Component.literal(r.time);
            small(g, font, time, end - width(font, time), y, color(0x9A9A9A, a));
            // what is left of it
            g.fill(x + 12, y + 8, end, y + 9, color(0x000000, 0.45F * a));
            g.fill(x + 12, y + 8, x + 12 + Math.round((float)(end - x - 12) * r.left), y + 9, color(ink, 0.7F * a));
            y += ROW;
         }

         return top - 3;
      }
   }

   private static void figure(GuiGraphics g, LocalPlayer player, int x0, int y0, float a) {
      float pulse = 0.8F + 0.2F * Mth.sin((float)player.tickCount * 0.25F);

      // a dark edge first, so the figure reads against snow
      for (int[] s : SHAPE) {
         g.fill(x0 + s[0] - 1, y0 + s[1] - 1, x0 + s[0] + s[2] + 1, y0 + s[1] + s[3] + 1, color(0x000000, 0.5F * a));
      }

      for (int[] s : FEET) {
         g.fill(x0 + s[0] - 1, y0 + s[1], x0 + s[0] + s[2] + 1, y0 + s[1] + s[3] + 1, color(0x000000, 0.5F * a));
      }

      g.fill(x0 + 9, y0 + 6, x0 + 11, y0 + 7, color(TONE[0], WEIGHT[0] * a));

      for (int i = 0; i < Injuries.PARTS; i++) {
         int[] s = SHAPE[i];
         int grade = shown < 1.0F && ClientState.grade[i] == 0 ? lastGrade[i] : ClientState.grade[i];
         float w = WEIGHT[grade] * (grade == Injuries.BREAK ? pulse : 1.0F) * a;
         int x = x0 + s[0];
         int y = y0 + s[1];
         g.fill(x, y, x + s[2], y + s[3], color(TONE[grade], w));
         // light from above
         g.fill(x, y, x + s[2], y + 1, color(0xFFFFFF, 0.18F * a));
         if (i >= Injuries.LEG_L) {
            int[] f = FEET[i - Injuries.LEG_L];
            g.fill(x0 + f[0], y0 + f[1], x0 + f[0] + f[2], y0 + f[1] + f[3], color(TONE[grade], w));
         }

         if (grade == Injuries.BREAK) {
            // the break itself: a dark jag across the part
            int m = y + s[3] / 2;
            g.fill(x, m, x + s[2] / 2, m + 1, color(0x101010, 0.95F * a));
            g.fill(x + s[2] / 2, m - 1, x + s[2], m, color(0x101010, 0.95F * a));
         } else if (grade == Injuries.SPRAIN) {
            g.fill(x + s[2] / 2, y + s[3] / 2, x + s[2] / 2 + 1, y + s[3] / 2 + 1, color(0x101010, 0.8F * a));
         }

         if (grade > 0 && (ClientState.treated & 1 << i) != 0) {
            // strapping
            g.fill(x, y + 2, x + s[2], y + 3, color(0x3C3C3C, 0.9F * a));
            g.fill(x, y + s[3] - 3, x + s[2], y + s[3] - 2, color(0x3C3C3C, 0.9F * a));
         }
      }
   }

   private static ItemStack set(LocalPlayer player) {
      if (player.getMainHandItem().is(ModItems.WALKIE_TALKIE.get())) {
         return player.getMainHandItem();
      } else {
         return player.getOffhandItem().is(ModItems.WALKIE_TALKIE.get()) ? player.getOffhandItem() : ItemStack.EMPTY;
      }
   }

   private static void walkie(GuiGraphics g, Minecraft mc, LocalPlayer player, int bottom) {
      ItemStack held = set(player);
      int state = ClientState.radioState;
      boolean show = state != Radio.IDLE || !held.isEmpty();
      radio += ((show ? 1.0F : 0.0F) - radio) * 0.18F;
      if (radio >= 0.03F) {
         Font font = mc.font;
         float a = radio;
         if (show) {
            int channel = state != Radio.IDLE || held.isEmpty() ? ClientState.radioChannel : Radio.channel(held);
            lastRadio = switch (state) {
               case Radio.TX -> Component.translatable("hud.megamountain.radio_tx", channel);
               case Radio.RX -> Component.translatable("hud.megamountain.radio_rx", channel, ClientState.radioFrom);
               case Radio.BUSY -> Component.translatable("hud.megamountain.radio_busy", channel);
               case Radio.NO_VOICE -> Component.translatable("hud.megamountain.radio_no_voice", channel);
               default -> Component.translatable("hud.megamountain.radio_idle", channel);
            };
         }

         boolean rx = state == Radio.RX;
         boolean tx = state == Radio.TX;
         boolean battery = !held.isEmpty();
         int text = width(font, lastRadio);
         int right = g.guiWidth() - 4;
         int w = 5 + 9 + text + (rx ? 20 : 0) + (battery ? 17 : 0) + 5;
         int left = right - w;
         int top = bottom - 13;
         card(g, left, top, right, bottom, a);
         int x = left + 5;
         int mid = top + 6;
         // the set's lamp: lit while a voice is on the channel, beating while it is your own
         float lamp = tx ? 0.6F + 0.4F * Mth.sin((float)player.tickCount * 0.5F) : (rx ? 1.0F : 0.35F);
         g.fill(x, mid - 2, x + 4, mid + 2, color(0x000000, 0.5F * a));
         g.fill(x + 1, mid - 1, x + 3, mid + 1, color(tx || rx ? 0xFFFFFF : 0x909090, lamp * a));
         x += 9;
         small(g, font, lastRadio, x, top + 4, color(tx || rx ? 0xECECEC : 0xA6A6A6, a));
         x += text + 4;
         if (rx) {
            // signal: four bars, as many lit as get through
            int bars = Mth.clamp(Mth.ceil((float)ClientState.radioSignal / 25.0F), 1, 4);

            for (int i = 0; i < 4; i++) {
               int h = 2 + i * 2;
               g.fill(x + i * 4, top + 10 - h, x + i * 4 + 3, top + 10, color(i < bars ? 0xE4E4E4 : 0x5A5A5A, (i < bars ? 0.95F : 0.6F) * a));
            }

            x += 20;
         }

         if (battery) {
            float charge = 1.0F - (float)held.getDamageValue() / (float)(Radio.CHARGE - 1);
            boolean low = charge < 0.15F;
            float blink = low && player.tickCount / 6 % 2 == 0 ? 0.35F : 1.0F;
            int y = top + 4;
            g.fill(x, y, x + 11, y + 6, color(0xB0B0B0, 0.9F * a));
            g.fill(x + 1, y + 1, x + 10, y + 5, color(0x101010, 0.9F * a));
            g.fill(x + 11, y + 2, x + 12, y + 4, color(0xB0B0B0, 0.9F * a));
            int fill = Math.round(7.0F * Mth.clamp(charge, 0.0F, 1.0F));
            if (fill > 0 || low) {
               g.fill(x + 2, y + 2, x + 2 + Math.max(1, fill), y + 4, color(low ? 0xFFFFFF : 0xCCCCCC, blink * a));
            }
         }
      }
   }
}
