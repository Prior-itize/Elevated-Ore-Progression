package com.example.oredeposits.drill;

import com.example.oredeposits.registry.ModBlockEntities;
import com.simibubi.create.AllShapes;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.foundation.block.IBE;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The drill part of the rig. FACING points at the deposit (the head side); the input shaft is on the back.
 * Rich cobblestone goes into any inventory touching one of the four sides around the drill.
 */
public class DepositDrillBlock extends DirectionalKineticBlock implements IBE<DepositDrillBlockEntity> {

    /** 0 when unpowered; otherwise the light level, which rises with rotation speed. Also drives the lava model. */
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);

    public DepositDrillBlock(Properties properties) {
        super(properties.lightLevel(state -> state.getValue(LIGHT)));
        registerDefaultState(defaultBlockState().setValue(LIGHT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(LIGHT));
    }

    /** Light for a given rotation speed: 0 unpowered, about 4 at 16 RPM, 9 at 128 RPM, 15 at 256 RPM. */
    public static int lightForSpeed(float speed) {
        float rpm = Math.abs(speed);
        if (rpm == 0)
            return 0;
        return Math.max(1, Math.min(15, Math.round(3 + rpm / 256f * 12)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return AllShapes.CASING_12PX.get(state.getValue(FACING));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("oredeposits.drill.tooltip.1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("oredeposits.drill.tooltip.2").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(FACING).getAxis();
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == state.getValue(FACING).getOpposite();
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public Class<DepositDrillBlockEntity> getBlockEntityClass() {
        return DepositDrillBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends DepositDrillBlockEntity> getBlockEntityType() {
        return ModBlockEntities.DEPOSIT_DRILL.get();
    }
}
