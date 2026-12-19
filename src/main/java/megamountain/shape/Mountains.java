package megamountain.shape;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class Mountains {
   public static final int CELL = 4096;
   private static final ConcurrentHashMap<Mountains.Key, Optional<Mountain>> CACHE = new ConcurrentHashMap<>();

   private Mountains() {
   }

   public static Mountain inCell(long seed, int cellX, int cellZ, int maxBuild, Mountains.Params p) {
      return CACHE.computeIfAbsent(
            new Mountains.Key(seed, cellX, cellZ, maxBuild, p), k -> Optional.ofNullable(Mountain.create(seed, cellX, cellZ, maxBuild, p))
         )
         .orElse(null);
   }

   public static Mountain at(long seed, int x, int z, int maxBuild, Mountains.Params p) {
      Mountain m = inCell(seed, Math.floorDiv(x, 4096), Math.floorDiv(z, 4096), maxBuild, p);
      if (m == null) {
         return null;
      } else {
         double dx = (double)(x - m.cx);
         double dz = (double)(z - m.cz);
         double r = m.R + 24.0;
         return dx * dx + dz * dz > r * r ? null : m;
      }
   }

   public static Mountain nearest(long seed, int x, int z, int maxBuild, Mountains.Params p, int cellRadius) {
      int cx = Math.floorDiv(x, 4096);
      int cz = Math.floorDiv(z, 4096);
      Mountain best = null;
      double bestD = Double.MAX_VALUE;

      for (int i = -cellRadius; i <= cellRadius; i++) {
         for (int j = -cellRadius; j <= cellRadius; j++) {
            Mountain m = inCell(seed, cx + i, cz + j, maxBuild, p);
            if (m != null) {
               double d = Math.hypot((double)(m.cx - x), (double)(m.cz - z));
               if (d < bestD) {
                  bestD = d;
                  best = m;
               }
            }
         }
      }

      return best;
   }

   public static Mountain nearestOf(long seed, int x, int z, int maxBuild, Mountains.Params p, int cellRadius, int kind) {
      int cx = Math.floorDiv(x, 4096);
      int cz = Math.floorDiv(z, 4096);
      Mountain best = null;
      double bestD = Double.MAX_VALUE;

      for (int i = -cellRadius; i <= cellRadius; i++) {
         for (int j = -cellRadius; j <= cellRadius; j++) {
            if (Mountain.kindIn(seed, cx + i, cz + j, maxBuild, p) == kind) {
               Mountain m = inCell(seed, cx + i, cz + j, maxBuild, p);
               double d = m == null ? Double.MAX_VALUE : Math.hypot((double)(m.cx - x), (double)(m.cz - z));
               if (d < bestD) {
                  bestD = d;
                  best = m;
               }
            }
         }
      }

      return best;
   }

   private static record Key(long seed, int cellX, int cellZ, int maxBuild, Mountains.Params params) {
   }

   public static record Params(double chance, int minPeakY, int maxPeakY, boolean guaranteeNearOrigin) {
   }
}
