package megamountain;

import java.util.EnumMap;
import java.util.List;
import megamountain.shape.Mountain;
import megamountain.shape.Mountains;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.ArmorItem.Type;
import net.minecraft.world.item.ArmorMaterial.Layer;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RotationSegment;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Items;

public final class ModItems {
   public static final String ANCHOR = "megamountain_anchor";
   public static final String ANCHOR_DIM = "megamountain_anchor_dim";
   private static final Items ITEMS = DeferredRegister.createItems("megamountain");
   private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, "megamountain");
   private static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, "megamountain");
   private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "megamountain");
   public static final DeferredHolder<MobEffect, MobEffect> ALTITUDE_SICKNESS = EFFECTS.register(
      "altitude_sickness",
      () -> new ModItems.Effect(MobEffectCategory.HARMFUL, 11557590)
            .addAttributeModifier(Attributes.MOVEMENT_SPEED, id("altitude_sickness"), -0.12, Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.ATTACK_SPEED, id("altitude_sickness"), -0.15, Operation.ADD_MULTIPLIED_TOTAL)
            .addAttributeModifier(Attributes.BLOCK_BREAK_SPEED, id("altitude_sickness"), -0.25, Operation.ADD_MULTIPLIED_TOTAL)
   );
   public static final DeferredHolder<MobEffect, MobEffect> FROSTBITE = EFFECTS.register(
      "frostbite",
      () -> new ModItems.Effect(MobEffectCategory.HARMFUL, 8377599)
            .addAttributeModifier(Attributes.ATTACK_DAMAGE, id("frostbite"), -0.15, Operation.ADD_MULTIPLIED_TOTAL)
   );
   public static final DeferredHolder<MobEffect, MobEffect> SNOW_BLINDNESS = EFFECTS.register(
      "snow_blindness", () -> new ModItems.Effect(MobEffectCategory.HARMFUL, 16766282)
   );
   public static final DeferredHolder<MobEffect, MobEffect> ACCLIMATIZED = EFFECTS.register(
      "acclimatized", () -> new ModItems.Effect(MobEffectCategory.BENEFICIAL, 6732650)
   );
   public static final DeferredHolder<MobEffect, MobEffect> WARMTH = EFFECTS.register(
      "warmth", () -> new ModItems.Effect(MobEffectCategory.BENEFICIAL, 16742938)
   );
   private static final Holder<ArmorMaterial> JACKET = material("down_jacket", 3, ModSounds.DOWN_EQUIP);
   private static final Holder<ArmorMaterial> TROUSERS = material("down_trousers", 2, ModSounds.DOWN_EQUIP);
   private static final Holder<ArmorMaterial> BOOTS = material("crampon_boots", 2, SoundEvents.ARMOR_EQUIP_IRON);
   private static final Holder<ArmorMaterial> GOGGLES = material("glacier_goggles", 1, SoundEvents.ARMOR_EQUIP_LEATHER);
   private static final Holder<ArmorMaterial> MASK = material("oxygen_mask", 1, SoundEvents.ARMOR_EQUIP_LEATHER);
   private static final Holder<ArmorMaterial> HELMET = material("climbing_helmet", 2, SoundEvents.ARMOR_EQUIP_IRON);
   private static final Holder<ArmorMaterial> EXPEDITION = material("expedition_helmet", 2, SoundEvents.ARMOR_EQUIP_IRON);
   public static final DeferredItem<Item> ICE_AXE = ITEMS.register("ice_axe", () -> new ModItems.Described(new Properties().durability(600)));
   public static final DeferredItem<Item> DOWN_JACKET = ITEMS.register("down_jacket", () -> new ModItems.Gear(JACKET, Type.CHESTPLATE, 240));
   public static final DeferredItem<Item> DOWN_TROUSERS = ITEMS.register("down_trousers", () -> new ModItems.Gear(TROUSERS, Type.LEGGINGS, 225));
   public static final DeferredItem<Item> CRAMPON_BOOTS = ITEMS.register("crampon_boots", () -> new ModItems.Gear(BOOTS, Type.BOOTS, 260) {
         @Override
         public boolean canWalkOnPowderedSnow(ItemStack stack, LivingEntity wearer) {
            return true;
         }
      });
   public static final DeferredItem<Item> GLACIER_GOGGLES = ITEMS.register("glacier_goggles", () -> new ModItems.Gear(GOGGLES, Type.HELMET, 200));
   public static final DeferredItem<Item> OXYGEN_MASK = ITEMS.register("oxygen_mask", () -> new ModItems.Gear(MASK, Type.HELMET, 1200) {
         @Override
         public boolean isEnchantable(ItemStack stack) {
            return false;
         }

         @Override
         public int getBarColor(ItemStack stack) {
            return ModItems.maskHasOxygen(stack) && (float)stack.getDamageValue() < (float)stack.getMaxDamage() * 0.85F ? 6281471 : 14696512;
         }
      });
   public static final DeferredItem<Item> CLIMBING_HELMET = ITEMS.register("climbing_helmet", () -> new ModItems.Gear(HELMET, Type.HELMET, 330));
   public static final DeferredItem<Item> EXPEDITION_HELMET = ITEMS.register("expedition_helmet", () -> new ModItems.Gear(EXPEDITION, Type.HELMET, 1200) {
         @Override
         public boolean isEnchantable(ItemStack stack) {
            return false;
         }

         @Override
         public int getBarColor(ItemStack stack) {
            return ModItems.maskHasOxygen(stack) && (float)stack.getDamageValue() < (float)stack.getMaxDamage() * 0.85F ? 6281471 : 14696512;
         }
      });
   public static final DeferredItem<Item> OXYGEN_CANISTER = ITEMS.register(
      "oxygen_canister",
      () -> new ModItems.Described(new Properties().stacksTo(16)) {
            @Override
            public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
               ItemStack stack = player.getItemInHand(hand);
               ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
               if (ModItems.isMask(head) && head.getDamageValue() != 0) {
                  if (!level.isClientSide) {
                     head.setDamageValue(0);
                     stack.consume(1, player);
                     level.playSound(null, player.blockPosition(), ModSounds.OXYGEN_REFILL.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
                  }

                  return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
               } else {
                  if (!level.isClientSide) {
                     player.displayClientMessage(
                        Component.translatable(ModItems.isMask(head) ? "message.megamountain.mask_full" : "message.megamountain.mask_needed"), true
                     );
                  }

                  return InteractionResultHolder.fail(stack);
               }
            }
         }
   );
   public static final DeferredItem<Item> THERMOS = ITEMS.register("thermos", () -> new ModItems.Described(new Properties().durability(7)) {
         @Override
         public UseAnim getUseAnimation(ItemStack stack) {
            return UseAnim.DRINK;
         }

         @Override
         public int getUseDuration(ItemStack stack, LivingEntity entity) {
            return 32;
         }

         @Override
         public SoundEvent getDrinkingSound() {
            return SoundEvents.EMPTY;
         }

         @Override
         public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
            if (level.isClientSide && remaining % 4 == 0) {
               Vec3 look = entity.getLookAngle();
               level.addParticle(ParticleTypes.CLOUD, entity.getX() + look.x * 0.4, entity.getEyeY() - 0.1, entity.getZ() + look.z * 0.4, 0.0, 0.03, 0.0);
            }
         }

         @Override
         public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getDamageValue() >= stack.getMaxDamage() - 1) {
               if (!level.isClientSide) {
                  player.displayClientMessage(Component.translatable("message.megamountain.thermos_empty"), true);
               }

               return InteractionResultHolder.fail(stack);
            } else {
               level.playSound(player, player.blockPosition(), ModSounds.THERMOS_DRINK.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
               return ItemUtils.startUsingInstantly(level, player, hand);
            }
         }

         @Override
         public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
            if (!level.isClientSide) {
               entity.setTicksFrozen(0);
               entity.removeEffect(ModItems.FROSTBITE);
               entity.addEffect(new MobEffectInstance(ModItems.WARMTH, 3600, 0));
               stack.setDamageValue(Math.min(stack.getMaxDamage() - 1, stack.getDamageValue() + 1));
               MountainEvents.drink(entity, 45.0F);
            }

            return stack;
         }
      });
   public static final DeferredItem<Item> CLIMBING_ROPE = ITEMS.register("climbing_rope", () -> new ModItems.Described(new Properties().durability(64)) {
         @Override
         public InteractionResult useOn(UseOnContext ctx) {
            Player player = ctx.getPlayer();
            if (player == null) {
               return InteractionResult.PASS;
            } else {
               if (!ctx.getLevel().isClientSide) {
                  BlockState state = ctx.getLevel().getBlockState(ctx.getClickedPos());
                  boolean anchor = state.is(ModBlocks.PITON.get()) || state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS);
                  if (anchor) {
                     ModItems.clipRope(player, ctx.getLevel(), ctx.getClickedPos());
                  } else {
                     player.displayClientMessage(Component.translatable("message.megamountain.rope_anchor").withStyle(ChatFormatting.YELLOW), true);
                  }
               }

               return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
            }
         }
      });
   public static final DeferredItem<Item> WALKIE_TALKIE = ITEMS.register("walkie_talkie", Kit.Walkie::new);
   public static final DeferredItem<Item> FIRST_AID_KIT = ITEMS.register("first_aid_kit", Kit.FirstAid::new);
   public static final int PITON_TICKS = 24;
   public static final DeferredItem<Item> PITON = ITEMS.register(
      "piton",
      () -> new ModItems.Described(new Properties().stacksTo(16)) {
            @Override
            public int getUseDuration(ItemStack stack, LivingEntity entity) {
               return 24;
            }

            @Override
            public InteractionResult useOn(UseOnContext ctx) {
               Player player = ctx.getPlayer();
               if (player == null) {
                  return InteractionResult.PASS;
               } else if (ModItems.pitonTarget(player) == null) {
                  if (!ctx.getLevel().isClientSide) {
                     player.displayClientMessage(Component.translatable("message.megamountain.piton_wall"), true);
                  }

                  return InteractionResult.FAIL;
               } else {
                  player.startUsingItem(ctx.getHand());
                  return InteractionResult.CONSUME;
               }
            }

            @Override
            public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
               BlockHitResult hit = ModItems.pitonTarget(entity);
               if (hit == null) {
                  entity.releaseUsingItem();
               } else {
                  int done = 24 - remaining;
                  if (done % 6 == 3) {
                     Vec3 at = hit.getLocation();
                     if (level.isClientSide) {
                        entity.swing(entity.getUsedItemHand());
                        BlockState rock = level.getBlockState(hit.getBlockPos());

                        for (int i = 0; i < 6; i++) {
                           level.addParticle(
                              new BlockParticleOption(ParticleTypes.BLOCK, rock),
                              at.x,
                              at.y,
                              at.z,
                              (double)hit.getDirection().getStepX() * 0.1,
                              0.05,
                              (double)hit.getDirection().getStepZ() * 0.1
                           );
                        }

                        level.addParticle(
                           ParticleTypes.CRIT, at.x, at.y, at.z, (double)hit.getDirection().getStepX() * 0.2, 0.1, (double)hit.getDirection().getStepZ() * 0.2
                        );
                     }

                     level.playSound(
                        entity instanceof Player p ? p : null,
                        at.x,
                        at.y,
                        at.z,
                        ModSounds.PITON_HAMMER.get(),
                        SoundSource.PLAYERS,
                        0.9F,
                        0.85F + (float)done * 0.02F
                     );
                  }
               }
            }

            @Override
            public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
               BlockHitResult hit = ModItems.pitonTarget(entity);
               if (!level.isClientSide && hit != null) {
                  BlockPos spot = hit.getBlockPos().relative(hit.getDirection());
                  level.setBlock(spot, ModBlocks.PITON.get().defaultBlockState().setValue(ModBlocks.PitonBlock.FACING, hit.getDirection()), 3);
                  level.playSound(null, spot, ModSounds.PITON_HAMMER.get(), SoundSource.PLAYERS, 1.0F, 1.45F);
                  if (entity instanceof ServerPlayer player) {
                     stack.consume(1, player);
                     MountainEvents.award(player, "piton");
                     ModItems.clipRope(player, level, spot);
                     if (Belay.weakness(level, spot) > 0.15) {
                        level.playSound(null, spot, ModSounds.PITON_HAMMER.get(), SoundSource.PLAYERS, 1.0F, 0.7F);
                        player.displayClientMessage(Component.translatable("message.megamountain.piton_dull").withStyle(ChatFormatting.YELLOW), true);
                     }
                  }

                  return stack;
               } else {
                  return stack;
               }
            }
         }
   );
   public static final DeferredItem<Item> ALTIMETER = ITEMS.register("altimeter", () -> new ModItems.Described(new Properties().stacksTo(1)) {
         @Override
         public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            level.playSound(player, player.blockPosition(), ModSounds.ALTIMETER_CLICK.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
            if (player instanceof ServerPlayer sp) {
               MountainEvents.report(sp);
            }

            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
         }
      });
   public static final DeferredItem<Item> SUMMIT_FLAG = ITEMS.register(
      "summit_flag",
      () -> new ModItems.Described(new Properties().stacksTo(16)) {
            @Override
            public InteractionResult useOn(UseOnContext ctx) {
               if (ctx.getLevel() instanceof ServerLevel level && ctx.getPlayer() instanceof ServerPlayer player) {
                  BlockPos pos = level.getBlockState(ctx.getClickedPos()).canBeReplaced()
                     ? ctx.getClickedPos()
                     : ctx.getClickedPos().relative(ctx.getClickedFace());
                  Mountain m = level.dimension() == Level.OVERWORLD
                     ? Mountains.at(level.getSeed(), pos.getX(), pos.getZ(), level.getMaxBuildHeight(), Config.params())
                     : null;
                  if (m == null) {
                     player.displayClientMessage(Component.translatable("message.megamountain.flag.wrong_place"), true);
                     return InteractionResult.FAIL;
                  }

                  double dist = Math.hypot((double)pos.getX() + 0.5 - (double)m.sx, (double)pos.getZ() + 0.5 - (double)m.sz);
                  if (!(dist > 7.0) && pos.getY() >= m.peakY - 3) {
                     if (level.getBlockState(pos).canBeReplaced() && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) {
                        level.setBlock(
                           pos,
                           ModBlocks.SUMMIT_FLAG
                              .get()
                              .defaultBlockState()
                              .setValue(ModBlocks.SummitFlagBlock.ROTATION, Integer.valueOf(RotationSegment.convertToSegment(player.getYRot() + 180.0F))),
                           3
                        );
                        if (level.getBlockEntity(pos) instanceof ModBlocks.SummitFlagBlockEntity flag) {
                           flag.planter = player.getGameProfile().getName();
                           flag.day = level.getDayTime() / 24000L + 1L;
                           flag.setChanged();
                           level.sendBlockUpdated(pos, level.getBlockState(pos), level.getBlockState(pos), 3);
                        }

                        ctx.getItemInHand().consume(1, player);
                        level.sendParticles(
                           ParticleTypes.TOTEM_OF_UNDYING,
                           (double)pos.getX() + 0.5,
                           (double)pos.getY() + 1.5,
                           (double)pos.getZ() + 0.5,
                           120,
                           0.6,
                           1.0,
                           0.6,
                           0.4
                        );
                        level.playSound(null, pos, ModSounds.FLAG_PLANT.get(), SoundSource.BLOCKS, 1.2F, 1.0F);
                        MountainEvents.summited(player, m);
                        if (MountainEvents.award(player, "summit")) {
                           level.getServer()
                              .getPlayerList()
                              .broadcastSystemMessage(
                                 Component.translatable("message.megamountain.flag.broadcast", player.getDisplayName(), m.peakY).withStyle(ChatFormatting.GOLD),
                                 false
                              );
                        }

                        return InteractionResult.SUCCESS;
                     }

                     player.displayClientMessage(Component.translatable("message.megamountain.flag.solid"), true);
                     return InteractionResult.FAIL;
                  }

                  player.displayClientMessage(
                     Component.translatable("message.megamountain.flag.not_summit", Math.max(0, m.peakY - pos.getY()), (int)dist)
                        .withStyle(ChatFormatting.YELLOW),
                     true
                  );
                  return InteractionResult.FAIL;
               }

               return InteractionResult.SUCCESS;
            }
         }
   );
   public static final DeferredItem<Item> RADIO = ITEMS.register("radio", () -> new ModItems.DescribedBlock(ModBlocks.RADIO.get()));
   public static final DeferredItem<Item> CREVASSE_LADDER = ITEMS.register(
      "crevasse_ladder", () -> new LadderBridgeBlock.LadderItem(ModBlocks.CREVASSE_LADDER.get())
   );
   public static final DeferredItem<Item> STOVE = ITEMS.register("stove", () -> new ModItems.DescribedBlock(ModBlocks.STOVE.get()));
   public static final DeferredItem<Item> TENT = ITEMS.register(
      "tent",
      () -> new ModItems.Described(new Properties().stacksTo(1)) {
            @Override
            public InteractionResult useOn(UseOnContext ctx) {
               Player player = ctx.getPlayer();
               Level level = ctx.getLevel();
               if (player == null) {
                  return InteractionResult.PASS;
               } else if (level.isClientSide) {
                  return InteractionResult.SUCCESS;
               } else {
                  BlockPos door = level.getBlockState(ctx.getClickedPos()).canBeReplaced()
                     ? ctx.getClickedPos()
                     : ctx.getClickedPos().relative(ctx.getClickedFace());
                  Direction away = player.getDirection();
                  BlockPos pack = door.relative(away, 3);
                  if (!ModBlocks.TentBlock.pitch(level, pack, away.getOpposite())) {
                     player.displayClientMessage(Component.translatable("message.megamountain.tent.no_room").withStyle(ChatFormatting.YELLOW), true);
                     return InteractionResult.FAIL;
                  } else {
                     ctx.getItemInHand().consume(1, player);
                     level.playSound(null, door, ModSounds.TENT.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                     if (player instanceof ServerPlayer sp) {
                        MountainEvents.bivouac(sp);
                     }

                     return InteractionResult.SUCCESS;
                  }
               }
            }
         }
   );
   public static final int DIG_TICKS = 40;
   public static final DeferredItem<Item> SNOW_SHOVEL = ITEMS.register(
      "snow_shovel",
      () -> new ShovelItem(Tiers.IRON, new Properties().attributes(ShovelItem.createAttributes(Tiers.IRON, 1.5F, -3.0F))) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
               lines.add(Component.translatable(this.getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
            }

            @Override
            public int getUseDuration(ItemStack stack, LivingEntity entity) {
               return 40;
            }

            @Override
            public InteractionResult useOn(UseOnContext ctx) {
               Player player = ctx.getPlayer();
               if (player != null && ModItems.snowy(ctx.getLevel().getBlockState(ctx.getClickedPos()))) {
                  player.startUsingItem(ctx.getHand());
                  return InteractionResult.CONSUME;
               } else {
                  return super.useOn(ctx);
               }
            }

            @Override
            public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
               if ((40 - remaining) % 8 == 4) {
                  Vec3 look = entity.getLookAngle();
                  double x = entity.getX() + look.x * 0.9;
                  double y = entity.getY() + 0.4;
                  double z = entity.getZ() + look.z * 0.9;
                  if (level.isClientSide) {
                     for (int i = 0; i < 10; i++) {
                        level.addParticle(
                           new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SNOW_BLOCK.defaultBlockState()),
                           x,
                           y,
                           z,
                           -look.x * 0.15 + (level.random.nextDouble() - 0.5) * 0.2,
                           0.25,
                           -look.z * 0.15 + (level.random.nextDouble() - 0.5) * 0.2
                        );
                     }
                  }

                  level.playSound(
                     entity instanceof Player p ? p : null,
                     x,
                     y,
                     z,
                     ModSounds.SHOVEL_DIG.get(),
                     SoundSource.PLAYERS,
                     0.9F,
                     0.9F + level.random.nextFloat() * 0.2F
                  );
               }
            }

            @Override
            public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
               if (!level.isClientSide && entity instanceof ServerPlayer player) {
                  BlockPos c = player.blockPosition();
                  Direction door = player.getDirection().getOpposite();
                  BlockState snow = Blocks.SNOW_BLOCK.defaultBlockState();

                  for (int dx = -2; dx <= 2; dx++) {
                     for (int dz = -2; dz <= 2; dz++) {
                        boolean ring = Math.abs(dx) == 2 != (Math.abs(dz) == 2);
                        boolean inside = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
                        if (ring || inside) {
                           boolean doorway = dx == door.getStepX() * 2 && dz == door.getStepZ() * 2;

                           for (int up = ring ? 0 : 2; up <= (ring ? 1 : 2); up++) {
                              BlockPos pos = c.offset(dx, up, dz);
                              if (!doorway && level.getBlockState(pos).canBeReplaced()) {
                                 level.setBlock(pos, snow, 3);
                              }
                           }
                        }
                     }
                  }

                  stack.hurtAndBreak(6, player, player.getUsedItemHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                  level.playSound(null, c, ModSounds.SHOVEL_DIG.get(), SoundSource.PLAYERS, 1.0F, 0.7F);
                  MountainEvents.spend(player, 35.0F);
                  MountainEvents.bivouac(player);
                  player.displayClientMessage(Component.translatable("message.megamountain.snow_hole").withStyle(ChatFormatting.GREEN), true);
                  return stack;
               } else {
                  return stack;
               }
            }
         }
   );
   public static final DeferredItem<Item> FIXED_ROPE = ITEMS.register("fixed_rope", () -> new ModItems.Described(new Properties().stacksTo(16)) {
         @Override
         public InteractionResult useOn(UseOnContext ctx) {
            Level level = ctx.getLevel();
            Player player = ctx.getPlayer();
            BlockPos anchor = null;
            BlockPos near = ctx.getClickedPos().relative(ctx.getClickedFace());
            double best = Double.MAX_VALUE;

            for (BlockPos p : BlockPos.betweenClosed(near.offset(-1, -1, -1), near.offset(1, 1, 1))) {
               BlockState st = level.getBlockState(p);
               double d = p.distSqr(near) + (double)(p.equals(ctx.getClickedPos()) ? -1 : 0);
               if ((st.is(ModBlocks.PITON.get()) || st.is(ModBlocks.FIXED_ROPE.get())) && d < best) {
                  best = d;
                  anchor = p.immutable();
               }
            }

            if (player != null && anchor != null) {
               if (level.isClientSide) {
                  return InteractionResult.SUCCESS;
               } else {
                  int hung = ModBlocks.RopeBlock.hang(level, anchor);
                  if (hung == 0) {
                     player.displayClientMessage(Component.translatable("message.megamountain.fixed_rope.no_room"), true);
                     return InteractionResult.FAIL;
                  } else {
                     ctx.getItemInHand().consume(1, player);
                     level.playSound(null, anchor, ModSounds.ROPE_UNCOIL.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
                     player.displayClientMessage(Component.translatable("message.megamountain.fixed_rope.done", hung).withStyle(ChatFormatting.GREEN), true);
                     if (player instanceof ServerPlayer sp) {
                        MountainEvents.award(sp, "fixed_rope");
                     }

                     return InteractionResult.SUCCESS;
                  }
               }
            } else {
               if (player != null && !level.isClientSide) {
                  player.displayClientMessage(Component.translatable("message.megamountain.fixed_rope.hint").withStyle(ChatFormatting.YELLOW), true);
               }

               return InteractionResult.FAIL;
            }
         }
      });
   public static final DeferredItem<Item> HIKING_BACKPACK = ITEMS.register("hiking_backpack", () -> new ModItems.Described(new Properties().stacksTo(1)));
   public static final DeferredItem<Item> EXPEDITION_LOG = ITEMS.register("expedition_log", () -> new ModItems.Described(new Properties().stacksTo(1)) {
         @Override
         public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            if (player instanceof ServerPlayer sp) {
               Logbook.open(sp);
            }

            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
         }
      });
   public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register(
      "main",
      () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.megamountain"))
            .icon(() -> new ItemStack(ICE_AXE.get()))
            .displayItems((params, out) -> ITEMS.getEntries().forEach(e -> out.accept(e.get())))
            .build()
   );

   private ModItems() {
   }

   private static ResourceLocation id(String path) {
      return ResourceLocation.fromNamespaceAndPath("megamountain", path);
   }

   private static Holder<ArmorMaterial> material(String name, int defense, Holder<SoundEvent> equip) {
      return MATERIALS.register(name, () -> new ArmorMaterial(Util.make(new EnumMap<>(Type.class), m -> {
            for (Type type : Type.values()) {
               m.put(type, defense);
            }
         }), 10, equip, () -> Ingredient.EMPTY, List.of(new Layer(id(name))), 0.0F, 0.0F));
   }

   public static boolean isMask(ItemStack stack) {
      return stack.is(OXYGEN_MASK.get()) || stack.is(EXPEDITION_HELMET.get());
   }

   public static boolean isHelmet(ItemStack stack) {
      return stack.is(CLIMBING_HELMET.get()) || stack.is(EXPEDITION_HELMET.get());
   }

   public static boolean shadesEyes(ItemStack stack) {
      return stack.is(GLACIER_GOGGLES.get()) || isMask(stack) || isHelmet(stack);
   }

   public static boolean maskHasOxygen(ItemStack stack) {
      return isMask(stack) && stack.getDamageValue() < stack.getMaxDamage() - 1;
   }

   public static boolean clipRope(Player player, Level level, BlockPos pos) {
      if (!Belay.hasRope(player)) {
         return false;
      } else {
         CompoundTag data = player.getPersistentData();
         Belay.clip(player, pos);
         level.playSound(null, pos, ModSounds.ROPE_ANCHOR.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
         player.displayClientMessage(Component.translatable("message.megamountain.clipped_in").withStyle(ChatFormatting.GREEN), true);
         return true;
      }
   }

   public static BlockHitResult pitonTarget(LivingEntity entity) {
      if (!(entity.pick(4.5, 1.0F, false) instanceof BlockHitResult hit) || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
         return null;
      }

      if (hit.getDirection().getAxis().isVertical()) {
         return null;
      } else {
         Level level = entity.level();
         BlockPos spot = hit.getBlockPos().relative(hit.getDirection());
         return level.getBlockState(spot).canBeReplaced() && level.getBlockState(hit.getBlockPos()).isFaceSturdy(level, hit.getBlockPos(), hit.getDirection())
            ? hit
            : null;
      }
   }

   private static boolean snowy(BlockState st) {
      return st.is(Blocks.SNOW_BLOCK) || st.is(Blocks.POWDER_SNOW) || st.is(Blocks.SNOW);
   }

   public static void register(IEventBus bus) {
      MATERIALS.register(bus);
      EFFECTS.register(bus);
      ITEMS.register(bus);
      TABS.register(bus);
   }

   private static class Described extends Item {
      Described(Properties p) {
         super(p);
      }

      @Override
      public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
         lines.add(Component.translatable(this.getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
      }
   }

   private static class DescribedBlock extends BlockItem {
      DescribedBlock(Block block) {
         super(block, new Properties());
      }

      @Override
      public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
         lines.add(Component.translatable(this.getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
      }
   }

   private static class Effect extends MobEffect {
      Effect(MobEffectCategory category, int color) {
         super(category, color);
      }
   }

   private static class Gear extends ArmorItem {
      Gear(Holder<ArmorMaterial> material, Type type, int durability) {
         super(material, type, new Properties().durability(durability));
      }

      @Override
      public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
         lines.add(Component.translatable(this.getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
      }
   }
}
