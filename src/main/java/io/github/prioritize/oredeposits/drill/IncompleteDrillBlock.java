package io.github.prioritize.oredeposits.drill;

import java.util.List;

import io.github.prioritize.oredeposits.registry.ModBlocks;
import io.github.prioritize.oredeposits.registry.ModDataComponents;
import io.github.prioritize.oredeposits.registry.ModItems;
import com.simibubi.create.AllShapes;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The drill body without a bit. Using a Diamond Drill Bit on it (like andesite alloy on a casing) turns it into a
 * working Deposit Drill facing the same way, with a fresh 8/8 bit.
 */
public class IncompleteDrillBlock extends DirectionalBlock {
    public static final com.mojang.serialization.MapCodec<IncompleteDrillBlock> CODEC = simpleCodec(IncompleteDrillBlock::new);

    public IncompleteDrillBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP));
    }

    @Override
    protected com.mojang.serialization.MapCodec<? extends DirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Same rule as Create's directional kinetic blocks: the head points away from you, or at you when sneaking. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction nearest = context.getNearestLookingDirection();
        boolean sneaking = context.getPlayer() != null && context.getPlayer().isShiftKeyDown();
        return defaultBlockState().setValue(FACING, sneaking ? nearest : nearest.getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return AllShapes.CASING_12PX.get(state.getValue(FACING));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ModItems.DIAMOND_DRILL_BIT.get()))
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            BlockState drill = ModBlocks.DEPOSIT_DRILL.get().defaultBlockState()
                    .setValue(DirectionalKineticBlock.FACING, state.getValue(FACING));
            level.setBlockAndUpdate(pos, drill);
            if (level.getBlockEntity(pos) instanceof DepositDrillBlockEntity be)
                be.setBitUses(ModDataComponents.MAX_BIT_USES);
            if (!player.getAbilities().instabuild)
                stack.shrink(1);
            level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6f, 1.4f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (!io.github.prioritize.oredeposits.Config.get(io.github.prioritize.oredeposits.Config.SHOW_ITEM_TOOLTIPS))
            return;
        tooltip.add(Component.translatable("oredeposits.incomplete_drill.needs_bit").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("oredeposits.incomplete_drill.tooltip").withStyle(ChatFormatting.GRAY));
    }
}
