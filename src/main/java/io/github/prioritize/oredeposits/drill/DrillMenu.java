package io.github.prioritize.oredeposits.drill;

import io.github.prioritize.oredeposits.Config;
import io.github.prioritize.oredeposits.compat.SableCompat;
import io.github.prioritize.oredeposits.registry.ModMenus;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * The drill's screen: live drill info, its storage, and the "dock with redstone" toggle. The server fills
 * {@link ContainerData} from the block entity each tick; values travel as shorts, so big numbers are split in two.
 */
public class DrillMenu extends AbstractContainerMenu {
    public static final int BUTTON_TOGGLE_DOCK = 0;

    public static final int STATUS = 0, RPM = 1, STRESS_HI = 2, STRESS_LO = 3, SPEED_PCT = 4, PROGRESS = 5,
            SEC_X10 = 6, UNITS_HI = 7, UNITS_LO = 8, START_HI = 9, START_LO = 10, TIER = 11, BIT = 12,
            DOCK_MODE = 13, DOCKED = 14, ON_SHIP = 15, POWERED = 16, AUGER = 17, COUNT = 18;

    /** Where the slots are; the info panel is left of them. */
    public static final int SLOTS_X = 212, STORAGE_Y = 20, INVENTORY_Y = 90;

    private final ContainerData data;
    private final DepositDrillBlockEntity drill; // null on the client

    /** Client side. */
    public DrillMenu(int id, Inventory inv) {
        super(ModMenus.DRILL.get(), id);
        this.drill = null;
        this.data = new SimpleContainerData(COUNT);
        addDataSlots(data);
        addSlots(inv, new DrillStorage(() -> {}));
    }

    /** Server side. */
    public DrillMenu(int id, Inventory inv, DepositDrillBlockEntity drill) {
        super(ModMenus.DRILL.get(), id);
        this.drill = drill;
        this.data = new ContainerData() {
            @Override
            public int get(int i) {
                return switch (i) {
                    case STATUS -> drill.getStatus().ordinal();
                    case RPM -> Math.round(Math.abs(drill.getSpeed()));
                    case STRESS_HI -> hi(stress());
                    case STRESS_LO -> lo(stress());
                    case SPEED_PCT -> Math.round(drill.speedFactor() * 100);
                    case PROGRESS -> drill.progressPercent();
                    case SEC_X10 -> Math.min(32767, Math.round(drill.secondsPerBlock() * 10));
                    case UNITS_HI -> hi(drill.getDepositUnits() + 2);
                    case UNITS_LO -> lo(drill.getDepositUnits() + 2);
                    case START_HI -> hi(drill.getDepositStarting());
                    case START_LO -> lo(drill.getDepositStarting());
                    case TIER -> drill.getDepositTier() + 1;
                    case BIT -> drill.getBitUses();
                    case DOCK_MODE -> drill.dockWithRedstone() ? 1 : 0;
                    case DOCKED -> drill.isDocked() ? 1 : 0;
                    case ON_SHIP -> drill.isOnShip() ? 1 : 0;
                    case POWERED -> drill.isPowered() ? 1 : 0;
                    case AUGER -> drill.getAuger().ordinal();
                    default -> 0;
                };
            }

            private int stress() {
                return (int) Math.round(Config.get(Config.DRILL_STRESS_IMPACT) * Math.abs(drill.getSpeed()));
            }

            @Override
            public void set(int i, int value) {}

            @Override
            public int getCount() {
                return COUNT;
            }
        };
        addDataSlots(data);
        addSlots(inv, drill.getStorage());
    }

    private void addSlots(Inventory inv, DrillStorage storage) {
        for (int i = 0; i < DrillStorage.SLOTS; i++)
            addSlot(new SlotItemHandler(storage, i, SLOTS_X + i % 9 * 18, STORAGE_Y + i / 9 * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false; // only the drill fills it
                }
            });
        for (int i = 0; i < 27; i++)
            addSlot(new Slot(inv, i + 9, SLOTS_X + i % 9 * 18, INVENTORY_Y + i / 9 * 18));
        for (int i = 0; i < 9; i++)
            addSlot(new Slot(inv, i, SLOTS_X + i * 18, INVENTORY_Y + 58));
    }

    private static int hi(int v) {
        return (Math.max(0, v) >> 15) & 0x7FFF;
    }

    private static int lo(int v) {
        return Math.max(0, v) & 0x7FFF;
    }

    private int join(int hi, int lo) {
        return (data.get(hi) << 15) | data.get(lo);
    }

    public int get(int i) {
        return data.get(i);
    }

    public int stress() {
        return join(STRESS_HI, STRESS_LO);
    }

    /** Units left, or {@link DepositDrillBlockEntity#UNITS_NONE} / {@link DepositDrillBlockEntity#UNITS_BOTTOMLESS}. */
    public int units() {
        return join(UNITS_HI, UNITS_LO) - 2;
    }

    public int starting() {
        return join(START_HI, START_LO);
    }

    public boolean flag(int i) {
        return data.get(i) != 0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_TOGGLE_DOCK && drill != null) {
            drill.toggleDockWithRedstone();
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (index >= DrillStorage.SLOTS || !slot.hasItem())
            return ItemStack.EMPTY; // nothing can be put into the drill
        ItemStack stack = slot.getItem().copy(), before = stack.copy();
        if (!moveItemStackTo(stack, DrillStorage.SLOTS, slots.size(), true))
            return ItemStack.EMPTY;
        slot.set(stack);
        return before;
    }

    @Override
    public boolean stillValid(Player player) {
        if (drill == null)
            return true;
        if (drill.isRemoved() || player.level() != drill.getLevel())
            return false;
        // On a ship the drill's stored position is in the ship's plot, far from the player; measure in world space.
        return SableCompat.distanceSqr(drill.getLevel(), player.position(), drill.getBlockPos()) <= 64;
    }
}
