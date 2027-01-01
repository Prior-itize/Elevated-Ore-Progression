package io.github.prioritize.oredeposits.drill;

import java.util.List;

import javax.annotation.Nullable;

import io.github.prioritize.oredeposits.deposit.DepositBlock;
import io.github.prioritize.oredeposits.deposit.DepositBlockEntity;
import io.github.prioritize.oredeposits.deposit.DepositRules;
import io.github.prioritize.oredeposits.deposit.DepositTier;
import io.github.prioritize.oredeposits.Config;
import io.github.prioritize.oredeposits.compat.SableCompat;
import io.github.prioritize.oredeposits.registry.ModDataComponents;
import io.github.prioritize.oredeposits.registry.ModItems;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Runs the extraction cycle. The server decides everything; the client only receives {@code running}
 * (plus the speed Create already syncs) to animate the head.
 */
public class DepositDrillBlockEntity extends KineticBlockEntity {
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final String TAG_STORAGE = "Storage";
    private static final String TAG_STORED = "Stored";
    private static final String TAG_AUGER = "Auger";
    private static final String TAG_PROGRESS = "Progress";
    private static final String TAG_RUNNING = "Running";
    private static final String TAG_STATUS = "Status";
    private static final String TAG_UNITS = "DepositUnits";
    private static final String TAG_TIER = "DepositTier";
    private static final String TAG_STARTING = "DepositStarting";
    private static final String TAG_CYCLE = "Cycle";
    private static final String TAG_BIT = "BitUses";
    private static final String TAG_DOCK_MODE = "DockWithRedstone";
    private static final String TAG_DOCKED = "Docked";
    private static final String TAG_ON_SHIP = "OnShip";
    private static final String TAG_POWERED = "Powered";
    /** Synced for the goggle tooltip: units left in the deposit, or one of these markers. */
    public static final int UNITS_NONE = -2, UNITS_BOTTOMLESS = -1;

    public enum Status { IDLE, NO_DEPOSIT, NO_POWER, OUTPUT_BLOCKED, RUNNING }

    /** An Auger Shaft on the drill's shaft side: none, carrying items away, or turning towards the drill. */
    public enum Auger { NONE, LIFTING, REVERSED }

    private final DrillStorage storage = new DrillStorage(this::setChanged);
    /** Items in the storage and the auger's state, synced for the goggles and the screen. */
    private int stored;
    private Auger auger = Auger.NONE;

    /** Drilling progress in ticks at full speed; grows by (RPM / full-speed RPM) each tick. */
    private float progress;
    private boolean running;
    private Status status = Status.IDLE;
    private int depositUnits = UNITS_NONE;
    private int depositTier = -1;
    private int depositStarting = 0;
    /** Ticks per output for the current deposit, synced so the client can count down. */
    private int cycleTicks = 0;
    private boolean outputThisTick;
    /** Uses left on the Diamond Drill Bit (8 when new). */
    private int bitUses = ModDataComponents.MAX_BIT_USES;
    /** On a ship: lock the ship to the deposit while a redstone signal is on. Set in the drill's screen. */
    private boolean dockWithRedstone = false;
    private boolean onShip, powered, docked;
    /** Sable constraint while docked; never saved, rebuilt on load if the conditions still hold. */
    @Nullable
    private Object dockHandle;

    public DepositDrillBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public Status getStatus() {
        return status;
    }

    public DrillStorage getStorage() {
        return storage;
    }

    public Auger getAuger() {
        return auger;
    }

    public boolean isRunning() {
        return running;
    }

    public int getBitUses() {
        return bitUses;
    }

    public void setBitUses(int uses) {
        bitUses = Math.max(0, Math.min(ModDataComponents.MAX_BIT_USES, uses));
        setChanged();
    }

    public boolean dockWithRedstone() {
        return dockWithRedstone;
    }

    public void toggleDockWithRedstone() {
        dockWithRedstone = !dockWithRedstone;
        setChanged();
        sendData();
    }

    public boolean isOnShip() {
        return onShip;
    }

    public boolean isPowered() {
        return powered;
    }

    public boolean isDocked() {
        return docked;
    }

    public int getDepositUnits() {
        return depositUnits;
    }

    public int getDepositStarting() {
        return depositStarting;
    }

    public int getDepositTier() {
        return depositTier;
    }

    /** The world block the drill head touches (on a ship this is in world space, not ship space). */
    public BlockPos depositPos() {
        return SableCompat.touchedBlock(level, worldPosition, getFacing());
    }

    /** 0..1: how fast the drill works at its current speed. Full speed (1 block/s on finite deposits) at the config RPM. */
    public float speedFactor() {
        float full = Config.get(Config.FULL_SPEED_RPM);
        return full <= 0 ? 1 : Math.min(1f, Math.abs(getSpeed()) / full);
    }

    public Direction getFacing() {
        return getBlockState().getValue(DirectionalKineticBlock.FACING);
    }

    private boolean hasPower() {
        return getSpeed() != 0 && Math.abs(getSpeed()) >= Config.get(Config.MIN_RPM)
                && !isOverStressed() && isSpeedRequirementFulfilled();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null)
            return;
        if (level.isClientSide) {
            // Client only predicts the countdown between server syncs.
            if (running && progress < cycleTicks)
                progress += speedFactor();
            return;
        }
        updateLight();
        boolean wasShip = onShip, wasPowered = powered, wasDocked = docked;
        onShip = SableCompat.onShip(level, worldPosition);
        powered = level.hasNeighborSignal(worldPosition);
        updateDocking();
        boolean flagsChanged = wasShip != onShip || wasPowered != powered || wasDocked != docked;

        Auger wasAuger = auger;
        auger = readAuger();
        Status next = runCycle();
        // With an auger carrying items away, everything goes up it; otherwise into the containers at the sides.
        if (auger != Auger.LIFTING && (outputThisTick || level.getGameTime() % 8 == 0) && !storage.isEmpty())
            storage.moveOneStack(DrillOutput.containers(level, worldPosition, getFacing()));
        int nowStored = storage.itemCount();
        flagsChanged |= wasAuger != auger || nowStored != stored && level.getGameTime() % 10 == 0;
        boolean nowRunning = next == Status.RUNNING;
        int units = readDepositUnits();
        int tier = readDepositTier();
        int starting = readDepositStarting();
        int cycle = readCycleTicks();
        if (nowRunning != running || next != status || units != depositUnits || tier != depositTier
                || starting != depositStarting || cycle != cycleTicks || outputThisTick || flagsChanged) {
            outputThisTick = false;
            running = nowRunning;
            status = next;
            depositUnits = units;
            depositTier = tier;
            depositStarting = starting;
            cycleTicks = cycle;
            stored = nowStored;
            sendData();
        }
    }

    private Auger readAuger() {
        Direction back = getFacing().getOpposite();
        if (getSpeed() == 0 || !DrillOutput.isAuger(level.getBlockState(worldPosition.relative(back))))
            return Auger.NONE;
        // An auger moves items along its axis, towards positive when it turns with positive speed.
        return getSpeed() > 0 == (back.getAxisDirection() == Direction.AxisDirection.POSITIVE) ? Auger.LIFTING : Auger.REVERSED;
    }

    /** Broken or replaced (not moved by a ship or contraption, which take the block entity's data along). */
    @Override
    public void destroy() {
        super.destroy();
        if (level != null && !level.isClientSide)
            storage.drop(level, worldPosition);
    }

    /** Docks the ship to the deposit while on a ship, docking is enabled and a redstone signal is on. */
    private void updateDocking() {
        boolean want = dockWithRedstone && onShip && powered && Config.get(Config.SHIP_DOCKING)
                && Config.get(Config.DRILL_ON_SHIPS)
                && level.getBlockState(depositPos()).getBlock() instanceof DepositBlock;
        if (want && !SableCompat.isDocked(dockHandle)) {
            dockHandle = SableCompat.dock(level, worldPosition, getFacing());
            LOGGER.debug("Drill at {} docked to deposit at {}: {}", worldPosition, depositPos(), dockHandle != null);
        } else if (!want && dockHandle != null) {
            releaseDock();
            LOGGER.debug("Drill at {} undocked", worldPosition);
        }
        docked = SableCompat.isDocked(dockHandle);
    }

    private void releaseDock() {
        SableCompat.undock(dockHandle);
        dockHandle = null;
        docked = false;
    }

    @Override
    public void invalidate() {
        super.invalidate();
        releaseDock();
    }

    @Override
    public void remove() {
        super.remove();
        releaseDock();
    }

    private Status runCycle() {
        BlockPos depositPos = depositPos();
        BlockState depositState = level.getBlockState(depositPos);
        if (!(depositState.getBlock() instanceof DepositBlock deposit) || onShip && !Config.get(Config.DRILL_ON_SHIPS))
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
            progress += speedFactor();
            setChanged();
            if (progress < cycle)
                return Status.RUNNING;
        }

        // Cycle complete: output first, so a full storage pauses without consuming the deposit.
        int count = Config.get(Config.ITEMS_PER_CYCLE);
        if (depositBE != null)
            count = Math.min(count, depositBE.getRemaining());
        ItemStack output = new ItemStack(ModItems.RICH_COBBLESTONE.get(deposit.mineral()).get(), count);
        if (!storage.fits(output))
            return Status.OUTPUT_BLOCKED;

        if (depositBE != null && depositBE.extract(count) <= 0)
            return pause(Status.NO_DEPOSIT, true);
        storage.store(output);
        progress = 0;
        outputThisTick = true;
        setChanged();
        return Status.RUNNING;
    }

    private int readDepositUnits() {
        BlockPos depositPos = depositPos();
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
        return level.getBlockEntity(depositPos()) instanceof DepositBlockEntity be ? be.getStarting() : 0;
    }

    private int readCycleTicks() {
        return level.getBlockState(depositPos()).getBlock() instanceof DepositBlock d
                ? DepositRules.cycleTicks(d.isBottomless()) : 0;
    }

    private int readDepositTier() {
        return level.getBlockEntity(depositPos()) instanceof DepositBlockEntity be ? be.getTier().ordinal() : -1;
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
        if (clientPacket)
            tag.putInt(TAG_STORED, stored);
        else
            tag.put(TAG_STORAGE, storage.serializeNBT(registries));
        tag.putString(TAG_AUGER, auger.name());
        tag.putBoolean(TAG_RUNNING, running);
        tag.putString(TAG_STATUS, status.name());
        tag.putInt(TAG_UNITS, depositUnits);
        tag.putInt(TAG_TIER, depositTier);
        tag.putInt(TAG_STARTING, depositStarting);
        tag.putInt(TAG_CYCLE, cycleTicks);
        tag.putFloat(TAG_PROGRESS, progress);
        tag.putInt(TAG_BIT, bitUses);
        tag.putBoolean(TAG_DOCK_MODE, dockWithRedstone);
        tag.putBoolean(TAG_ON_SHIP, onShip);
        tag.putBoolean(TAG_POWERED, powered);
        tag.putBoolean(TAG_DOCKED, docked);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        if (clientPacket)
            stored = tag.getInt(TAG_STORED);
        else if (tag.contains(TAG_STORAGE))
            storage.deserializeNBT(registries, tag.getCompound(TAG_STORAGE));
        try {
            auger = Auger.valueOf(tag.getString(TAG_AUGER));
        } catch (IllegalArgumentException e) {
            auger = Auger.NONE;
        }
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
        progress = tag.getFloat(TAG_PROGRESS);
        bitUses = tag.contains(TAG_BIT) ? tag.getInt(TAG_BIT) : ModDataComponents.MAX_BIT_USES;
        dockWithRedstone = tag.getBoolean(TAG_DOCK_MODE);
        onShip = tag.getBoolean(TAG_ON_SHIP);
        powered = tag.getBoolean(TAG_POWERED);
        docked = tag.getBoolean(TAG_DOCKED);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        bitUses = input.getOrDefault(ModDataComponents.BIT_USES.get(), ModDataComponents.MAX_BIT_USES);
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        builder.set(ModDataComponents.BIT_USES.get(), bitUses);
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        super.removeComponentsFromTag(tag);
        tag.remove(TAG_BIT);
    }

    /** Seconds until the next block, counting 3s, 2s, 1s, 0s. */
    public int secondsUntilNext() {
        float rate = speedFactor();
        if (rate <= 0)
            return 0;
        return Math.max(0, (int) Math.ceil((cycleTicks - progress) / rate / 20f));
    }

    /** Seconds per block at the current speed, or 0 when there is no deposit or no power. */
    public float secondsPerBlock() {
        float rate = speedFactor();
        return cycleTicks <= 0 || rate <= 0 ? 0 : cycleTicks / rate / 20f;
    }

    /** 0..100 */
    public int progressPercent() {
        return cycleTicks <= 0 ? 0 : Math.min(100, (int) (progress * 100 / cycleTicks));
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        // Create's base adds "Kinetic Stats / Stress Impact: N su". Works with engineer's goggles and, through
        // Create's goggle predicate, the Aeronautics aviator's goggles.
        boolean base = super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        if (!Config.get(Config.SHOW_GOGGLE_INFO))
            return base;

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

        tooltip.add(Component.literal("    ")
                .append(Component.translatable("oredeposits.drill.bit", bitUses, ModDataComponents.MAX_BIT_USES))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.literal("    ")
                .append(Component.translatable("oredeposits.drill.stored", String.format("%,d", stored)))
                .withStyle(ChatFormatting.GRAY));
        if (auger != Auger.NONE)
            tooltip.add(Component.literal("    ")
                    .append(Component.translatable("oredeposits.drill.auger." + auger.name().toLowerCase()))
                    .withStyle(auger == Auger.LIFTING ? ChatFormatting.GREEN : ChatFormatting.GOLD));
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
