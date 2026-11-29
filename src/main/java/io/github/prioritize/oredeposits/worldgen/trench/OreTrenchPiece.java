package io.github.prioritize.oredeposits.worldgen.trench;

import io.github.prioritize.oredeposits.mineral.Mineral;
import io.github.prioritize.oredeposits.deposit.BottomlessDepositBlock;
import io.github.prioritize.oredeposits.worldgen.BottomlessPlacer;
import io.github.prioritize.oredeposits.worldgen.ModFeatures;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/**
 * The whole trench is one piece. Each chunk carves only its own columns (the {@code box} passed to postProcess),
 * so the trench can cross chunk borders. The profile is a U: full depth along the middle, shallower towards the
 * walls and the two ends, with a little noise on the width so the walls aren't ruler-straight.
 */
public class OreTrenchPiece extends StructurePiece {
    private final BlockPos centre;
    private final boolean alongX;
    private final int halfLength, halfWidth, depth;
    private final Mineral mineral;
    private final long seed;

    public OreTrenchPiece(BlockPos centre, boolean alongX, int halfLength, int halfWidth, int depth, Mineral mineral,
                          long seed, int minBuildHeight) {
        super(ModFeatures.ORE_TRENCH_PIECE.get(), 0, box(centre, alongX, halfLength, halfWidth, depth, minBuildHeight));
        this.centre = centre;
        this.alongX = alongX;
        this.halfLength = halfLength;
        this.halfWidth = halfWidth;
        this.depth = depth;
        this.mineral = mineral;
        this.seed = seed;
    }

    public OreTrenchPiece(CompoundTag tag) {
        super(ModFeatures.ORE_TRENCH_PIECE.get(), tag);
        centre = new BlockPos(tag.getInt("CX"), tag.getInt("CY"), tag.getInt("CZ"));
        alongX = tag.getBoolean("AlongX");
        halfLength = tag.getInt("HalfLength");
        halfWidth = tag.getInt("HalfWidth");
        depth = tag.getInt("Depth");
        Mineral m = Mineral.byId(tag.getString("Mineral"));
        mineral = m != null ? m : Mineral.IRON;
        seed = tag.getLong("Seed");
    }

    private static BoundingBox box(BlockPos c, boolean alongX, int halfLength, int halfWidth, int depth, int minY) {
        int across = halfWidth + 2;
        int dx = alongX ? halfLength : across, dz = alongX ? across : halfLength;
        return new BoundingBox(c.getX() - dx, Math.max(minY + 1, c.getY() - depth - 16), c.getZ() - dz,
                c.getX() + dx, c.getY() + 12, c.getZ() + dz);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("CX", centre.getX());
        tag.putInt("CY", centre.getY());
        tag.putInt("CZ", centre.getZ());
        tag.putBoolean("AlongX", alongX);
        tag.putInt("HalfLength", halfLength);
        tag.putInt("HalfWidth", halfWidth);
        tag.putInt("Depth", depth);
        tag.putString("Mineral", mineral.id());
        tag.putLong("Seed", seed);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator,
                            RandomSource random, BoundingBox box, ChunkPos chunkPos, BlockPos pivot) {
        int minY = level.getMinBuildHeight() + 2;
        BlockPos depositAt = null;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = Math.max(box.minX(), boundingBox.minX()); x <= Math.min(box.maxX(), boundingBox.maxX()); x++) {
            for (int z = Math.max(box.minZ(), boundingBox.minZ()); z <= Math.min(box.maxZ(), boundingBox.maxZ()); z++) {
                int a = alongX ? x - centre.getX() : z - centre.getZ();
                int c = alongX ? z - centre.getZ() : x - centre.getX();
                double fa = (double) a / halfLength;
                if (Math.abs(fa) > 1)
                    continue;
                double end = Math.sqrt(1 - fa * fa);
                double hw = halfWidth * (0.5 + 0.5 * end) + (noise(x, z) - 0.5) * 1.2;
                if (hw <= 0.5 || Math.abs(c) > hw)
                    continue;
                double fc = c / hw;
                int d = (int) Math.round(depth * end * (1 - 0.55 * fc * fc));
                if (d < 1)
                    continue;
                int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
                int water = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1 - floor;
                if (water < 6)
                    continue; // never cut into a shore (works for lakes above sea level too)
                int bottom = Math.max(minY, floor - d);
                for (int y = floor; y > bottom; y--)
                    level.setBlock(p.set(x, y, z), Blocks.WATER.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(p.set(x, bottom, z), floorBlock(x, z, bottom), Block.UPDATE_CLIENTS);
                if (a == 0 && c == 0)
                    depositAt = new BlockPos(x, bottom, z);
            }
        }
        if (depositAt != null)
            BottomlessPlacer.place(level, depositAt, mineral, BottomlessDepositBlock.Palette.TUFF);
    }

    private BlockState floorBlock(int x, int z, int y) {
        double n = noise(x * 3 + 1, z * 3 - 1);
        if (n < 0.45)
            return y < 8 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.GRAVEL.defaultBlockState();
        if (n < 0.75)
            return Blocks.TUFF.defaultBlockState();
        if (n < 0.92)
            return Blocks.SMOOTH_BASALT.defaultBlockState();
        return Blocks.MAGMA_BLOCK.defaultBlockState();
    }

    /** Cheap deterministic 0..1 value per column, so neighbouring chunks agree on the trench's shape. */
    private double noise(int x, int z) {
        long h = seed ^ (x * 341873128712L) ^ (z * 132897987541L);
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        return ((h >>> 11) & 0xFFFF) / 65535.0;
    }
}
