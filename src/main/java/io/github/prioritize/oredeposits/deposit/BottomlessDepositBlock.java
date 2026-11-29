package io.github.prioritize.oredeposits.deposit;

import java.util.Locale;

import io.github.prioritize.oredeposits.mineral.Mineral;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * A bottomless deposit. {@link #PALETTE} only changes the host rock it is drawn in: deepslate (default, and every
 * deposit from before 0.8.0), tuff in ocean trenches, blackstone under lava lakes, bedrock in the bedrock layer.
 */
public class BottomlessDepositBlock extends DepositBlock {
    public enum Palette implements StringRepresentable {
        DEEPSLATE, TUFF, BLACKSTONE, BEDROCK;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Palette> PALETTE = EnumProperty.create("palette", Palette.class);

    public BottomlessDepositBlock(Mineral mineral, Properties properties) {
        super(mineral, true, properties);
        registerDefaultState(stateDefinition.any().setValue(PALETTE, Palette.DEEPSLATE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PALETTE);
    }

    public BlockState withPalette(Palette palette) {
        return defaultBlockState().setValue(PALETTE, palette);
    }
}
