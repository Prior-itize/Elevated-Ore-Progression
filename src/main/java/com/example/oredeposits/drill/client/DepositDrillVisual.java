package com.example.oredeposits.drill.client;

import com.example.oredeposits.drill.DepositDrillBlockEntity;
import com.simibubi.create.content.kinetics.base.OrientedRotatingVisual;

import dev.engine_room.flywheel.api.visualization.VisualizationContext;
import dev.engine_room.flywheel.lib.model.Models;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Flywheel visual: the head spins at shaft speed while running and stops when the drill pauses. */
public class DepositDrillVisual extends OrientedRotatingVisual<DepositDrillBlockEntity> {

    public DepositDrillVisual(VisualizationContext context, DepositDrillBlockEntity be, float partialTick) {
        super(context, be, partialTick, Direction.SOUTH, be.getBlockState().getValue(BlockStateProperties.FACING),
                Models.partial(ModPartialModels.DRILL_HEAD));
        applySpeed();
    }

    @Override
    public void update(float pt) {
        applySpeed();
    }

    private void applySpeed() {
        rotatingModel.setup(blockEntity, blockEntity.isRunning() && com.example.oredeposits.Config.get(com.example.oredeposits.Config.DRILL_HEAD_ANIMATION) ? blockEntity.getSpeed() : 0)
                .setChanged();
    }
}
