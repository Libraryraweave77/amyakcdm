package megamountain.client;

import java.util.ArrayList;
import java.util.List;
import megamountain.Logbook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

public final class LogScreen extends Screen {
   private static final int LINE = 10;
   private final List<Component> text;
   private final List<FormattedCharSequence> wrapped = new ArrayList<>();
   private int scroll;

   private LogScreen(List<Component> text) {
      super(text.get(0));
      this.text = text;
   }

   public static void open(Logbook.Page page) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level != null) {
         mc.setScreen(new LogScreen(Logbook.lines(page.data(), mc.level.registryAccess())));
      }
   }

   private int pageWidth() {
      return Math.min(380, this.width - 40);
   }

   private int rows() {
      return Math.max(1, (this.height - 64) / 10);
   }

   private int last() {
      return Math.max(0, this.wrapped.size() - this.rows());
   }

   @Override
   protected void init() {
      this.wrapped.clear();

      for (Component line : this.text.subList(1, this.text.size())) {
         if (line.getString().isEmpty()) {
            this.wrapped.add(FormattedCharSequence.EMPTY);
         } else {
            this.wrapped.addAll(this.font.split(line, this.pageWidth()));
         }
      }

      this.scroll = Mth.clamp(this.scroll, 0, this.last());
   }

   @Override
   public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      super.render(g, mouseX, mouseY, partialTick);
      int w = this.pageWidth();
      int x = (this.width - w) / 2;
      int top = 34;
      int rows = this.rows();
      g.fill(x - 8, top - 6, x + w + 8, top + rows * 10 + 6, -1072688104);
      g.drawCenteredString(this.font, this.title, this.width / 2, 14, -1);

      for (int i = 0; i < rows && this.scroll + i < this.wrapped.size(); i++) {
         g.drawString(this.font, this.wrapped.get(this.scroll + i), x, top + i * 10, -1, true);
      }

      int last = this.last();
      if (last > 0) {
         int track = rows * 10;
         int bar = Math.max(12, track * rows / this.wrapped.size());
         int y = top + (track - bar) * this.scroll / last;
         g.fill(x + w + 4, y, x + w + 6, y + bar, -602014);
      }
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
      this.scroll = Mth.clamp(this.scroll - (int)Math.signum(scrollY) * 3, 0, this.last());
      return true;
   }

   @Override
   public boolean keyPressed(int key, int scan, int modifiers) {
      int rows = this.rows();

      int to = switch (key) {
         case 264 -> this.scroll + 1;
         case 265 -> this.scroll - 1;
         case 266 -> this.scroll - rows;
         case 267 -> this.scroll + rows;
         case 268 -> 0;
         case 269 -> this.last();
         default -> -1;
      };
      if (to == -1 && key != 265 && key != 266) {
         return super.keyPressed(key, scan, modifiers);
      } else {
         this.scroll = Mth.clamp(to, 0, this.last());
         return true;
      }
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
