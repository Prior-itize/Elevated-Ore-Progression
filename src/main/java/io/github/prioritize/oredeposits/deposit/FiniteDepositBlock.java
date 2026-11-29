package io.github.prioritize.oredeposits.deposit;

import org.jetbrains.annotations.Nullable;

import io.github.prioritize.oredeposits.mineral.Mineral;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A finite deposit: keeps its tier and remaining units in a {@link DepositBlockEntity}. */
public class FiniteDepositBlock extends DepositBlock implements EntityBlock {
    public FiniteDepositBlock(Mineral mineral, Properties properties) {
        super(mineral, false, properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DepositBlockEntity(pos, state);
    }
}
