package io.github.prioritize.oredeposits.deposit;

import java.util.List;



import io.github.prioritize.oredeposits.mineral.Mineral;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;

/**
 * One class for all minerals, finite or bottomless. Players can break deposits, but the loot tables are
 * empty, so the only way to get rich cobblestone out is the deposit drill. Finite deposits keep their remaining
 * amount in a block entity ({@link FiniteDepositBlock}); bottomless deposits need no state, so they are plain blocks
 * (a block entity type on them made worldgen log a warning for every bottomless deposit it loaded).
 */
public class DepositBlock extends Block {
    private final Mineral mineral;
    private final boolean bottomless;

    public DepositBlock(Mineral mineral, boolean bottomless, Properties properties) {
        super(properties.pushReaction(PushReaction.BLOCK));
        this.mineral = mineral;
        this.bottomless = bottomless;
    }

    public Mineral mineral() {
        return mineral;
    }

    public boolean isBottomless() {
        return bottomless;
    }

    /** Keeps the radars' index up to date when a deposit is placed or removed. */
    @Override
    protected void onPlace(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (level instanceof net.minecraft.server.level.ServerLevel server)
            io.github.prioritize.oredeposits.scanner.DepositIndex.markChanged(server, pos);
    }

    @Override
    protected void onRemove(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (level instanceof net.minecraft.server.level.ServerLevel server)
            io.github.prioritize.oredeposits.scanner.DepositIndex.markChanged(server, pos);
    }

    /** Config playersCanBreakDeposits: off makes deposits unbreakable for survival players. */
    @Override
    protected float getDestroyProgress(BlockState state, net.minecraft.world.entity.player.Player player,
                                       net.minecraft.world.level.BlockGetter level, net.minecraft.core.BlockPos pos) {
        if (!player.isCreative() && !io.github.prioritize.oredeposits.Config.get(io.github.prioritize.oredeposits.Config.PLAYERS_CAN_BREAK_DEPOSITS))
            return 0;
        return super.getDestroyProgress(state, player, level, pos);
    }

    /** Backs up {@link #getDestroyProgress} on the server (e.g. instant-break tools from other mods). */
    public static void onBreak(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent event) {
        if (event.getState().getBlock() instanceof DepositBlock && !event.getPlayer().isCreative()
                && !io.github.prioritize.oredeposits.Config.get(io.github.prioritize.oredeposits.Config.PLAYERS_CAN_BREAK_DEPOSITS))
            event.setCanceled(true);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (!io.github.prioritize.oredeposits.Config.get(io.github.prioritize.oredeposits.Config.SHOW_ITEM_TOOLTIPS))
            return;
        if (bottomless) {
            tooltip.add(Component.translatable("oredeposits.deposit.tooltip.bottomless").withStyle(ChatFormatting.LIGHT_PURPLE));
            tooltip.add(Component.translatable("oredeposits.deposit.tooltip.bottomless_where").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("oredeposits.deposit.tooltip.finite").withStyle(ChatFormatting.GRAY));
            for (DepositTier tier : DepositTier.values())
                tooltip.add(Component.literal("  ")
                        .append(Component.translatable("oredeposits.deposit.tooltip.tier",
                                Component.translatable(tier.translationKey()), String.format("%,d", tier.amount())))
                        .withStyle(ChatFormatting.DARK_GRAY));
        }
        tooltip.add(Component.translatable("oredeposits.deposit.tooltip.drill").withStyle(ChatFormatting.DARK_GRAY));
    }
}
