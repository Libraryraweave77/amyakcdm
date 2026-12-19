package megamountain;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** The walkie-talkie and the first aid kit. */
final class Kit {
   private Kit() {
   }

   /**
    * Hold use to talk, sneak and use to change channel. The durability bar is the battery; redstone dropped onto the
    * set in the inventory recharges it.
    */
   static final class Walkie extends Item {
      private static final int PER_DUST = 300;

      Walkie() {
         super(new Properties().durability(Radio.CHARGE));
      }

      @Override
      public int getUseDuration(ItemStack stack, LivingEntity entity) {
         return 72000;
      }

      @Override
      public UseAnim getUseAnimation(ItemStack stack) {
         return UseAnim.TOOT_HORN;
      }

      @Override
      public boolean isEnchantable(ItemStack stack) {
         return false;
      }

      @Override
      public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
         // the battery ticking down is not a new item in the hand
         return slotChanged || oldStack.getItem() != newStack.getItem();
      }

      @Override
      public boolean canContinueUsing(ItemStack oldStack, ItemStack newStack) {
         return oldStack.getItem() == newStack.getItem();
      }

      @Override
      public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
         ItemStack stack = player.getItemInHand(hand);
         if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
               int channel = Radio.channel(stack) % Radio.CHANNELS + 1;
               Radio.channel(stack, channel);
               level.playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.4F, 1.6F);
               player.displayClientMessage(Component.translatable("message.megamountain.radio_channel", channel).withStyle(ChatFormatting.GRAY), true);
            }

            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
         } else if (!Radio.charged(stack)) {
            if (!level.isClientSide) {
               player.displayClientMessage(Component.translatable("message.megamountain.radio_flat").withStyle(ChatFormatting.YELLOW), true);
            }

            return InteractionResultHolder.fail(stack);
         } else {
            if (!level.isClientSide && Radio.voice == null) {
               player.displayClientMessage(Component.translatable("message.megamountain.radio_no_voice").withStyle(ChatFormatting.YELLOW), true);
            }

            return ItemUtils.startUsingInstantly(level, player, hand);
         }
      }

      @Override
      public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess access) {
         if (action == ClickAction.SECONDARY && other.is(Items.REDSTONE) && stack.getDamageValue() > 0 && slot.allowModification(player)) {
            stack.setDamageValue(Math.max(0, stack.getDamageValue() - PER_DUST));
            other.shrink(1);
            player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.4F, 1.2F);
            return true;
         } else {
            return false;
         }
      }

      @Override
      public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
         lines.add(Component.translatable(this.getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
         lines.add(
            Component.translatable(
                  "item.megamountain.walkie_talkie.state", Radio.channel(stack), 100 - stack.getDamageValue() * 100 / (Radio.CHARGE - 1)
               )
               .withStyle(ChatFormatting.DARK_GRAY)
         );
      }
   }

   /** Hold use to dress your own injuries: closes wounds, splints breaks, and shortens what is left of each. */
   static final class FirstAid extends Item {
      FirstAid() {
         super(new Properties().durability(6));
      }

      @Override
      public int getUseDuration(ItemStack stack, LivingEntity entity) {
         return 48;
      }

      @Override
      public UseAnim getUseAnimation(ItemStack stack) {
         return UseAnim.BOW;
      }

      @Override
      public boolean isEnchantable(ItemStack stack) {
         return false;
      }

      @Override
      public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
         return ItemUtils.startUsingInstantly(level, player, hand);
      }

      @Override
      public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
         if (entity instanceof ServerPlayer p) {
            if (Falls.firstAid(p)) {
               level.playSound(null, p.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1.0F, 1.1F);
               p.displayClientMessage(Component.translatable("message.megamountain.first_aid").withStyle(ChatFormatting.GREEN), true);
               if (!p.isCreative()) {
                  stack.hurtAndBreak(1, p, p.getEquipmentSlotForItem(stack));
               }

               p.getCooldowns().addCooldown(this, 40);
            } else {
               p.displayClientMessage(Component.translatable("message.megamountain.first_aid_none").withStyle(ChatFormatting.GRAY), true);
            }
         }

         return stack;
      }

      @Override
      public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
         lines.add(Component.translatable(this.getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
      }
   }
}
