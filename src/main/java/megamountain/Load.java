package megamountain;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Load {
   public static final float LIMIT = 18.0F;
   public static final float PACK_LIMIT = 36.0F;
   private static final ResourceLocation SLOW = ResourceLocation.fromNamespaceAndPath("megamountain", "load");
   private static Map<Item, Float> gear;

   private Load() {
   }

   private static Map<Item, Float> gear() {
      if (gear == null) {
         gear = Map.ofEntries(
            Map.entry(ModItems.ICE_AXE.get(), 0.6F),
            Map.entry(ModItems.DOWN_JACKET.get(), 1.2F),
            Map.entry(ModItems.DOWN_TROUSERS.get(), 0.9F),
            Map.entry(ModItems.CRAMPON_BOOTS.get(), 2.2F),
            Map.entry(ModItems.GLACIER_GOGGLES.get(), 0.2F),
            Map.entry(ModItems.OXYGEN_MASK.get(), 0.6F),
            Map.entry(ModItems.CLIMBING_HELMET.get(), 0.4F),
            Map.entry(ModItems.EXPEDITION_HELMET.get(), 1.0F),
            Map.entry(ModItems.OXYGEN_CANISTER.get(), 2.5F),
            Map.entry(ModItems.THERMOS.get(), 0.8F),
            Map.entry(ModItems.CLIMBING_ROPE.get(), 3.0F),
            Map.entry(ModItems.PITON.get(), 0.1F),
            Map.entry(ModItems.ALTIMETER.get(), 0.1F),
            Map.entry(ModItems.SUMMIT_FLAG.get(), 0.5F),
            Map.entry(ModItems.RADIO.get(), 1.2F),
            Map.entry(ModItems.CREVASSE_LADDER.get(), 3.0F),
            Map.entry(ModItems.STOVE.get(), 1.5F),
            Map.entry(ModItems.TENT.get(), 4.0F),
            Map.entry(ModItems.SNOW_SHOVEL.get(), 0.8F),
            Map.entry(ModItems.FIXED_ROPE.get(), 0.5F),
            Map.entry(ModItems.HIKING_BACKPACK.get(), 1.5F),
            Map.entry(ModItems.EXPEDITION_LOG.get(), 0.3F)
         );
      }

      return gear;
   }

   public static float each(ItemStack stack) {
      Float w = gear().get(stack.getItem());
      return w != null ? w : (stack.getItem() instanceof BlockItem ? 2.0F : 1.0F) / (float)stack.getMaxStackSize();
   }

   public static float weight(ItemStack stack) {
      return stack.isEmpty() ? 0.0F : each(stack) * (float)stack.getCount();
   }

   public static float carried(Player p) {
      Inventory inv = p.getInventory();
      float sum = 0.0F;

      for (ItemStack stack : inv.items) {
         sum += weight(stack);
      }

      for (ItemStack stack : inv.armor) {
         sum += weight(stack) * 0.5F;
      }

      for (ItemStack stack : inv.offhand) {
         sum += weight(stack);
      }

      return sum;
   }

   public static boolean hasPack(Player p) {
      return p.getInventory().hasAnyMatching(stack -> stack.is(ModItems.HIKING_BACKPACK.get()));
   }

   public static float burden(float load, float limit) {
      return Math.max(0.0F, Math.min(1.0F, (load - limit) / limit));
   }

   static void tick(ServerPlayer p, MountainEvents.State s) {
      if (p.tickCount % 10 == 0) {
         boolean pack = hasPack(p);
         if (pack != s.pack || pack && p.tickCount % 40 == 0) {
            s.pack = pack;
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Net.Pack(p.getId(), pack));
         }

         boolean on = Config.ENCUMBRANCE.get() && !p.isCreative() && !p.isSpectator();
         s.carried = on ? carried(p) : 0.0F;
         s.limit = pack ? 36.0F : 18.0F;
         s.burden = burden(s.carried, s.limit);
         double slow = s.mountain == null ? 0.0 : -0.05 * (double)Math.round(s.burden * 0.35F / 0.05F);
         AttributeInstance speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
         if (speed != null) {
            AttributeModifier now = speed.getModifier(SLOW);
            if (slow == 0.0) {
               if (now != null) {
                  speed.removeModifier(SLOW);
               }
            } else if (now == null || now.amount() != slow) {
               speed.addOrUpdateTransientModifier(new AttributeModifier(SLOW, slow, Operation.ADD_MULTIPLIED_TOTAL));
            }
         }
      }
   }
}
