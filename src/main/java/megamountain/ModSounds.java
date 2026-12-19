package megamountain;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
   private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, "megamountain");
   public static final DeferredHolder<SoundEvent, SoundEvent> WIND = sound("ambient.wind");
   public static final DeferredHolder<SoundEvent, SoundEvent> BLIZZARD = sound("ambient.blizzard");
   public static final DeferredHolder<SoundEvent, SoundEvent> GUST = sound("ambient.gust");
   public static final DeferredHolder<SoundEvent, SoundEvent> RUMBLE = sound("ambient.rumble");
   public static final DeferredHolder<SoundEvent, SoundEvent> AXE_STRIKE = sound("item.ice_axe.strike");
   public static final DeferredHolder<SoundEvent, SoundEvent> ROPE_ANCHOR = sound("item.rope.anchor");
   public static final DeferredHolder<SoundEvent, SoundEvent> ROPE_CATCH = sound("item.rope.catch");
   public static final DeferredHolder<SoundEvent, SoundEvent> OXYGEN_BREATHE = sound("item.oxygen.breathe");
   public static final DeferredHolder<SoundEvent, SoundEvent> OXYGEN_REFILL = sound("item.oxygen.refill");
   public static final DeferredHolder<SoundEvent, SoundEvent> OXYGEN_ALARM = sound("item.oxygen.alarm");
   public static final DeferredHolder<SoundEvent, SoundEvent> THERMOS_DRINK = sound("item.thermos.drink");
   public static final DeferredHolder<SoundEvent, SoundEvent> ALTIMETER_CLICK = sound("item.altimeter.click");
   public static final DeferredHolder<SoundEvent, SoundEvent> DOWN_EQUIP = sound("item.down.equip");
   public static final DeferredHolder<SoundEvent, SoundEvent> FLAG_PLANT = sound("block.flag.plant");
   public static final DeferredHolder<SoundEvent, SoundEvent> FLAG_FLAP = sound("block.flag.flap");
   public static final DeferredHolder<SoundEvent, SoundEvent> HEARTBEAT = sound("effect.heartbeat");
   public static final DeferredHolder<SoundEvent, SoundEvent> AVALANCHE = sound("hazard.avalanche");
   public static final DeferredHolder<SoundEvent, SoundEvent> CRACK = sound("hazard.crack");
   public static final DeferredHolder<SoundEvent, SoundEvent> ROCKFALL = sound("hazard.rockfall");
   public static final DeferredHolder<SoundEvent, SoundEvent> WHUMPF = sound("hazard.whumpf");
   public static final DeferredHolder<SoundEvent, SoundEvent> STORM_FRONT = sound("ambient.storm_front");
   public static final DeferredHolder<SoundEvent, SoundEvent> PITON_HAMMER = sound("item.piton.hammer");
   public static final DeferredHolder<SoundEvent, SoundEvent> CRAMPON_KICK = sound("item.crampon.kick");
   public static final DeferredHolder<SoundEvent, SoundEvent> PANT = sound("effect.pant");
   public static final DeferredHolder<SoundEvent, SoundEvent> RADIO = sound("block.radio.static");
   public static final DeferredHolder<SoundEvent, SoundEvent> STOVE = sound("block.stove.hiss");
   public static final DeferredHolder<SoundEvent, SoundEvent> SIZZLE = sound("block.stove.sizzle");
   public static final DeferredHolder<SoundEvent, SoundEvent> TENT = sound("block.tent.pitch");
   public static final DeferredHolder<SoundEvent, SoundEvent> SHOVEL_DIG = sound("item.snow_shovel.dig");
   public static final DeferredHolder<SoundEvent, SoundEvent> ROPE_UNCOIL = sound("item.rope.uncoil");
   public static final DeferredHolder<SoundEvent, SoundEvent> ROPE_SLIDE = sound("item.rope.slide");

   private ModSounds() {
   }

   private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
      return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("megamountain", name)));
   }

   public static void register(IEventBus bus) {
      SOUNDS.register(bus);
   }
}
