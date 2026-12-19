package megamountain;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * What a fall leaves behind. Six parts of the body each carry one injury of a grade (bruise, sprain, break; for the
 * head daze, concussion, severe concussion) that heals with time and rest, and open wounds bleed until they are
 * bandaged or clot. Each kind costs something different: legs speed and footing, arms and ribs the strength to climb,
 * the head a clear view.
 */
public final class Injuries {
   public static final int HEAD = 0;
   public static final int CHEST = 1;
   public static final int ARM_L = 2;
   public static final int ARM_R = 3;
   public static final int LEG_L = 4;
   public static final int LEG_R = 5;
   public static final int PARTS = 6;
   /** Regions for a blow that does not choose a side. */
   public static final int ARMS = -1;
   public static final int LEGS = -2;
   public static final int BRUISE = 1;
   public static final int SPRAIN = 2;
   public static final int BREAK = 3;
   private static final String[] REGION = new String[]{"head", "chest", "arm", "arm", "leg", "leg"};
   /** Seconds to heal by grade, scaled per part. */
   private static final float[] SPAN = new float[]{0.0F, 110.0F, 380.0F, 900.0F};
   private static final float[] PART = new float[]{0.6F, 0.8F, 1.0F, 1.0F, 1.0F, 1.0F};
   private static final double[] LIMP = new double[]{0.0, -0.04, -0.1, -0.2};
   private static final float[] STRAIN = new float[]{0.0F, 0.12F, 0.3F, 0.55F};
   private static final float[] ARM_CAP = new float[]{0.0F, 4.0F, 12.0F, 24.0F};
   private static final float[] RIB_CAP = new float[]{0.0F, 5.0F, 12.0F, 22.0F};
   private static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath("megamountain", "leg_injury");

   private Injuries() {
   }

   public static final class Body {
      public final float[] left = new float[PARTS];
      public final int[] grade = new int[PARTS];
      /** Bit per part: splinted, strapped or rested under someone's care. */
      public int treated;
      /** Seconds an open wound will go on bleeding. */
      public float bleed;
      int sent = -1;
      int clock;
   }

   /** How long an injury of this grade takes to heal untreated, in seconds: the scale of the overlay's bars. */
   public static float span(int part, int grade) {
      return SPAN[Mth.clamp(grade, 0, 3)] * PART[part];
   }

   public static boolean side(int part) {
      return part >= ARM_L;
   }

   /** "Broken left arm", "Concussion": the name shown in chat and on the injury overlay. */
   public static Component name(int part, int grade) {
      String key = "injury.megamountain." + REGION[part] + "." + Mth.clamp(grade, 1, 3);
      return side(part) ? Component.translatable(key, Component.translatable((part & 1) == 0 ? "injury.megamountain.left" : "injury.megamountain.right"))
         : Component.translatable(key);
   }

   static void load(Body b, CompoundTag t) {
      int[] left = t.getIntArray("inj_left");
      int[] grade = t.getIntArray("inj_grade");
      if (left.length == PARTS && grade.length == PARTS) {
         for (int i = 0; i < PARTS; i++) {
            b.left[i] = (float)left[i];
            b.grade[i] = left[i] > 0 ? Mth.clamp(grade[i], 1, 3) : 0;
         }
      } else {
         // saves from before 1.17 knew only "a leg", "an arm", "the head"
         carry(b, LEG_L, t.getFloat("hurt_leg"));
         carry(b, ARM_R, t.getFloat("hurt_arm"));
         carry(b, HEAD, t.getFloat("hurt_head"));
      }

      t.remove("hurt_leg");
      t.remove("hurt_arm");
      t.remove("hurt_head");
      b.treated = t.contains("inj_treated") ? t.getInt("inj_treated") : 0;
      b.bleed = t.getFloat("inj_bleed");
   }

   private static void carry(Body b, int part, float seconds) {
      if (seconds > 0.0F) {
         b.left[part] = seconds;
         b.grade[part] = seconds > 400.0F ? BREAK : SPRAIN;
      }
   }

   private static void save(ServerPlayer p, Body b) {
      CompoundTag t = MountainEvents.saved(p);
      int[] left = new int[PARTS];

      for (int i = 0; i < PARTS; i++) {
         left[i] = Mth.ceil(b.left[i]);
      }

      t.putIntArray("inj_left", left);
      t.putIntArray("inj_grade", b.grade.clone());
      t.putInt("inj_treated", b.treated);
      t.putFloat("inj_bleed", b.bleed);
   }

   static void forget(ServerPlayer p) {
      CompoundTag t = MountainEvents.saved(p);
      t.remove("inj_left");
      t.remove("inj_grade");
      t.remove("inj_treated");
      t.remove("inj_bleed");
   }

   private static boolean spared(ServerPlayer p) {
      return !Config.SPEC.isLoaded() || !Config.FALLS.get() || p.isCreative() || p.isSpectator();
   }

   public static boolean any(Body b) {
      for (int i = 0; i < PARTS; i++) {
         if (b.grade[i] > 0) {
            return true;
         }
      }

      return b.bleed > 0.0F;
   }

   /**
    * A blow to a region. {@code force} runs from 0 (a knock) to 1 (enough to break bone) and sets the grade; a second
    * blow to a part already hurt can make it worse.
    */
   static boolean hit(ServerPlayer p, Body b, int region, double chance, double force) {
      if (spared(p) || p.getRandom().nextDouble() >= chance) {
         return false;
      } else {
         int part = region == ARMS ? ARM_L + p.getRandom().nextInt(2) : (region == LEGS ? LEG_L + p.getRandom().nextInt(2) : region);
         int grade = force < 0.34 ? BRUISE : (force < 0.67 ? SPRAIN : BREAK);
         float span = SPAN[grade] * PART[part] * (0.85F + p.getRandom().nextFloat() * 0.3F);
         if (b.grade[part] >= grade) {
            if (b.grade[part] == grade && grade < BREAK && p.getRandom().nextFloat() < 0.35F) {
               grade++;
               span = SPAN[grade] * PART[part];
            } else {
               grade = b.grade[part];
               span = b.left[part] + 60.0F;
            }
         }

         b.grade[part] = grade;
         b.left[part] = Math.min(900.0F, Math.max(b.left[part], span));
         b.treated &= ~(1 << part);
         p.displayClientMessage(Component.translatable("message.megamountain.injured", name(part, grade)).withStyle(ChatFormatting.RED), false);
         Logbook.count(p, "injuries");
         if (part == HEAD) {
            p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100 + grade * 60, 0, false, false, false));
            if (grade == BREAK) {
               p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, false, false, false));
            }
         }

         b.sent = -1;
         apply(p, b);
         return true;
      }
   }

   /** Skin torn on rock: bleeds for a while unless bandaged. */
   static void cut(ServerPlayer p, Body b, float seconds) {
      if (!spared(p) && seconds > 0.0F) {
         boolean fresh = b.bleed <= 0.0F;
         b.bleed = Math.min(120.0F, b.bleed + seconds);
         if (fresh && b.bleed >= 6.0F) {
            p.displayClientMessage(Component.translatable("message.megamountain.bleeding").withStyle(ChatFormatting.RED), false);
         }

         b.sent = -1;
      }
   }

   private static int worst(Body b, int from, int to) {
      return Math.max(b.grade[from], b.grade[to]);
   }

   static int legs(Body b) {
      return worst(b, LEG_L, LEG_R);
   }

   /** How much harder every hold is on the arms. */
   static float strain(Body b) {
      float s = 1.0F;

      for (int arm = ARM_L; arm <= ARM_R; arm++) {
         s += STRAIN[b.grade[arm]] * ((b.treated & 1 << arm) != 0 ? 0.7F : 1.0F);
      }

      return s;
   }

   /** The most stamina hurt arms and ribs leave. */
   static float cap(Body b) {
      return Math.max(45.0F, 100.0F - ARM_CAP[b.grade[ARM_L]] - ARM_CAP[b.grade[ARM_R]] - RIB_CAP[b.grade[CHEST]]);
   }

   /** How much likelier a slip is on hurt legs. */
   static double footing(Body b) {
      return 1.0 + 0.3 * (double)(b.grade[LEG_L] + b.grade[LEG_R]) + (b.grade[HEAD] >= SPRAIN ? 0.3 : 0.0);
   }

   private static void modify(ServerPlayer p, Holder<Attribute> attribute, double amount) {
      AttributeInstance a = p.getAttribute(attribute);
      if (a != null) {
         AttributeModifier now = a.getModifier(MODIFIER);
         if (amount == 0.0) {
            if (now != null) {
               a.removeModifier(MODIFIER);
            }
         } else if (now == null || now.amount() != amount) {
            a.addOrUpdateTransientModifier(new AttributeModifier(MODIFIER, amount, Operation.ADD_MULTIPLIED_TOTAL));
         }
      }
   }

   static void apply(ServerPlayer p, Body b) {
      double limp = 0.0;

      for (int leg = LEG_L; leg <= LEG_R; leg++) {
         // a splint or a strapped ankle takes weight again
         limp += LIMP[b.grade[leg]] * ((b.treated & 1 << leg) != 0 ? 0.6 : 1.0);
      }

      if (limp < 0.0 && Team.supported(p)) {
         limp *= 0.4;
      }

      int legs = legs(b);
      modify(p, Attributes.MOVEMENT_SPEED, Math.max(-0.4, limp));
      modify(p, Attributes.JUMP_STRENGTH, legs >= BREAK ? -0.15 : (legs >= SPRAIN ? -0.06 : 0.0));
      int grades = 0;
      int sig = b.treated * 31 + Mth.ceil(b.bleed);

      for (int i = 0; i < PARTS; i++) {
         grades |= b.grade[i] << i * 2;
         sig = sig * 31 + Mth.ceil(b.left[i]) * 4 + b.grade[i];
      }

      if (sig != b.sent) {
         b.sent = sig;
         int[] left = new int[PARTS];

         for (int i = 0; i < PARTS; i++) {
            left[i] = Mth.ceil(b.left[i]);
         }

         PacketDistributor.sendToPlayer(p, new Net.Injuries(left, grades, b.treated, Mth.ceil(b.bleed)));
         save(p, b);
      }
   }

   /**
    * Care: a companion's hands or a first aid kit. Either shortens what is left of each injury once; the kit also
    * closes wounds and splints breaks.
    */
   static boolean treat(ServerPlayer p, Body b, boolean kit) {
      boolean any = false;

      for (int i = 0; i < PARTS; i++) {
         if (b.grade[i] > 0 && (b.treated & 1 << i) == 0) {
            b.left[i] *= 0.6F;
            b.treated |= 1 << i;
            any = true;
         }
      }

      if (b.bleed > 0.0F) {
         b.bleed = kit ? 0.0F : b.bleed * 0.4F;
         any = true;
      }

      if (any) {
         b.sent = -1;
         apply(p, b);
      }

      return any;
   }

   static void clear(Body b) {
      for (int i = 0; i < PARTS; i++) {
         b.left[i] = 0.0F;
         b.grade[i] = 0;
      }

      b.treated = 0;
      b.bleed = 0.0F;
   }

   /** A night's sleep. */
   static void rest(Body b, float seconds) {
      for (int i = 0; i < PARTS; i++) {
         if (b.left[i] > 0.0F) {
            b.left[i] = Math.max(0.5F, b.left[i] - seconds);
         }
      }

      b.bleed = 0.0F;
   }

   /** Once a second. {@code rate} is how fast rest heals here; {@code still} whether the climber is resting. */
   static void second(ServerPlayer p, Body b, float rate, boolean still) {
      b.clock++;

      for (int i = 0; i < PARTS; i++) {
         if (b.grade[i] > 0) {
            b.left[i] = Math.max(0.0F, b.left[i] - rate);
            if (b.left[i] <= 0.0F) {
               p.displayClientMessage(Component.translatable("message.megamountain.healed", name(i, b.grade[i])).withStyle(ChatFormatting.GREEN), false);
               b.grade[i] = 0;
               b.treated &= ~(1 << i);
            } else if (b.grade[i] == BREAK && b.left[i] < SPAN[SPRAIN] * PART[i] * 0.5F) {
               // a knitting bone is no longer a fresh break
               b.grade[i] = SPRAIN;
            }
         }
      }

      if (b.bleed > 0.0F) {
         b.bleed = Math.max(0.0F, b.bleed - (still ? 2.0F : 1.0F));
         p.serverLevel()
            .sendParticles(
               new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()), p.getX(), p.getY() + 0.7, p.getZ(), 2, 0.15, 0.2, 0.15, 0.0
            );
         if (b.clock % 8 == 0 && p.getHealth() > 2.0F && !p.isCreative() && !p.isSpectator()) {
            p.hurt(MountainEvents.source(p.serverLevel(), "slide"), 1.0F);
            p.hurtMarked = false;
         }
      }

      int head = b.grade[HEAD];
      if (head >= SPRAIN && !p.isSleeping()) {
         if (b.clock % 45 == 20) {
            p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 140, 0, false, false, false));
         }

         if (head >= BREAK && b.clock % 70 == 50) {
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 45, 0, false, false, false));
         }
      }

      apply(p, b);
   }
}
