package megamountain.shape;

public final class Holds {
   private static final long SEED = 7882820390927431022L;

   private Holds() {
   }

   public static double rock(int along, int y, int depth) {
      double s = (double)along + 0.61 * (double)depth;
      double patch = Noise.perlin(7882820390927431022L, s / 6.0, (double)y / 8.0);
      double chance = Math.max(0.03, Math.min(0.7, 0.2 + 0.95 * patch));
      double crack = Math.abs(Noise.perlin(7882820390927431023L, s / 5.5, (double)y / 38.0));
      if (crack < 0.16 && Noise.perlin(7882820390927431024L, s / 9.0, (double)y / 13.0) > -0.2) {
         chance = Math.max(chance, 0.88);
      }

      double shelf = Math.abs(Noise.perlin(7882820390927431025L, s / 34.0, (double)y / 4.5));
      if (shelf < 0.1 && Noise.perlin(7882820390927431026L, s / 11.0, (double)y / 9.0) > 0.0) {
         chance = Math.max(chance, 0.8);
      }

      return chance;
   }
}
