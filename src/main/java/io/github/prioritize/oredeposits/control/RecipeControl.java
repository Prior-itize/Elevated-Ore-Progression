package io.github.prioritize.oredeposits.control;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import com.simibubi.create.content.processing.recipe.ProcessingOutput;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.simibubi.create.foundation.recipe.RecipeFinder;
import com.simibubi.create.foundation.recipe.trie.RecipeTrieFinder;

import io.github.prioritize.oredeposits.Config;

import net.minecraft.core.RegistryAccess;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagNetworkSerialization;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;

/**
 * Takes disabled items, and the metals from the recipes listed in {@code farming.renewableMetalRecipes}, out of the
 * loaded recipes. A Create recipe with several outputs only loses the unwanted ones (washing gravel still gives
 * flint); a recipe with nothing left is removed. The recipes as loaded from data packs are kept, so enabling an item
 * brings its recipes back without a reload.
 */
public final class RecipeControl {
    private static final Logger LOGGER = LogUtils.getLogger();

    @Nullable
    private static RecipeManager manager;
    private static List<RecipeHolder<?>> original = List.of();

    private RecipeControl() {}

    /** Call after data packs loaded, before recipes are sent to players. */
    public static void onDataLoaded(MinecraftServer server) {
        manager = server.getRecipeManager();
        original = List.copyOf(manager.getOrderedRecipes());
        filter(server);
    }

    public static void unload() {
        manager = null;
        original = List.of();
    }

    /** Filters again after the disabled items or the config changed, and updates every player. */
    public static void refresh(MinecraftServer server) {
        if (manager != server.getRecipeManager())
            return; // a data reload is running; it filters when it is done
        filter(server);
        // Both packets, like /reload, because JEI only rebuilds its recipes once it has seen both.
        server.getPlayerList().broadcastAll(
                new ClientboundUpdateTagsPacket(TagNetworkSerialization.serializeTagsToNetwork(server.registries())));
        server.getPlayerList().broadcastAll(new ClientboundUpdateRecipesPacket(manager.getOrderedRecipes()));
    }

    private static void filter(MinecraftServer server) {
        Set<String> metalRecipes = Config.get(Config.DISABLE_METAL_FARMING)
                ? new HashSet<>(Config.get(Config.RENEWABLE_METAL_RECIPES)) : Set.of();
        List<RecipeHolder<?>> kept = filter(original, metalRecipes, server.registryAccess());
        manager.replaceRecipes(kept);
        // Create remembers its recipe searches until the next data reload.
        RecipeFinder.LISTENER.onResourceManagerReload(server.getResourceManager());
        RecipeTrieFinder.LISTENER.onResourceManagerReload(server.getResourceManager());
        if (kept.size() != original.size())
            LOGGER.info("Removed {} recipes (disabled items and metal farming)", original.size() - kept.size());
    }

    static List<RecipeHolder<?>> filter(Collection<RecipeHolder<?>> recipes, Set<String> metalRecipes, RegistryAccess registries) {
        List<RecipeHolder<?>> kept = new ArrayList<>(recipes.size());
        for (RecipeHolder<?> holder : recipes) {
            boolean metals = metalRecipes.contains(holder.id().toString());
            if (!metals && DisabledItems.isEmpty()) {
                kept.add(holder);
                continue;
            }
            Predicate<ItemStack> unwanted = s -> DisabledItems.isDisabled(s) || metals && MetalFarming.isCoreMetal(s);
            try {
                Recipe<?> recipe = without(holder.value(), unwanted, registries);
                if (recipe == holder.value())
                    kept.add(holder);
                else if (recipe != null)
                    kept.add(new RecipeHolder<>(holder.id(), recipe));
            } catch (Exception e) {
                LOGGER.warn("Could not check recipe {}; leaving it as it is", holder.id(), e);
                kept.add(holder);
            }
        }
        return kept;
    }

    /** The recipe itself if nothing in it is unwanted, a copy without the unwanted outputs, or null if none are left. */
    @Nullable
    private static Recipe<?> without(Recipe<?> recipe, Predicate<ItemStack> unwanted, RegistryAccess registries) {
        if (recipe instanceof ProcessingRecipe<?, ?> p) {
            List<ProcessingOutput> results = p.getRollableResults();
            long bad = count(results, unwanted);
            if (bad == 0)
                return recipe;
            return bad == results.size() && p.getFluidResults().isEmpty() ? null : rebuild(recipe, results, unwanted, registries);
        }
        if (recipe instanceof SequencedAssemblyRecipe s) {
            if (count(s.resultPool, unwanted) == 0)
                return recipe;
            // The first output is what the recipe is for; the rest is salvage from failed tries.
            return unwanted.test(s.resultPool.get(0).getStack()) ? null : rebuild(recipe, s.resultPool, unwanted, registries);
        }
        return unwanted.test(recipe.getResultItem(registries)) ? null : recipe;
    }

    private static long count(List<ProcessingOutput> outputs, Predicate<ItemStack> unwanted) {
        return outputs.stream().filter(o -> unwanted.test(o.getStack())).count();
    }

    /** Create's recipes can't be changed once made, so write the recipe as JSON, drop the outputs, and read it back. */
    private static Recipe<?> rebuild(Recipe<?> recipe, List<ProcessingOutput> outputs, Predicate<ItemStack> unwanted,
            RegistryAccess registries) {
        RegistryOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
        JsonObject json = Recipe.CODEC.encodeStart(ops, recipe).getOrThrow().getAsJsonObject();
        JsonArray results = json.getAsJsonArray("results");
        // A recipe's fluid outputs are in the same list, after the items.
        for (int i = outputs.size() - 1; i >= 0; i--)
            if (unwanted.test(outputs.get(i).getStack()))
                results.remove(i);
        return Recipe.CODEC.parse(ops, json).getOrThrow();
    }
}
