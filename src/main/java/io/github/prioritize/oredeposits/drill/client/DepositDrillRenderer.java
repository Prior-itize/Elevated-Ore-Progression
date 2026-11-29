package io.github.prioritize.oredeposits.drill.client;

import io.github.prioritize.oredeposits.drill.DepositDrillBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;

import dev.engine_room.flywheel.api.visualization.VisualizationManager;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Fallback renderer used when Flywheel is off. Spins the head with the shaft while the drill is running and
 * holds it still otherwise.
 */
public class DepositDrillRenderer extends KineticBlockEntityRenderer<DepositDrillBlockEntity> {

    public DepositDrillRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(DepositDrillBlockEntity be, float partialTicks, PoseStack ms, MultiBufferSource buffer,
                              int light, int overlay) {
        if (VisualizationManager.supportsVisualization(be.getLevel()))
            return;
        BlockState state = getRenderedBlockState(be);
        Direction.Axis axis = getRotationAxisOf(be);
        float angle = be.isRunning() && io.github.prioritize.oredeposits.Config.get(io.github.prioritize.oredeposits.Config.DRILL_HEAD_ANIMATION) ? getAngleForBe(be, be.getBlockPos(), axis) : 0;
        kineticRotationTransform(getRotatedModel(be, state), be, axis, angle, light)
                .renderInto(ms, buffer.getBuffer(getRenderType(be, state)));
    }

    @Override
    protected SuperByteBuffer getRotatedModel(DepositDrillBlockEntity be, BlockState state) {
        return CachedBuffers.partialFacing(ModPartialModels.DRILL_HEAD, state);
    }
}
