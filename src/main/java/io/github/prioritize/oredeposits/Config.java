package io.github.prioritize.oredeposits;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import io.github.prioritize.oredeposits.control.MetalFarming;
import io.github.prioritize.oredeposits.deposit.DepositTier;

import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Settings, in categories. {@link #SPEC} is the server config ({@code <world>/serverconfig/oredeposits-server.toml},
 * synced to players so their screens and countdowns match the server). {@link #CLIENT_SPEC} holds per-player display
 * options. Both can be edited in game from the Mods list (Create's config screen). Where deposits spawn is in
 * {@code config/oredeposits-worldgen.json}.
 */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // deposits
    public static final Map<DepositTier, ModConfigSpec.IntValue> TIER_AMOUNTS = new EnumMap<>(DepositTier.class);
    public static final Map<DepositTier, ModConfigSpec.IntValue> TIER_WEIGHTS = new EnumMap<>(DepositTier.class);
    public static final ModConfigSpec.ConfigValue<String> DEPLETED_BLOCK;
    public static final ModConfigSpec.BooleanValue PLAYERS_CAN_BREAK_DEPOSITS;
    // drill
    public static final ModConfigSpec.IntValue FULL_SPEED_RPM;
    public static final ModConfigSpec.IntValue MIN_RPM;
    public static final ModConfigSpec.IntValue FINITE_CYCLE_TICKS;
    public static final ModConfigSpec.IntValue BOTTOMLESS_CYCLE_TICKS;
    public static final ModConfigSpec.IntValue ITEMS_PER_CYCLE;
    public static final ModConfigSpec.DoubleValue DRILL_STRESS_IMPACT;
    public static final ModConfigSpec.BooleanValue DRILL_GLOWS;
    // drill bit
    public static final ModConfigSpec.BooleanValue BIT_WEAR;
    public static final ModConfigSpec.IntValue BIT_USES_LOST_PER_MINING;
    // ships
    public static final ModConfigSpec.BooleanValue DRILL_ON_SHIPS;
    public static final ModConfigSpec.BooleanValue SHIP_DOCKING;
    // worldgen switches
    public static final ModConfigSpec.BooleanValue SURFACE_CLUSTERS;
    public static final ModConfigSpec.BooleanValue OCEAN_TRENCHES;
    public static final ModConfigSpec.BooleanValue LAVA_LAKE_DEPOSITS;
    public static final ModConfigSpec.BooleanValue CAVE_CLUSTERS;
    // scanner
    public static final ModConfigSpec.BooleanValue SCANNER_ENABLED;
    public static final ModConfigSpec.IntValue SCANNER_AREA_CHUNKS;
    public static final ModConfigSpec.IntValue SCANNER_INTERVAL_TICKS;
    public static final ModConfigSpec.BooleanValue SCANNER_SHOWS_BOTTOMLESS;

    // farming limits
    public static final ModConfigSpec.BooleanValue DISABLE_METAL_FARMING;
    public static final ModConfigSpec.ConfigValue<List<? extends String>> RENEWABLE_METAL_RECIPES;
    public static final ModConfigSpec.BooleanValue DISABLE_RIPTIDE;

    /** Tier sizes before 0.8.0; a config still holding these is moved to the new defaults on load. */
    static final int[] OLD_AMOUNTS = {1024, 4096, 8192, 12288};
    static final int[] AMOUNTS = {128, 256, 512, 768};

    static {
        BUILDER.comment("Finite deposits: size tiers, what is left behind, and breaking.").push("deposits");
        int[] weights = {50, 30, 15, 5};
        BUILDER.comment("A finite deposit rolls one tier when it generates and holds that many blocks of rich cobblestone.")
                .push("tiers");
        for (DepositTier tier : DepositTier.values()) {
            BUILDER.push(tier.id());
            TIER_AMOUNTS.put(tier, BUILDER.comment("Blocks of rich cobblestone in a " + tier.id() + " deposit.")
                    .defineInRange("amount", AMOUNTS[tier.ordinal()], 1, 10_000_000));
            TIER_WEIGHTS.put(tier, BUILDER.comment("Relative chance of rolling this tier (0 = never).")
                    .defineInRange("weight", weights[tier.ordinal()], 0, 10_000));
            BUILDER.pop();
        }
        BUILDER.pop();
        DEPLETED_BLOCK = BUILDER.comment("Block an empty finite deposit turns into (a block id).")
                .define("depletedBlock", "minecraft:stone");
        PLAYERS_CAN_BREAK_DEPOSITS = BUILDER
                .comment("Whether players in survival can break deposits (they never drop anything either way).")
                .define("playersCanBreakDeposits", true);
        BUILDER.pop();

        BUILDER.comment("The deposit drill.").push("drill");
        BUILDER.comment("How fast the drill works.").push("speed");
        FULL_SPEED_RPM = BUILDER.comment("RPM at which the drill runs at full speed. Slower speeds drill proportionally slower.")
                .defineInRange("fullSpeedRpm", 256, 1, 1024);
        MIN_RPM = BUILDER.comment("Below this RPM the drill does not run at all (0 = any speed works).")
                .defineInRange("minimumRpm", 0, 0, 1024);
        FINITE_CYCLE_TICKS = BUILDER.comment("Ticks per output from a finite deposit at full speed (20 = 1 second).")
                .defineInRange("finiteCycleTicks", 20, 1, 72_000);
        BOTTOMLESS_CYCLE_TICKS = BUILDER.comment("Ticks per output from a bottomless deposit at full speed.")
                .defineInRange("bottomlessCycleTicks", 60, 1, 72_000);
        ITEMS_PER_CYCLE = BUILDER.comment("Rich cobblestone produced per cycle. A finite deposit loses this many units.")
                .defineInRange("itemsPerCycle", 1, 1, 64);
        BUILDER.pop();
        DRILL_STRESS_IMPACT = BUILDER
                .comment("Stress impact per RPM. 16.0 matches a pair of Create crushing wheels. Needs a restart.")
                .worldRestart()
                .defineInRange("stressImpact", 16.0, 0.0, 1024.0);
        DRILL_GLOWS = BUILDER.comment("Whether the drill gives off light while it turns.")
                .define("glowWhenRunning", true);
        BUILDER.comment("Diamond Drill Bit durability.").push("bit");
        BIT_WEAR = BUILDER.comment("Whether mining a drill wears its bit. Off = drills always drop with the same uses.")
                .define("bitWear", true);
        BIT_USES_LOST_PER_MINING = BUILDER.comment("Uses the bit loses each time the drill is mined (a new bit has 8).")
                .defineInRange("usesLostPerMining", 1, 1, 8);
        BUILDER.pop();
        BUILDER.pop();

        BUILDER.comment("Drills on Sable / Create Aeronautics ships.").push("ships");
        DRILL_ON_SHIPS = BUILDER.comment("Whether a drill on a ship can mine the deposit its head touches.")
                .define("drillOnShips", true);
        SHIP_DOCKING = BUILDER.comment("Whether drills can dock their ship to a deposit with a redstone signal.")
                .define("docking", true);
        BUILDER.pop();

        BUILDER.comment("Turn deposit generation on or off. Where and how often deposits spawn is set per biome class in",
                "config/oredeposits-worldgen.json. Only affects chunks generated after the change.").push("worldgen");
        SURFACE_CLUSTERS = BUILDER.comment("Finite deposit clusters on the surface.").define("surfaceClusters", true);
        OCEAN_TRENCHES = BUILDER.comment("Ocean trenches with a bottomless deposit.").define("oceanTrenches", true);
        CAVE_CLUSTERS = BUILDER.comment("Finite deposit clusters on the floors of cave biomes.").define("caveClusters", true);
        LAVA_LAKE_DEPOSITS = BUILDER.comment("Bottomless deposits under cave lava lakes.").define("lavaLakeDeposits", true);
        BUILDER.pop();

        BUILDER.comment("The Prospector's Radar.").push("scanner");
        SCANNER_ENABLED = BUILDER.comment("Whether the scanner works at all.").define("enabled", true);
        SCANNER_AREA_CHUNKS = BUILDER.comment("Width of the scanned square around the player, in chunks. 16 = the 16x16 chunks around you.")
                .defineInRange("areaChunks", 16, 1, 64);
        SCANNER_INTERVAL_TICKS = BUILDER.comment("Ticks between scans while a player holds the radar (20 = 1 second).")
                .defineInRange("intervalTicks", 20, 5, 200);
        SCANNER_SHOWS_BOTTOMLESS = BUILDER.comment("Whether bottomless deposits show up on the radar.")
                .define("showsBottomless", true);
        BUILDER.pop();

        BUILDER.comment("Limits on farming. Items turned off with /disable are in oredeposits-disabled-items.json.")
                .push("farming");
        DISABLE_METAL_FARMING = BUILDER.comment("Stop renewable sources of iron, gold, copper, zinc and brass: mob drops,",
                        "piglin bartering, and the recipes in renewableMetalRecipes. Which items count is the item tag",
                        "oredeposits:core_metals. Ores, chests and deposits are not affected.")
                .define("disableMetalFarming", true);
        RENEWABLE_METAL_RECIPES = BUILDER.comment("Recipes that lose their metal outputs when disableMetalFarming is on. Other",
                        "outputs stay (washing gravel still gives flint). Add recipe ids from other mods here.")
                .defineListAllowEmpty("renewableMetalRecipes", MetalFarming.DEFAULT_RECIPES, () -> "minecraft:example",
                        o -> o instanceof String s && ResourceLocation.tryParse(s) != null);
        DISABLE_RIPTIDE = BUILDER.comment("Turn off Riptide: it can't be obtained, and tridents that have it act as if they don't.")
                .define("disableRiptide", true);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    // client
    private static final ModConfigSpec.Builder CLIENT = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue SHOW_GOGGLE_INFO;
    public static final ModConfigSpec.BooleanValue SHOW_ITEM_TOOLTIPS;
    public static final ModConfigSpec.BooleanValue DRILL_HEAD_ANIMATION;
    public static final ModConfigSpec.BooleanValue RADAR_HEADING_UP;
    public static final ModConfigSpec.DoubleValue RADAR_SWEEP_SECONDS;
    public static final ModConfigSpec.BooleanValue RADAR_LEGEND;

    static {
        CLIENT.comment("Display options, per player.").push("display");
        SHOW_GOGGLE_INFO = CLIENT.comment("Show drill details (status, countdown, deposit, bit) when wearing goggles.")
                .define("goggleInfo", true);
        SHOW_ITEM_TOOLTIPS = CLIENT.comment("Show the extra lines on drill and deposit item tooltips.")
                .define("itemTooltips", true);
        DRILL_HEAD_ANIMATION = CLIENT.comment("Spin the drill head while the drill turns.")
                .define("drillHeadAnimation", true);
        CLIENT.pop();
        CLIENT.comment("The Prospector's Radar screen (right-click the scanner).").push("radar");
        RADAR_HEADING_UP = CLIENT.comment("Turn the radar with you, so straight up is the way you face. Off = north up.")
                .define("headingUp", true);
        RADAR_SWEEP_SECONDS = CLIENT.comment("Seconds for one turn of the sweep.").defineInRange("sweepSeconds", 3.0, 0.5, 20.0);
        RADAR_LEGEND = CLIENT.comment("Show the colour legend.").define("legend", true);
        CLIENT.pop();
    }

    public static final ModConfigSpec CLIENT_SPEC = CLIENT.build();

    /** A value, or its default before the config is loaded (e.g. tooltips on the title screen, game tests). */
    public static <T> T get(ModConfigSpec.ConfigValue<T> value) {
        try {
            return value.get();
        } catch (IllegalStateException notLoaded) {
            return value.getDefault();
        }
    }

    /** Moves tier sizes still at the pre-0.8.0 defaults to the new ones. Called when the config loads. */
    public static void migrate() {
        boolean changed = false;
        for (DepositTier tier : DepositTier.values()) {
            ModConfigSpec.IntValue v = TIER_AMOUNTS.get(tier);
            if (v.get() == OLD_AMOUNTS[tier.ordinal()]) {
                v.set(AMOUNTS[tier.ordinal()]);
                changed = true;
            }
        }
        if (changed)
            SPEC.save();
    }

    private Config() {}
}
