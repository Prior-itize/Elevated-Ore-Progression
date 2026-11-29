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
 * Holds the per-biome deposit table (cluster chance and ore percentages for every biome), the cluster shape, and
 * where bottomless deposits come from. Loaded when the server starts and again on {@code /reload}.
 */
public final class WorldgenConfig {
    private static final Logger LOG = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    public static final String FILE_NAME = "oredeposits-worldgen.json";

    /** One row of the biome table. */
    public record BiomeEntry(double clusterChance, Map<Mineral, Double> ores) {
        @Nullable
        public Mineral pick(RandomSource random) {
            return pickWeighted(ores, random);
        }
    }

    public record Cluster(int satellitesMin, int satellitesMax, int spreadMin, int spreadMax,
                          Map<DepositTier, Double> centreTiers, Map<DepositTier, Double> satelliteTiers) {}

    public record Trench(int minWaterDepth, int bottomY, int regionChunks, double regionChance, Map<Mineral, Double> ores) {}

    public record LavaPools(double chancePerChunk, int minLavaBlocks, int minY, int maxY, Map<Mineral, Double> ores) {}

    private final double chanceMultiplier;
    private final Cluster cluster;
    private final Trench trench;
    private final LavaPools lavaPools;
    /** Keys are a biome id or {@code #tag}; ids win over tags, then tags are tried in file order. */
    private final Map<String, BiomeEntry> biomes;
    private final Map<ResourceLocation, BiomeEntry> exact = new LinkedHashMap<>();
    private final List<Map.Entry<TagKey<Biome>, BiomeEntry>> tags = new ArrayList<>();
    private final Map<ResourceLocation, java.util.Optional<BiomeEntry>> cache = new ConcurrentHashMap<>();

    private static volatile WorldgenConfig current;

    private WorldgenConfig(double chanceMultiplier, Cluster cluster, Trench trench, LavaPools lavaPools,
                           Map<String, BiomeEntry> biomes) {
        this.chanceMultiplier = chanceMultiplier;
        this.cluster = cluster;
        this.trench = trench;
        this.lavaPools = lavaPools;
        this.biomes = biomes;
        biomes.forEach((key, entry) -> {
            if (key.startsWith("#")) {
                ResourceLocation rl = ResourceLocation.tryParse(key.substring(1));
                if (rl != null)
                    tags.add(Map.entry(TagKey.create(Registries.BIOME, rl), entry));
                else
                    LOG.warn("[oredeposits] Ignoring bad biome tag '{}' in {}", key, FILE_NAME);
            } else {
                ResourceLocation rl = ResourceLocation.tryParse(key);
                if (rl != null)
                    exact.put(rl, entry);
                else
                    LOG.warn("[oredeposits] Ignoring bad biome id '{}' in {}", key, FILE_NAME);
            }
        });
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
    public Map<String, BiomeEntry> biomes() { return biomes; }

    /** The table row for a biome, or null if the biome has no deposits. */
    @Nullable
    public BiomeEntry forBiome(Holder<Biome> biome) {
        ResourceLocation id = biome.unwrapKey().map(k -> k.location()).orElse(null);
        if (id == null)
            return lookup(biome);
        return cache.computeIfAbsent(id, k -> java.util.Optional.ofNullable(lookup(biome))).orElse(null);
    }

    @Nullable
    private BiomeEntry lookup(Holder<Biome> biome) {
        var key = biome.unwrapKey();
        if (key.isPresent() && exact.containsKey(key.get().location()))
            return exact.get(key.get().location());
        for (var e : tags)
            if (biome.is(e.getKey()))
                return e.getValue();
        return null;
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
            if (lookup(h) == null)
                missing.add(h.key().location().toString());
        });
        if (!missing.isEmpty())
            LOG.info("[oredeposits] {} land biomes have no row in {} and get no surface deposits: {}",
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
            LOG.info("[oredeposits] Loaded worldgen config ({} biome entries)", current.biomes.size());
        } catch (IOException | RuntimeException e) {
            LOG.error("[oredeposits] Could not read {}, using the built-in defaults: {}", path, e.toString());
            current = parse(defaultsJson());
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

        Map<String, BiomeEntry> biomes = new LinkedHashMap<>();
        JsonObject bt = obj(root, "biomes", new JsonObject());
        for (var e : bt.entrySet()) {
            if (!e.getValue().isJsonObject())
                continue;
            JsonObject o = e.getValue().getAsJsonObject();
            biomes.put(e.getKey(), new BiomeEntry(Math.max(0, getDouble(o, "clusterChance", 0)), ores(obj(o, "ores", new JsonObject()))));
        }
        return new WorldgenConfig(Math.max(0, mult), cluster, trench, lava, biomes);
    }

    private static Map<Mineral, Double> ores(JsonObject o) {
        Map<Mineral, Double> m = new EnumMap<>(Mineral.class);
        for (var e : o.entrySet()) {
            Mineral mineral = Mineral.byId(e.getKey());
            if (mineral == null) {
                LOG.warn("[oredeposits] Unknown ore '{}' in {} (use iron, copper, gold, andesite or zinc)", e.getKey(), FILE_NAME);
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

    private static void biome(JsonObject table, String id, double chance, JsonObject ores) {
        JsonObject o = new JsonObject();
        o.addProperty("clusterChance", chance);
        o.add("ores", ores);
        table.add(id.contains(":") ? id : "minecraft:" + id, o);  // "#c:..." already has a colon
    }

    static JsonObject defaultsJson() {
        JsonObject root = new JsonObject();
        JsonArray help = new JsonArray();
        for (String line : new String[] {
                "Elevated: Ore Progression worldgen settings. Changes apply to newly generated chunks after a restart or /reload.",
                "Deposits spawn in clusters: one big deposit in the middle with smaller ones around it, each in its own crater.",
                "biomes: one entry per biome. clusterChance = chance per chunk (0 to 1) that a cluster starts in that biome.",
                "  0.01 is about one cluster per 100 chunks. ores = how often each ore is picked for a cluster there, as",
                "  percentages (they don't have to add up to 100, they are scaled). Ores: iron, copper, gold, andesite, zinc.",
                "  Keys are biome ids (minecraft:plains) or biome tags (#c:is_plains). An id beats a tag; tags are checked",
                "  top to bottom. Biomes not listed get no deposits. Add modded biomes the same way.",
                "globalChanceMultiplier: multiplies every clusterChance (0 turns surface deposits off).",
                "cluster: how many smaller deposits surround the big one, how far away (blocks), and size tier weights.",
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

        JsonObject cluster = new JsonObject();
        cluster.addProperty("satellitesMin", 2);
        cluster.addProperty("satellitesMax", 4);
        cluster.addProperty("spreadMin", 8);
        cluster.addProperty("spreadMax", 13);
        cluster.add("centreTierWeights", ores("large", 70, "gigantic", 30));
        cluster.add("satelliteTierWeights", ores("small", 70, "moderate", 30));
        root.add("cluster", cluster);

        JsonObject bottomless = new JsonObject();
        JsonObject trench = new JsonObject();
        trench.addProperty("minWaterDepth", 8);
        trench.addProperty("bottomY", 30);
        trench.addProperty("regionChunks", 15);
        trench.addProperty("regionChance", 0.5);
        trench.add("ores", ores("iron", 25, "copper", 25, "gold", 15, "zinc", 20, "andesite", 15));
        bottomless.add("oceanTrench", trench);
        JsonObject lava = new JsonObject();
        lava.addProperty("chancePerChunk", 0.02);
        lava.addProperty("minLavaBlocks", 40);
        lava.addProperty("minY", -64);
        lava.addProperty("maxY", 40);
        lava.add("ores", ores("iron", 30, "copper", 20, "gold", 25, "zinc", 15, "andesite", 10));
        bottomless.add("lavaPools", lava);
        root.add("bottomless", bottomless);

        JsonObject b = new JsonObject();
        // Iron: temperate lowlands and forests
        biome(b, "plains", 0.010, ores("iron", 100));
        biome(b, "sunflower_plains", 0.010, ores("iron", 100));
        biome(b, "forest", 0.010, ores("iron", 90, "copper", 10));
        biome(b, "flower_forest", 0.010, ores("iron", 100));
        biome(b, "birch_forest", 0.010, ores("iron", 100));
        biome(b, "old_growth_birch_forest", 0.010, ores("iron", 100));
        biome(b, "dark_forest", 0.010, ores("iron", 85, "zinc", 15));
        biome(b, "meadow", 0.010, ores("iron", 70, "copper", 30));
        biome(b, "taiga", 0.010, ores("iron", 80, "zinc", 20));
        // Gold: dry and hot
        biome(b, "badlands", 0.007, ores("gold", 100));
        biome(b, "eroded_badlands", 0.007, ores("gold", 100));
        biome(b, "wooded_badlands", 0.007, ores("gold", 80, "iron", 20));
        biome(b, "desert", 0.007, ores("gold", 100));
        biome(b, "savanna", 0.007, ores("gold", 100));
        biome(b, "savanna_plateau", 0.007, ores("gold", 100));
        biome(b, "windswept_savanna", 0.008, ores("gold", 60, "copper", 40));
        // Copper: windswept hills and peaks
        biome(b, "windswept_hills", 0.010, ores("copper", 100));
        biome(b, "windswept_gravelly_hills", 0.010, ores("copper", 100));
        biome(b, "windswept_forest", 0.010, ores("copper", 100));
        biome(b, "stony_peaks", 0.010, ores("copper", 100));
        biome(b, "jagged_peaks", 0.010, ores("copper", 100));
        // Zinc: cold, wet and jungle
        biome(b, "snowy_plains", 0.007, ores("zinc", 100));
        biome(b, "snowy_taiga", 0.007, ores("zinc", 80, "iron", 20));
        biome(b, "swamp", 0.007, ores("zinc", 100));
        biome(b, "mangrove_swamp", 0.007, ores("zinc", 100));
        biome(b, "jungle", 0.007, ores("zinc", 100));
        biome(b, "sparse_jungle", 0.007, ores("zinc", 100));
        biome(b, "bamboo_jungle", 0.007, ores("zinc", 100));
        // Andesite: rivers and shores (craters avoid water, so these need a higher chance)
        biome(b, "river", 0.015, ores("andesite", 100));
        biome(b, "frozen_river", 0.015, ores("andesite", 100));
        biome(b, "beach", 0.015, ores("andesite", 100));
        biome(b, "snowy_beach", 0.015, ores("andesite", 100));
        biome(b, "stony_shore", 0.015, ores("andesite", 100));
        // No deposits by default; raise clusterChance and add ores to turn them on
        for (String id : new String[] {"old_growth_pine_taiga", "old_growth_spruce_taiga", "grove", "snowy_slopes",
                "frozen_peaks", "ice_spikes", "cherry_grove", "mushroom_fields"})
            biome(b, id, 0.0, new JsonObject());
        // Fallbacks by convention tag, for modded biomes (Archipelago World, Biomes O' Plenty, ...). Biome ids above
        // win over these; the first matching tag wins.
        biome(b, "#c:is_badlands", 0.007, ores("gold", 100));
        biome(b, "#c:is_desert", 0.007, ores("gold", 100));
        biome(b, "#c:is_savanna", 0.007, ores("gold", 100));
        biome(b, "#c:is_windswept", 0.010, ores("copper", 100));
        biome(b, "#c:is_mountain", 0.010, ores("copper", 100));
        biome(b, "#c:is_swamp", 0.007, ores("zinc", 100));
        biome(b, "#c:is_jungle", 0.007, ores("zinc", 100));
        biome(b, "#c:is_snowy", 0.007, ores("zinc", 100));
        biome(b, "#c:is_river", 0.015, ores("andesite", 100));
        biome(b, "#c:is_beach", 0.015, ores("andesite", 100));
        biome(b, "#c:is_stony_shores", 0.015, ores("andesite", 100));
        biome(b, "#c:is_plains", 0.010, ores("iron", 100));
        biome(b, "#c:is_forest", 0.010, ores("iron", 100));
        biome(b, "#c:is_taiga", 0.010, ores("iron", 80, "zinc", 20));
        root.add("biomes", b);
        return root;
    }
}
