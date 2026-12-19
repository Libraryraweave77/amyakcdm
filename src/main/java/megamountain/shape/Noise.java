package megamountain.shape;

public final class Noise {
   private Noise() {
   }

   public static long mix(long h) {
      h ^= h >>> 33;
      h *= -49064778989728563L;
      h ^= h >>> 33;
      h *= -4265267296055464877L;
      return h ^ h >>> 33;
   }

   public static long hash(long seed, int x, int z) {
      return mix(seed ^ mix((long)x * -7046029254386353131L + (long)z * -4417276706812531889L + 7146057691288625177L));
   }

   public static double unit(long h) {
      return (double)(h >>> 11) * 1.110223E-16F;
   }

   private static double grad(long seed, int ix, int iz, double fx, double fz) {
      switch ((int)(hash(seed, ix, iz) & 7L)) {
         case 0:
            return fx;
         case 1:
            return -fx;
         case 2:
            return fz;
         case 3:
            return -fz;
         case 4:
            return 0.7071 * (fx + fz);
         case 5:
            return 0.7071 * (fx - fz);
         case 6:
            return 0.7071 * (-fx + fz);
         default:
            return 0.7071 * (-fx - fz);
      }
   }

   public static double perlin(long seed, double x, double z) {
      int x0 = (int)Math.floor(x);
      int z0 = (int)Math.floor(z);
      double fx = x - (double)x0;
      double fz = z - (double)z0;
      double u = fx * fx * fx * (fx * (fx * 6.0 - 15.0) + 10.0);
      double v = fz * fz * fz * (fz * (fz * 6.0 - 15.0) + 10.0);
      double a = grad(seed, x0, z0, fx, fz);
      double b = grad(seed, x0 + 1, z0, fx - 1.0, fz);
      double c = grad(seed, x0, z0 + 1, fx, fz - 1.0);
      double d = grad(seed, x0 + 1, z0 + 1, fx - 1.0, fz - 1.0);
      double top = a + (b - a) * u;
      double bot = c + (d - c) * u;
      return (top + (bot - top) * v) * 1.5;
   }

   public static double fbm(long seed, double x, double z, int octaves) {
      double sum = 0.0;
      double amp = 1.0;
      double norm = 0.0;

      for (int i = 0; i < octaves; i++) {
         sum += perlin(seed + (long)i * 7919L, x, z) * amp;
         norm += amp;
         amp *= 0.5;
         x *= 2.03;
         z *= 2.03;
      }

      return sum / norm;
   }
}
