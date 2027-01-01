package io.github.prioritize.oredeposits.scanner;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import io.github.prioritize.oredeposits.deposit.BottomlessDepositBlock;
import io.github.prioritize.oredeposits.deposit.DepositBlock;
import io.github.prioritize.oredeposits.deposit.DepositBlockEntity;
import io.github.prioritize.oredeposits.mineral.Mineral;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Where the deposits of a dimension are, saved with the world. Each chunk is read when it loads and again when a
 * deposit in it appears or goes, so radars can show deposits far outside the loaded chunks without loading any.
 * Chunks that were never generated are not in here.
 */
public final class DepositIndex extends SavedData {
    /** {@code kind} is a size tier's ordinal, or {@link ScanResultPayload#KIND_BOTTOMLESS}. */
    public record Entry(BlockPos pos, Mineral mineral, int kind) {}

    private static final String NAME = "oredeposits_index";
    private static final Factory<DepositIndex> FACTORY = new Factory<>(DepositIndex::new, DepositIndex::load);

    private final Long2ObjectOpenHashMap<List<Entry>> chunks = new Long2ObjectOpenHashMap<>();
    private final LongOpenHashSet dirty = new LongOpenHashSet();

    public static DepositIndex get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    /** Reads the chunk again at the end of the tick (its block entities may not be there yet). */
    public static void markChanged(ServerLevel level, BlockPos pos) {
        get(level).dirty.add(ChunkPos.asLong(pos));
    }

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk)
            get(level).dirty.add(chunk.getPos().toLong());
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level)
            get(level).refresh(level);
    }

    private void refresh(ServerLevel level) {
        if (dirty.isEmpty())
            return;
        long[] todo = dirty.toLongArray();
        dirty.clear();
        for (long key : todo) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk == null)
                continue;
            List<Entry> found = read(chunk);
            List<Entry> before = found.isEmpty() ? chunks.remove(key) : chunks.put(key, found);
            if (!found.equals(before == null ? List.of() : before))
                setDirty();
        }
    }

    private static List<Entry> read(LevelChunk chunk) {
        List<Entry> out = new ArrayList<>();
        for (BlockEntity be : List.copyOf(chunk.getBlockEntities().values()))
            if (be instanceof DepositBlockEntity d && be.getBlockState().getBlock() instanceof DepositBlock b)
                out.add(new Entry(be.getBlockPos(), b.mineral(), d.getTier().ordinal()));
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(s -> s.getBlock() instanceof BottomlessDepositBlock))
                continue;
            BlockPos corner = chunk.getPos().getBlockAt(0, chunk.getSectionYFromSectionIndex(i) << 4, 0);
            for (int y = 0; y < 16; y++)
                for (int z = 0; z < 16; z++)
                    for (int x = 0; x < 16; x++)
                        if (section.getBlockState(x, y, z).getBlock() instanceof BottomlessDepositBlock b)
                            out.add(new Entry(corner.offset(x, y, z), b.mineral(), ScanResultPayload.KIND_BOTTOMLESS));
        }
        out.sort(java.util.Comparator.comparing(Entry::pos));
        return out;
    }

    /** Calls {@code out} for every known deposit in a rectangle of chunks (corners included). */
    public void forEach(int minChunkX, int minChunkZ, int maxChunkX, int maxChunkZ, Consumer<Entry> out) {
        if ((long) (maxChunkX - minChunkX + 1) * (maxChunkZ - minChunkZ + 1) <= chunks.size()) {
            for (int x = minChunkX; x <= maxChunkX; x++)
                for (int z = minChunkZ; z <= maxChunkZ; z++) {
                    List<Entry> here = chunks.get(ChunkPos.asLong(x, z));
                    if (here != null)
                        here.forEach(out);
                }
            return;
        }
        chunks.forEach((key, here) -> {
            int x = ChunkPos.getX(key), z = ChunkPos.getZ(key);
            if (x >= minChunkX && x <= maxChunkX && z >= minChunkZ && z <= maxChunkZ)
                here.forEach(out);
        });
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        chunks.values().forEach(here -> here.forEach(e -> {
            CompoundTag t = new CompoundTag();
            t.putLong("Pos", e.pos().asLong());
            t.putString("Ore", e.mineral().id());
            t.putByte("Kind", (byte) e.kind());
            list.add(t);
        }));
        tag.put("Deposits", list);
        return tag;
    }

    private static DepositIndex load(CompoundTag tag, HolderLookup.Provider registries) {
        DepositIndex index = new DepositIndex();
        for (Tag t : tag.getList("Deposits", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Mineral mineral = Mineral.byId(c.getString("Ore"));
            if (mineral == null)
                continue;
            BlockPos pos = BlockPos.of(c.getLong("Pos"));
            index.chunks.computeIfAbsent(ChunkPos.asLong(pos), k -> new ArrayList<>())
                    .add(new Entry(pos, mineral, c.getByte("Kind")));
        }
        return index;
    }
}
