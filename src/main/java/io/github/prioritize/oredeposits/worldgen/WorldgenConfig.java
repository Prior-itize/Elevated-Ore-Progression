package io.github.prioritize.oredeposits.worldgen;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import io.github.prioritize.oredeposits.deposit.DepositTier;
import io.github.prioritize.oredeposits.mineral.Mineral;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Worldgen settings, read from {@code config/oredeposits-worldgen.json} (written with defaults on first start).
 * Holds the biome classes (which biomes, cluster chance and ore percentages), overrides for single biomes, the
 * cluster and oil field shape, the empty ring around spawn, and where bottomless deposits come from. Loaded when the server starts and again on {@code /reload}.
 */
public final class WorldgenConfig {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    public static final String FILE_NAME = "oredeposits-worldgen.json";

    /** Written to the file; a file without it is from before biome classes (0.13.0) and is replaced. */
    private static final int FORMAT = 2;
    public static final String OIL = "oil";

    /** A biome class, or the row of one biome. {@code oil} is oil's weight next to the ores. */
    public record BiomeEntry(double clusterChance, Map<Mineral, Double> ores, double oil, boolean bottomlessOil) {
        @Nullable
        public Mineral pick(RandomSource random) {
            return pickWeighted(ores, random);
        }
    }

    public record Cluster(int satellitesMin, int satellitesMax, int spreadMin, int spreadMax,
                          Map<DepositTier, Double> centreTiers, Map<DepositTier, Double> satelliteTiers) {}

    public record Trench(int minWaterDepth, int bottomY, int regionChunks, double regionChance, Map<Mineral, Double> ores) {}

    public record LavaPools(double chancePerChunk, int minLavaBlocks, int minY, int maxY, Map<Mineral, Double> ores) {}

    /** Oil fields: millibuckets in the middle chunk and the chunks around it, and how many of those there are. */
    public record Oil(boolean control, int centreMin, int centreMax, int satelliteMin, int satelliteMax,
                      int satellitesMin, int satellitesMax) {}

    private final double chanceMultiplier;
    private final int minDistanceFromSpawn;
    private final Oil oil;
    private final double maxSurfaceChance, maxCaveChance;
    private final Cluster cluster;
    private final Trench trench;
    private final LavaPools lavaPools;
    private final Table surface, caves;

    /** Biome to entry. Single-biome rows win over classes; in a class, ids win over {@code *:name}, and both over tags. */
    private static final class Table {
        final Map<ResourceLocation, BiomeEntry> exact = new LinkedHashMap<>();
        final Map<String, BiomeEntry> byPath = new LinkedHashMap<>();
        final List<Map.Entry<TagKey<Biome>, BiomeEntry>> tags = new ArrayList<>();
        final Map<ResourceLocation, java.util.Optional<BiomeEntry>> cache = new ConcurrentHashMap<>();

        void add(String key, BiomeEntry entry) {
            if (key.startsWith("*:")) {
                byPath.putIfAbsent(key.substring(2), entry);
                return;
            }
            boolean tag = key.startsWith("#");
            ResourceLocation rl = ResourceLocation.tryParse(tag ? key.substring(1) : key);
            if (rl == null)
                LOG.warn("[oredeposits] Ignoring bad biome '{}' in {}", key, FILE_NAME);
            else if (tag)
                tags.add(Map.entry(TagKey.create(Registries.BIOME, rl), entry));
            else
                exact.putIfAbsent(rl, entry);
        }

        @Nullable
        BiomeEntry get(Holder<Biome> biome) {
            ResourceLocation id = biome.unwrapKey().map(k -> k.location()).orElse(null);
            if (id == null)
                return byTag(biome);
            return cache.computeIfAbsent(id, k -> java.util.Optional.ofNullable(
                    exact.containsKey(k) ? exact.get(k) : byPath.containsKey(k.getPath()) ? byPath.get(k.getPath()) : byTag(biome)))
                    .orElse(null);
        }

        @Nullable
        private BiomeEntry byTag(Holder<Biome> biome) {
            for (var e : tags)
                if (biome.is(e.getKey()))
                    return e.getValue();
            return null;
        }
    }

    private static volatile WorldgenConfig current;

    private WorldgenConfig(double chanceMultiplier, int minDistanceFromSpawn, Cluster cluster, Trench trench,
                           LavaPools lavaPools, Oil oil, Table surface, Table caves, double maxSurface, double maxCave) {
        this.chanceMultiplier = chanceMultiplier;
        this.minDistanceFromSpawn = minDistanceFromSpawn;
        this.cluster = cluster;
        this.trench = trench;
        this.lavaPools = lavaPools;
        this.oil = oil;
        this.surface = surface;
        this.caves = caves;
        this.maxSurfaceChance = maxSurface;
        this.maxCaveChance = maxCave;
    }

    public static WorldgenConfig get() {
        WorldgenConfig c = current;
        if (c == null) {
            synchronized (WorldgenConfig.class) {
                if (current == null)
                    load();
                c = current;
            }
        }
        return c;
    }

    public double chanceMultiplier() { return chanceMultiplier; }
    public Cluster cluster() { return cluster; }
    public Trench trench() { return trench; }
    public LavaPools lavaPools() { return lavaPools; }
    public Oil oil() { return oil; }
    /** Blocks around world spawn that stay free of deposits and oil. */
    public int minDistanceFromSpawn() { return minDistanceFromSpawn; }
    /** The highest cluster chance of any surface row, to skip most chunks without looking up their biome. */
    double maxSurfaceChance() { return maxSurfaceChance; }
    double maxCaveChance() { return maxCaveChance; }

    /** The surface class (or own row) of a biome, or null if it has no deposits. */
    @Nullable
    public BiomeEntry forBiome(Holder<Biome> biome) {
        return surface.get(biome);
    }

    /** The cave class of a biome, or null if it is not an underground biome. */
    @Nullable
    public BiomeEntry forCaveBiome(Holder<Biome> biome) {
        return caves.get(biome);
    }

    /**
     * Logs the land biomes of the running world that have no row (so no deposits), e.g. a world-type mod's own
     * biomes, so a server owner knows what to add to the file.
     */
    public void reportUncovered(net.minecraft.core.RegistryAccess access) {
        var registry = access.registryOrThrow(Registries.BIOME);
        List<String> missing = new ArrayList<>();
        registry.holders().forEach(h -> {
            if (h.is(net.minecraft.tags.BiomeTags.IS_NETHER) || h.is(net.minecraft.tags.BiomeTags.IS_END)
                    || h.is(net.minecraft.tags.BiomeTags.IS_OCEAN) || h.is(net.neoforged.neoforge.common.Tags.Biomes.IS_CAVE)
                    || h.is(net.neoforged.neoforge.common.Tags.Biomes.IS_UNDERGROUND)
                    || h.is(net.minecraft.world.level.biome.Biomes.THE_VOID))
                return;
            if (surface.get(h) == null)
                missing.add(h.key().location().toString());
        });
        if (!missing.isEmpty())
            LOG.info("[oredeposits] {} land biomes are in no class in {} and get no surface deposits: {}",
                    missing.size(), FILE_NAME, String.join(", ", missing));
    }

    // ------------------------------------------------------------------ loading

    public static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
    }

    /** Reads the file, writing the defaults first if it is missing. A broken file is reported and the defaults used. */
    public static synchronized void load() {
        Path path = path();
        try {
            if (Files.exists(path) && !isCurrentFormat(path)) {
                // The old table listed every biome, so keeping it would hide the new classes. Keep a copy instead.
                Path old = path.resolveSibling("oredeposits-worldgen.before-0.13.json");
                Files.move(path, old, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                LOG.warn("[oredeposits] {} is from before biome classes. Wrote a new one and kept yours as {}",
                        FILE_NAME, old.getFileName());
            }
            if (!Files.exists(path)) {
                Files.createDirectories(path.getParent());
                try (Writer w = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                    GSON.toJson(defaultsJson(), w);
                }
                LOG.info("[oredeposits] Wrote default worldgen config to {}", path);
            }
            try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                current = parse(JsonParser.parseReader(r).getAsJsonObject());
            }
            LOG.info("[oredeposits] Loaded worldgen config (no deposits within {} blocks of spawn)", current.minDistanceFromSpawn);
        } catch (IOException | RuntimeException e) {
            LOG.error("[oredeposits] Could not read {}, using the built-in defaults: {}", path, e.toString());
            current = parse(defaultsJson());
        }
        DepositRolls.clearCache();
        io.github.prioritize.oredeposits.worldgen.trench.TrenchRegions.clearCache();
    }

    /** False only for a readable file without the current format number; a broken file is left for its owner to fix. */
    private static boolean isCurrentFormat(Path path) throws IOException {
        try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return getInt(JsonParser.parseReader(r).getAsJsonObject(), "format", 1) >= FORMAT;
        } catch (RuntimeException broken) {
            return true;
        }
    }

    /** For game tests: use the built-in defaults without touching the config folder. */
    public static WorldgenConfig defaults() {
        return parse(defaultsJson());
    }

    static WorldgenConfig parse(JsonObject root) {
        JsonObject def = defaultsJson();
        double mult = getDouble(root, "globalChanceMultiplier", 1.0);

        JsonObject c = obj(root, "cluster", def.getAsJsonObject("cluster"));
        int sMin = clamp(getInt(c, "satellitesMin", 2), 0, 8);
        int sMax = clamp(getInt(c, "satellitesMax", 4), sMin, 8);
        int dMin = clamp(getInt(c, "spreadMin", 8), 4, 18);
        int dMax = clamp(getInt(c, "spreadMax", 13), dMin, 18); // keeps the cluster inside the 3x3 chunks a feature may edit
        Cluster cluster = new Cluster(sMin, sMax, dMin, dMax,
                tiers(obj(c, "centreTierWeights", def.getAsJsonObject("cluster").getAsJsonObject("centreTierWeights"))),
                tiers(obj(c, "satelliteTierWeights", def.getAsJsonObject("cluster").getAsJsonObject("satelliteTierWeights"))));

        JsonObject b = obj(root, "bottomless", def.getAsJsonObject("bottomless"));
        JsonObject t = obj(b, "oceanTrench", def.getAsJsonObject("bottomless").getAsJsonObject("oceanTrench"));
        Trench trench = new Trench(clamp(getInt(t, "minWaterDepth", 8), 2, 200),
                clamp(getInt(t, "bottomY", 30), -60, 300),
                clamp(getInt(t, "regionChunks", 15), 4, 64), Math.min(1, Math.max(0, getDouble(t, "regionChance", 0.5))), ores(obj(t, "ores", new JsonObject())));
        JsonObject l = obj(b, "lavaPools", def.getAsJsonObject("bottomless").getAsJsonObject("lavaPools"));
        LavaPools lava = new LavaPools(Math.max(0, getDouble(l, "chancePerChunk", 0.02)),
                clamp(getInt(l, "minLavaBlocks", 40), 1, 4000), getInt(l, "minY", -64), getInt(l, "maxY", 40),
                ores(obj(l, "ores", new JsonObject())));

        JsonObject o = obj(root, "oil", def.getAsJsonObject("oil"));
        int centreMin = clamp(getInt(o, "centreMinMb", 7_000_000), 1, 2_000_000_000);
        int satMin = clamp(getInt(o, "satelliteMinMb", 4_000_000), 1, 2_000_000_000);
        int around = clamp(getInt(o, "satellitesMin", 2), 0, 8);
        Oil oil = new Oil(!o.has("control") || o.get("control").getAsBoolean(),
                centreMin, clamp(getInt(o, "centreMaxMb", 9_500_000), centreMin, 2_000_000_000),
                satMin, clamp(getInt(o, "satelliteMaxMb", 6_500_000), satMin, 2_000_000_000),
                around, clamp(getInt(o, "satellitesMax", 4), around, 8));

        Table surface = new Table(), caves = new Table();
        double maxSurface = 0, maxCave = 0;
        JsonObject single = obj(root, "biomes", new JsonObject());
        for (var e : single.entrySet()) {
            if (!e.getValue().isJsonObject())
                continue;
            BiomeEntry entry = entry(e.getValue().getAsJsonObject());
            surface.add(e.getKey(), entry);
            maxSurface = Math.max(maxSurface, entry.clusterChance());
        }
        JsonObject classes = obj(root, "biomeClasses", def.getAsJsonObject("biomeClasses"));
        for (var e : classes.entrySet()) {
            if (!e.getValue().isJsonObject())
                continue;
            JsonObject cls = e.getValue().getAsJsonObject();
            BiomeEntry entry = entry(cls);
            boolean inCaves = cls.has("inCaves") && cls.get("inCaves").getAsBoolean();
            if (inCaves)
                maxCave = Math.max(maxCave, entry.clusterChance());
            else
                maxSurface = Math.max(maxSurface, entry.clusterChance());
            if (cls.has("biomes") && cls.get("biomes").isJsonArray())
                for (JsonElement biome : cls.getAsJsonArray("biomes"))
                    (inCaves ? caves : surface).add(biome.getAsString(), entry);
        }
        return new WorldgenConfig(Math.max(0, mult), Math.max(0, getInt(root, "minDistanceFromSpawn", 5000)), cluster,
                trench, lava, oil, surface, caves, maxSurface, maxCave);
    }

    private static BiomeEntry entry(JsonObject o) {
        JsonObject ores = obj(o, "ores", new JsonObject());
        return new BiomeEntry(Math.max(0, getDouble(o, "clusterChance", 0)), ores(ores), Math.max(0, getDouble(ores, OIL, 0)),
                o.has("bottomlessOil") && o.get("bottomlessOil").getAsBoolean());
    }

    private static Map<Mineral, Double> ores(JsonObject o) {
        Map<Mineral, Double> m = new EnumMap<>(Mineral.class);
        for (var e : o.entrySet()) {
            if (e.getKey().equalsIgnoreCase(OIL))
                continue; // read by entry()
            Mineral mineral = Mineral.byId(e.getKey());
            if (mineral == null) {
                LOG.warn("[oredeposits] Unknown ore '{}' in {} (use iron, copper, gold, andesite, zinc, quartz, redstone or oil)", e.getKey(), FILE_NAME);
                continue;
            }
            double v = e.getValue().getAsDouble();
            if (v > 0)
                m.put(mineral, v);
        }
        return m;
    }

    private static Map<DepositTier, Double> tiers(JsonObject o) {
        Map<DepositTier, Double> m = new EnumMap<>(DepositTier.class);
        for (DepositTier tier : DepositTier.values())
            if (o.has(tier.id()) && o.get(tier.id()).getAsDouble() > 0)
                m.put(tier, o.get(tier.id()).getAsDouble());
        return m;
    }

    @Nullable
    public static <K> K pickWeighted(Map<K, Double> weights, RandomSource random) {
        double total = 0;
        for (double w : weights.values())
            total += w;
        if (total <= 0)
            return null;
        double r = random.nextDouble() * total;
        K last = null;
        for (var e : weights.entrySet()) {
            last = e.getKey();
            r -= e.getValue();
            if (r < 0)
                return last;
        }
        return last;
    }

    private static JsonObject obj(JsonObject o, String key, JsonObject fallback) {
        return o.has(key) && o.get(key).isJsonObject() ? o.getAsJsonObject(key) : fallback;
    }

    private static double getDouble(JsonObject o, String key, double def) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsDouble() : def;
    }

    private static int getInt(JsonObject o, String key, int def) {
        return o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsInt() : def;
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    // ------------------------------------------------------------------ defaults

    private static JsonObject ores(Object... kv) {
        JsonObject o = new JsonObject();
        for (int i = 0; i < kv.length; i += 2)
            o.addProperty((String) kv[i], (Number) kv[i + 1]);
        return o;
    }

    private static void biomeClass(JsonObject table, String name, double chance, JsonObject ores, String... biomes) {
        JsonObject o = new JsonObject();
        o.addProperty("clusterChance", chance);
        o.add("ores", ores);
        JsonArray list = new JsonArray();
        for (String id : biomes)
            list.add(id.contains(":") ? id : "minecraft:" + id);
        o.add("biomes", list);
        table.add(name, o);
    }

    static JsonObject defaultsJson() {
        JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        JsonArray help = new JsonArray();
        for (String line : new String[] {
                "Elevated: Ore Progression worldgen settings. Changes apply to newly generated chunks after a restart or /reload.",
                "Deposits spawn in clusters: one big deposit in the middle with smaller ones around it, each in its own crater.",
                "minDistanceFromSpawn: no deposits, trenches or oil closer to world spawn than this many blocks.",
                "biomeClasses: groups of biomes that share the same deposits. clusterChance = chance per chunk (0 to 1) that a",
                "  cluster starts there; 0.01 is about one cluster per 100 chunks. ores = how often each ore is picked, as",
                "  percentages (scaled if they don't add up to 100). Ores: iron, copper, gold, andesite, zinc, quartz, redstone,",
                "  and oil (Create: Diesel Generators; without that mod the other ores share oil's part).",
                "  biomes = biome ids (minecraft:plains), names from any mod (*:red_sand_desert) or biome tags (#c:is_plains).",
                "  Ids beat names, names beat tags, and the first class with a matching tag wins. Biomes in no class get nothing.",
                "  inCaves: the clusters go on cave floors inside those biomes instead of on the surface.",
                "biomes: settings for one biome, which beat its class: {\"minecraft:river\": {\"clusterChance\": 0.01, \"ores\": {\"iron\": 100}}}",
                "globalChanceMultiplier: multiplies every clusterChance (0 turns surface and cave deposits and oil off).",
                "cluster: how many smaller deposits surround the big one, how far away (blocks), and size tier weights.",
                "oil: an oil field is a middle chunk plus a few of the chunks touching it, with this much oil each (millibuckets;",
                "  Diesel Generators treats more than 10,000,000 as bottomless). control false = leave oil to Diesel Generators.",
                "  bottomlessOil in a class makes the middle chunk of its fields bottomless.",
                "bottomless: bottomless deposits only spawn at the bottom of ocean trenches and under lava lakes in caves",
                "  with at least minLavaBlocks lava source blocks. Trenches: the world is split into square regions of",
                "  oceanTrench.regionChunks chunks (15 = 15x15 chunks). Each region has a regionChance (0.5 = 50%) of one",
                "  trench, and never more than one. Every 2x2 group of regions (30x30 chunks) always gets at least one,",
                "  as long as it has any deep enough water. Trenches only go in ocean, river and lake biomes, under water at",
                "  least oceanTrench.minWaterDepth blocks deep;",
                "  oceanTrench.bottomY = the y the trench is cut down to (+-3). A deposit that lands on bedrock replaces it,",
                "  except the bottom bedrock layer, which is never replaced."
        })
            help.add(line);
        root.add("_help", help);
        root.addProperty("globalChanceMultiplier", 1.0);
        root.addProperty("minDistanceFromSpawn", 5000);

        // The default biome classes. The tags at the end of each cover modded biomes.
        JsonObject k = new JsonObject();
        biomeClass(k, "hot", 0.010, ores(OIL, 70, "gold", 30),
                "badlands", "desert", "eroded_badlands", "wooded_badlands", "*:red_sand_desert",
                "#c:is_badlands", "#c:is_desert");
        biomeClass(k, "warm", 0.010, ores("copper", 80, "iron", 10, "gold", 10),
                "bamboo_jungle", "sparse_jungle", "jungle", "savanna", "savanna_plateau", "windswept_savanna", "mangrove_swamp",
                "#c:is_jungle", "#c:is_savanna");
        biomeClass(k, "freezing", 0.010, ores("quartz", 80, "iron", 20),
                "snowy_beach", "ice_spikes", "snowy_plains", "grove", "snowy_slopes", "snowy_taiga", "frozen_peaks", "jagged_peaks",
                "#c:is_snowy", "#c:is_icy");
        biomeClass(k, "cold", 0.010, ores("zinc", 80, "iron", 10, "andesite", 10),
                "old_growth_pine_taiga", "old_growth_spruce_taiga", "taiga", "stony_shore", "windswept_forest",
                "windswept_gravelly_hills", "windswept_hills", "swamp",
                "#c:is_taiga", "#c:is_windswept", "#c:is_swamp", "#c:is_stony_shores");
        biomeClass(k, "temperate", 0.010, ores("iron", 90, "andesite", 10),
                "beach", "plains", "sunflower_plains", "dark_forest", "flower_forest", "forest", "pale_garden", "birch_forest",
                "old_growth_birch_forest", "cherry_grove", "meadow",
                "#c:is_beach", "#c:is_plains", "#c:is_forest");
        biomeClass(k, "underground", 0.020, ores("redstone", 100),
                "deep_dark", "dripstone_caves", "lush_caves", "sulfur_caves", "#c:is_cave");
        k.getAsJsonObject("underground").addProperty("inCaves", true);
        biomeClass(k, "ocean", 0.005, ores(OIL, 100), "#minecraft:is_ocean", "#c:is_ocean");
        k.getAsJsonObject("ocean").addProperty("bottomlessOil", true);
        root.add("biomeClasses", k);

        // Vanilla biomes in no class. Listed so the tags above don't pick them up.
        JsonObject none = new JsonObject();
        for (String id : new String[] {"river", "frozen_river", "stony_peaks", "mushroom_fields"}) {
            JsonObject off = new JsonObject();
            off.addProperty("clusterChance", 0);
            off.add("ores", new JsonObject());
            none.add("minecraft:" + id, off);
        }
        root.add("biomes", none);

        JsonObject cluster = new JsonObject();
        cluster.addProperty("satellitesMin", 2);
        cluster.addProperty("satellitesMax", 4);
        cluster.addProperty("spreadMin", 8);
        cluster.addProperty("spreadMax", 13);
        cluster.add("centreTierWeights", ores("large", 70, "gigantic", 30));
        cluster.add("satelliteTierWeights", ores("small", 70, "moderate", 30));
        root.add("cluster", cluster);

        JsonObject oil = new JsonObject();
        oil.addProperty("control", true);
        oil.addProperty("centreMinMb", 7_000_000);
        oil.addProperty("centreMaxMb", 9_500_000);
        oil.addProperty("satelliteMinMb", 4_000_000);
        oil.addProperty("satelliteMaxMb", 6_500_000);
        oil.addProperty("satellitesMin", 2);
        oil.addProperty("satellitesMax", 4);
        root.add("oil", oil);

        JsonObject bottomless = new JsonObject();
        JsonObject trench = new JsonObject();
        trench.addProperty("minWaterDepth", 8);
        trench.addProperty("bottomY", 30);
        trench.addProperty("regionChunks", 15);
        trench.addProperty("regionChance", 0.5);
        JsonObject equal = new JsonObject();
        for (Mineral m : Mineral.values())
            equal.addProperty(m.id(), 1);
        trench.add("ores", equal);
        bottomless.add("oceanTrench", trench);
        JsonObject lava = new JsonObject();
        lava.addProperty("chancePerChunk", 0.02);
        lava.addProperty("minLavaBlocks", 40);
        lava.addProperty("minY", -64);
        lava.addProperty("maxY", 40);
        lava.add("ores", ores("iron", 30, "copper", 20, "gold", 25, "zinc", 15, "andesite", 10));
        bottomless.add("lavaPools", lava);
        root.add("bottomless", bottomless);
        return root;
    }
}
