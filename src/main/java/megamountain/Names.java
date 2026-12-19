package megamountain;

import megamountain.shape.Mountain;
import net.minecraft.network.chat.Component;

public final class Names {
   private Names() {
   }

   public static Component camp(Mountain.Camp k) {
      return Component.translatable(k.key(), k.args());
   }

   public static Component section(Mountain.Section s) {
      return Component.translatable(s.name());
   }

   public static Component character(Mountain m) {
      return Component.translatable(m.character());
   }

   public static Component palette(Mountain m) {
      return Component.translatable(m.paletteName());
   }
}
