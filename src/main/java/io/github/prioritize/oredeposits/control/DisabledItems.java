package io.github.prioritize.oredeposits.control;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentSkipListMap;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

/**
 * The items operators turned off with {@code /disable}, and for each whether existing copies are wiped from players.
 * Saved per world in {@code <world>/serverconfig/oredeposits-disabled-items.json}. Ids of items whose mod is missing
 * are kept. Changed only on the server thread, but loot may be rolled on others.
 */
public final class DisabledItems {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String FILE = "oredeposits-disabled-items.json";

    /** Item id to "wipe from inventories". */
    private static final Map<ResourceLocation, Boolean> ITEMS = new ConcurrentSkipListMap<>();
    @Nullable
    private static Path file;

    private DisabledItems() {}

    public static void load(MinecraftServer server) {
        file = server.getWorldPath(new LevelResource("serverconfig")).resolve(FILE);
        ITEMS.clear();
        if (!Files.exists(file))
            return;
        try {
            JsonObject items = GSON.fromJson(Files.readString(file), JsonObject.class).getAsJsonObject("items");
            for (Map.Entry<String, JsonElement> e : items.entrySet())
                ITEMS.put(ResourceLocation.parse(e.getKey()), e.getValue().getAsJsonObject().get("wipe").getAsBoolean());
        } catch (Exception e) {
            LOGGER.error("Could not read {}; the entries after the mistake are not disabled", file, e);
            try { // keep the broken file, because the next /disable writes a new one
                Files.copy(file, file.resolveSibling(FILE + ".broken"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException copyFailed) {
                LOGGER.error("Could not back up {}", file, copyFailed);
            }
        }
    }

    public static void unload() {
        ITEMS.clear();
        file = null;
    }

    private static void save() {
        if (file == null)
            return;
        JsonObject items = new JsonObject();
        ITEMS.forEach((id, wipe) -> {
            JsonObject entry = new JsonObject();
            entry.addProperty("wipe", wipe);
            items.add(id.toString(), entry);
        });
        JsonObject root = new JsonObject();
        root.add("items", items);
        try {
            Files.createDirectories(file.getParent());
            Path tmp = file.resolveSibling(FILE + ".tmp");
            Files.writeString(tmp, GSON.toJson(root));
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOGGER.error("Could not save {}", file, e);
        }
    }

    /** Returns the previous wipe setting, or null if the item was not disabled. */
    @Nullable
    public static Boolean disable(Item item, boolean wipe) {
        Boolean before = ITEMS.put(BuiltInRegistries.ITEM.getKey(item), wipe);
        save();
        return before;
    }

    public static boolean enable(ResourceLocation id) {
        boolean removed = ITEMS.remove(id) != null;
        if (removed)
            save();
        return removed;
    }

    public static Map<ResourceLocation, Boolean> all() {
        return Collections.unmodifiableMap(ITEMS);
    }

    public static boolean isEmpty() {
        return ITEMS.isEmpty();
    }

    public static boolean isDisabled(ItemStack stack) {
        return !ITEMS.isEmpty() && !stack.isEmpty() && ITEMS.containsKey(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** Disabled, and existing copies are wiped too. */
    public static boolean isWiped(ItemStack stack) {
        return !ITEMS.isEmpty() && !stack.isEmpty()
                && ITEMS.getOrDefault(BuiltInRegistries.ITEM.getKey(stack.getItem()), false);
    }
}
