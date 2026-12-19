package megamountain.shape;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

public final class Mountain {
   public static final int BASE = 48;
   public static final int T_BASE = 0;
   public static final int T_CAMP = 1;
   public static final int T_SMALL = 2;
   public static final int T_CACHE = 3;
   public static final int T_SUMMIT = 4;
   public static final int T_BIVY = 5;
   public static final int T_JUNCTION = 6;
   public static final int S_NONE = 0;
   public static final int S_ICEFALL = 1;
   public static final int S_BAND = 2;
   public static final int S_KNIFE = 3;
   public static final int S_COULOIR = 4;
   public static final int S_STEP = 5;
   public static final int S_WALL = 6;
   public static final int A_PYRAMID = 0;
   public static final int A_TOWER = 1;
   public static final int A_DOME = 2;
   public static final int A_TWIN = 3;
   public static final int A_WALL = 4;
   public static final int A_SAWTOOTH = 5;
   public static final int A_VOLCANO = 6;
   public static final int A_MESA = 7;
   public static final int A_SPIRE = 8;
   public static final int A_ICECAP = 9;
   public static final int P_GRANITE = 0;
   public static final int P_BASALT = 1;
   public static final int P_LIMESTONE = 2;
   public static final int P_BANDED = 3;
   public static final int P_SCORIA = 4;
   private static final String[] ARCH_NAMES = new String[]{
      "archetype.megamountain.pyramid",
      "archetype.megamountain.tower",
      "archetype.megamountain.dome",
      "archetype.megamountain.ridge",
      "archetype.megamountain.wall",
      "archetype.megamountain.sawtooth",
      "archetype.megamountain.volcano",
      "archetype.megamountain.mesa",
      "archetype.megamountain.spire",
      "archetype.megamountain.icecap"
   };
   private static final String[] PAL_NAMES = new String[]{
      "palette.megamountain.granite",
      "palette.megamountain.basalt",
      "palette.megamountain.limestone",
      "palette.megamountain.sandstone",
      "palette.megamountain.scoria"
   };
   private static final double[] CD = new double[]{0.0, 6.0, 40.0, 44.0, 110.0, 120.0, 135.0, 300.0, 316.0, 500.0, 560.0, 640.0};
   private static final double[] CDROP = new double[]{0.0, 0.0, 20.0, 36.0, 76.0, 70.0, 80.0, 230.0, 230.0, 420.0, 424.0, 390.0};
   private static final double[] VU = new double[]{0.44, 0.6, 0.68, 0.8, 1.0};
   private static final double[] VV = new double[]{0.2487, 0.19, 0.075, 0.03, 0.0};
   private static final double[][] NATURE = new double[][]{
      {1.5, 1.2, 1.3, 1.1, 0.2, 1.0, 0.0, 1.0},
      {0.8, 1.6, 0.8, 1.2, 0.14, 0.8, 0.0, 1.5},
      {1.7, 0.5, 1.4, 1.2, 0.2, 1.8, 1.0, 0.6},
      {1.4, 1.2, 1.0, 1.0, 0.22, 1.0, 0.0, 1.0},
      {1.15, 1.8, 1.2, 1.0, 0.24, 1.0, 0.0, 1.4},
      {1.05, 2.0, 0.8, 1.1, 0.3, 0.8, 0.0, 1.5},
      {0.6, 1.2, 0.3, 0.8, 0.34, 0.0, 0.0, 0.5},
      {0.3, 1.6, 0.5, 0.9, 0.24, 0.0, 0.0, 2.9},
      {0.8, 1.5, 2.0, 1.7, 0.12, 1.3, 1.0, 3.0},
      {0.4, 0.1, 0.7, 1.7, 0.15, 2.4, 1.0, 0.8}
   };
   private static final double[] GRADES = new double[]{3.6, 4.4, 5.1, 6.1};
   public final long seed;
   public final int cx;
   public final int cz;
   public final int peakY;
   public final double H;
   public final double R;
   public final double sc;
   public final double leeSign;
   public int deathZoneY;
   public final Mountain.Peril peril;
   public final int archetype;
   public final int palette;
   public final int snowOffset;
   private final int nr;
   private final double[] rdx;
   private final double[] rdz;
   private final double[] rexp;
   private final double[] rlen;
   private final double[] camp;
   private final double[] clen;
   private final double[] cph;
   private final double angA;
   private final double angV;
   private final double vdx;
   private final double vdz;
   private final double facePow;
   private final double ridgeW;
   private final double noiseAmp;
   private final double terrace;
   private final double gLo;
   private final double gHi;
   private final double gK;
   private final double sLo;
   private final double sHi;
   private final int twin;
   private final double twinS;
   private final double twinA;
   private final double twinW;
   private final double dipX;
   private final double dipZ;
   private final double wallAmp;
   private final double wallBand;
   private final double wallRise;
   private final double asym;
   private final double asymA;
   private final double spurAmp;
   private double[] segW;
   private double[] segD;
   private boolean[] segL;
   private double segR;
   private double segH;
   private double lobeAmp;
   private double footR;
   private double footH;
   private double platR;
   private double platH;
   private double capR;
   private double rimR;
   private double craterD;
   private double lakeR;
   private double coneP;
   private double rimDip;
   private double sumA;
   private double turn;
   private double cirR;
   private double cirL;
   private double cirD;
   private double bergAt;
   private double[] capRamp;
   private double[] capOut;
   private double[] outA;
   private double[] outW;
   private double[][] nunatak;
   public int craterY;
   public int sx;
   public int sz;
   public int n;
   public double[] px;
   public double[] pz;
   public int[] ty;
   public int ridgeStart;
   public final List<Mountain.Camp> camps = new ArrayList<>();
   public final List<Mountain.Section> sections = new ArrayList<>();
   public final List<Mountain.Cairn> cairns = new ArrayList<>();
   public final List<Mountain.Tarn> tarns = new ArrayList<>();
   public final List<Mountain.Camp> faceCamps = new ArrayList<>();
   public int fn;
   public double[] fpx;
   public double[] fpz;
   public int[] fty;
   private double[] ffw;
   private byte[] secAt;
   private float[] secP;
   private final HashMap<Long, int[]> index = new HashMap<>();
   private final HashMap<Long, int[]> fidx = new HashMap<>();
   private int faceStart;
   private int faceEnd;
   private List<Mountain.Cave> caves;

   static Mountain create(long worldSeed, int cellX, int cellZ, int maxBuild, Mountains.Params p) {
      long h = Noise.hash(worldSeed ^ 5570765058989967694L, cellX, cellZ);
      boolean forced = p.guaranteeNearOrigin() && cellX == 0 && cellZ == 0;
      if (!forced && Noise.unit(h) >= p.chance()) {
         return null;
      } else {
         int lo = Math.min(p.minPeakY(), p.maxPeakY());
         int hi = Math.max(p.minPeakY(), p.maxPeakY());
         int peak = lo + (int)(Noise.unit(Noise.mix(h + 1L)) * (double)(hi - lo + 1));
         peak = Math.min(peak, maxBuild - 40);
         return peak - 48 < 200 ? null : new Mountain(Noise.mix(h + 2L), cellX, cellZ, peak);
      }
   }

   static int kind(long seed) {
      double rn = rnd(seed, 30);
      if (rn < 0.33) {
         return rn < 0.115 ? 6 : (rn < 0.225 ? 7 : 8);
      } else if (rn < 0.42) {
         return 9;
      } else {
         double ra = rnd(seed, 0);
         return ra < 0.22 ? 0 : (ra < 0.4 ? 1 : (ra < 0.54 ? 2 : (ra < 0.68 ? 3 : (ra < 0.85 ? 4 : 5))));
      }
   }

   static int kindIn(long worldSeed, int cellX, int cellZ, int maxBuild, Mountains.Params p) {
      long h = Noise.hash(worldSeed ^ 5570765058989967694L, cellX, cellZ);
      boolean forced = p.guaranteeNearOrigin() && cellX == 0 && cellZ == 0;
      if (!forced && Noise.unit(h) >= p.chance()) {
         return -1;
      } else {
         int lo = Math.min(p.minPeakY(), p.maxPeakY());
         int hi = Math.max(p.minPeakY(), p.maxPeakY());
         int peak = Math.min(lo + (int)(Noise.unit(Noise.mix(h + 1L)) * (double)(hi - lo + 1)), maxBuild - 40);
         return peak - 48 < 200 ? -1 : kind(Noise.mix(h + 2L));
      }
   }

   private static double rnd(long seed, int salt) {
      return Noise.unit(Noise.mix(seed + 1000L + (long)salt * 7919L));
   }

   private double rnd(int salt) {
      return rnd(this.seed, salt);
   }

   private Mountain(long seed, int cellX, int cellZ, int peak) {
      this.seed = seed;
      int arch = kind(seed);
      double height = (double)(peak - 48);
      this.H = arch == 9 ? 150.0 + 0.24 * height : (arch == 6 && height > 1000.0 ? 1000.0 + 0.6 * (height - 1000.0) : height);
      this.R = Math.min((arch == 9 ? 5.0 : (arch == 6 ? 1.7 : 1.25)) * this.H, 2016.0);
      this.sc = this.H / 1300.0;
      double margin = this.R + 24.0;
      double span = 4096.0 - 2.0 * margin;
      this.cx = (int)((double)((long)cellX * 4096L) + margin + span * Noise.unit(Noise.mix(seed + 3L)));
      this.cz = (int)((double)((long)cellZ * 4096L) + margin + span * Noise.unit(Noise.mix(seed + 4L)));
      this.archetype = arch;
      this.palette = arch == 6 ? 4 : (int)(rnd(seed, 1) * 4.0);
      double u1 = rnd(seed, 2);
      double u2 = rnd(seed, 3);
      double u3 = rnd(seed, 4);
      double u4 = rnd(seed, 5);
      double rexpAdd = 0.0;
      double sp = 1.0;
      int ridges;
      double fp;
      double rw;
      double na;
      double tr;
      double ge;
      double so;
      double wa;
      if (arch == 6) {
         ridges = 1;
         fp = 2.0;
         rw = 1.0;
         na = 0.35;
         tr = 0.25;
         ge = 1.0;
         so = 120.0 + 200.0 * u1;
         wa = 0.0;
      } else if (arch == 7) {
         ridges = 1;
         fp = 2.0;
         rw = 1.0;
         na = 0.8;
         tr = 0.9;
         ge = 1.0;
         so = 150.0 + 250.0 * u1;
         wa = 0.0;
      } else if (arch == 8) {
         ridges = 1;
         fp = 2.0;
         rw = 1.0;
         na = 0.7;
         tr = 0.5;
         ge = 1.0;
         so = -30.0 + 40.0 * u1;
         wa = 0.0;
      } else if (arch == 9) {
         ridges = 1;
         fp = 2.0;
         rw = 1.0;
         na = 0.3;
         tr = 0.6;
         ge = 1.0;
         so = -175.0 + 30.0 * u1;
         wa = 0.0;
      } else if (arch == 4) {
         ridges = 4;
         fp = 1.55 + 0.35 * u2;
         rw = 0.7 + 0.25 * u3;
         na = 0.9;
         tr = 1.4;
         ge = 0.6 + 0.3 * u4;
         so = (u1 - 0.5) * 40.0;
         rexpAdd = 0.3;
         wa = 1.0;
      } else if (arch == 5) {
         ridges = 6;
         fp = 2.5 + 0.5 * u2;
         rw = 0.5 + 0.15 * u3;
         na = 1.4;
         tr = 1.2;
         ge = 0.6 + 0.3 * u4;
         so = 10.0 + 25.0 * u1;
         rexpAdd = 0.25;
         wa = 0.75;
         sp = 1.7;
      } else if (arch == 1) {
         ridges = 4 + (u1 < 0.3 ? 1 : 0);
         fp = 2.9 + 0.5 * u2;
         rw = 0.6 + 0.2 * u3;
         na = 1.3;
         tr = 1.6;
         ge = 0.5 + 0.3 * u4;
         so = 15.0 + 30.0 * u1;
         rexpAdd = 0.5;
         wa = 0.85;
      } else if (arch == 2) {
         ridges = 5 + (u1 < 0.5 ? 1 : 0);
         fp = 1.6 + 0.3 * u2;
         rw = 0.8 + 0.2 * u3;
         na = 0.6;
         tr = 0.35;
         ge = 1.6 + 0.5 * u4;
         so = -45.0 + 20.0 * u2;
         rexpAdd = 0.8;
         wa = 0.3;
      } else if (arch == 3) {
         ridges = 4 + (u1 < 0.4 ? 1 : 0);
         fp = 2.1 + 0.4 * u2;
         rw = 0.8 + 0.3 * u3;
         na = 1.0;
         tr = 1.1;
         ge = 0.9 + 0.3 * u4;
         so = (u1 - 0.5) * 50.0;
         wa = 0.6;
      } else {
         ridges = 4 + (int)(u1 * 2.0);
         fp = 2.2 + 0.4 * u2;
         rw = 0.85 + 0.3 * u3;
         na = 1.0;
         tr = 1.0;
         ge = 0.8 + 0.4 * u4;
         so = (u3 - 0.5) * 40.0;
         wa = 0.55;
      }

      this.wallAmp = Math.min(1.0, wa * (0.7 + 0.6 * rnd(seed, 20)));
      this.wallBand = (48.0 + 70.0 * rnd(seed, 21)) * Math.max(0.6, Math.min(1.2, this.H / 1300.0));
      this.wallRise = 0.55 + 0.25 * rnd(seed, 22);
      this.asym = 0.25 + 0.5 * rnd(seed, 23);
      this.asymA = rnd(seed, 24) * Math.PI * 2.0;
      this.spurAmp = sp * (0.7 + 0.7 * rnd(seed, 25));
      this.nr = ridges;
      this.facePow = fp;
      this.ridgeW = rw;
      this.noiseAmp = na;
      this.terrace = tr;
      this.snowOffset = (int)so;
      this.buildProfile(u2, u3, u4);
      this.gLo = arch == 8 ? 1.25 * this.footR / this.R : Math.min(0.48, Math.max(0.3, 0.4 - 0.1 * (ge - 1.0)));
      this.gHi = arch == 8 ? 0.74 : (arch == 9 ? 0.92 : Math.min(0.78, Math.max(0.6, 0.72 + 0.1 * (ge - 1.0))));
      this.gK = arch == 8 ? 1.0 : (arch >= 6 ? 0.0 : 0.05 * ge * (arch == 2 ? 1.5 : 1.0));
      this.sLo = this.gLo + 0.625 * (this.gHi - this.gLo);
      this.sHi = this.gLo + 0.875 * (this.gHi - this.gLo);
      this.twin = arch == 3 ? 1 : -1;
      this.twinS = this.H * (0.8 + 0.12 * rnd(seed, 6));
      this.twinA = this.R * (0.26 + 0.1 * rnd(seed, 7));
      this.twinW = this.R * (0.11 + 0.05 * rnd(seed, 8));
      double dipA = rnd(seed, 10) * Math.PI * 2.0;
      double dip = 0.1 + 0.16 * rnd(seed, 11);
      this.dipX = Math.cos(dipA) * dip;
      this.dipZ = Math.sin(dipA) * dip;
      this.rdx = new double[this.nr];
      this.rdz = new double[this.nr];
      this.rexp = new double[this.nr];
      this.rlen = new double[this.nr];
      this.camp = new double[this.nr];
      this.clen = new double[this.nr];
      this.cph = new double[this.nr];
      this.angA = Noise.unit(Noise.mix(seed + 6L)) * Math.PI * 2.0;
      double ang1 = 0.0;

      for (int i = 0; i < this.nr; i++) {
         double jit = i == 0 ? 0.0 : (Noise.unit(Noise.mix(seed + 10L + (long)i)) - 0.5) * (i == 1 ? 0.12 : 0.36);
         double a = this.angA + (double)i * Math.PI * 2.0 / (double)this.nr + jit;
         if (i == 1) {
            ang1 = a;
         }

         this.rdx[i] = Math.cos(a);
         this.rdz[i] = Math.sin(a);
         this.rexp[i] = 1.15 + 0.35 * Noise.unit(Noise.mix(seed + 20L + (long)i)) + (i == 0 ? 0.0 : rexpAdd);
         this.rlen[i] = 0.85 + 0.15 * Noise.unit(Noise.mix(seed + 30L + (long)i));
         this.camp[i] = (i == 0 ? 0.08 : 0.12 + 0.12 * Noise.unit(Noise.mix(seed + 50L + (long)i)))
            * (double)((Noise.mix(seed + 60L + (long)i) & 1L) == 0L ? 1 : -1);
         this.clen[i] = this.R * (0.45 + 0.4 * Noise.unit(Noise.mix(seed + 70L + (long)i)));
         this.cph[i] = Noise.unit(Noise.mix(seed + 80L + (long)i)) * Math.PI * 2.0;
      }

      if (this.twin >= 0) {
         this.rexp[this.twin] = 1.1 + 0.2 * rnd(seed, 9);
         this.rlen[this.twin] = 1.0;
      }

      this.angV = (this.angA + ang1) / 2.0;
      this.vdx = Math.cos(this.angV);
      this.vdz = Math.sin(this.angV);
      if (arch == 9) {
         this.buildIcecap();
      }

      this.leeSign = (Noise.mix(seed + 40L) & 1L) == 0L ? 1.0 : -1.0;
      this.peril = this.buildPeril();
      if (arch >= 6) {
         this.buildKindRoute();
      } else {
         this.buildRoute();
      }

      this.sx = (int)Math.round(this.px[this.n - 1]);
      this.sz = (int)Math.round(this.pz[this.n - 1]);
      this.peakY = this.ty[this.n - 1];
      this.buildExtras();
   }

   public String character() {
      return ARCH_NAMES[this.archetype];
   }

   private double spread(int salt) {
      return Math.exp((this.rnd(salt) - 0.5) * 1.1);
   }

   private Mountain.Peril buildPeril() {
      double[] b = NATURE[this.archetype];
      boolean hard = this.archetype == 7 || this.archetype == 8;
      boolean icecap = this.archetype == 9;
      boolean benign = !hard && !icecap && this.rnd(40) < 0.15;
      boolean rotten = !benign && !icecap && this.archetype != 8 && this.rnd(41) < 0.18;
      double ease = benign ? 0.5 : 1.0;
      double avalanche = b[0] * this.spread(42) * ease;
      double rockfall = b[1] * this.spread(43) * ease * (rotten ? 1.5 : 1.0);
      double icefall = b[2] * this.spread(44) * ease;
      double storm = Math.max(0.5, Math.min(2.0, b[3] * (0.7 + 0.6 * this.rnd(45)) * (benign ? 0.7 : 1.0)));
      double soft = this.palette != 2 && this.palette != 3 ? (this.palette == 0 ? -0.03 : 0.0) : 0.04;
      double looseRock = Math.max(0.08, Math.min(0.3, b[4] * (0.65 + 0.8 * this.rnd(46)) + soft));
      looseRock = rotten ? 0.33 + 0.09 * this.rnd(47) : (benign ? Math.min(looseRock, 0.14) : looseRock);
      double looseIce = Math.max(0.08, Math.min(0.26, 0.14 * this.spread(48) * (b[2] > 1.3 ? 1.25 : 1.0)));
      int chill = benign ? 0 : (int)b[6] + (icecap && this.rnd(38) < 0.35 ? 1 : 0);
      double crevasse = b[5] * this.spread(49);
      boolean volcano = this.archetype == 6;
      double bombs = volcano ? this.spread(39) : 0.0;
      double score = b[7]
         + 0.45 * avalanche
         + 0.45 * rockfall
         + 0.3 * icefall
         + 1.2 * (storm - 0.5)
         + 4.0 * (looseRock - 0.1)
         + 0.4 * (double)chill
         + 0.25 * crevasse
         + (volcano ? 1.3 + 0.6 * bombs : 0.0)
         + (icecap ? 1.3 : 0.0)
         + 0.4 * clamp01((this.H - 750.0) / 650.0);
      int grade = 1;

      for (double g : GRADES) {
         grade += score >= g ? 1 : 0;
      }

      String[] names = new String[]{"avalanche", "rockfall", "icefall", "storm", "rotten", "cold", "crevasse", "gas", "bombs", "walls", "whiteout"};
      double[] weight = new double[]{
         avalanche / 1.3,
         rockfall / 1.5,
         icefall / 1.5,
         storm / 1.3,
         looseRock / 0.29,
         chill > 0 ? 1.1 : 0.0,
         crevasse / 1.5,
         volcano ? 1.6 : 0.0,
         bombs / 0.9,
         hard ? 1.7 : b[7] / 1.6,
         icecap ? 1.8 : 0.0
      };
      ArrayList<String> dangers = new ArrayList<>();

      for (int k = 0; k < 3; k++) {
         int best = -1;

         for (int i = 0; i < weight.length; i++) {
            if (weight[i] >= 1.0 && (best < 0 || weight[i] > weight[best])) {
               best = i;
            }
         }

         if (best >= 0) {
            dangers.add("danger.megamountain." + names[best]);
            weight[best] = 0.0;
         }
      }

      return new Mountain.Peril(
         avalanche, rockfall, icefall, storm, looseRock, looseIce, chill, crevasse, volcano ? 1.0 : 0.0, bombs, grade, score, List.copyOf(dangers)
      );
   }

   public String paletteName() {
      return PAL_NAMES[this.palette];
   }

   private static double clamp01(double v) {
      return v < 0.0 ? 0.0 : (v > 1.0 ? 1.0 : v);
   }

   private static double sstep(double v) {
      v = clamp01(v);
      return v * v * (3.0 - 2.0 * v);
   }

   private static double piecewise(double[] xs, double[] ys, double x) {
      if (x <= xs[0]) {
         return ys[0];
      } else {
         for (int i = 1; i < xs.length; i++) {
            if (x <= xs[i]) {
               return ys[i - 1] + (ys[i] - ys[i - 1]) * (x - xs[i - 1]) / (xs[i] - xs[i - 1]);
            }
         }

         return ys[ys.length - 1];
      }
   }

   private double bend(int i, double d) {
      return this.camp[i] * Math.sin(d / this.clen[i] * Math.PI + this.cph[i]) * sstep(d / (250.0 * this.sc));
   }

   private double crest(int i, double al) {
      if (i == 0) {
         double a = al / this.sc;
         double drop;
         if (a >= 640.0) {
            drop = 390.0 + (a - 640.0) / 985.0 * 910.0;
         } else {
            drop = piecewise(CD, CDROP, a);
         }

         return Math.max(0.0, this.H - drop * this.sc);
      } else {
         double base = this.H * Math.pow(Math.max(0.0, 1.0 - al / (this.R * this.rlen[i])), this.rexp[i]);
         double wave = Noise.perlin(this.seed + 36L, al / (0.085 * this.R), (double)i * 7.3);
         base *= 1.0 + (0.11 * wave + 0.05 * Math.max(0.0, wave) * wave) * sstep(al / (0.14 * this.R));
         if (i == this.twin) {
            double q = (al - this.twinA) / this.twinW;
            base = Math.max(base, this.twinS * Math.exp(-q * q));
         }

         return base;
      }
   }

   private double freedom(double dx, double dz, double d) {
      double rad = sstep((d - 0.06 * this.R) / (0.2 * this.R));
      if (rad <= 0.0) {
         return 0.0;
      } else {
         double mid = (this.angA + this.angV) / 2.0;
         double half = Math.abs(this.angV - this.angA) / 2.0 + 0.36;
         double off = Math.abs(Math.IEEEremainder(Math.atan2(dz, dx) - mid, Math.PI * 2));
         return rad * sstep((off - half) / 0.4);
      }
   }

   private static double ridged(double n) {
      double r = 1.0 - Math.min(1.0, Math.abs(n) * 1.6);
      return r * r;
   }

   public double strataShift(int x, int z) {
      return (double)(x - this.cx) * this.dipX + (double)(z - this.cz) * this.dipZ + 22.0 * Noise.perlin(this.seed + 37L, (double)x / 260.0, (double)z / 260.0);
   }

   private void macro(double x, double z, Mountain.Col c) {
      double rx = x - (double)this.cx;
      double rz = z - (double)this.cz;
      double real = Math.sqrt(rx * rx + rz * rz);
      c.u = real / this.R;
      c.m = 0.0;
      c.k0 = 0.0;
      c.kOther = 0.0;
      c.gap = 9.0;
      c.free = 0.0;
      c.wx = rx;
      c.wz = rz;
      c.rough = 1.0;
      c.q = real;
      c.icy = false;
      if (c.u >= 1.0) {
         c.smooth = 48.0;
      } else if (this.archetype >= 6) {
         this.macroKind(x, z, rx, rz, real, c);
      } else {
         double free = this.freedom(rx, rz, real);
         double dx = rx;
         double dz = rz;
         if (free > 0.0) {
            double big = 0.42 * this.R;
            double small = 0.13 * this.R;
            dx = rx + free * this.R * (0.15 * Noise.fbm(this.seed + 31L, x / big, z / big, 2) + 0.026 * Noise.perlin(this.seed + 33L, x / small, z / small));
            dz = rz + free * this.R * (0.15 * Noise.fbm(this.seed + 32L, x / big, z / big, 2) + 0.026 * Noise.perlin(this.seed + 34L, x / small, z / small));
         }

         double d = Math.sqrt(dx * dx + dz * dz);
         double u = d / this.R;
         c.u = u;
         c.free = free;
         c.wx = dx;
         c.wz = dz;
         if (u >= 1.0) {
            c.smooth = 48.0;
            return;
         }

         double inv = d < 1.0 ? 0.0 : 1.0 / d;
         double dirN = Noise.perlin(this.seed + 13L, dx * inv * 1.7, dz * inv * 1.7);
         double lean = free > 0.0 ? free * this.asym * Math.cos(Math.atan2(dz, dx) - this.asymA) : 0.0;
         double face = Math.pow(1.0 - u, Math.max(1.2, this.facePow + 0.5 * dirN * clamp01(u * 4.0) + lean));
         double m = 0.0;
         if (dx * this.vdx + dz * this.vdz > 0.0) {
            m = sstep(1.0 - Math.abs(dz * this.vdx - dx * this.vdz) / (0.32 * d + 1.0));
         }

         if (u > 0.44 && m > 0.0) {
            double f0 = Math.pow(0.56, this.facePow + 0.5 * dirN);
            face += (piecewise(VU, VV, u) * f0 / VV[0] - face) * m;
         }

         c.m = m;
         double hf = this.H * face;
         if (free > 0.0) {
            double spur = ridged(Noise.perlin(this.seed + 35L, dx * inv * 3.3 + 1.1 * u, dz * inv * 3.3 - 1.1 * u));
            double rib = ridged(Noise.perlin(this.seed + 38L, dx / (0.11 * this.R), dz / (0.11 * this.R)));
            double env = sstep(u / 0.22) * (1.0 - u);
            hf += free * this.H * env * this.spurAmp * (0.15 * (spur - 0.3) + 0.045 * (rib - 0.3) * (0.4 + spur));
            if (hf < 0.0) {
               hf = 0.0;
            }
         }

         double h = hf;

         for (int i = 0; i < this.nr; i++) {
            double phi = this.bend(i, d);
            double cs = Math.cos(phi);
            double sn = Math.sin(phi);
            double bx = dx * cs + dz * sn;
            double bz = dz * cs - dx * sn;
            double al = bx * this.rdx[i] + bz * this.rdz[i];
            if (!(al <= 0.0)) {
               double q = Math.abs(bz * this.rdx[i] - bx * this.rdz[i]) / ((18.0 * this.sc + 0.3 * al) * this.ridgeW);
               if (q < c.gap) {
                  c.gap = q;
               }

               double k = 1.0 - q;
               if (!(k <= 0.0)) {
                  double cr = this.crest(i, al);
                  if (cr > hf) {
                     double cand = hf + (cr - hf) * Math.pow(k, 1.4);
                     if (cand > h) {
                        h = cand;
                     }
                  }

                  if (i == 0) {
                     c.k0 = k;
                  } else if (k > c.kOther) {
                     c.kOther = k;
                  }
               }
            }
         }

         double amp = 44.0 * this.sc * this.noiseAmp * clamp01(d / (300.0 * this.sc)) * clamp01((1.0 - u) * 5.0) * (1.0 - 0.75 * m) * (1.0 - 0.8 * c.k0);
         h += amp * Noise.fbm(this.seed + 1L, x / 170.0, z / 170.0, 3);
         c.smooth = 48.0 + h * sstep((1.0 - real / this.R) / 0.07);
      }
   }

   private void buildProfile(double u2, double u3, double u4) {
      ArrayList<double[]> seg = new ArrayList<>();
      if (this.archetype == 6) {
         this.lobeAmp = 0.02;
         this.rimR = Math.max(16.0, (0.045 + 0.02 * u2) * this.R);
         this.craterD = (0.07 + 0.05 * u3) * this.H;
         this.lakeR = this.rnd(31) < 0.65 ? this.rimR * (0.26 + 0.1 * this.rnd(32)) : 0.0;
         this.coneP = 1.08 + 0.14 * u4;
         this.rimDip = 0.025 + 0.045 * this.rnd(33);
         this.sumA = this.rnd(34) * Math.PI * 2.0;
         this.turn = (this.rnd(35) < 0.5 ? 1.0 : -1.0) * (1.5 + 0.9 * this.rnd(36));
         this.footR = this.rimR + 3.0;
         this.craterY = 48 + (int)Math.round(this.H * (1.0 - this.rimDip - 0.024) - this.craterD);
      } else if (this.archetype == 7) {
         this.lobeAmp = 0.2;
         this.platR = (0.3 + 0.08 * u2) * this.R;
         this.platH = (0.88 + 0.05 * u4) * this.H;
         this.footH = (0.34 + 0.08 * u3) * this.H;
         double wall = this.platH - this.footH - 10.0;
         double low = 0.28 + 0.12 * this.rnd(31);
         double mid = 0.28 + 0.12 * this.rnd(32);
         this.segR = this.platR;
         this.segH = this.platH;
         seg.add(new double[]{5.0 + 4.0 * this.rnd(33), wall * (1.0 - low - mid), 0.0});
         seg.add(new double[]{18.0 + 6.0 * this.rnd(34), 3.0, 1.0});
         seg.add(new double[]{5.0 + 4.0 * this.rnd(35), wall * mid, 0.0});
         seg.add(new double[]{18.0 + 6.0 * this.rnd(36), 3.0, 1.0});
         seg.add(new double[]{5.0 + 4.0 * this.rnd(37), wall * low, 0.0});
         seg.add(new double[]{24.0, 4.0, 0.0});
      } else if (this.archetype == 8) {
         this.lobeAmp = 0.2;
         this.footR = Math.max(78.0, (0.085 + 0.03 * u2) * this.R);
         this.footH = (0.38 + 0.08 * u3) * this.H;
         this.capR = 7.0 + 2.0 * u4;
         double tower = this.H - this.footH;
         double run = Math.max(4.0, 0.045 * this.footR);
         double third = (0.16 + 0.04 * this.rnd(31)) * tower;
         double second = (0.22 + 0.06 * this.rnd(32)) * tower;
         this.segR = 0.0;
         this.segH = this.H;
         seg.add(new double[]{this.capR, 0.0, 0.0});
         seg.add(new double[]{3.0, 0.07 * tower, 0.0});
         seg.add(new double[]{0.13 * this.footR, 0.13 * tower, 0.0});
         seg.add(new double[]{13.0, 2.0, 1.0});
         seg.add(new double[]{run, third, 0.0});
         seg.add(new double[]{Math.max(16.0, 0.12 * this.footR), 3.0, 1.0});
         seg.add(new double[]{run, second, 0.0});
         seg.add(new double[]{Math.max(18.0, 0.14 * this.footR), 3.0, 1.0});
         seg.add(new double[]{run, 0.75 * tower - 8.0 - third - second, 0.0});
         double r = 0.0;

         for (double[] g : seg) {
            r += g[0];
         }

         seg.add(new double[]{Math.max(2.0, this.footR - r), 0.05 * tower, 0.0});
      }

      this.segW = new double[seg.size()];
      this.segD = new double[seg.size()];
      this.segL = new boolean[seg.size()];
      double r = this.segR;

      for (int i = 0; i < seg.size(); i++) {
         this.segW[i] = seg.get(i)[0];
         this.segD[i] = seg.get(i)[1];
         this.segL[i] = seg.get(i)[2] > 0.0;
         r += this.segW[i];
      }

      if (this.archetype != 6) {
         this.footR = r;
      }

      if (this.archetype == 8) {
         this.cirR = this.footR + 60.0 + 0.11 * this.R;
         this.cirD = Math.max(70.0, Math.min(130.0, 0.2 * this.footH));
         this.cirL = this.cirD / 0.6;
         int last = this.segW.length - 1;
         this.bergAt = this.segD[last] / this.segW[last] >= 1.6 ? this.segW[last] + 3.0 : 4.5;
      } else if (this.archetype == 9) {
         this.lobeAmp = 0.1;
         this.footR = 0.0;
      }
   }

   private static double[] outline(double[] at, double[] slope, double left) {
      double[] out = new double[513];
      double sum = 0.0;

      for (int i = 1; i < out.length; i++) {
         sum += piecewise(at, slope, ((double)i - 0.5) / 512.0);
         out[i] = sum;
      }

      for (int i = 0; i < out.length; i++) {
         out[i] = 1.0 - (1.0 - left) * out[i] / sum;
      }

      return out;
   }

   private static double along(double[] line, double s) {
      double t = clamp01(s) * (double)(line.length - 1);
      int i = Math.min(line.length - 2, (int)t);
      return line[i] + (line[i + 1] - line[i]) * (t - (double)i);
   }

   private void buildIcecap() {
      this.capRamp = outline(new double[]{0.0, 0.15, 0.4, 0.86, 0.92, 0.96, 1.0}, new double[]{0.0, 0.5, 1.0, 1.25, 1.5, 0.5, 0.4}, 0.1);
      this.capOut = outline(new double[]{0.0, 0.15, 0.4, 0.7, 0.8, 0.85, 0.9, 0.95, 1.0}, new double[]{0.0, 0.5, 0.9, 0.8, 0.9, 3.4, 3.2, 0.4, 0.3}, 0.08);
      int outlets = 4 + (int)(this.rnd(31) * 3.0);
      this.outA = new double[outlets];
      this.outW = new double[outlets];

      for (int i = 0; i < outlets; i++) {
         this.outA[i] = this.angV + 0.75 + 4.783185307179586 * ((double)i + 0.15 + 0.7 * this.rnd(300 + i)) / (double)outlets;
         this.outW[i] = 0.2 + 0.16 * this.rnd(310 + i);
      }

      this.nunatak = new double[3 + (int)(this.rnd(32) * 4.0)][];

      for (int i = 0; i < this.nunatak.length; i++) {
         double a = this.angV + 0.5 + 5.283185307179586 * ((double)i + this.rnd(320 + i)) / (double)this.nunatak.length;
         double d = (0.4 + 0.4 * this.rnd(330 + i)) * this.R;
         this.nunatak[i] = new double[]{
            (double)this.cx + Math.cos(a) * d, (double)this.cz + Math.sin(a) * d, 45.0 + 70.0 * this.rnd(340 + i), (0.06 + 0.1 * this.rnd(350 + i)) * this.H
         };
      }
   }

   private double icecap(double x, double z, double rx, double rz, double q, double ux, double uz, Mountain.Col c) {
      double s = q / this.R;
      double ang = Math.atan2(rz, rx);
      double out = 0.0;

      for (int i = 0; i < this.outA.length; i++) {
         double off = Math.abs(Math.IEEEremainder(ang - this.outA[i], Math.PI * 2));
         out = Math.max(out, 1.0 - sstep((off - 0.4 * this.outW[i]) / (0.6 * this.outW[i])));
      }

      out *= sstep((s - 0.4) / 0.2);
      double ramp = along(this.capRamp, s);
      double h = this.H * (ramp + (along(this.capOut, s) - ramp) * out);
      h += (5.0 * Noise.perlin(this.seed + 58L, x / 180.0, z / 180.0) + 2.5 * Noise.perlin(this.seed + 59L, x / 70.0, z / 70.0)) * clamp01((this.H - h) / 10.0);
      double off = Math.abs(Math.IEEEremainder(ang - this.angV, Math.PI * 2));
      double edge = Math.min(
         0.895 + 0.04 * Noise.perlin(this.seed + 56L, ux * 3.0, uz * 3.0) + 0.012 * Noise.perlin(this.seed + 52L, ux * 9.0, uz * 9.0), 0.925 + 0.3 * off
      );
      c.icy = s < edge + 0.035 * out;
      c.m = out * clamp01(1.6 - Math.abs(s - 0.86) / 0.045) + 0.3 * Noise.perlin(this.seed + 53L, x / 50.0, z / 50.0) > 0.55 ? 1.0 : 0.0;
      if (out < 1.0 && s > edge - 0.01) {
         double cliff = (6.0 + 10.0 * clamp01(0.5 + Noise.perlin(this.seed + 57L, ux * 9.0, uz * 9.0)))
            * sstep((Noise.perlin(this.seed + 55L, ux * 4.0, uz * 4.0) + 0.1) / 0.2)
            * sstep((off - 0.1) / 0.1)
            * (1.0 - out);
         h -= cliff * sstep((s - edge) * this.R / 3.0 + 0.5) * (1.0 - sstep((s - edge) / (1.0 - edge)));
      }

      for (double[] n : this.nunatak) {
         double d = Math.hypot(x - n[0], z - n[1]);
         if (d < n[2]) {
            double up = n[3] * Math.pow(1.0 - d / n[2], 1.4) * (0.75 + 0.5 * Noise.perlin(this.seed + 60L, x / 24.0, z / 24.0));
            up = Math.min(up, Math.max(0.0, this.H - 18.0 - h));
            h += up;
            c.icy &= up < 3.0;
         }
      }

      return h;
   }

   private double cirque(double q, double off, double ux, double uz, double h, Mountain.Col c) {
      double gate = sstep((off - 0.2) / 0.22);
      double side = this.vdx * uz - this.vdz * ux > 0.0 ? 2.5 : 7.5;
      double end = this.cirR + this.cirL;
      double shelf = h - 0.05 * (this.cirR - c.foot);
      double low = shelf - this.cirD;
      double v = clamp01((q - end) / (this.R - end));
      double half = (0.27 * (1.0 - 0.45 * v) + 0.035 * Noise.perlin(this.seed + 53L, q / 90.0, side))
         * Math.sqrt(clamp01((0.73 * this.R - q) / (0.1 * this.R)));
      boolean fall = gate + 0.2 * Noise.perlin(this.seed + 52L, ux * q / 45.0, uz * q / 45.0) < 0.5;
      c.icy = q < this.cirR - 10.0 * gate || fall && q < end || off < half - 0.015;
      c.m = fall && q > this.cirR - 12.0 && q < end + 12.0 ? 1.0 : 0.0;
      c.rough = c.icy ? 1.0 : 0.25 + 0.75 * Math.max(sstep(v / 0.06), gate * sstep((q - this.cirR + 20.0) / 12.0));
      if (q < this.cirR) {
         h -= 0.05 * (q - c.foot);
      } else {
         double cliff = 35.0 + 40.0 * clamp01(0.5 + Noise.perlin(this.seed + 51L, ux * 3.0, uz * 3.0));
         double t = clamp01((q - this.cirR) / (this.cirL + (cliff - this.cirL) * gate));
         double steps = Math.max(3.0, Math.rint(this.cirD / 22.0));
         double f = t * steps - Math.floor(t * steps);
         double stair = t >= 1.0 ? 1.0 : (Math.floor(t * steps) + (f < 0.1 ? 5.0 * f : 0.5 + 0.5 * (f - 0.1) / 0.9)) / steps;
         h = (shelf - this.cirD * (stair + (t - stair) * gate)) * Math.pow(1.0 - v, 1.3);
      }

      if (gate > 0.0) {
         double crest = this.cirR + 8.0;
         double rim = (30.0 + 45.0 * clamp01(0.5 + Noise.perlin(this.seed + 56L, ux * 4.0, uz * 4.0))) * gate;
         h += rim * (q < crest ? sstep((q - this.cirR + 16.0) / 24.0) : 1.0 - sstep((q - crest) / 30.0));
      }

      if (v > 0.0) {
         double rib = ridged(Noise.perlin(this.seed + 54L, ux * 6.0 + 0.8 * v, uz * 6.0 - 0.8 * v));
         h += this.H * 0.03 * (rib - 0.35) * sstep(v / 0.1) * (1.0 - v) * sstep((off - half) / 0.08);
         double bank = (off - half) * q / 9.0;
         h += 6.0 * sstep(v / 0.03) * Math.exp(-bank * bank) * (1.0 - sstep((q - 0.73 * this.R) / 12.0));
      }

      c.smooth = h;
      return v;
   }

   private double tiers(double q, double ux, double uz, double away, Mountain.Col c) {
      double r = this.segR;
      double h = this.segH;

      for (int i = 0; i < this.segW.length; i++) {
         double w = this.segW[i];
         if (this.segL[i]) {
            double n = Noise.perlin(this.seed + 55L + (long)i, ux * 2.3, uz * 2.3);
            double s = this.archetype == 8 ? 0.55 + 1.6 * n : 0.8 + 1.5 * n;
            w *= 1.5 + (Math.max(0.06, Math.min(1.5, s)) - 1.5) * away;
         }

         if (q < r + w) {
            c.foot = -1.0;
            c.cone = i == this.segW.length - 1 ? q - r : -1.0;
            return h - this.segD[i] * (q - r) / w;
         }

         r += w;
         h -= this.segD[i];
      }

      c.foot = r;
      c.cone = q - r + this.segW[this.segW.length - 1];
      return h;
   }

   private void macroKind(double x, double z, double rx, double rz, double real, Mountain.Col c) {
      double inv = real < 1.0 ? 0.0 : 1.0 / real;
      double ux = rx * inv;
      double uz = rz * inv;
      double lobe = 1.0
         + this.lobeAmp
            * (0.75 * Noise.perlin(this.seed + 50L, ux * 1.4, uz * 1.4) + 0.45 * Noise.perlin(this.seed + 51L, ux * 3.3, uz * 3.3))
            * (1.0 - sstep((real / this.R - 0.5) / 0.4));
      double q = real / lobe;
      double v = 0.0;
      double h;
      if (this.archetype == 9) {
         h = this.icecap(x, z, rx, rz, q, ux, uz, c);
      } else if (this.archetype == 6) {
         double side = 0.5 - 0.5 * Math.cos(Math.atan2(rz, rx) - this.sumA);
         double rim = this.H * (1.0 - side * (this.rimDip + 0.012 * (1.0 + Noise.perlin(this.seed + 53L, ux * 5.0, uz * 5.0))));
         if (q >= this.rimR + 3.0) {
            v = clamp01((q - this.rimR - 3.0) / (this.R - this.rimR - 3.0));
            h = rim * Math.pow(1.0 - v, this.coneP);
            double rib = ridged(Noise.perlin(this.seed + 54L, ux * 4.5 + 0.6 * v, uz * 4.5 - 0.6 * v));
            h += this.H * 0.02 * (rib - 0.35) * sstep((v - 0.05) / 0.25) * (1.0 - v);
            c.rough = 0.35;
         } else if (q >= this.rimR - 3.0) {
            h = rim;
            c.rough = 0.1;
         } else {
            double floor = (double)(this.craterY - 48);
            h = rim + (floor - rim) * sstep((this.rimR - 3.0 - q) / (0.62 * this.rimR));
            c.rough = 0.1;
         }
      } else {
         if (this.archetype == 7) {
            q += 9.0 * Noise.perlin(this.seed + 52L, x / 40.0, z / 40.0) * sstep(real / (0.3 * this.platR));
         }

         if (this.archetype == 7 && q <= this.platR) {
            double s = q / this.platR;
            double tor = 0.16 * this.platR;
            h = this.platH + (this.H - this.platH) * (0.5 * (1.0 - s * s) + 0.5 * Math.exp(-q * q / (tor * tor)));
            c.rough = 0.7 * sstep((q - 6.0) / 30.0);
         } else {
            double off = Math.abs(Math.IEEEremainder(Math.atan2(rz, rx) - this.angV, Math.PI * 2));
            h = this.tiers(q, ux, uz, sstep((off - 0.12) / 0.3), c);
            if (c.foot < 0.0) {
               c.rough = q < this.capR + 2.0 ? 0.0 : 0.25;
               c.icy = this.archetype == 8 && c.cone >= 1.0;
            } else if (this.archetype == 8) {
               v = this.cirque(q, off, ux, uz, h, c);
               h = c.smooth;
            } else {
               v = clamp01((q - c.foot) / (this.R - c.foot));
               h *= Math.pow(1.0 - v, this.archetype == 7 ? 1.5 : 1.6);
               if (this.archetype == 7) {
                  double rib = ridged(Noise.perlin(this.seed + 54L, ux * 6.0 + 0.8 * v, uz * 6.0 - 0.8 * v));
                  h += this.H * 0.03 * (rib - 0.35) * sstep(v / 0.12) * (1.0 - v);
               }

               c.rough = 0.25 + 0.75 * sstep(v / 0.06);
            }
         }
      }

      if (v > 0.0) {
         h += 44.0 * this.sc * this.noiseAmp * sstep(v / 0.15) * clamp01((1.0 - v) * 5.0) * Noise.fbm(this.seed + 1L, x / 170.0, z / 170.0, 3);
      }

      c.q = q;
      c.u = Math.min(0.999, q / this.R);
      c.smooth = 48.0 + Math.max(0.0, h) * sstep((1.0 - real / this.R) / 0.07);
   }

   private boolean vent(int x, int z, double real) {
      if (!(this.rimR <= 0.0) && !(real > 2.4 * this.rimR)) {
         long h = Noise.hash(this.seed + 61L, Math.floorDiv(x, 6), Math.floorDiv(z, 6));
         if (Math.floorMod(x, 6) == (int)((h >>> 8) % 6L) && Math.floorMod(z, 6) == (int)((h >>> 16) % 6L)) {
            int odds = real < 0.6 * this.rimR ? (this.lakeR > 0.0 ? 5 : 2) : (real < this.rimR + 3.0 ? 9 : 16);
            return (h >>> 24) % (long)odds == 0L;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public List<int[]> vents(int x, int z, int reach) {
      ArrayList<int[]> out = new ArrayList<>();
      if (this.rimR > 0.0 && Math.hypot((double)(x - this.cx), (double)(z - this.cz)) < 2.4 * this.rimR + (double)reach) {
         Mountain.Col c = new Mountain.Col();

         for (int gx = Math.floorDiv(x - reach, 6); gx <= Math.floorDiv(x + reach, 6); gx++) {
            for (int gz = Math.floorDiv(z - reach, 6); gz <= Math.floorDiv(z + reach, 6); gz++) {
               long h = Noise.hash(this.seed + 61L, gx, gz);
               int vx = gx * 6 + (int)((h >>> 8) % 6L);
               int vz = gz * 6 + (int)((h >>> 16) % 6L);
               if (Math.hypot((double)(vx - x), (double)(vz - z)) <= (double)reach) {
                  this.column(vx, vz, c);
                  if (c.vent) {
                     out.add(new int[]{vx, vz, c.top});
                  }
               }
            }
         }
      }

      return out;
   }

   public double gas(double x, double y, double z) {
      if (this.rimR <= 0.0) {
         return 0.0;
      } else {
         double d = Math.hypot(x - (double)this.cx, z - (double)this.cz);
         double g = 0.0;
         if (d < this.rimR) {
            double depth = ((double)this.craterY + this.craterD - 2.0 - y) / this.craterD;
            g = depth > 0.0 ? 0.3 + 0.7 * clamp01(depth) : 0.0;
         }

         if (g < 0.5 && d < 2.4 * this.rimR + 5.0) {
            for (int[] vent : this.vents((int)Math.floor(x), (int)Math.floor(z), 4)) {
               if (Math.abs(y - (double)vent[2]) <= 6.0) {
                  g = 0.5;
               }
            }
         }

         return g;
      }
   }

   public boolean underCrater(double x, double z) {
      return this.rimR > 0.0 && Math.hypot(x - (double)this.cx, z - (double)this.cz) < 0.4 * this.R;
   }

   private int kindColumn(int x, int z, Mountain.Col c, int top) {
      if (this.archetype == 6) {
         c.hot = c.q < this.rimR + 3.0;
         if (c.q < this.lakeR) {
            double s = c.q / this.lakeR;
            c.lava = this.craterY - 1;
            return this.craterY - 3 - (int)Math.round(4.0 * (1.0 - s * s));
         }

         c.vent = !c.trail && this.vent(x, z, Math.hypot((double)(x - this.cx), (double)(z - this.cz)));
      } else if (this.archetype == 8 && c.q < this.capR + 3.0 + 0.07 * this.footR) {
         c.ice = 10;
      }

      return top;
   }

   private int climbTo(int[] g, double frac) {
      int want = g[6] + (int)Math.round(frac * (double)(g[this.n - 1] - g[6]));

      for (int i = 6; i < this.n; i++) {
         if (g[i] >= want) {
            return i;
         }
      }

      return this.n - 1;
   }

   private void buildKindRoute() {
      boolean volcano = this.archetype == 6;
      boolean icecap = this.archetype == 9;
      double a0 = volcano ? this.sumA + this.turn : this.angV;
      double dStart = this.baseDistance(Math.cos(a0), Math.sin(a0));
      double dEnd = volcano ? this.rimR : 0.0;
      double[] xs = new double[(int)(dStart * 4.0 * 3.0) + 16];
      double[] zs = new double[xs.length];
      int count = 0;

      for (double d = dStart; count < xs.length - 1; d -= 0.25) {
         boolean last = d <= dEnd;
         double dd = last ? dEnd : d;
         double a = volcano ? this.sumA + this.turn * (dd - dEnd) / (dStart - dEnd) : a0;
         double off = volcano
            ? 0.0
            : (icecap ? 30.0 * Math.sin((dStart - dd) / 190.0) : 8.0 * this.sc * Math.sin((dStart - dd) / 60.0)) * clamp01((dd - this.footR - 50.0) / 60.0);
         double x = (double)this.cx + Math.cos(a) * dd - Math.sin(a) * off;
         double z = (double)this.cz + Math.sin(a) * dd + Math.cos(a) * off;
         if (count == 0 || last || Math.hypot(x - xs[count - 1], z - zs[count - 1]) >= 1.0) {
            xs[count] = x;
            zs[count] = z;
            count++;
         }

         if (last) {
            break;
         }
      }

      this.n = count;
      this.px = Arrays.copyOf(xs, this.n);
      this.pz = Arrays.copyOf(zs, this.n);
      this.ridgeStart = this.n;
      this.faceStart = -1;
      this.faceEnd = -1;
      int[] g = new int[this.n];
      Mountain.Col c = new Mountain.Col();

      for (int i = 0; i < this.n; i++) {
         this.macro(this.px[i], this.pz[i], c);
         g[i] = (int)Math.round(c.smooth);
      }

      boolean[] wall = new boolean[this.n];
      ArrayList<int[]> ledges = new ArrayList<>();
      int foot = -1;
      if (!volcano && !icecap) {
         double reach = this.archetype == 8 ? this.cirR - 30.0 : this.R;

         for (int i = 0; i < this.n; i++) {
            wall[i] = Math.abs(g[Math.min(this.n - 1, i + 2)] - g[Math.max(0, i - 2)]) >= 8
               && Math.hypot(this.px[i] - (double)this.cx, this.pz[i] - (double)this.cz) < reach;
         }

         for (int i = 0; i < this.n; i++) {
            if (wall[i]) {
               foot = foot < 0 ? i : foot;
            } else if (foot >= 0) {
               int j = i;

               while (j < this.n && !wall[j]) {
                  j++;
               }

               if (j - i < 8 && j < this.n) {
                  Arrays.fill(wall, i, j, true);
               } else {
                  ledges.add(new int[]{i, j});
               }

               i = j - 1;
            }
         }
      }

      int[] cIdx = new int[]{6, this.climbTo(g, 0.22), this.climbTo(g, 0.42), this.climbTo(g, 0.6), this.climbTo(g, 0.78), this.climbTo(g, 0.93), this.n - 1};
      int[] cRad = new int[]{10, 9, 9, 7, 9, 4, 4};
      int[] cType = new int[]{0, 1, 1, 2, 1, 3, 4};
      if (foot > 60 && !ledges.isEmpty()) {
         cIdx[1] = 6 + (foot - 6) / 2;
         cIdx[2] = foot - (this.archetype == 8 ? Math.max(45, (int)this.segW[this.segW.length - 1] + 26) : 13);
         int[] top = ledges.remove(ledges.size() - 1);
         int slots = this.archetype == 7 ? 2 : 3;

         for (int k = 0; k < slots; k++) {
            int[] l = k < ledges.size() ? ledges.get(k) : null;
            cIdx[3 + k] = l != null ? (l[0] + l[1]) / 2 : foot + (top[0] - foot) * (k + 1) / (slots + 1);
            cRad[3 + k] = l != null ? Math.max(4, Math.min(k == 2 ? 4 : 7, (l[1] - l[0] - 1) / 2)) : 4;
            cType[3 + k] = l != null && k < 2 && cRad[3 + k] >= 5 ? 2 : 3;
         }

         if (this.archetype == 7) {
            cIdx[5] = Math.min(top[0] + 9, this.n - 20);
         }
      }

      if (icecap) {
         double[] share = new double[]{0.14, 0.34, 0.54, 0.72, 0.9};

         for (int k = 1; k < 6; k++) {
            cIdx[k] = (int)(share[k - 1] * (double)this.n);
         }
      }

      for (int k = 1; k < 6; k++) {
         cIdx[k] = Math.max(cIdx[k - 1] + cRad[k - 1] + cRad[k] + 4, Math.min(cIdx[k], this.n - 1 - (6 - k) * 14));
      }

      boolean[] flat = new boolean[this.n];

      for (int k = 0; k < cIdx.length; k++) {
         this.markFlat(flat, cIdx[k], cRad[k] + 1);
      }

      this.secAt = new byte[this.n];
      this.secP = new float[this.n];
      this.ty = new int[this.n];
      int lastJump = -99;

      for (int ix = 0; ix < this.n; ix++) {
         if (ix != 0 && !wall[ix]) {
            int prev = this.ty[ix - 1];
            int diff = g[ix] - prev;
            if (flat[ix] && flat[ix - 1] && !wall[ix - 1]) {
               this.ty[ix] = prev;
            } else if (Math.abs(diff) <= 1) {
               this.ty[ix] = g[ix];
            } else if (wall[ix - 1] || Math.abs(diff) >= 6 && ix - lastJump >= 4) {
               this.ty[ix] = wall[ix - 1] ? g[ix] : prev + Math.max(-14, Math.min(14, diff));
               lastJump = ix;
            } else {
               this.ty[ix] = prev;
            }
         } else {
            this.ty[ix] = g[ix];
            if (wall[ix]) {
               this.secAt[ix] = 6;
            }
         }
      }

      String[] names = new String[]{
         "camp.megamountain.base",
         "camp.megamountain.camp_1",
         "camp.megamountain.camp_2",
         "camp.megamountain.camp_3",
         "camp.megamountain.camp_4_high",
         "camp.megamountain.last_cache",
         volcano ? "camp.megamountain.crater_rim" : "camp.megamountain.summit"
      };

      for (int k = 0; k < cIdx.length; k++) {
         this.addCamp(names[k], cType[k], cIdx[k], cRad[k]);
      }

      this.deathZoneY = this.camps.get(4).y() - 4;
      this.indexRoute();
   }

   private double detail(int x, int z, Mountain.Col c) {
      double d = c.u * this.R;
      if (c.glacier) {
         double h = Noise.fbm(this.seed + 3L, (double)x / 30.0, (double)z / 30.0, 2) * 2.5;
         if (c.serac) {
            long hh = Noise.hash(this.seed + 4L, Math.floorDiv(x, 5), Math.floorDiv(z, 5));
            if ((hh & 3L) == 0L) {
               h += (double)(3L + (hh >>> 4) % 7L);
            } else if ((hh & 3L) == 1L) {
               h -= 2.0;
            }
         }

         return this.archetype == 9 ? h * clamp01((this.H + 46.0 - c.smooth) / 6.0) : h;
      } else {
         double alt = c.smooth - 48.0;
         double s = clamp01(Noise.perlin(this.seed + 5L, (double)x / 140.0, (double)z / 140.0) * 1.3 + 0.4) * clamp01(d / (120.0 * this.sc));
         double band = 26.0;
         double t = (alt + this.strataShift(x, z) + 10.0 * Noise.perlin(this.seed + 6L, (double)x / 70.0, (double)z / 70.0)) / band;
         double f = t - Math.floor(t);
         double h = (clamp01((f - 0.5) * 3.2 + 0.5) - f) * band * s * this.terrace;
         h += Noise.fbm(this.seed + 7L, (double)x / 38.0, (double)z / 38.0, 3) * 7.0 * clamp01(d / (150.0 * this.sc));
         if (c.kOther > 0.7) {
            h += Math.max(0.0, Noise.perlin(this.seed + 8L, (double)x / 11.0, (double)z / 11.0))
               * 24.0
               * ((c.kOther - 0.7) / 0.3)
               * clamp01(d / (200.0 * this.sc));
         }

         if (c.free > 0.0) {
            h += this.walls(x, z, alt, d, c);
         }

         double dx = c.wx;
         double dz = c.wz;
         double inv = 1.0 / Math.max(1.0, d);
         double flute = Math.abs(Noise.perlin(this.seed + 14L, dx * inv * 13.0, dz * inv * 13.0));
         if (flute < 0.1 && this.archetype < 6) {
            h -= (1.0 - flute / 0.1) * 9.0 * clamp01(d / (200.0 * this.sc)) * clamp01((0.55 - c.u) * 6.0) * (1.0 - Math.max(c.k0, c.kOther));
         }

         return h * clamp01((1.0 - c.u) * 8.0);
      }
   }

   private double walls(int x, int z, double alt, double d, Mountain.Col c) {
      double patch = 0.16 * this.R;
      double on = sstep((Noise.fbm(this.seed + 44L, (double)x / patch, (double)z / patch, 2) + 0.55 * this.wallAmp - 0.1) / 0.3);
      double a = on * this.wallAmp * c.free * clamp01(d / (200.0 * this.sc)) * clamp01((1.0 - c.u) * 6.0);
      if (a <= 0.01) {
         return 0.0;
      } else {
         double band = this.wallBand * (1.0 + 0.1 * Noise.perlin(this.seed + 45L, (double)x / (0.3 * this.R), (double)z / (0.3 * this.R)));
         double t = (alt + 0.7 * this.strataShift(x, z) + 16.0 * Noise.perlin(this.seed + 46L, (double)x / 48.0, (double)z / 48.0)) / band;
         double f = t - Math.floor(t);
         double run = 0.035 + 0.05 * clamp01(0.5 + Noise.perlin(this.seed + 47L, (double)x / 120.0, (double)z / 120.0));
         double bench = 1.0 - this.wallRise;
         double g = f < 1.0 - run ? f * bench / (1.0 - run) : bench + (f - (1.0 - run)) * this.wallRise / run;
         return (g - f) * band * a;
      }
   }

   private static long key(int chunkX, int chunkZ) {
      return (long)chunkX << 32 ^ (long)chunkZ & 4294967295L;
   }

   private void nearest(int x, int z, Mountain.Col c) {
      int[] cand = this.index.get(key(x >> 4, z >> 4));
      if (cand != null) {
         double best = 1.0E9;
         int bi = -1;

         for (int i : cand) {
            double ddx = this.px[i] - (double)x;
            double ddz = this.pz[i] - (double)z;
            double q = ddx * ddx + ddz * ddz;
            if (q < best) {
               best = q;
               bi = i;
            }
         }

         c.ti = bi;
         c.td = Math.sqrt(best);
         int a = Math.max(0, bi - 1);
         int b = Math.min(this.n - 1, bi + 1);
         c.side = (this.px[b] - this.px[a]) * ((double)z - this.pz[bi]) - (this.pz[b] - this.pz[a]) * ((double)x - this.px[bi]);
      }
   }

   private void nearestFace(int x, int z, Mountain.Col c) {
      int[] cand = this.fidx.get(key(x >> 4, z >> 4));
      if (cand != null) {
         double best = 1.0E9;
         int bi = -1;

         for (int i : cand) {
            double ddx = this.fpx[i] - (double)x;
            double ddz = this.fpz[i] - (double)z;
            double q = ddx * ddx + ddz * ddz;
            if (q < best) {
               best = q;
               bi = i;
            }
         }

         c.fi = bi;
         c.fd = Math.sqrt(best);
      }
   }

   private double sectionShape(int s, double v, Mountain.Col c) {
      double t0 = (double)this.ty[c.ti];
      double td = c.td;
      if (s == 2 || s == 5) {
         double w = 1.0 - sstep((td - 3.5) / 4.5);
         return v + w * (t0 - v);
      } else if (s == 3) {
         double w = 1.0 - sstep((td - 4.0) / 6.0);
         return v >= t0 ? v + w * (t0 - 3.0 - v) : t0 - (t0 - v) * (1.0 + 1.6 * w) - 3.0 * w;
      } else if (s == 4) {
         double wall = (double)this.secP[c.ti] * sstep((td - 2.0) / 3.0) * (1.0 - sstep((td - 6.0) / 4.0));
         return Math.max(v, t0 + wall);
      } else {
         return v;
      }
   }

   public void column(int x, int z, Mountain.Col c) {
      c.top = 48;
      c.lidY = 0;
      c.crev = 0;
      c.ti = -1;
      c.camp = -1;
      c.td = 99.0;
      c.side = 0.0;
      c.sect = 0;
      c.water = 0;
      c.ice = 0;
      c.fi = -1;
      c.fd = 99.0;
      c.trail = false;
      c.glacier = false;
      c.serac = false;
      c.lid = false;
      c.inside = false;
      c.face = false;
      c.faceLedge = false;
      c.frozen = false;
      c.lava = 0;
      c.vent = false;
      c.hot = false;
      this.macro((double)x, (double)z, c);
      if (!(c.u >= 1.0)) {
         c.inside = true;
         this.nearest(x, z, c);
         double campBlend = 1.0;
         int campY = 0;

         for (int i = 0; i < this.camps.size(); i++) {
            Mountain.Camp k = this.camps.get(i);
            double dd = Math.hypot((double)(x - k.x()), (double)(z - k.z()));
            if (dd <= (double)k.radius()) {
               c.top = k.y();
               c.camp = i;
               return;
            }

            if (dd < (double)(k.radius() + 4)) {
               campBlend = (dd - (double)k.radius()) / 4.0;
               campY = k.y();
            }
         }

         c.trail = c.td <= 1.5 && this.secAt[c.ti] != 6;
         boolean fz = false;
         double fs = 99.0;
         if (this.fn > 0 && !c.trail) {
            this.nearestFace(x, z, c);
            if (c.fi >= 0) {
               fs = c.fd - this.ffw[c.fi];
               fz = fs < 6.5 && (c.td > 3.0 || fs <= 0.0);
            }
         }

         double gn = Noise.perlin(this.seed + 15L, (double)x / 90.0, (double)z / 90.0);
         double edge = 1.0 - sstep((c.gap - 1.0) / 0.45);
         c.glacier = Math.max(c.k0, c.kOther) < this.gK * (1.0 + gn) && c.u > this.gLo + 0.04 * gn + 0.05 * edge && c.u < this.gHi + 0.03 * gn - 0.15 * edge;
         c.serac = c.glacier && c.m > 0.25 && c.u > this.sLo && c.u < this.sHi;
         if (this.archetype == 8 || this.archetype == 9) {
            c.glacier = c.icy;
            c.serac = c.icy && c.m > 0.25;
         }

         if (fz) {
            c.glacier = false;
            c.serac = false;
         }

         if (c.ti >= 0 && c.td <= 8.0) {
            c.sect = this.secAt[c.ti];
         }

         int top;
         if (c.trail) {
            top = this.ty[c.ti];
         } else if (fz && fs <= 0.0) {
            top = this.fty[c.fi];
         } else {
            double v = c.smooth + clamp01((c.td - 1.5) / 6.0) * this.detail(x, z, c) * c.rough;
            if (c.sect != 0 && c.td < 10.5) {
               v = this.sectionShape(c.sect, v, c);
            }

            if (fz) {
               v += (1.0 - sstep((fs - 1.5) / 5.0)) * ((double)this.fty[c.fi] - 1.2 * fs - v);
            }

            if (campBlend < 1.0) {
               v = (double)campY + (v - (double)campY) * campBlend;
            }

            top = (int)Math.round(v);
         }

         if (fz) {
            c.face = fs <= 3.0;
            c.faceLedge = fs <= 0.0;
            c.ice = 18;
         }

         if (this.archetype >= 6) {
            top = this.kindColumn(x, z, c, top);
         }

         if (this.archetype == 8 && c.glacier && campBlend >= 1.0) {
            double b = c.cone - this.bergAt;
            if (b >= 0.0 && b < 4.0 + 1.5 * Noise.perlin(this.seed + 63L, (double)x / 14.0, (double)z / 14.0)) {
               long hh = Noise.hash(this.seed + 64L, Math.floorDiv(x, 9), Math.floorDiv(z, 9));
               c.crev = 16 + (int)((hh >>> 8) % 9L);
               c.lid = !c.trail && (hh & 255L) < 64L;
               c.lidY = top;
               top -= c.crev;
            }
         }

         if (c.glacier && c.crev == 0 && campBlend >= 1.0) {
            double q = c.u * this.R + (this.archetype == 9 ? 10.0 : 26.0) * Noise.perlin(this.seed + 9L, (double)x / 55.0, (double)z / 55.0);
            double field = 0.0;
            if (this.archetype == 9 && !c.serac) {
               field = Math.max(
                  sstep((Noise.perlin(this.seed + 62L, (double)x / 240.0, (double)z / 240.0) - 0.1) / 0.22), clamp01(1.5 - Math.abs(c.u - 0.74) / 0.06)
               );
            }

            double spacing = (c.serac ? 13.0 : (this.archetype == 9 ? 48.0 - 28.0 * field : 34.0))
               / Math.sqrt(Math.max(0.6, Math.min(2.0, this.peril.crevasse())));
            double stripe = Math.floor(q / spacing);
            double wide = field > 0.0 ? 2.3 + 2.0 * field * Noise.unit(Noise.hash(this.seed + 13L, (int)stripe, 7)) : 2.3;
            if (q - stripe * spacing < wide
               && (this.archetype != 9 || c.u > 0.03)
               && (field > 0.6 || Noise.perlin(this.seed + 10L, (double)x / 80.0, (double)z / 80.0) > -0.2)) {
               long hh = Noise.hash(this.seed + 12L, (int)stripe, Math.floorDiv(x, 12) * 31 + Math.floorDiv(z, 12));
               c.crev = 8 + (int)((hh >>> 8) % 13L) + (int)(10.0 * field);
               c.lid = !c.trail && !c.serac && (double)(hh & 255L) / 256.0 < Math.min(0.85, 0.5 * this.peril.crevasse());
               c.lidY = top;
               top -= c.crev;
            }
         }

         if (!this.tarns.isEmpty() && !c.trail && !fz && c.crev == 0) {
            top = this.tarn(x, z, c, top);
         }

         c.top = top;
      }
   }

   private int tarn(int x, int z, Mountain.Col c, int top) {
      for (Mountain.Tarn t : this.tarns) {
         double dx = (double)(x - t.x());
         double dz = (double)(z - t.z());
         double lim = (double)t.r() * 1.6;
         double d2 = dx * dx + dz * dz;
         if (!(d2 > lim * lim)) {
            double s = Math.sqrt(d2) / ((double)t.r() * (1.0 + 0.15 * Noise.perlin(this.seed + 22L, (double)x / 8.0, (double)z / 8.0)));
            if (s < 1.0) {
               c.water = t.level();
               c.frozen = t.frozen();
               return t.level() - 2 - (int)Math.round((double)t.depth() * (1.0 - s * s));
            }

            if (s < 1.3) {
               return (int)Math.round((double)t.level() + (double)(top - t.level()) * sstep((s - 1.0) / 0.3));
            }
         }
      }

      return top;
   }

   private void markFlat(boolean[] a, int idx, int r) {
      for (int i = Math.max(0, idx - r); i <= Math.min(this.n - 1, idx + r); i++) {
         a[i] = true;
      }
   }

   private void buildRoute() {
      ArrayList<double[]> raw = new ArrayList<>();
      double dTop = 0.45 * this.R;
      double dStart = this.baseDistance(this.vdx, this.vdz);
      double dCol = 545.0 * this.sc;
      double d1 = dStart - 0.42 * (dStart - dTop);
      double d2 = dStart - 0.92 * (dStart - dTop);
      double pxv = -this.vdz;
      double pzv = this.vdx;
      boolean c1 = false;
      boolean c2 = false;

      for (double d = dStart; d > dTop; d -= 0.25) {
         double off = 10.0 * this.sc * Math.sin((dStart - d) / 55.0) * clamp01((d - dTop) / 60.0);
         int tag = -1;
         if (!c1 && d <= d1) {
            c1 = true;
            tag = 1;
         }

         if (!c2 && d <= d2) {
            c2 = true;
            tag = 2;
         }

         raw.add(new double[]{(double)this.cx + this.vdx * d + pxv * off, (double)this.cz + this.vdz * d + pzv * off, (double)tag});
      }

      int steps = (int)(4.0 * (dTop + dCol));

      for (int i = 0; i <= steps; i++) {
         double t = (double)i / (double)steps;
         double d = dTop + (dCol - dTop) * t;
         double a = this.angV + (this.angA + this.bend(0, d) - this.angV) * t;
         raw.add(new double[]{(double)this.cx + Math.cos(a) * d, (double)this.cz + Math.sin(a) * d, i == steps / 2 ? 3.0 : (double)(i == steps ? 10 : -1)});
      }

      boolean c4 = false;
      boolean bal = false;

      for (double d = dCol; d >= 0.0; d -= 0.25) {
         int tagx = -1;
         if (!c4 && d <= 530.0 * this.sc) {
            c4 = true;
            tagx = 4;
         }

         if (!bal && d <= 308.0 * this.sc) {
            bal = true;
            tagx = 5;
         }

         double a = this.angA + this.bend(0, d);
         raw.add(new double[]{(double)this.cx + Math.cos(a) * d, (double)this.cz + Math.sin(a) * d, (double)tagx});
      }

      raw.add(new double[]{(double)this.cx, (double)this.cz, -1.0});
      double[] xs = new double[raw.size() + 1];
      double[] zs = new double[raw.size() + 1];
      int[] marks = new int[11];
      int count = 0;
      double lx = raw.get(0)[0];
      double lz = raw.get(0)[1];
      xs[count] = lx;
      zs[count] = lz;
      count++;

      for (double[] p : raw) {
         if (Math.hypot(p[0] - lx, p[1] - lz) >= 1.0) {
            lx = p[0];
            lz = p[1];
            xs[count] = lx;
            zs[count] = lz;
            count++;
         }

         if (p[2] >= 0.0) {
            marks[(int)p[2]] = count - 1;
         }
      }

      xs[count] = (double)this.cx;
      zs[count] = (double)this.cz;
      this.n = ++count;
      this.px = Arrays.copyOf(xs, this.n);
      this.pz = Arrays.copyOf(zs, this.n);
      this.ridgeStart = marks[10];
      int[] g = new int[this.n];
      Mountain.Col c = new Mountain.Col();

      for (int i = 0; i < this.n; i++) {
         this.macro(this.px[i], this.pz[i], c);
         g[i] = (int)Math.round(c.smooth);
      }

      int[] cIdx = new int[]{6, marks[1], marks[2], marks[3], marks[4], marks[5], this.n - 1};
      int[] cRad = new int[]{10, 9, 9, 7, 9, 4, 4};
      boolean[] flat = new boolean[this.n];
      boolean[] keep = new boolean[this.n];

      for (int k = 0; k < cIdx.length; k++) {
         this.markFlat(flat, cIdx[k], cRad[k] + 5);
         this.markFlat(keep, cIdx[k], cRad[k] + 12);
      }

      int fs = marks[2] + 16;
      int fe = marks[5] - 14;
      boolean faceOk = fs + 100 < fe && fe > marks[4] + 30 && fs < marks[3] - 30;
      this.faceStart = faceOk ? fs : -1;
      this.faceEnd = faceOk ? fe : -1;
      if (faceOk) {
         this.markFlat(flat, fs, 5);
         this.markFlat(flat, fe, 6);
         this.markFlat(keep, fs, 14);
         this.markFlat(keep, fe, 16);
      }

      this.secAt = new byte[this.n];
      this.secP = new float[this.n];
      int[] secTy = new int[this.n];
      this.planSections(g, keep, secTy, marks[2] + 20);
      this.ty = new int[this.n];
      int lastJump = -99;

      for (int i = 0; i < this.n; i++) {
         if (i == 0) {
            this.ty[i] = g[i];
         } else {
            int prev = this.ty[i - 1];
            int target = secTy[i] != 0 ? secTy[i] : g[i];
            int diff = target - prev;
            if (flat[i] && flat[i - 1]) {
               this.ty[i] = prev;
            } else if (Math.abs(diff) <= 1) {
               this.ty[i] = target;
            } else if (Math.abs(diff) >= 6 && i - lastJump >= 4) {
               this.ty[i] = prev + Math.max(-14, Math.min(14, diff));
               lastJump = i;
            } else {
               this.ty[i] = prev;
            }
         }
      }

      this.addCamp("camp.megamountain.base", 0, 6, 10);
      this.addCamp("camp.megamountain.camp_1", 1, marks[1], 9);
      this.addCamp("camp.megamountain.camp_2", 1, marks[2], 9);
      this.addCamp("camp.megamountain.camp_3", 2, marks[3], 7);
      this.addCamp("camp.megamountain.camp_4", 1, marks[4], 9);
      this.addCamp("camp.megamountain.balcony", 3, marks[5], 4);
      this.addCamp("camp.megamountain.summit", 4, this.n - 1, 4);
      this.deathZoneY = this.camps.get(4).y() - 4;
      this.indexRoute();
   }

   private void indexRoute() {
      HashMap<Long, ArrayList<Integer>> tmp = new HashMap<>();

      for (int ix = 0; ix < this.n; ix++) {
         addToIndex(tmp, this.px[ix], this.pz[ix], ix);
      }

      tmp.forEach((k, v) -> this.index.put(k, v.stream().mapToInt(Integer::intValue).toArray()));
   }

   private static void addToIndex(HashMap<Long, ArrayList<Integer>> tmp, double x, double z, int i) {
      int x0 = (int)Math.floor(x - 11.0) >> 4;
      int x1 = (int)Math.floor(x + 11.0) >> 4;
      int z0 = (int)Math.floor(z - 11.0) >> 4;
      int z1 = (int)Math.floor(z + 11.0) >> 4;

      for (int a = x0; a <= x1; a++) {
         for (int b = z0; b <= z1; b++) {
            tmp.computeIfAbsent(key(a, b), k -> new ArrayList<>()).add(i);
         }
      }
   }

   private double baseDistance(double dirX, double dirZ) {
      if (this.archetype == 9) {
         return 0.945 * this.R;
      } else {
         Mountain.Col c = new Mountain.Col();
         double want = 0.07 * this.H;
         double lo = Math.max(0.62 * this.R, (this.gHi + 0.03) * this.R);
         double found = 0.69 * this.R;

         for (double d = 0.88 * this.R; d > 0.5 * this.R; d -= 4.0) {
            this.macro((double)this.cx + dirX * d, (double)this.cz + dirZ * d, c);
            if (c.smooth - 48.0 >= want) {
               found = d;
               break;
            }
         }

         return Math.min(0.88 * this.R, Math.max(found, lo));
      }
   }

   private void mark(int a, int b, int type, double param) {
      for (int i = a; i < b; i++) {
         this.secAt[i] = (byte)type;
         this.secP[i] = (float)param;
      }
   }

   private void planSections(int[] g, boolean[] keep, int[] secTy, int from) {
      ArrayList<int[]> zones = new ArrayList<>();
      int i = from;

      while (i < this.n - 20) {
         if (keep[i]) {
            i++;
         } else {
            int j = i;

            while (j < this.n - 20 && !keep[j]) {
               j++;
            }

            if (j - i >= 40) {
               zones.add(new int[]{i, j});
            }

            i = j;
         }
      }

      int zid = 0;

      for (int[] z : zones) {
         int slots = z[1] - z[0] > 230 ? 2 : 1;
         int cursor = z[0];

         for (int s = 0; s < slots; s++) {
            int salt = zid * 8 + s;
            if (!(this.rnd(200 + salt) < 0.2)) {
               int lo = cursor + 3;
               int hi = z[1] - 3;
               boolean ridge = lo >= this.ridgeStart;
               int[] order = ridge ? new int[]{3, 3, 3, 3, 2, 2, 5, 5, 4} : new int[]{2, 2, 2, 4, 4, 4, 5, 5};
               int first = (int)(this.rnd(210 + salt) * (double)order.length);

               for (int q = 0; q < order.length; q++) {
                  int end = this.place(order[(first + q) % order.length], lo, hi, g, secTy, salt);
                  if (end > 0) {
                     cursor = end + 12;
                     break;
                  }
               }
            }
         }

         zid++;
      }
   }

   private int place(int type, int lo, int hi, int[] g, int[] secTy, int salt) {
      int span = hi - lo;
      if (span < 30) {
         return -1;
      } else if (type != 3 && type != 4) {
         if (type == 2) {
            int len = Math.min(span, 40 + (int)(this.rnd(320 + salt) * 40.0));

            for (int attempt = 0; attempt < 6; attempt++) {
               int a = lo + (int)(this.rnd(330 + salt * 6 + attempt) * (double)(span - len + 1));
               int b = a + len;
               int rise = g[b - 1] - g[a];
               int kmin = (rise + 11) / 12;
               int kmax = Math.min(rise / 6, len / 6 - 1);
               if (rise >= 12 && kmin <= kmax) {
                  int k = Math.max(kmin, Math.min(kmax, (int)Math.round((double)rise / 8.0)));
                  int[] jump = new int[k];
                  Arrays.fill(jump, 6);
                  int rem = rise - 6 * k;

                  for (int q = 0; rem > 0; q++) {
                     int j = (int)((Noise.hash(this.seed + 340L, q, salt) >>> 8) % (long)k);
                     if (jump[j] < 12) {
                        jump[j]++;
                        rem--;
                     }
                  }

                  rem = g[a];
                  int next = 0;
                  int at = a + len / (k + 1);

                  for (int p = a; p < b; p++) {
                     if (next < k && p >= at) {
                        rem += jump[next++];
                        at = a + len * (next + 1) / (k + 1);
                     }

                     secTy[p] = rem;
                  }

                  this.mark(a, b, 2, 0.0);
                  return b;
               }
            }

            return -1;
         } else {
            int off = (int)(this.rnd(350 + salt) * 10.0);

            for (int a = lo + off; a + 26 < hi; a += 3) {
               for (int len = 16; len <= 24; len += 4) {
                  int rise = g[a + len] - g[a];
                  if (rise >= 9 && rise <= 16) {
                     int mid = a + len / 2;

                     for (int p = a; p < a + len; p++) {
                        secTy[p] = g[a] + (p >= mid ? rise : 0);
                     }

                     this.mark(a, a + len, 5, 0.0);
                     return a + len;
                  }
               }
            }

            return -1;
         }
      } else {
         int lenx = type == 3 ? 30 + (int)(this.rnd(300 + salt) * 50.0) : 40 + (int)(this.rnd(305 + salt) * 50.0);
         lenx = Math.min(lenx, span);
         int a = lo + (int)(this.rnd(310 + salt) * (double)(span - lenx + 1));
         this.mark(a, a + lenx, type, 6.0 + 5.0 * this.rnd(315 + salt));
         return a + lenx;
      }
   }

   private boolean buildFace() {
      int sIdx = this.faceStart;
      int eIdx = this.faceEnd;
      if (sIdx < 0) {
         return false;
      } else {
         int rise = this.ty[eIdx] - this.ty[sIdx];
         if (rise < 40) {
            return false;
         } else {
            double sx = this.px[sIdx];
            double sz = this.pz[sIdx];
            double ex = this.px[eIdx];
            double ez = this.pz[eIdx];
            double len = Math.hypot(ex - sx, ez - sz);
            double nx = -(ez - sz) / len;
            double nz = (ex - sx) / len;
            int kMin = (rise + 15) / 16;
            int need = 34 + 4 * (kMin - 1) + 8;
            double sign0 = this.rnd(500) < 0.5 ? 1.0 : -1.0;
            double[] bulges = new double[]{0.0, 0.1, 0.2, 0.32, 0.45};
            double[] meander = new double[]{0.0, 0.07, 0.14};

            for (int mi = 0; mi < meander.length; mi++) {
               for (int bi = 0; bi < bulges.length; bi++) {
                  for (int si = 0; si < 2; si++) {
                     double sgn = si == 0 ? sign0 : -sign0;
                     double bulge = bulges[bi] * len * sgn;
                     double mean = meander[mi] * len;
                     double ph = this.rnd(501) * 6.28;
                     int m = (int)(len * 8.0);
                     double[] qx = new double[m + 1];
                     double[] qz = new double[m + 1];
                     double[] arc = new double[m + 1];

                     for (int j = 0; j <= m; j++) {
                        double t = (double)j / (double)m;
                        double off = bulge * Math.sin(Math.PI * t) + mean * Math.sin((Math.PI * 5) * t + ph) * Math.sin(Math.PI * t);
                        qx[j] = sx + (ex - sx) * t + nx * off;
                        qz[j] = sz + (ez - sz) * t + nz * off;
                        if (j > 0) {
                           arc[j] = arc[j - 1] + Math.hypot(qx[j] - qx[j - 1], qz[j] - qz[j - 1]);
                        }
                     }

                     int cnt = (int)Math.round(arc[m]) + 1;
                     if (cnt >= need) {
                        double[] fx = new double[cnt];
                        double[] fz = new double[cnt];
                        int k = 0;

                        for (int jx = 0; k < cnt; k++) {
                           double want = arc[m] * (double)k / (double)(cnt - 1);

                           while (jx < m - 1 && arc[jx + 1] < want) {
                              jx++;
                           }

                           double f = arc[jx + 1] > arc[jx] ? (want - arc[jx]) / (arc[jx + 1] - arc[jx]) : 0.0;
                           fx[k] = qx[jx] + (qx[jx + 1] - qx[jx]) * f;
                           fz[k] = qz[jx] + (qz[jx + 1] - qz[jx]) * f;
                        }

                        if (this.faceClear(fx, fz, cnt) && this.planFace(fx, fz, cnt, rise, kMin)) {
                           return true;
                        }
                     }
                  }
               }
            }

            return false;
         }
      }
   }

   private boolean faceClear(double[] fx, double[] fz, int cnt) {
      for (int k = 0; k < cnt; k++) {
         if (Math.hypot(fx[k] - (double)this.cx, fz[k] - (double)this.cz) > 0.9 * this.R) {
            return false;
         }

         for (int l = k + 15; l < cnt; l++) {
            double dx = fx[k] - fx[l];
            double dz = fz[k] - fz[l];
            if (dx * dx + dz * dz < 64.0) {
               return false;
            }
         }

         double need = Math.min(9.0, 0.3 * (double)Math.min(k, cnt - 1 - k));
         double best = 1.0E9;

         for (int j = 0; j < this.n; j++) {
            double dx = fx[k] - this.px[j];
            double dz = fz[k] - this.pz[j];
            double q = dx * dx + dz * dz;
            if (q < best) {
               best = q;
            }
         }

         if (Math.sqrt(best) < need) {
            return false;
         }

         for (Mountain.Camp cp : this.camps) {
            if (Math.hypot(fx[k] - (double)cp.x(), fz[k] - (double)cp.z()) < (double)(cp.radius() + 4)) {
               return false;
            }
         }
      }

      return true;
   }

   private boolean planFace(double[] fx, double[] fz, int cnt, int rise, int kMin) {
      int base = this.ty[this.faceStart];
      int k = Math.max(kMin, Math.min(rise / 8, (int)Math.round((double)rise / 12.0)));
      int[] jump = new int[k];
      Arrays.fill(jump, 8);
      int rem = rise - 8 * k;

      for (int q = 0; rem > 0; q++) {
         int j = (int)((Noise.hash(this.seed + 510L, q, 0) >>> 8) % (long)k);
         if (jump[j] < 16) {
            jump[j]++;
            rem--;
         }
      }

      Mountain.Col c = new Mountain.Col();
      double[] nat = new double[cnt];

      for (int i = 0; i < cnt; i++) {
         this.macro(fx[i], fz[i], c);
         nat[i] = c.smooth;
      }

      double[] env = new double[cnt];
      double run = -1.0E9;

      for (int i = 0; i < cnt; i++) {
         double s = 0.0;
         int w = 0;

         for (int j = Math.max(0, i - 5); j <= Math.min(cnt - 1, i + 5); j++) {
            s += nat[j];
            w++;
         }

         run = Math.max(run, s / (double)w);
         env[i] = run;
      }

      boolean[] bivy = new boolean[k + 1];
      int nb = k >= 14 ? 3 : (k >= 6 ? 2 : (k >= 3 ? 1 : 0));

      for (int b = 1; b <= nb; b++) {
         bivy[Math.max(1, Math.min(k - 1, (int)Math.round((double)(k * b) / ((double)nb + 1.0))))] = true;
      }

      int[] minLen = new int[k + 1];

      for (int j = 0; j <= k; j++) {
         minLen[j] = j == 0 ? 18 : (j == k ? 16 : (bivy[j] ? 8 : 4));
      }

      int[] p = new int[k + 2];
      p[0] = 0;
      p[k + 1] = cnt;
      int level = base;

      for (int j = 1; j <= k; j++) {
         double th = (double)level + (double)jump[j - 1] / 2.0;
         level += jump[j - 1];
         int at = cnt;

         for (int i = 0; i < cnt; i++) {
            if (env[i] >= th) {
               at = i;
               break;
            }
         }

         p[j] = at;
      }

      for (int j = 1; j <= k; j++) {
         p[j] = Math.max(p[j], p[j - 1] + minLen[j - 1]);
      }

      p[k] = Math.min(p[k], cnt - minLen[k]);

      for (int j = k - 1; j >= 1; j--) {
         p[j] = Math.min(p[j], p[j + 1] - minLen[j]);
      }

      if (p[1] < minLen[0]) {
         return false;
      } else {
         this.fn = cnt;
         this.fpx = fx;
         this.fpz = fz;
         this.fty = new int[cnt];
         this.ffw = new double[cnt];
         level = base;

         for (int j = 0; j <= k; j++) {
            for (int ix = p[j]; ix < p[j + 1]; ix++) {
               this.fty[ix] = level;
               this.ffw[ix] = bivy[j] ? 3.2 : 1.5;
            }

            if (j < k) {
               level += jump[j];
            }
         }

         HashMap<Long, ArrayList<Integer>> tmp = new HashMap<>();

         for (int ix = 0; ix < cnt; ix++) {
            addToIndex(tmp, fx[ix], fz[ix], ix);
         }

         tmp.forEach((key, v) -> this.fidx.put(key, v.stream().mapToInt(Integer::intValue).toArray()));
         int[] s0 = this.signSpot(this.faceStart);
         this.faceCamps
            .add(
               new Mountain.Camp(
                  "camp.megamountain.direct",
                  6,
                  this.faceStart,
                  s0 == null ? (int)Math.round(this.px[this.faceStart]) : s0[0],
                  s0 == null ? (int)Math.round(this.pz[this.faceStart]) : s0[1],
                  s0 == null ? this.ty[this.faceStart] : s0[2],
                  1
               )
            );
         int nbv = 0;

         for (int j = 1; j < k; j++) {
            if (bivy[j]) {
               int mid = (p[j] + p[j + 1] - 1) / 2;
               this.faceCamps
                  .add(
                     new Mountain.Camp(
                        "camp.megamountain.bivouac|" + "I".repeat(++nbv), 5, mid, (int)Math.round(fx[mid]), (int)Math.round(fz[mid]), this.fty[mid], 3
                     )
                  );
            }
         }

         int[] s1 = this.signSpot(this.faceEnd);
         this.faceCamps
            .add(
               new Mountain.Camp(
                  "camp.megamountain.direct_top",
                  6,
                  this.faceEnd,
                  s1 == null ? (int)Math.round(this.px[this.faceEnd]) : s1[0],
                  s1 == null ? (int)Math.round(this.pz[this.faceEnd]) : s1[1],
                  s1 == null ? this.ty[this.faceEnd] : s1[2],
                  1
               )
            );
         return true;
      }
   }

   private int[] signSpot(int i) {
      Mountain.Col c = new Mountain.Col();

      for (int di : new int[]{0, 1, -1, 2, -2, 3, -3}) {
         int j = i + di;
         if (j >= 1 && j < this.n - 1) {
            double tx = this.px[j + 1] - this.px[j - 1];
            double tz = this.pz[j + 1] - this.pz[j - 1];
            double l = Math.hypot(tx, tz);
            if (!(l < 1.0E-6)) {
               for (int sgn = 1; sgn >= -1; sgn -= 2) {
                  int x = (int)Math.round(this.px[j] - (double)sgn * tz / l);
                  int z = (int)Math.round(this.pz[j] + (double)sgn * tx / l);
                  this.column(x, z, c);
                  if (c.trail && c.crev == 0 && c.camp < 0 && c.top == this.ty[j]) {
                     return new int[]{x, z, c.top};
                  }
               }
            }
         }
      }

      return null;
   }

   private void buildExtras() {
      Mountain.Col c = new Mountain.Col();
      int a = -1;
      int b = -1;

      for (int i = 0; i < this.n && i < this.camps.get(2).idx(); i++) {
         this.column((int)Math.round(this.px[i]), (int)Math.round(this.pz[i]), c);
         if (c.serac) {
            if (a < 0) {
               a = i;
            }

            b = i;
         }
      }

      ArrayList<int[]> found = new ArrayList<>();
      if (a >= 0 && b - a >= 12) {
         this.mark(a, b + 1, 1, 0.0);
         found.add(new int[]{a, b + 1, 1});
      }

      boolean[] seen = new boolean[this.n];

      for (int ix = 1; ix < this.n; ix++) {
         int s = this.secAt[ix];
         if (s != 0 && s != 1 && !seen[ix]) {
            int e;
            for (e = ix; e < this.n && this.secAt[e] == s; e++) {
               seen[e] = true;
            }

            found.add(new int[]{ix, e, s});
         }
      }

      this.buildFace();
      found.sort((p, q) -> Integer.compare(p[0], q[0]));

      for (int[] f : found) {
         String name = switch (f[2]) {
            case 1 -> "section.megamountain.icefall";
            case 2 -> "section.megamountain.rock_band";
            case 3 -> "section.megamountain.knife_edge";
            case 4 -> "section.megamountain.couloir";
            default -> "section.megamountain.step";
            case 6 -> "section.megamountain.wall";
         };
         int[] spot = null;

         for (int ixx = f[0] + 3; ixx < f[1] - 3 && spot == null && f[2] != 6; ixx++) {
            spot = this.signSpot(ixx);
         }

         for (int ixx = f[0] - 2; ixx > f[0] - 9 && spot == null && f[2] == 6; ixx--) {
            spot = this.signSpot(ixx);
         }

         this.sections
            .add(
               spot == null
                  ? new Mountain.Section(name, f[2], f[0], f[1], Integer.MIN_VALUE, 0, 0)
                  : new Mountain.Section(name, f[2], f[0], f[1], spot[0], spot[1], spot[2])
            );
      }

      this.buildTarns();
      this.buildCairns();
   }

   private void buildTarns() {
      Mountain.Col c = new Mountain.Col();
      double lowU = Math.max(0.5, this.gHi + 0.04);

      for (int t = 0; t < 60 && this.tarns.size() < 3; t++) {
         double ang = this.rnd(600 + t * 4) * Math.PI * 2.0;
         double u = lowU + (0.93 - lowU) * this.rnd(601 + t * 4);
         int x = (int)Math.round((double)this.cx + Math.cos(ang) * u * this.R);
         int z = (int)Math.round((double)this.cz + Math.sin(ang) * u * this.R);
         int r = 7 + (int)(this.rnd(602 + t * 4) * 10.0);
         this.column(x, z, c);
         if (c.inside && !c.glacier && c.crev <= 0 && c.top >= 66 && !(Math.max(c.k0, c.kOther) > 0.3)) {
            int level = c.top - 1;
            int lo = c.top;
            int hi = c.top;
            boolean ok = true;

            for (int q = 0; q < 8 && ok; q++) {
               double a2 = (double)q * Math.PI / 4.0;
               this.column((int)Math.round((double)x + Math.cos(a2) * (double)r * 1.5), (int)Math.round((double)z + Math.sin(a2) * (double)r * 1.5), c);
               ok = c.inside && !c.glacier && c.crev == 0 && c.camp < 0;
               lo = Math.min(lo, c.top);
               hi = Math.max(hi, c.top);
            }

            if (ok && hi - lo <= 8) {
               for (int j = 0; j < this.n && ok; j += 3) {
                  ok = Math.hypot(this.px[j] - (double)x, this.pz[j] - (double)z) > (double)(r + 40);
               }

               for (Mountain.Camp cp : this.camps) {
                  ok &= Math.hypot((double)(cp.x() - x), (double)(cp.z() - z)) > (double)(r + 60);
               }

               for (Mountain.Tarn o : this.tarns) {
                  ok &= Math.hypot((double)(o.x() - x), (double)(o.z() - z)) > (double)(r + o.r() + 30);
               }

               if (ok) {
                  this.tarns.add(new Mountain.Tarn(x, z, r, level, 3 + r / 6, level > 100 || this.rnd(603 + t) < 0.4));
               }
            }
         }
      }
   }

   private void buildCairns() {
      Mountain.Col c = new Mountain.Col();
      double walked = 30.0;

      for (int i = this.camps.get(0).idx() + 12; i < this.n - 25; i++) {
         walked += Math.hypot(this.px[i] - this.px[i - 1], this.pz[i] - this.pz[i - 1]);
         if (!(walked < (this.archetype == 9 ? 150.0 : 55.0))) {
            boolean ok = this.secAt[i] != 3 && Math.abs(this.ty[i + 5] - this.ty[i - 5]) <= (this.archetype == 9 ? 7 : 3);

            for (Mountain.Camp k : this.camps) {
               ok &= Math.hypot(this.px[i] - (double)k.x(), this.pz[i] - (double)k.z()) > (double)(k.radius() + 16);
            }

            for (Mountain.Section s : this.sections) {
               ok &= s.x() == Integer.MIN_VALUE || Math.hypot(this.px[i] - (double)s.x(), this.pz[i] - (double)s.z()) > 8.0;
            }

            if (ok) {
               double tx = this.px[i + 3] - this.px[i - 3];
               double tz = this.pz[i + 3] - this.pz[i - 3];
               int ax = Math.abs(tz) > Math.abs(tx) ? 1 : 0;
               int az = 1 - ax;
               int x = (int)Math.round(this.px[i]);
               int z = (int)Math.round(this.pz[i]);

               for (int s = -3; s <= 3 && ok; s += 3) {
                  this.column(x + ax * s, z + az * s, c);
                  ok = c.crev == 0 && c.camp < 0 && !c.face && c.water == 0 && (s == 0 ? c.trail && c.top == this.ty[i] : Math.abs(c.top - this.ty[i]) <= 2);
               }

               if (ok) {
                  this.cairns.add(new Mountain.Cairn(x, z, this.ty[i], ax, az));
                  walked = 0.0;
               }
            }
         }
      }
   }

   public synchronized List<Mountain.Cave> caves() {
      if (this.caves != null) {
         return this.caves;
      } else if (this.archetype == 9) {
         return this.caves = List.of();
      } else {
         ArrayList<Mountain.Cave> out = new ArrayList<>();
         Mountain.Col c = new Mountain.Col();
         int[][] dirs = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
         double walked = 50.0;

         for (int i = this.camps.get(0).idx() + 20; i < this.n - 30; i++) {
            walked += Math.hypot(this.px[i] - this.px[i - 1], this.pz[i] - this.pz[i - 1]);
            if (!(walked < 75.0) && this.ty[i] >= 130) {
               int x = (int)Math.round(this.px[i]);
               int z = (int)Math.round(this.pz[i]);
               int y = this.ty[i];
               boolean nearCamp = false;

               for (Mountain.Camp k : this.camps) {
                  nearCamp |= Math.hypot((double)(x - k.x()), (double)(z - k.z())) < (double)(k.radius() + 24);
               }

               if (!nearCamp) {
                  this.column(x, z, c);
                  if (c.trail && c.crev <= 0 && c.top == y) {
                     Mountain.Cave best = null;

                     for (int pass = 0; pass < 2 && best == null; pass++) {
                        for (int len = pass == 0 ? 2 : 6; len <= (pass == 0 ? 16 : 12) && best == null; len++) {
                           for (int[] d : dirs) {
                              Mountain.Cave cave = new Mountain.Cave(x, z, y, d[0], d[1], len, pass == 1);
                              if (this.fits(cave, c)) {
                                 best = cave;
                                 break;
                              }
                           }
                        }
                     }

                     if (best != null) {
                        out.add(best);
                        walked = 0.0;
                     }
                  }
               }
            }
         }

         return this.caves = out;
      }
   }

   private boolean fits(Mountain.Cave cave, Mountain.Col c) {
      for (int k = 1; k <= cave.len() + 1; k++) {
         for (int s = -1; s <= 1; s++) {
            int px = cave.x() + cave.dx() * k + cave.dz() * s;
            int pz = cave.z() + cave.dz() * k + cave.dx() * s;
            this.column(px, pz, c);
            if (!c.inside || c.crev > 0 || c.camp >= 0 || c.serac || c.face || c.water > 0 || k >= 2 && c.trail) {
               return false;
            }

            if (c.top < cave.floor(px, pz) + (k >= 3 ? 2 : 0)) {
               return false;
            }
         }
      }

      int r = 5;

      for (int ax = -r; ax <= r; ax++) {
         for (int az = -r; az <= r; az++) {
            if (ax * ax + az * az <= r * r) {
               this.column(cave.chamberX() + ax, cave.chamberZ() + az, c);
               if (!c.inside || c.crev > 0 || c.camp >= 0 || c.face || c.water > 0 || c.td < 3.0 || c.top < cave.chamberY() + 6) {
                  return false;
               }
            }
         }
      }

      return true;
   }

   private void addCamp(String name, int type, int idx, int radius) {
      this.camps.add(new Mountain.Camp(name, type, idx, (int)Math.round(this.px[idx]), (int)Math.round(this.pz[idx]), this.ty[idx], radius));
   }

   public static record Cairn(int x, int z, int y, int ax, int az) {
   }

   public static record Camp(String name, int type, int idx, int x, int z, int y, int radius) {
      public String key() {
         int i = this.name.indexOf(124);
         return i < 0 ? this.name : this.name.substring(0, i);
      }

      public String[] args() {
         int i = this.name.indexOf(124);
         return i < 0 ? new String[0] : new String[]{this.name.substring(i + 1)};
      }
   }

   public static record Cave(int x, int z, int y, int dx, int dz, int len, boolean drop) {
      public static final int CHAMBER_R = 3;

      public int chamberX() {
         return this.x + this.dx * (this.len + 3);
      }

      public int chamberZ() {
         return this.z + this.dz * (this.len + 3);
      }

      public int chamberY() {
         return this.drop ? this.y - this.len : this.y;
      }

      public int along(int px, int pz) {
         return (px - this.x) * this.dx + (pz - this.z) * this.dz;
      }

      public int floor(int px, int pz) {
         int along = this.along(px, pz);
         int across = Math.abs((px - this.x) * this.dz - (pz - this.z) * this.dx);
         if (along >= 1 && along <= this.len + 1 && across <= 1) {
            return this.drop ? this.y - Math.min(along, this.len) : this.y;
         } else {
            return Math.hypot((double)(px - this.chamberX()), (double)(pz - this.chamberZ())) <= 3.5 ? this.chamberY() : Integer.MIN_VALUE;
         }
      }

      public int headroom(int px, int pz) {
         return Math.hypot((double)(px - this.chamberX()), (double)(pz - this.chamberZ())) <= 2.0 ? 4 : 3;
      }
   }

   public static final class Col {
      public int top;
      public int lidY;
      public int crev;
      public int ti;
      public int camp;
      public int sect;
      public int water;
      public int ice;
      public double td;
      public double side;
      public double u;
      public double m;
      public double k0;
      public double kOther;
      public double smooth;
      public double gap;
      public double free;
      public double wx;
      public double wz;
      public boolean trail;
      public boolean glacier;
      public boolean serac;
      public boolean lid;
      public boolean inside;
      public boolean face;
      public boolean faceLedge;
      public boolean frozen;
      public int lava;
      public boolean vent;
      public boolean hot;
      double rough;
      boolean icy;
      double cone;
      double q;
      double foot;
      int fi;
      double fd;

      public boolean routeCell() {
         return (this.trail || this.camp >= 0) && this.crev == 0;
      }
   }

   public static record Peril(
      double avalanche,
      double rockfall,
      double icefall,
      double storm,
      double looseRock,
      double looseIce,
      int chill,
      double crevasse,
      double gas,
      double bombs,
      int grade,
      double score,
      List<String> dangers
   ) {
   }

   public static record Section(String name, int type, int from, int to, int x, int z, int y) {
   }

   public static record Tarn(int x, int z, int r, int level, int depth, boolean frozen) {
   }
}
