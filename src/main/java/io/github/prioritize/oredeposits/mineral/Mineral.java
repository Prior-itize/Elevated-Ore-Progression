package io.github.prioritize.oredeposits.mineral;

import net.minecraft.world.level.material.MapColor;

/** The minerals. Each has its own block ids, textures and lang entries, not its own logic. */
public enum Mineral {
    IRON("iron", MapColor.RAW_IRON),
    COPPER("copper", MapColor.COLOR_ORANGE),
    GOLD("gold", MapColor.GOLD),
    ANDESITE("andesite", MapColor.STONE),
    ZINC("zinc", MapColor.GLOW_LICHEN),
    /** Nether quartz, from the freezing biomes. */
    QUARTZ("quartz", MapColor.QUARTZ),
    /** From the floors of cave biomes. */
    REDSTONE("redstone", MapColor.FIRE);

    private final String id;
    private final MapColor mapColor;

    Mineral(String id, MapColor mapColor) {
        this.id = id;
        this.mapColor = mapColor;
    }

    public String id() {
        return id;
    }

    @org.jetbrains.annotations.Nullable
    public static Mineral byId(String id) {
        if (id.equalsIgnoreCase("nether_quartz"))
            return QUARTZ;
        for (Mineral m : values())
            if (m.id.equalsIgnoreCase(id))
                return m;
        return null;
    }

    public MapColor mapColor() {
        return mapColor;
    }
}
