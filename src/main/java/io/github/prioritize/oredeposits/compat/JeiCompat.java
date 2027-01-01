package io.github.prioritize.oredeposits.compat;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.control.HiddenItems;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.runtime.IIngredientManager;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Hides disabled items from JEI's item list. JEI finds this class by its annotation; nothing else may refer to it. */
@JeiPlugin
public class JeiCompat implements IModPlugin {
    @Nullable
    private static IIngredientManager ingredients;
    /** Everything taken out of JEI so far, to put back when an item is enabled or the player becomes an operator. */
    private static final List<ItemStack> REMOVED = new ArrayList<>();

    @Override
    public ResourceLocation getPluginUid() {
        return OreDepositsMod.id("jei");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        ingredients = runtime.getIngredientManager();
        REMOVED.clear(); // JEI restarted with its full list
        HiddenItems.onChange(JeiCompat::update);
        update();
    }

    @Override
    public void onRuntimeUnavailable() {
        ingredients = null;
        REMOVED.clear();
    }

    private static void update() {
        if (ingredients == null)
            return;
        Set<ResourceLocation> hidden = HiddenItems.get();
        List<ItemStack> back = REMOVED.stream().filter(s -> !isIn(hidden, s)).toList();
        if (!back.isEmpty()) {
            REMOVED.removeAll(back);
            ingredients.addIngredientsAtRuntime(VanillaTypes.ITEM_STACK, back);
        }
        List<ItemStack> hide = ingredients.getAllItemStacks().stream().filter(s -> isIn(hidden, s)).toList();
        if (!hide.isEmpty()) {
            REMOVED.addAll(hide);
            ingredients.removeIngredientsAtRuntime(VanillaTypes.ITEM_STACK, hide);
        }
    }

    private static boolean isIn(Set<ResourceLocation> ids, ItemStack stack) {
        return ids.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }
}
