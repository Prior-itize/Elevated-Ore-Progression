package io.github.prioritize.oredeposits.deposit;

import io.github.prioritize.oredeposits.Config;

import io.github.prioritize.oredeposits.registry.ModBlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Stores the remaining units of a finite deposit. A size tier (and so the amount) is rolled from the config the first time the block
 * is drilled, unless worldgen preset the tier (clusters do). Server-only state: nothing is synced.
 */
public class DepositBlockEntity extends BlockEntity {
    private static final String TAG_REMAINING = "Remaining";
    private static final String TAG_TIER = "Tier";
    private static final String TAG_STARTING = "Starting";
    private static final String TAG_PRESET = "TierPreset";
    private DepositTier tier = DepositTier.MODERATE;
    /** Units the deposit started with (the tier amount when it was rolled). */
    private int starting = -1;
    /** -1 until the first extraction rolls the starting amount. */
    private int remaining = -1;
    /** Set by worldgen (cluster centres are big, the ones around them small); the amount is still read on first use. */
    private boolean tierPreset;

    public DepositBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DEPOSIT.get(), pos, state);
    }

    public int getRemaining() {
        ensureInitialized();
        return remaining;
    }

    public int getStarting() {
        ensureInitialized();
        return starting > 0 ? starting : Math.max(remaining, tier.amount());
    }

    public DepositTier getTier() {
        ensureInitialized();
        return tier;
    }

    /** Sets the tier and refills the deposit to that tier's amount. */
    public void setTier(DepositTier tier) {
        this.tier = tier;
        this.remaining = tier.amount();
        this.starting = this.remaining;
        setChanged();
        reindex();
    }

    /** Fixes the tier without filling the deposit yet, so the amount follows the config when it is first drilled. */
    public void presetTier(DepositTier tier) {
        this.tier = tier;
        this.tierPreset = true;
        this.remaining = -1;
        this.starting = -1;
        setChanged();
        reindex();
    }

    private void reindex() {
        if (level instanceof net.minecraft.server.level.ServerLevel server)
            io.github.prioritize.oredeposits.scanner.DepositIndex.markChanged(server, worldPosition);
    }

    /** Sets the remaining amount directly (used by game tests and admin tooling). */
    public void setRemaining(int amount) {
        remaining = Math.max(0, amount);
        setChanged();
    }

    private void ensureInitialized() {
        if (remaining < 0 && level != null) {
            if (!tierPreset)
                tier = DepositTier.roll(level.getRandom());
            remaining = tier.amount();
            starting = remaining;
            setChanged();
        }
    }

    /**
     * Takes one unit. When the deposit is empty it turns into plain stone.
     * @return true if a unit was taken
     */
    public boolean extractOne() {
        return extract(1) == 1;
    }

    /** Takes up to {@code n} units; returns how many were taken. An emptied deposit turns into the depleted block. */
    public int extract(int n) {
        if (level == null || level.isClientSide)
            return 0;
        ensureInitialized();
        int taken = Math.min(n, remaining);
        if (taken <= 0)
            return 0;
        remaining -= taken;
        setChanged();
        if (remaining == 0)
            deplete(level, worldPosition);
        return taken;
    }

    private static void deplete(Level level, BlockPos pos) {
        Block block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(
                net.minecraft.resources.ResourceLocation.tryParse(Config.get(Config.DEPLETED_BLOCK))).orElse(Blocks.STONE);
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(TAG_REMAINING, remaining);
        tag.putString(TAG_TIER, tier.id());
        tag.putInt(TAG_STARTING, starting);
        if (tierPreset)
            tag.putBoolean(TAG_PRESET, true);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        remaining = tag.contains(TAG_REMAINING) ? tag.getInt(TAG_REMAINING) : -1;
        starting = tag.contains(TAG_STARTING) ? tag.getInt(TAG_STARTING) : -1;
        tierPreset = tag.getBoolean(TAG_PRESET);
        tier = DepositTier.MODERATE;
        for (DepositTier t : DepositTier.values())
            if (t.id().equals(tag.getString(TAG_TIER)))
                tier = t;
    }
}
