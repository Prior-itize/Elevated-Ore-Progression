package com.example.oredeposits.drill;

import java.util.List;

import javax.annotation.Nullable;

import com.example.oredeposits.deposit.DepositBlock;
import com.example.oredeposits.deposit.DepositBlockEntity;
import com.example.oredeposits.deposit.DepositRules;
import com.example.oredeposits.deposit.DepositTier;
import com.example.oredeposits.registry.ModItems;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Runs the extraction cycle. The server decides everything; the client only receives {@code running}
 * (plus the speed Create already syncs) to animate the head.
 */
public class DepositDrillBlockEntity extends KineticBlockEntity {
    private static final String TAG_PROGRESS = "Progress";
    private static final String TAG_RUNNING = "Running";
    private static final String TAG_STATUS = "Status";
    private static final String TAG_UNITS = "DepositUnits";
    private static final String TAG_TIER = "DepositTier";
    private static final String TAG_STARTING = "DepositStarting";
    private static final String TAG_CYCLE = "Cycle";
    /** Synced for the goggle tooltip: units left in the deposit, or one of these markers. */
    public static final int UNITS_NONE = -2, UNITS_BOTTOMLESS = -1;

    public enum Status { IDLE, NO_DEPOSIT, NO_POWER, OUTPUT_BLOCKED, RUNNING }

    private int progress;
    private boolean running;
    private Status status = Status.IDLE;
    private int depositUnits = UNITS_NONE;
    private int depositTier = -1;
    private int depositStarting = 0;
    /** Ticks per output for the current deposit, synced so the client can count down. */
    private int cycleTicks = 0;
    private boolean outputThisTick;

    public DepositDrillBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public Status getStatus() {
        return status;
    }

    public boolean isRunning() {
        return running;
    }

    public Direction getFacing() {
        return getBlockState().getValue(DirectionalKineticBlock.FACING);
    }

    private boolean hasPower() {
        return getSpeed() != 0 && !isOverStressed() && isSpeedRequirementFulfilled();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null)
            return;
        if (level.isClientSide) {
            // Client only predicts the countdown between server syncs.
            if (running && progress < cycleTicks)
                progress++;
            return;
        }
        updateLight();

        Status next = runCycle();
        boolean nowRunning = next == Status.RUNNING;
        int units = readDepositUnits();
        int tier = readDepositTier();
        int starting = readDepositStarting();
        int cycle = readCycleTicks();
        if (nowRunning != running || next != status || units != depositUnits || tier != depositTier
                || starting != depositStarting || cycle != cycleTicks || outputThisTick) {
            outputThisTick = false;
            running = nowRunning;
            status = next;
            depositUnits = units;
            depositTier = tier;
            depositStarting = starting;
            cycleTicks = cycle;
            sendData();
        }
    }

    private Status runCycle() {
        BlockPos depositPos = worldPosition.relative(getFacing());
        BlockState depositState = level.getBlockState(depositPos);
        if (!(depositState.getBlock() instanceof DepositBlock deposit))
            return pause(Status.NO_DEPOSIT, true);

        @Nullable DepositBlockEntity depositBE = null;
        if (!deposit.isBottomless()) {
            if (!(level.getBlockEntity(depositPos) instanceof DepositBlockEntity be) || be.getRemaining() <= 0)
                return pause(Status.NO_DEPOSIT, true);
            depositBE = be;
        }

        if (!hasPower())
            return pause(Status.NO_POWER, false);

        int cycle = DepositRules.cycleTicks(deposit.isBottomless());
        if (progress < cycle) {
            progress++;
            setChanged();
            if (progress < cycle)
                return Status.RUNNING;
        }

        // Cycle complete: output first, so a full container pauses without consuming the deposit.
        ItemStack output = new ItemStack(ModItems.RICH_COBBLESTONE.get(deposit.mineral()).get());
        IItemHandler target = DrillOutput.findAccepting(level, worldPosition, getFacing(), output);
        if (target == null)
            return Status.OUTPUT_BLOCKED;

        if (depositBE != null && !depositBE.extractOne())
            return pause(Status.NO_DEPOSIT, true);
        DrillOutput.insert(target, output);
        progress = 0;
        outputThisTick = true;
        setChanged();
        return Status.RUNNING;
    }

    private int readDepositUnits() {
        BlockPos depositPos = worldPosition.relative(getFacing());
        if (!(level.getBlockState(depositPos).getBlock() instanceof DepositBlock deposit))
            return UNITS_NONE;
        if (deposit.isBottomless())
            return UNITS_BOTTOMLESS;
        return level.getBlockEntity(depositPos) instanceof DepositBlockEntity be ? be.getRemaining() : UNITS_NONE;
    }

    private void updateLight() {
        BlockState state = getBlockState();
        int light = DepositDrillBlock.lightForSpeed(getSpeed());
        if (state.getValue(DepositDrillBlock.LIGHT) != light)
            level.setBlock(worldPosition, state.setValue(DepositDrillBlock.LIGHT, light), Block.UPDATE_CLIENTS);
    }

    private int readDepositStarting() {
        return level.getBlockEntity(worldPosition.relative(getFacing())) instanceof DepositBlockEntity be
                ? be.getStarting() : 0;
    }

    private int readCycleTicks() {
        return level.getBlockState(worldPosition.relative(getFacing())).getBlock() instanceof DepositBlock d
                ? DepositRules.cycleTicks(d.isBottomless()) : 0;
    }

    private int readDepositTier() {
        return level.getBlockEntity(worldPosition.relative(getFacing())) instanceof DepositBlockEntity be
                ? be.getTier().ordinal() : -1;
    }

    private Status pause(Status reason, boolean resetProgress) {
        if (resetProgress && progress != 0) {
            progress = 0;
            setChanged();
        }
        return reason;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean(TAG_RUNNING, running);
        tag.putString(TAG_STATUS, status.name());
        tag.putInt(TAG_UNITS, depositUnits);
        tag.putInt(TAG_TIER, depositTier);
        tag.putInt(TAG_STARTING, depositStarting);
        tag.putInt(TAG_CYCLE, cycleTicks);
        tag.putInt(TAG_PROGRESS, progress);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        running = tag.getBoolean(TAG_RUNNING);
        try {
            status = Status.valueOf(tag.getString(TAG_STATUS));
        } catch (IllegalArgumentException e) {
            status = Status.IDLE;
        }
        depositUnits = tag.contains(TAG_UNITS) ? tag.getInt(TAG_UNITS) : UNITS_NONE;
        depositTier = tag.contains(TAG_TIER) ? tag.getInt(TAG_TIER) : -1;
        depositStarting = tag.getInt(TAG_STARTING);
        cycleTicks = tag.getInt(TAG_CYCLE);
        progress = tag.getInt(TAG_PROGRESS);
    }

    /** Seconds until the next block, counting 3s, 2s, 1s, 0s. */
    public int secondsUntilNext() {
        return Math.max(0, (cycleTicks - progress + 19) / 20);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        // Create's base adds "Kinetic Stats / Stress Impact: N su". Works with engineer's goggles and, through
        // Create's goggle predicate, the Aeronautics aviator's goggles.
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);

        tooltip.add(Component.literal("    ")
                .append(Component.translatable("block.oredeposits.deposit_drill")).withStyle(ChatFormatting.WHITE));
        tooltip.add(Component.literal("    ")
                .append(Component.translatable("oredeposits.drill.status." + status.name().toLowerCase()))
                .withStyle(status == Status.RUNNING ? ChatFormatting.GREEN : ChatFormatting.GOLD));

        if (cycleTicks > 0 && (status == Status.RUNNING || status == Status.OUTPUT_BLOCKED))
            tooltip.add(Component.literal("    ")
                    .append(Component.translatable("oredeposits.drill.next", Component.literal(secondsUntilNext() + "s")
                            .withStyle(ChatFormatting.AQUA)))
                    .withStyle(ChatFormatting.GRAY));

        if (depositUnits == UNITS_BOTTOMLESS)
            tooltip.add(Component.literal("    ")
                    .append(Component.translatable("oredeposits.drill.deposit.bottomless"))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        else if (depositUnits >= 0)
            tooltip.add(Component.literal("    ")
                    .append(Component.translatable("oredeposits.drill.deposit.units",
                            Component.translatable(DepositTier.byOrdinal(depositTier).translationKey()),
                            Component.literal("[" + String.format("%,d", depositUnits) + " b / "
                                    + String.format("%,d", depositStarting) + " b]").withStyle(ChatFormatting.AQUA)))
                    .withStyle(ChatFormatting.GRAY));
        return true;
    }
}
