package megamountain;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Blocks;

public final class ModBlocks {
   private static final Blocks BLOCKS = DeferredRegister.createBlocks("megamountain");
   private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "megamountain");
   private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, "megamountain");
   public static final DeferredBlock<ModBlocks.SummitFlagBlock> SUMMIT_FLAG = BLOCKS.register(
      "summit_flag",
      () -> new ModBlocks.SummitFlagBlock(
            Properties.of().mapColor(MapColor.COLOR_RED).strength(0.6F).noOcclusion().sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY)
         )
   );
   public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ModBlocks.SummitFlagBlockEntity>> SUMMIT_FLAG_ENTITY = BLOCK_ENTITIES.register(
      "summit_flag",
      () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(ModBlocks.SummitFlagBlockEntity::new, SUMMIT_FLAG.get()).build(null)
   );
   public static final DeferredBlock<ModBlocks.PitonBlock> PITON = BLOCKS.register(
      "piton",
      () -> new ModBlocks.PitonBlock(
            Properties.of().mapColor(MapColor.METAL).strength(0.4F).noOcclusion().noCollission().sound(SoundType.CHAIN).pushReaction(PushReaction.DESTROY)
         )
   );
   public static final DeferredBlock<ModBlocks.TentBlock> TENT = BLOCKS.register(
      "tent",
      () -> new ModBlocks.TentBlock(
            Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.3F).noOcclusion().sound(SoundType.WOOL).pushReaction(PushReaction.DESTROY)
         )
   );
   public static final DeferredBlock<Block> TENT_WALL = BLOCKS.register(
      "tent_wall", () -> new Block(Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(0.5F).sound(SoundType.WOOL).pushReaction(PushReaction.DESTROY))
   );
   public static final DeferredBlock<ModBlocks.RopeBlock> FIXED_ROPE = BLOCKS.register(
      "fixed_rope",
      () -> new ModBlocks.RopeBlock(
            Properties.of()
               .mapColor(MapColor.COLOR_ORANGE)
               .strength(0.2F)
               .noOcclusion()
               .noCollission()
               .sound(SoundType.WOOL)
               .pushReaction(PushReaction.DESTROY)
         )
   );
   public static final DeferredBlock<ModBlocks.RadioBlock> RADIO = BLOCKS.register(
      "radio", () -> new ModBlocks.RadioBlock(Properties.of().mapColor(MapColor.COLOR_GRAY).strength(1.0F).noOcclusion().sound(SoundType.METAL))
   );
   public static final DeferredBlock<ModBlocks.StoveBlock> STOVE = BLOCKS.register(
      "stove", () -> new ModBlocks.StoveBlock(Properties.of().mapColor(MapColor.METAL).strength(0.8F).noOcclusion().lightLevel(s -> 9).sound(SoundType.METAL))
   );
   public static final DeferredBlock<LadderBridgeBlock> CREVASSE_LADDER = BLOCKS.register(
      "crevasse_ladder",
      () -> new LadderBridgeBlock(
            Properties.of().mapColor(MapColor.METAL).strength(0.6F).noOcclusion().sound(SoundType.METAL).pushReaction(PushReaction.DESTROY)
         )
   );
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SPINDRIFT = PARTICLES.register("spindrift", () -> new SimpleParticleType(false));
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> RAIN = PARTICLES.register("rain", () -> new SimpleParticleType(false));
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> MIST = PARTICLES.register("mist", () -> new SimpleParticleType(false));
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BREATH = PARTICLES.register("breath", () -> new SimpleParticleType(false));
   public static final DeferredHolder<ParticleType<?>, SimpleParticleType> GLINT = PARTICLES.register("glint", () -> new SimpleParticleType(false));

   private ModBlocks() {
   }

   public static void register(IEventBus bus) {
      BLOCKS.register(bus);
      BLOCK_ENTITIES.register(bus);
      PARTICLES.register(bus);
   }

   public static class PitonBlock extends Block {
      public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
      private static final VoxelShape NORTH = Block.box(5.0, 2.0, 8.0, 11.0, 10.0, 16.0);
      private static final VoxelShape SOUTH = Block.box(5.0, 2.0, 0.0, 11.0, 10.0, 8.0);
      private static final VoxelShape WEST = Block.box(8.0, 2.0, 5.0, 16.0, 10.0, 11.0);
      private static final VoxelShape EAST = Block.box(0.0, 2.0, 5.0, 8.0, 10.0, 11.0);

      public PitonBlock(Properties properties) {
         super(properties);
         this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
      }

      @Override
      protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
         builder.add(FACING);
      }

      @Override
      protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
         return switch ((Direction)state.getValue(FACING)) {
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
            default -> NORTH;
         };
      }

      @Override
      protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
         Direction facing = state.getValue(FACING);
         BlockPos wall = pos.relative(facing.getOpposite());
         return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
      }

      @Override
      protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
         return dir == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos)
            ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState()
            : state;
      }

      @Override
      protected ItemInteractionResult useItemOn(
         ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
      ) {
         return stack.is(ModItems.FIXED_ROPE.get())
            ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
            : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
      }

      @Override
      protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
         if (!level.isClientSide && !ModItems.clipRope(player, level, pos)) {
            player.displayClientMessage(Component.translatable("message.megamountain.rope_needed"), true);
         }

         return InteractionResult.sidedSuccess(level.isClientSide);
      }
   }

   public static class RadioBlock extends Block {
      public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
      private static final VoxelShape Z = Block.box(2.0, 0.0, 4.0, 14.0, 10.0, 12.0);
      private static final VoxelShape X = Block.box(4.0, 0.0, 2.0, 12.0, 10.0, 14.0);

      public RadioBlock(Properties properties) {
         super(properties);
         this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
      }

      @Override
      protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
         builder.add(FACING);
      }

      @Override
      public BlockState getStateForPlacement(BlockPlaceContext ctx) {
         return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
      }

      @Override
      protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
         return state.getValue(FACING).getAxis() == Axis.Z ? Z : X;
      }

      @Override
      protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
         if (player instanceof ServerPlayer sp) {
            MountainEvents.forecast(sp, pos);
         }

         return InteractionResult.sidedSuccess(level.isClientSide);
      }
   }

   public static class RopeBlock extends Block {
      public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
      public static final int LENGTH = 24;
      private static final VoxelShape NORTH = Block.box(6.0, 0.0, 11.0, 10.0, 16.0, 16.0);
      private static final VoxelShape SOUTH = Block.box(6.0, 0.0, 0.0, 10.0, 16.0, 5.0);
      private static final VoxelShape WEST = Block.box(11.0, 0.0, 6.0, 16.0, 16.0, 10.0);
      private static final VoxelShape EAST = Block.box(0.0, 0.0, 6.0, 5.0, 16.0, 10.0);

      public RopeBlock(Properties properties) {
         super(properties);
         this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
      }

      @Override
      protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
         builder.add(FACING);
      }

      @Override
      protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
         return switch ((Direction)state.getValue(FACING)) {
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case EAST -> EAST;
            default -> NORTH;
         };
      }

      private static boolean holds(BlockState state) {
         return state.is(ModBlocks.FIXED_ROPE.get()) || state.is(ModBlocks.PITON.get());
      }

      @Override
      protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
         return holds(level.getBlockState(pos.above()));
      }

      @Override
      protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
         return dir == Direction.UP && !state.canSurvive(level, pos) ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : state;
      }

      public static int hang(Level level, BlockPos from) {
         BlockState top = level.getBlockState(from);
         if (!holds(top)) {
            return 0;
         } else {
            Direction facing = top.getValue(top.is(ModBlocks.PITON.get()) ? ModBlocks.PitonBlock.FACING : FACING);
            BlockPos pos = from.below();

            while (holds(level.getBlockState(pos))) {
               pos = pos.below();
            }

            int hung = 0;

            while (hung < 24 && pos.getY() > level.getMinBuildHeight()) {
               BlockState there = level.getBlockState(pos);
               if (there.is(ModBlocks.PITON.get())) {
                  pos = pos.below();
               } else {
                  if (!there.canBeReplaced() || !there.getFluidState().isEmpty()) {
                     break;
                  }

                  level.setBlock(pos, ModBlocks.FIXED_ROPE.get().defaultBlockState().setValue(FACING, facing), 3);
                  hung++;
                  pos = pos.below();
               }
            }

            return hung;
         }
      }

      @Override
      protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
         if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
         } else if (level.isClientSide) {
            return InteractionResult.SUCCESS;
         } else {
            BlockPos top = pos;

            while (holds(level.getBlockState(top.above()))) {
               top = top.above();
            }

            int coiled = 0;

            for (BlockPos p = top; holds(level.getBlockState(p)); p = p.below()) {
               if (level.getBlockState(p).is(ModBlocks.FIXED_ROPE.get())) {
                  level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 18);
                  coiled++;
               }
            }

            ItemStack back = new ItemStack(ModItems.FIXED_ROPE.get(), Math.max(1, (coiled + 24 - 1) / 24));
            if (!player.getInventory().add(back)) {
               player.drop(back, false);
            }

            level.playSound(null, pos, ModSounds.ROPE_UNCOIL.get(), SoundSource.PLAYERS, 0.8F, 1.2F);
            player.displayClientMessage(Component.translatable("message.megamountain.rope_coiled"), true);
            return InteractionResult.SUCCESS;
         }
      }
   }

   public static class StoveBlock extends Block {
      public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
      private static final VoxelShape SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 11.0, 12.0);

      public StoveBlock(Properties properties) {
         super(properties);
         this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
      }

      @Override
      protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
         builder.add(FACING);
      }

      @Override
      public BlockState getStateForPlacement(BlockPlaceContext ctx) {
         return this.defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
      }

      @Override
      protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
         return SHAPE;
      }

      private static boolean snow(ItemStack s) {
         return s.is(Items.SNOWBALL) || s.is(Items.SNOW_BLOCK) || s.is(Items.SNOW);
      }

      private static boolean emptyThermos(ItemStack s) {
         return s.is(ModItems.THERMOS.get()) && s.getDamageValue() > 0;
      }

      private static ItemStack find(Inventory inv, Predicate<ItemStack> test) {
         for (int i = 0; i < inv.getContainerSize(); i++) {
            if (test.test(inv.getItem(i))) {
               return inv.getItem(i);
            }
         }

         return ItemStack.EMPTY;
      }

      @Override
      protected ItemInteractionResult useItemOn(
         ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit
      ) {
         if (!snow(stack) && !emptyThermos(stack) && !stack.is(Items.GLASS_BOTTLE)) {
            SingleRecipeInput input = new SingleRecipeInput(stack);
            Optional<RecipeHolder<CampfireCookingRecipe>> recipe = level.getRecipeManager().getRecipeFor(RecipeType.CAMPFIRE_COOKING, input, level);
            if (recipe.isEmpty()) {
               return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            } else {
               if (!level.isClientSide && !player.getCooldowns().isOnCooldown(stack.getItem())) {
                  ItemStack cooked = recipe.get().value().assemble(input, level.registryAccess());
                  player.getCooldowns().addCooldown(stack.getItem(), 30);
                  stack.consume(1, player);
                  if (!player.getInventory().add(cooked)) {
                     player.drop(cooked, false);
                  }

                  level.playSound(null, pos, ModSounds.SIZZLE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
               }

               return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
         } else if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
         } else {
            Inventory inv = player.getInventory();
            ItemStack ice = snow(stack) ? stack : find(inv, ModBlocks.StoveBlock::snow);
            ItemStack thermos = emptyThermos(stack) ? stack : (stack.is(Items.GLASS_BOTTLE) ? ItemStack.EMPTY : find(inv, ModBlocks.StoveBlock::emptyThermos));
            ItemStack bottle = stack.is(Items.GLASS_BOTTLE) ? stack : (thermos.isEmpty() ? find(inv, s -> s.is(Items.GLASS_BOTTLE)) : ItemStack.EMPTY);
            if (ice.isEmpty()) {
               player.displayClientMessage(Component.translatable("message.megamountain.stove.no_snow"), true);
            } else if (!thermos.isEmpty()) {
               thermos.setDamageValue(0);
               ice.shrink(1);
               player.displayClientMessage(Component.translatable("message.megamountain.stove.thermos").withStyle(ChatFormatting.GREEN), true);
               level.playSound(null, pos, ModSounds.STOVE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            } else if (!bottle.isEmpty()) {
               bottle.shrink(1);
               ice.shrink(1);
               ItemStack water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
               if (!inv.add(water)) {
                  player.drop(water, false);
               }

               player.displayClientMessage(Component.translatable("message.megamountain.stove.bottle").withStyle(ChatFormatting.GREEN), true);
               level.playSound(null, pos, ModSounds.STOVE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            } else {
               player.displayClientMessage(Component.translatable("message.megamountain.stove.no_container"), true);
            }

            return ItemInteractionResult.SUCCESS;
         }
      }

      @Override
      protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
         if (!level.isClientSide) {
            player.displayClientMessage(Component.translatable("message.megamountain.stove.hint"), true);
         }

         return InteractionResult.sidedSuccess(level.isClientSide);
      }

      @Override
      public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
         double x = (double)pos.getX() + 0.5;
         double y = (double)pos.getY() + 0.78;
         double z = (double)pos.getZ() + 0.5;
         if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.CLOUD, x + (random.nextDouble() - 0.5) * 0.2, y + 0.1, z + (random.nextDouble() - 0.5) * 0.2, 0.0, 0.03, 0.0);
         }

         if (random.nextInt(4) == 0) {
            level.addParticle(
               ParticleTypes.SMALL_FLAME,
               x + (random.nextDouble() - 0.5) * 0.25,
               (double)pos.getY() + 0.42,
               z + (random.nextDouble() - 0.5) * 0.25,
               0.0,
               0.0,
               0.0
            );
         }
      }
   }

   public static class SummitFlagBlock extends Block implements EntityBlock {
      public static final IntegerProperty ROTATION = BlockStateProperties.ROTATION_16;
      private static final VoxelShape SHAPE = Block.box(7.0, 0.0, 7.0, 9.0, 16.0, 9.0);

      public SummitFlagBlock(Properties properties) {
         super(properties);
         this.registerDefaultState(this.stateDefinition.any().setValue(ROTATION, Integer.valueOf(0)));
      }

      @Override
      protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
         builder.add(ROTATION);
      }

      @Override
      protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
         return SHAPE;
      }

      @Override
      protected RenderShape getRenderShape(BlockState state) {
         return RenderShape.ENTITYBLOCK_ANIMATED;
      }

      @Override
      public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
         return new ModBlocks.SummitFlagBlockEntity(pos, state);
      }

      @Override
      protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
         return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
      }

      @Override
      protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
         return dir == Direction.DOWN && !state.canSurvive(level, pos) ? net.minecraft.world.level.block.Blocks.AIR.defaultBlockState() : state;
      }

      @Override
      protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
         if (!level.isClientSide && level.getBlockEntity(pos) instanceof ModBlocks.SummitFlagBlockEntity flag && !flag.planter.isEmpty()) {
            player.displayClientMessage(
               Component.translatable("message.megamountain.flag.planted_by", flag.planter, flag.day, pos.getY()).withStyle(ChatFormatting.GOLD), true
            );
         }

         return InteractionResult.sidedSuccess(level.isClientSide);
      }

      @Override
      public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
         return new ItemStack(ModItems.SUMMIT_FLAG.get());
      }

      @Override
      public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
         if (random.nextFloat() < 0.04F + ClientState.wind * 0.3F) {
            level.playLocalSound(
               (double)pos.getX() + 0.5,
               (double)pos.getY() + 1.5,
               (double)pos.getZ() + 0.5,
               ModSounds.FLAG_FLAP.get(),
               SoundSource.BLOCKS,
               0.25F + ClientState.wind * 0.6F,
               0.85F + random.nextFloat() * 0.3F,
               false
            );
         }
      }
   }

   public static class SummitFlagBlockEntity extends BlockEntity {
      public String planter = "";
      public long day;

      public SummitFlagBlockEntity(BlockPos pos, BlockState state) {
         super(ModBlocks.SUMMIT_FLAG_ENTITY.get(), pos, state);
      }

      @Override
      protected void saveAdditional(CompoundTag tag, Provider registries) {
         super.saveAdditional(tag, registries);
         tag.putString("planter", this.planter);
         tag.putLong("day", this.day);
      }

      @Override
      protected void loadAdditional(CompoundTag tag, Provider registries) {
         super.loadAdditional(tag, registries);
         this.planter = tag.getString("planter");
         this.day = tag.getLong("day");
      }

      @Override
      public CompoundTag getUpdateTag(Provider registries) {
         return this.saveWithoutMetadata(registries);
      }

      @Override
      public Packet<ClientGamePacketListener> getUpdatePacket() {
         return ClientboundBlockEntityDataPacket.create(this);
      }
   }

   public static class TentBlock extends Block {
      public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
      private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 8.0, 14.0);
      public static final int LENGTH = 4;

      public TentBlock(Properties properties) {
         super(properties);
         this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
      }

      @Override
      protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
         builder.add(FACING);
      }

      @Override
      protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
         return SHAPE;
      }

      private static List<BlockPos> fabric(BlockPos pack, Direction door) {
         Direction side = door.getClockWise();
         List<BlockPos> out = new ArrayList<>();

         for (int k = 0; k < 4; k++) {
            BlockPos mid = pack.relative(door, k);

            for (int up = 0; up <= 1; up++) {
               out.add(mid.relative(side).above(up));
               out.add(mid.relative(side.getOpposite()).above(up));
            }

            out.add(mid.above(2));
         }

         out.add(pack.relative(door, -1));
         out.add(pack.relative(door, -1).above());
         return out;
      }

      public static boolean pitch(Level level, BlockPos pack, Direction door) {
         for (int k = 0; k < 4; k++) {
            BlockPos mid = pack.relative(door, k);
            if (!level.getBlockState(mid).canBeReplaced()
               || !level.getBlockState(mid.above()).canBeReplaced()
               || !level.getBlockState(mid.below()).isFaceSturdy(level, mid.below(), Direction.UP)) {
               return false;
            }
         }

         for (BlockPos pos : fabric(pack, door)) {
            if (level.getBlockState(pos).canBeReplaced()) {
               level.setBlock(pos, ModBlocks.TENT_WALL.get().defaultBlockState(), 3);
            }
         }

         for (int kx = 0; kx < 4; kx++) {
            level.setBlock(pack.relative(door, kx), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(pack.relative(door, kx).above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
         }

         level.setBlock(pack, ModBlocks.TENT.get().defaultBlockState().setValue(FACING, door), 3);
         BlockState bag = net.minecraft.world.level.block.Blocks.ORANGE_BED.defaultBlockState().setValue(BedBlock.FACING, door.getOpposite());
         level.setBlock(pack.relative(door, 1), bag.setValue(BedBlock.PART, BedPart.HEAD), 18);
         level.setBlock(pack.relative(door, 2), bag.setValue(BedBlock.PART, BedPart.FOOT), 18);
         return true;
      }

      @Override
      protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
         if (!state.is(newState.getBlock())) {
            Direction door = state.getValue(FACING);

            for (BlockPos p : fabric(pos, door)) {
               if (level.getBlockState(p).is(ModBlocks.TENT_WALL.get())) {
                  level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
               }
            }

            for (int k = 1; k <= 2; k++) {
               BlockPos px = pos.relative(door, k);
               if (level.getBlockState(px).is(net.minecraft.world.level.block.Blocks.ORANGE_BED)) {
                  level.setBlock(px, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 50);
               }
            }
         }

         super.onRemove(state, level, pos, newState, moved);
      }
   }
}
