package io.github.prioritize.oredeposits.compat.radar;

import java.util.List;
import java.util.function.Predicate;

import com.happysg.radar.block.radar.receiver.AbstractRadarFrame;
import com.happysg.radar.registry.ModShapes;

import io.github.prioritize.oredeposits.compat.RadarCompat;

import net.createmod.catnip.placement.IPlacementHelper;
import net.createmod.catnip.placement.PlacementHelpers;
import net.createmod.catnip.placement.PlacementOffset;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A radar plate that also sees underground. Create: Radars counts any {@link AbstractRadarFrame} in an assembly as a
 * plate, so range and assembly work as with its own; {@link GeoRadarServer} looks for this block in the assembly.
 */
public class GeophysicalRadarPlateBlock extends AbstractRadarFrame {
    private static final int HELPER = PlacementHelpers.register(new Helper());

    private GeophysicalRadarPlateBlock(Properties properties) {
        super(properties, ModShapes.RADAR_PLATE);
    }

    public static Block create() {
        return new GeophysicalRadarPlateBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_BROWN)
                .strength(0.8f)
                .sound(SoundType.NETHERITE_BLOCK)
                .noOcclusion());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        IPlacementHelper helper = PlacementHelpers.get(HELPER);
        if (!player.isShiftKeyDown() && player.mayBuild() && helper.matchesItem(held)) {
            helper.getOffset(player, level, state, pos, hit).placeInWorld(level, (BlockItem) held.getItem(), player, hand, hit);
            return ItemInteractionResult.SUCCESS;
        }
        return super.useItemOn(held, state, level, pos, player, hand, hit);
    }

    private static final class Helper implements IPlacementHelper {
        @Override
        public Predicate<ItemStack> getItemPredicate() {
            return stack -> stack.is(RadarCompat.plateItem.get());
        }

        @Override
        public Predicate<BlockState> getStatePredicate() {
            return state -> state.getBlock() instanceof AbstractRadarFrame;
        }

        @Override
        public PlacementOffset getOffset(Player player, Level level, BlockState state, BlockPos pos, BlockHitResult ray) {
            List<Direction> sides = IPlacementHelper.orderedByDistanceExceptAxis(pos, ray.getLocation(),
                    state.getValue(FACING).getAxis(), dir -> level.getBlockState(pos.relative(dir)).canBeReplaced());
            return sides.isEmpty() ? PlacementOffset.fail()
                    : PlacementOffset.success(pos.relative(sides.get(0)), s -> s.setValue(FACING, state.getValue(FACING)));
        }
    }
}
