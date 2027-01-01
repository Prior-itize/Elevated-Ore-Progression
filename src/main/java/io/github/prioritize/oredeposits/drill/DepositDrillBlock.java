package io.github.prioritize.oredeposits.drill;

import io.github.prioritize.oredeposits.registry.ModBlockEntities;
import io.github.prioritize.oredeposits.registry.ModBlocks;
import io.github.prioritize.oredeposits.registry.ModDataComponents;
import io.github.prioritize.oredeposits.registry.ModItems;
import com.simibubi.create.content.equipment.wrench.WrenchItem;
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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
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
        if (rpm == 0 || !io.github.prioritize.oredeposits.Config.get(io.github.prioritize.oredeposits.Config.DRILL_GLOWS))
            return 0;
        return Math.max(1, Math.min(15, Math.round(3 + rpm / 256f * 12)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return AllShapes.CASING_12PX.get(state.getValue(FACING));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int uses = stack.getOrDefault(ModDataComponents.BIT_USES.get(), ModDataComponents.MAX_BIT_USES);
        tooltip.add(Component.translatable("oredeposits.drill.bit", uses, ModDataComponents.MAX_BIT_USES)
                .withStyle(uses > 2 ? ChatFormatting.AQUA : ChatFormatting.RED));
        if (!io.github.prioritize.oredeposits.Config.get(io.github.prioritize.oredeposits.Config.SHOW_ITEM_TOOLTIPS))
            return;
        tooltip.add(Component.translatable("oredeposits.drill.bit.hint").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("oredeposits.drill.tooltip.1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("oredeposits.drill.tooltip.2").withStyle(ChatFormatting.GRAY));
        if (net.neoforged.fml.ModList.get().isLoaded("simulated"))
            tooltip.add(Component.translatable("oredeposits.drill.tooltip.auger").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("oredeposits.drill.tooltip.3").withStyle(ChatFormatting.GRAY));
    }

    /**
     * Mining the drill wears the bit: the dropped drill has one use fewer. At 0 the bit is gone and the
     * drill drops as an Incomplete Drill.
     */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        int uses = params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof DepositDrillBlockEntity be
                ? be.getBitUses() : ModDataComponents.MAX_BIT_USES;
        return List.of(wornDrop(uses));
    }

    public static ItemStack wornDrop(int usesBefore) {
        if (!io.github.prioritize.oredeposits.Config.get(io.github.prioritize.oredeposits.Config.BIT_WEAR)) {
            ItemStack same = new ItemStack(ModItems.DEPOSIT_DRILL.get());
            same.set(ModDataComponents.BIT_USES.get(), Math.max(1, usesBefore));
            return same;
        }
        int left = usesBefore - io.github.prioritize.oredeposits.Config.get(io.github.prioritize.oredeposits.Config.BIT_USES_LOST_PER_MINING);
        if (left <= 0)
            return new ItemStack(ModItems.INCOMPLETE_DRILL.get());
        ItemStack stack = new ItemStack(ModItems.DEPOSIT_DRILL.get());
        stack.set(ModDataComponents.BIT_USES.get(), left);
        return stack;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        // Let the wrench (and other tools that act on blocks) do their thing; anything else opens the screen.
        if (stack.getItem() instanceof WrenchItem || player.isShiftKeyDown())
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof DepositDrillBlockEntity be))
            return InteractionResult.PASS;
        if (!level.isClientSide)
            player.openMenu(new SimpleMenuProvider((id, inv, p) -> new DrillMenu(id, inv, be),
                    Component.translatable("oredeposits.gui.title")));
        return InteractionResult.sidedSuccess(level.isClientSide);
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
