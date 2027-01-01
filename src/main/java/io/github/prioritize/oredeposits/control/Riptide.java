package io.github.prioritize.oredeposits.control;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.prioritize.oredeposits.Config;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.event.enchanting.GetEnchantmentLevelEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Turns Riptide off: tridents that have it act as if they don't, and it is taken out of the enchantment tags that the
 * enchanting table, villagers, loot and mob gear pick from. Nothing is removed from items, so turning the config
 * option off brings it all back.
 */
public final class Riptide {
    private static Map<TagKey<Enchantment>, List<Holder<Enchantment>>> original = Map.of();

    private Riptide() {}

    public static void onDataLoaded(RegistryAccess registries) {
        Map<TagKey<Enchantment>, List<Holder<Enchantment>>> tags = new HashMap<>();
        registries.registryOrThrow(Registries.ENCHANTMENT).getTags()
                .forEach(p -> tags.put(p.getFirst(), List.copyOf(p.getSecond().stream().toList())));
        original = tags;
        apply(registries);
    }

    public static void apply(RegistryAccess registries) {
        Registry<Enchantment> registry = registries.registryOrThrow(Registries.ENCHANTMENT);
        if (original.isEmpty() || !(registry instanceof MappedRegistry<Enchantment> mapped))
            return;
        boolean off = Config.get(Config.DISABLE_RIPTIDE);
        Map<TagKey<Enchantment>, List<Holder<Enchantment>>> tags = new HashMap<>();
        original.forEach((tag, holders) -> tags.put(tag, off && !tag.equals(EnchantmentTags.TOOLTIP_ORDER)
                ? holders.stream().filter(h -> !h.is(Enchantments.RIPTIDE)).toList() : holders));
        mapped.bindTags(tags);
    }

    public static void unload() {
        original = Map.of();
    }

    /** Fires on both sides; the config is synced, so the client does not predict a launch the server refuses. */
    public static void onGetLevel(GetEnchantmentLevelEvent event) {
        if (event.isTargetting(Enchantments.RIPTIDE) && Config.get(Config.DISABLE_RIPTIDE))
            event.getHolder(Enchantments.RIPTIDE).ifPresent(h -> event.getEnchantments().set(h, 0));
    }

    public static void onTooltip(ItemTooltipEvent event) {
        if (Config.get(Config.DISABLE_RIPTIDE) && has(event.getItemStack()))
            event.getToolTip().add(Component.translatable("oredeposits.riptide.disabled").withStyle(ChatFormatting.RED));
    }

    private static boolean has(ItemStack stack) {
        return has(stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY))
                || has(stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY));
    }

    private static boolean has(ItemEnchantments enchantments) {
        return enchantments.keySet().stream().anyMatch(h -> h.is(Enchantments.RIPTIDE));
    }
}
