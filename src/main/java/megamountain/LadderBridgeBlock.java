package megamountain;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LadderBridgeBlock extends Block {
   public static final EnumProperty<Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
   public static final BooleanProperty FIXED = BooleanProperty.create("fixed");
   public static final int MAX_SPAN = 6;
   private static final VoxelShape ALONG_Z = Block.box(1.0, 13.0, 0.0, 15.0, 16.0, 16.0);
   private static final VoxelShape ALONG_X = Block.box(0.0, 13.0, 1.0, 16.0, 16.0, 15.0);

   public LadderBridgeBlock(Properties properties) {
      super(properties);
      this.registerDefaultState(this.stateDefinition.any().setValue(AXIS, Axis.Z).setValue(FIXED, Boolean.valueOf(false)));
   }

   @Override
   protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
      builder.add(AXIS, FIXED);
   }

   @Override
   protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
      return state.getValue(AXIS) == Axis.X ? ALONG_X : ALONG_Z;
   }

   private static boolean holds(LevelReader level, BlockPos pos, Direction toward, Axis axis) {
      BlockPos at = pos.relative(toward);
      BlockState st = level.getBlockState(at);
      return st.getBlock() instanceof LadderBridgeBlock ? st.getValue(AXIS) == axis : st.isFaceSturdy(level, at, toward.getOpposite());
   }

   @Override
   protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
      if (state.getValue(FIXED)) {
         return true;
      } else {
         Axis axis = state.getValue(AXIS);
         Direction a = Direction.fromAxisAndDirection(axis, AxisDirection.POSITIVE);
         return holds(level, pos, a, axis) && holds(level, pos, a.getOpposite(), axis);
      }
   }

   @Override
   protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
      return dir.getAxis() == state.getValue(AXIS) && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
   }

   private static boolean gap(Level level, BlockPos pos) {
      BlockState st = level.getBlockState(pos);
      if (st.isAir() || st.is(Blocks.POWDER_SNOW) || st.canBeReplaced() && st.getFluidState().isEmpty()) {
         BlockPos below = pos.below();
         BlockState under = level.getBlockState(below);
         return under.is(Blocks.POWDER_SNOW) || under.getCollisionShape(level, below).isEmpty();
      } else {
         return false;
      }
   }

   public static class LadderItem extends BlockItem {
      public LadderItem(Block block) {
         super(block, new net.minecraft.world.item.Item.Properties().stacksTo(16));
      }

      @Override
      public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
         lines.add(Component.translatable(this.getDescriptionId() + ".desc", 6).withStyle(ChatFormatting.GRAY));
      }

      private static InteractionResult fail(Player player, Component why) {
         if (player != null) {
            player.displayClientMessage(why.copy().withStyle(ChatFormatting.YELLOW), true);
         }

         return InteractionResult.FAIL;
      }

      @Override
      public InteractionResult useOn(UseOnContext ctx) {
         Level level = ctx.getLevel();
         Player player = ctx.getPlayer();
         Direction face = ctx.getClickedFace();
         if (face == Direction.DOWN) {
            return InteractionResult.PASS;
         } else if (level.isClientSide) {
            return InteractionResult.SUCCESS;
         } else {
            Direction dir;
            BlockPos first;
            if (face == Direction.UP) {
               dir = ctx.getHorizontalDirection();
               first = ctx.getClickedPos();

               for (int i = 0; i < 3 && !LadderBridgeBlock.gap(level, first) && !(level.getBlockState(first).getBlock() instanceof LadderBridgeBlock); i++) {
                  first = first.relative(dir);
               }
            } else {
               dir = face;
               first = ctx.getClickedPos().relative(face);
            }

            if (level.getBlockState(first).getBlock() instanceof LadderBridgeBlock) {
               return InteractionResult.FAIL;
            } else if (LadderBridgeBlock.gap(level, first)
               && level.getBlockState(first.relative(dir.getOpposite())).isFaceSturdy(level, first.relative(dir.getOpposite()), dir)) {
               int span = 1;

               while (span <= 6 && LadderBridgeBlock.gap(level, first.relative(dir, span))) {
                  span++;
               }

               BlockPos far = first.relative(dir, span);
               if (span <= 6 && level.getBlockState(far).isFaceSturdy(level, far, dir.getOpposite())) {
                  ItemStack stack = ctx.getItemInHand();
                  boolean free = player != null && player.getAbilities().instabuild;
                  if (!free && stack.getCount() < span) {
                     return fail(player, Component.translatable("message.megamountain.ladder.need", span));
                  } else {
                     BlockState state = this.getBlock().defaultBlockState().setValue(LadderBridgeBlock.AXIS, dir.getAxis());

                     for (int i = 0; i < span; i++) {
                        BlockPos at = first.relative(dir, i);
                        BlockState old = level.getBlockState(at);
                        if (!old.isAir() && !old.is(Blocks.POWDER_SNOW)) {
                           level.destroyBlock(at, true);
                        }

                        level.setBlock(at, state, 3);
                     }

                     level.playSound(null, first, SoundType.METAL.getPlaceSound(), SoundSource.BLOCKS, 1.0F, 1.3F);
                     if (!free) {
                        stack.shrink(span);
                     }

                     return InteractionResult.CONSUME;
                  }
               } else {
                  return fail(player, Component.translatable("message.megamountain.ladder.no_far_side", 6));
               }
            } else {
               return fail(player, Component.translatable("message.megamountain.ladder.no_gap"));
            }
         }
      }
   }
}
