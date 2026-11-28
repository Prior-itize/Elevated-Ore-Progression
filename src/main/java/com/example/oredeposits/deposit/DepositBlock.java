package com.example.oredeposits.deposit;

import java.util.List;



import com.example.oredeposits.mineral.Mineral;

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
 * One class for all five minerals, finite or bottomless. Players can break deposits, but the loot tables are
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

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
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
