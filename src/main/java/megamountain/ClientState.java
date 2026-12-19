package megamountain;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class ClientState {
   public static volatile boolean on;
   public static volatile int weather;
   public static volatile int zone;
   public static volatile int peakY;
   public static volatile int risk;
   public static volatile int accOk;
   public static volatile int resting;
   public static volatile boolean sheltered;
   public static volatile boolean exhausted;
   public static volatile boolean jumpHeld;
   public static float climbForward;
   public static float climbStrafe;
   public static volatile int climbMode;
   public static final Anchor[] grip = new Anchor[2];
   public static final Vec3[] handFrom = new Vec3[2];
   public static final int[] handAt = new int[2];
   public static int lead;
   public static int gripDirty;
   public static final Map<Integer, Anchor[]> remote = new ConcurrentHashMap<>();
   public static final Map<Integer, List<BlockPos>> belay = new ConcurrentHashMap<>();
   public static final Map<Integer, Integer> team = new ConcurrentHashMap<>();
   public static BlockPos ropeTop;
   public static double ropeLen;
   public static boolean hung;
   /** The partner the rope length was last measured to; null while clipped to a piton or untied. */
   public static Integer ropeMate;
   public static boolean ropeEnd;
   public static final Map<Anchor, Long> broken = new ConcurrentHashMap<>();
   public static final Set<Integer> packs = ConcurrentHashMap.newKeySet();
   public static volatile float load;
   public static volatile float limit = 18.0F;
   public static volatile float cap = 100.0F;
   public static volatile float water = 100.0F;
   public static float waterAlpha;
   public static volatile float stamina = 100.0F;
   public static volatile int shake;
   public static volatile float shakeStrength;
   public static volatile int slide;
   public static volatile float slideX;
   public static volatile float slideZ;
   public static boolean sliding;
   public static double slideVx;
   public static double slideVz;
   public static int slideAge;
   public static int slideStill;
   public static int slideAir;
   public static int slideKind;
   public static boolean slidePosed;
   public static boolean arrest;
   public static final int[] injury = new int[3];
   /** Seconds left and grade per body part (see Injuries), which parts are treated, and seconds of bleeding. */
   public static final int[] part = new int[Injuries.PARTS];
   public static final int[] grade = new int[Injuries.PARTS];
   public static int treated;
   public static int bleed;
   /** Free fall: ticks spent falling fast, ticks left tumbling, and the fall speed in blocks a tick. */
   public static int fallTicks;
   public static int tumble;
   public static float fallSpeed;
   /** Walkie-talkie: state (see Radio), channel, signal 0..100, who is heard, and when it last changed. */
   public static int radioState;
   public static int radioChannel;
   public static int radioSignal;
   public static String radioFrom = "";
   public static float staminaShown = 100.0F;
   public static float staminaAlpha;
   public static volatile float windAngle;
   public static float fog;
   public static float wind = 0.15F;
   public static float angle;
   public static boolean exposed;
   public static float altitude;

   private ClientState() {
   }

   public static void apply(Net.MountainSync p) {
      on = p.on();
      weather = p.weather();
      zone = p.zone();
      peakY = p.peakY();
      windAngle = p.windAngle();
      risk = p.risk();
      sheltered = p.sheltered();
      accOk = p.accOk();
   }

   public static void apply(Net.Vitals p) {
      stamina = p.stamina();
      exhausted = p.exhausted();
      resting = p.resting();
      cap = p.cap();
      water = p.water();
      load = p.load();
      limit = p.limit();
   }

   public static void apply(Net.Pack p) {
      if (p.on()) {
         packs.add(p.entity());
      } else {
         packs.remove(p.entity());
      }
   }

   public static void apply(Net.Team p) {
      if (p.partner() < 0) {
         team.remove(p.entity());
      } else {
         team.put(p.entity(), p.partner());
      }
   }

   public static void apply(Net.Lifted p) {
      Climbing.releaseAll();
      hung = false;
      sliding = false;
   }

   public static void apply(Net.Belay p) {
      if (p.chain().isEmpty()) {
         belay.remove(p.entity());
      } else {
         belay.put(p.entity(), p.chain());
      }
   }

   public static void apply(Net.Slide p, Player local) {
      if (p.entity() == local.getId()) {
         sliding = p.on();
         arrest = false;
         if (p.on()) {
            slideVx = (double)p.vx();
            slideVz = (double)p.vz();
            slideAge = 0;
            slideStill = 0;
            slideAir = 0;
         }
      } else if (local.level().getEntity(p.entity()) instanceof Player other) {
         other.setForcedPose(p.on() ? Pose.SWIMMING : null);
      }
   }

   public static void apply(Net.Injuries p) {
      for (int i = 0; i < Injuries.PARTS; i++) {
         part[i] = p.left()[i];
         grade[i] = part[i] > 0 ? p.grades() >> i * 2 & 3 : 0;
      }

      treated = p.treated();
      bleed = p.bleed();
      // what the rest of the client asks: a leg too bad to run on, a head that swims
      int leg = Math.max(grade[Injuries.LEG_L], grade[Injuries.LEG_R]);
      injury[0] = leg >= Injuries.SPRAIN ? Math.max(part[Injuries.LEG_L], part[Injuries.LEG_R]) : 0;
      injury[1] = Math.max(part[Injuries.ARM_L], part[Injuries.ARM_R]);
      injury[2] = grade[Injuries.HEAD] >= Injuries.SPRAIN ? part[Injuries.HEAD] : Math.min(part[Injuries.HEAD], 10);
   }

   public static void apply(Net.Tumble p) {
      tumble = Math.max(tumble, p.ticks());
   }

   public static void apply(Net.Radio p) {
      radioState = p.state();
      radioChannel = p.channel();
      radioSignal = p.signal();
      radioFrom = p.from();
   }

   public static void apply(Net.HoldBroke p) {
      broken.put(p.anchor(), System.currentTimeMillis() + 300000L);

      for (int arm = 0; arm < 2; arm++) {
         if (p.anchor().equals(grip[arm])) {
            grip[arm] = null;
         }
      }
   }

   public static void apply(Net.GripSync p, int localId) {
      if (p.entity() == localId) {
         grip[0] = p.left();
         grip[1] = p.right();
         gripDirty = 0;
      } else if (p.left() == null && p.right() == null) {
         remote.remove(p.entity());
      } else {
         remote.put(p.entity(), new Anchor[]{p.left(), p.right()});
      }
   }

   public static void apply(Net.Cue p) {
      switch (p.kind()) {
         case 0:
            shake = 50;
            shakeStrength = 0.5F;
            break;
         case 1:
            shake = 115;
            shakeStrength = 1.6F;
            slide = 110;
            slideX = p.dx();
            slideZ = p.dz();
            break;
         case 2:
            shake = 45;
            shakeStrength = 0.7F;
            break;
         default:
            shake = 18;
            shakeStrength = 1.2F;
      }
   }

   public static void reset() {
      Hand.reset();
      ropeEnd = false;
      on = false;
      fog = 0.0F;
      Peril.clearWhiteout();
      wind = 0.15F;
      staminaShown = 100.0F;
      stamina = 100.0F;
      exhausted = false;
      resting = 0;
      water = 100.0F;
      cap = 100.0F;
      slide = 0;
      sliding = false;
      arrest = false;
      injury[0] = injury[1] = injury[2] = 0;
      java.util.Arrays.fill(part, 0);
      java.util.Arrays.fill(grade, 0);
      treated = bleed = 0;
      fallTicks = tumble = 0;
      fallSpeed = 0.0F;
      radioState = 0;
      shake = 0;
      risk = 0;
      grip[0] = grip[1] = null;
      gripDirty = 0;
      climbMode = 0;
      remote.clear();
      belay.clear();
      team.clear();
      broken.clear();
      packs.clear();
      load = 0.0F;
      ropeTop = null;
      ropeMate = null;
      hung = false;
   }

   public static Weather weather() {
      return Weather.values()[Math.floorMod(weather, Weather.values().length)];
   }

   public static void tick(double y, boolean sky) {
      exposed = sky;
      if (shake > 0) {
         shake--;
      }

      if (slide > 0) {
         slide--;
      }

      staminaShown = staminaShown + (stamina - staminaShown) * 0.3F;
      staminaAlpha = staminaAlpha + ((!(stamina < 99.5F) && !(cap < 92.0F) && !exhausted ? 0.0F : 1.0F) - staminaAlpha) * 0.12F;
      waterAlpha = waterAlpha + ((water < 60.0F ? 1.0F : 0.0F) - waterAlpha) * 0.12F;
      altitude = (float)Math.max(0.0, Math.min(1.0, (y - 170.0) / 120.0));
      Weather w = weather();
      float shelter = sky ? 1.0F : 0.25F;
      float fogTarget = !on ? 0.0F : altitude * shelter * (w == Weather.BLIZZARD ? 1.0F : (w == Weather.SNOW ? 0.55F : 0.0F));
      float windTarget = !on ? 0.15F : 0.15F + altitude * (w == Weather.BLIZZARD ? 0.85F : (w == Weather.WIND ? 0.6F : (w == Weather.SNOW ? 0.25F : 0.05F)));
      fog = fog + (fogTarget - fog) * 0.02F;
      Peril.easeWhiteout(on);
      wind = wind + (windTarget - wind) * 0.03F;
      float d = (float)Math.IEEEremainder((double)(windAngle - angle), Math.PI * 2);
      angle += d * 0.02F;
   }
}
