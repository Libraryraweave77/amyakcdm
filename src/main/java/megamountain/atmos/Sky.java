package megamountain.atmos;

import megamountain.Weather;
import megamountain.shape.Mountain;
import megamountain.shape.Noise;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;

/**
 * The state of the air over one mountain. It is a pure function of the mountain, the clock and the vanilla weather, so
 * the server never stores it and every player on the mountain is told the same thing; everything a single player feels
 * (temperature at their height, whether they stand inside the cloud, what falls on them) is derived from it locally.
 */
public final class Sky {
   public static final int RAIN = 0;
   public static final int SLEET = 1;
   public static final int SNOW = 2;
   /** Mountain the state belongs to: summit column and heights, so clients can place clouds without the shape. */
   public int cx;
   public int cz;
   public int peakY;
   public int snowline;
   public int mode;
   /** Air temperature at sea level in degrees C. */
   public float temp;
   public float humidity;
   /** Deviation from standard sea-level pressure in hPa. */
   public float pressure;
   public float wind;
   public float windAngle;
   /** The cloud deck the mountain stands in: where it starts, where it ends and how closed it is. */
   public float deckBase;
   public float deckTop;
   public float deckCover;
   /** Cloud above the deck, which is what darkens the sky for somebody standing over the deck. */
   public float highCover;
   /** Thin ice cloud ahead of a front: the cause of halos. */
   public float cirrus;
   public float precip;
   public float storm;
   public float aurora;
   public float meteors;

   private static volatile int forcedEvent;
   private static volatile long forcedEventUntil;

   /** 1 = aurora, 2 = meteor shower, 0 = none; lasts until the given game time. */
   public static void forceEvent(int kind, long until) {
      forcedEvent = kind;
      forcedEventUntil = until;
   }

   private static float smooth(float v) {
      v = Mth.clamp(v, 0.0F, 1.0F);
      return v * v * (3.0F - 2.0F * v);
   }

   private static float unit(long seed, long a, int b) {
      return (float)Noise.unit(Noise.hash(seed, (int)a, b));
   }

   /** Smooth value noise over time: one random value per period, eased between neighbours. */
   private static float drift(long seed, long time, int period, int salt) {
      long i = Math.floorDiv(time, (long)period);
      float f = smooth((float)Math.floorMod(time, (long)period) / (float)period);
      return Mth.lerp(f, unit(seed, i, salt), unit(seed, i + 1L, salt));
   }

   // cover, precipitation, wind, humidity, pressure for CLEAR, WIND, SNOW, BLIZZARD
   private static final float[][] KIND = new float[][]{
      {0.1F, 0.0F, 0.15F, 0.3F, 8.0F}, {0.3F, 0.0F, 0.75F, 0.4F, -3.0F}, {0.85F, 0.55F, 0.35F, 0.88F, -9.0F}, {1.0F, 1.0F, 1.0F, 0.97F, -24.0F}
   };

   /**
    * @param dayTime  time of day, 0..23999, 6000 = noon
    * @param rain     vanilla rain level, only used when the weather mode lets vanilla weather in
    * @param thunder  vanilla thunder level
    */
   public static Sky compute(Mountain m, int snowline, long time, long dayTime, float rain, float thunder, int mode, Sky s) {
      s.cx = m.cx;
      s.cz = m.cz;
      s.peakY = m.peakY;
      s.snowline = snowline;
      s.mode = mode;
      // the hazards run on the coarse weather of each slot; the air eases from one slot to the next around the change
      float f = (float)Math.floorMod(time, 6000L) / 6000.0F;
      Weather now = Weather.at(m, time);
      Weather other = Weather.at(m, f < 0.5F ? time - 6000L : time + 6000L);
      float t = f < 0.5F ? 0.5F - f : f - 0.5F;
      float k = smooth(smooth(t));
      float[] a = KIND[now.ordinal()];
      float[] b = KIND[other.ordinal()];
      float cover = Mth.lerp(k, a[0], b[0]);
      s.precip = Mth.lerp(k, a[1], b[1]);
      s.wind = Mth.lerp(k, a[2], b[2]);
      s.humidity = Mth.lerp(k, a[3], b[3]);
      s.pressure = Mth.lerp(k, a[4], b[4]);
      long slot = Math.floorDiv(time, 6000L);
      // no two fine days are the same: fair-weather cloud, gustiness and dampness wander slowly
      float wander = drift(m.seed + 31L, time, 2400, 11);
      cover = Mth.clamp(cover + (wander - 0.35F) * 0.45F * (1.0F - s.precip), 0.0F, 1.0F);
      s.wind = Mth.clamp(s.wind + (drift(m.seed + 32L, time, 900, 12) - 0.5F) * 0.3F, 0.02F, 1.0F);
      s.humidity = Mth.clamp(s.humidity + (drift(m.seed + 33L, time, 3600, 13) - 0.5F) * 0.3F, 0.05F, 1.0F);
      s.pressure += (drift(m.seed + 34L, time, 5000, 14) - 0.5F) * 6.0F;
      if (mode == 1) {
         s.precip = Math.max(s.precip, rain * 0.6F);
         cover = Math.max(cover, rain * 0.85F);
         s.humidity = Math.max(s.humidity, rain * 0.9F);
      }

      s.storm = Mth.clamp(Math.max((s.precip - 0.6F) * 2.5F, mode == 1 ? thunder : 0.0F), 0.0F, 1.0F);
      s.windAngle = (float)Weather.windAngle(m, time) + (drift(m.seed + 35L, time, 1500, 15) - 0.5F) * 0.5F;
      // a front announces itself: ice cloud spreads over a still fine sky while the next slot is already bad
      Weather next = Weather.at(m, time + 6000L);
      boolean worsening = next.ordinal() >= 2 && now.ordinal() < 2;
      s.cirrus = Mth.clamp((worsening ? 0.35F + 0.65F * f : 0.0F) + Math.max(0.0F, drift(m.seed + 36L, time, 7000, 16) - 0.72F) * 2.5F, 0.0F, 1.0F)
         * (1.0F - s.precip);
      float span = (float)(m.peakY - snowline);
      boolean night = dayTime > 13000L && dayTime < 23000L;
      // an inversion keeps the cloud low: the valley drowns and the upper mountain stands clear above a white sea
      float inversion = unit(m.seed + 37L, slot, 17);
      boolean sea = inversion < (now == Weather.BLIZZARD ? 0.0F : (now == Weather.SNOW ? 0.3F : (night || dayTime < 2500L ? 0.4F : 0.14F)));
      if (sea && now.ordinal() < 2) {
         // valley cloud under a fine sky
         float lift = dayTime < 6000L ? (float)dayTime / 6000.0F : 0.0F;
         s.deckBase = (float)snowline - 90.0F + lift * 60.0F;
         s.deckTop = s.deckBase + 55.0F + inversion * 120.0F;
         s.deckCover = Mth.clamp(0.9F - Math.max(0.0F, lift - 0.5F) * 1.2F, 0.0F, 1.0F) * (1.0F - k * 0.6F);
         s.highCover = cover * 0.6F;
      } else {
         s.deckBase = (float)snowline - 70.0F + (1.0F - s.humidity) * span * 0.75F;
         float thick = 70.0F + cover * span * (sea ? 0.3F : 0.85F) + s.storm * span;
         s.deckTop = s.deckBase + thick;
         s.deckCover = cover;
         s.highCover = sea ? cover * 0.2F : cover * cover;
      }

      float diurnal = (float)Math.cos((double)(dayTime - 8000L) / 24000.0 * Math.PI * 2.0);
      s.temp = 9.0F + (drift(m.seed + 38L, time, 48000, 18) - 0.5F) * 9.0F + diurnal * 5.5F * (1.0F - 0.6F * cover) - 4.0F * s.precip
         - (float)m.peril.chill() * 2.0F;
      long nightIndex = Math.floorDiv(time - 12000L, 24000L);
      float dark = night ? smooth(Math.min((float)(dayTime - 13000L), (float)(23000L - dayTime)) / 1500.0F) : 0.0F;
      float clear = 1.0F - Math.max(s.highCover, s.cirrus * 0.5F);
      boolean polar = m.archetype == 9;
      float au = unit(m.seed + 39L, nightIndex, 19) < (polar ? 0.3F : 0.12F) ? 0.55F + 0.45F * drift(m.seed + 40L, time, 700, 20) : 0.0F;
      float me = unit(m.seed + 41L, nightIndex, 21) < 0.1F ? 0.5F + 0.5F * drift(m.seed + 42L, time, 1100, 22) : 0.0F;
      int forced = time < forcedEventUntil ? forcedEvent : 0;
      s.aurora = (forced == 1 ? 1.0F : au) * dark * clear;
      s.meteors = (forced == 2 ? 1.0F : me) * dark * clear;
      return s;
   }

   /** Air temperature at a height: a steep lapse up to the snowline, a gentler one in the dry air above it. */
   public float tempAt(double y) {
      float low = (float)Math.min(y, (double)this.snowline) - 63.0F;
      float high = (float)Math.max(0.0, y - (double)this.snowline);
      float lapse = 10.0F / Math.max(60.0F, (float)this.snowline - 63.0F);
      return this.temp - low * lapse - high * 0.028F;
   }

   /** 0..1: how deep inside the cloud deck a height is; the edges are ragged over some twenty blocks. */
   public float inCloud(double y) {
      float edge = 22.0F;
      float in = Math.min(((float)y - this.deckBase) / edge, (this.deckTop - (float)y) / edge);
      return smooth(in) * smooth((this.deckCover - 0.35F) / 0.4F);
   }

   /** What falls at a height: nothing above the deck, and less from a thin or broken one. */
   public float precipAt(double y) {
      return this.precip * smooth((this.deckTop + 10.0F - (float)y) / 30.0F);
   }

   public int precipKind(double y) {
      float t = this.tempAt(y);
      return t > 2.0F ? RAIN : (t > -0.5F ? SLEET : SNOW);
   }

   /** Wind grows with height: the valley is in the lee of everything, the summit ridge in the jet. */
   public float windAt(double y) {
      float h = Mth.clamp(((float)y - 63.0F) / Math.max(100.0F, (float)this.peakY - 63.0F), 0.0F, 1.0F);
      return this.wind * (0.35F + 0.65F * h);
   }

   /** Share of the sky that is closed for somebody at a height. */
   public float overcastAt(double y) {
      float below = smooth((this.deckTop - (float)y) / 30.0F);
      return Math.max(this.highCover, this.deckCover * below);
   }

   public float pressureAt(double y) {
      return (1013.0F + this.pressure) * (float)Math.exp(-(y - 63.0) / 1300.0);
   }

   public void write(FriendlyByteBuf buf) {
      buf.writeVarInt(this.cx);
      buf.writeVarInt(this.cz);
      buf.writeVarInt(this.peakY);
      buf.writeVarInt(this.snowline);
      buf.writeByte(this.mode);
      buf.writeFloat(this.temp);
      buf.writeFloat(this.humidity);
      buf.writeFloat(this.pressure);
      buf.writeFloat(this.wind);
      buf.writeFloat(this.windAngle);
      buf.writeFloat(this.deckBase);
      buf.writeFloat(this.deckTop);
      buf.writeFloat(this.deckCover);
      buf.writeFloat(this.highCover);
      buf.writeFloat(this.cirrus);
      buf.writeFloat(this.precip);
      buf.writeFloat(this.storm);
      buf.writeFloat(this.aurora);
      buf.writeFloat(this.meteors);
   }

   public static Sky read(FriendlyByteBuf buf) {
      Sky s = new Sky();
      s.cx = buf.readVarInt();
      s.cz = buf.readVarInt();
      s.peakY = buf.readVarInt();
      s.snowline = buf.readVarInt();
      s.mode = buf.readByte();
      s.temp = buf.readFloat();
      s.humidity = buf.readFloat();
      s.pressure = buf.readFloat();
      s.wind = buf.readFloat();
      s.windAngle = buf.readFloat();
      s.deckBase = buf.readFloat();
      s.deckTop = buf.readFloat();
      s.deckCover = buf.readFloat();
      s.highCover = buf.readFloat();
      s.cirrus = buf.readFloat();
      s.precip = buf.readFloat();
      s.storm = buf.readFloat();
      s.aurora = buf.readFloat();
      s.meteors = buf.readFloat();
      return s;
   }

   /** Moves this state a step towards another, so a change of weather arrives as a change and not as a cut. */
   public void ease(Sky to, float k) {
      this.cx = to.cx;
      this.cz = to.cz;
      this.peakY = to.peakY;
      this.snowline = to.snowline;
      this.mode = to.mode;
      this.temp += (to.temp - this.temp) * k;
      this.humidity += (to.humidity - this.humidity) * k;
      this.pressure += (to.pressure - this.pressure) * k;
      this.wind += (to.wind - this.wind) * k;
      this.windAngle += (float)Math.IEEEremainder((double)(to.windAngle - this.windAngle), Math.PI * 2.0) * k;
      this.deckBase += (to.deckBase - this.deckBase) * k;
      this.deckTop += (to.deckTop - this.deckTop) * k;
      this.deckCover += (to.deckCover - this.deckCover) * k;
      this.highCover += (to.highCover - this.highCover) * k;
      this.cirrus += (to.cirrus - this.cirrus) * k;
      this.precip += (to.precip - this.precip) * k;
      this.storm += (to.storm - this.storm) * k;
      this.aurora += (to.aurora - this.aurora) * k;
      this.meteors += (to.meteors - this.meteors) * k;
   }

   public void copy(Sky to) {
      this.ease(to, 1.0F);
      this.windAngle = to.windAngle;
   }
}
