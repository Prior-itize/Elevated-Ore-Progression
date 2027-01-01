package io.github.prioritize.oredeposits.drill;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/** The drill's own storage, as big as a barrel. Only the drill puts items in; anything can take them out. */
public class DrillStorage extends ItemStackHandler {
    public static final int SLOTS = 27;
    private final Runnable changed;

    public DrillStorage(Runnable changed) {
        super(SLOTS);
        this.changed = changed;
    }

    @Override
    protected void onContentsChanged(int slot) {
        changed.run();
    }

    public boolean fits(ItemStack stack) {
        return ItemHandlerHelper.insertItemStacked(this, stack.copy(), true).isEmpty();
    }

    public void store(ItemStack stack) {
        ItemHandlerHelper.insertItemStacked(this, stack.copy(), false);
    }

    public boolean isEmpty() {
        return itemCount() == 0;
    }

    public int itemCount() {
        int n = 0;
        for (ItemStack s : stacks)
            n += s.getCount();
        return n;
    }

    /** Moves as much as fits of the first stack that can move at all. */
    public void moveOneStack(Iterable<IItemHandler> targets) {
        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = getStackInSlot(i);
            if (stack.isEmpty())
                continue;
            for (IItemHandler target : targets) {
                ItemStack left = ItemHandlerHelper.insertItemStacked(target, stack.copy(), false);
                if (left.getCount() < stack.getCount()) {
                    setStackInSlot(i, left);
                    return;
                }
            }
        }
    }

    public void drop(Level level, BlockPos pos) {
        for (int i = 0; i < SLOTS; i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), getStackInSlot(i));
            setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    /** What hoppers, funnels, augers and the screen see: take only. */
    public IItemHandler output() {
        return output;
    }

    private final net.neoforged.neoforge.items.IItemHandlerModifiable output = new net.neoforged.neoforge.items.wrapper.RangedWrapper(this, 0, SLOTS) {
        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    };
}
