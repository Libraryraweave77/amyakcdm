package megamountain.radio;

import java.util.Random;

/**
 * What a cheap handheld set does to a voice: a narrow band, a hard limiter, hiss that rises as the signal fades and,
 * near the edge of range, gaps where the carrier is lost. Works on 48 kHz mono frames.
 */
public final class Dsp {
   private static final float SAMPLE_RATE = 48000.0F;
   private static final float HIGH = 1.0F / (1.0F + 6.2832F * 340.0F / SAMPLE_RATE);
   private static final float LOW = 6.2832F * 2900.0F / SAMPLE_RATE / (1.0F + 6.2832F * 2900.0F / SAMPLE_RATE);
   /** Length of the pieces a fading signal breaks into: 5 ms. */
   private static final int CHUNK = 240;

   private Dsp() {
   }

   public static final class State {
      private final Random random = new Random();
      private float hpIn;
      private float hpOut;
      private float lp1;
      private float lp2;
      private float noise;
      private int gap;
      private float gate = 1.0F;
   }

   public static short[] process(short[] in, float quality, State s) {
      short[] out = new short[in.length];
      float q = Math.max(0.0F, Math.min(1.0F, quality));
      float voice = 0.5F + 0.5F * q;
      float fade = 1.0F - q;
      float hiss = 220.0F + 5200.0F * fade * (float)Math.sqrt((double)fade);

      for (int i = 0; i < in.length; i++) {
         if (i % CHUNK == 0) {
            if (s.gap > 0) {
               s.gap--;
            } else if (q < 0.4F && s.random.nextFloat() < (0.4F - q) * 0.22F) {
               s.gap = 2 + s.random.nextInt(7);
            }
         }

         float want = s.gap > 0 ? 0.08F : 1.0F;
         s.gate += (want - s.gate) * 0.02F;
         float x = (float)in[i];
         float hp = HIGH * (s.hpOut + x - s.hpIn);
         s.hpIn = x;
         s.hpOut = hp;
         s.lp1 += LOW * (hp - s.lp1);
         s.lp2 += LOW * (s.lp1 - s.lp2);
         // band-limited noise, louder in the gaps where the receiver hunts for the carrier
         s.noise += 0.35F * ((s.random.nextFloat() * 2.0F - 1.0F) - s.noise);
         float y = s.lp2 * 2.6F * voice * s.gate + s.noise * hiss * (1.6F - 0.6F * s.gate);
         // the limiter that gives a radio its flat, pressed sound
         y = 24000.0F * (float)Math.tanh((double)(y / 15000.0F));
         out[i] = (short)y;
      }

      return out;
   }

   private static void sine(short[] out, int from, int length, float hz, float volume) {
      for (int i = 0; i < length && from + i < out.length; i++) {
         float edge = Math.min(1.0F, Math.min((float)i, (float)(length - i)) / 200.0F);
         out[from + i] = (short)(Math.sin(6.2832 * (double)hz * (double)i / (double)SAMPLE_RATE) * (double)(volume * edge));
      }
   }

   private static void burst(short[] out, int from, int length, float volume, Random r) {
      float n = 0.0F;

      for (int i = 0; i < length && from + i < out.length; i++) {
         n += 0.4F * ((r.nextFloat() * 2.0F - 1.0F) - n);
         out[from + i] = (short)(n * volume * (1.0F - (float)i / (float)length));
      }
   }

   /** The tones the set makes by itself: roger beep with squelch tail, the refusal of a busy channel, the key click. */
   public static short[] tone(int kind) {
      Random r = new Random(7L);
      short[] out;
      if (kind == megamountain.Radio.TONE_ROGER) {
         out = new short[960 * 12];
         sine(out, 0, 3300, 1050.0F, 5200.0F);
         sine(out, 3500, 3300, 1400.0F, 5200.0F);
         burst(out, 7000, 4500, 5000.0F, r);
      } else if (kind == megamountain.Radio.TONE_BUSY) {
         out = new short[960 * 12];
         sine(out, 0, 4300, 430.0F, 5200.0F);
         sine(out, 5700, 4300, 430.0F, 5200.0F);
      } else {
         out = new short[960 * 3];
         burst(out, 0, 2400, 4200.0F, r);
      }

      return out;
   }
}
