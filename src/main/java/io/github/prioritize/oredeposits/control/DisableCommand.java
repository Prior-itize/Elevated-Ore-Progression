package io.github.prioritize.oredeposits.control;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * {@code /disable [wipeInventories]} turns the held item off ({@code true} by default), {@code /disable list} shows
 * what is off, and {@code /enable [item]} turns the held or named item back on. Operators only.
 */
public final class DisableCommand {
    private static final SimpleCommandExceptionType NO_ITEM =
            new SimpleCommandExceptionType(Component.translatable("oredeposits.disable.no_item"));
    private static final SimpleCommandExceptionType NOT_DISABLED =
            new SimpleCommandExceptionType(Component.translatable("oredeposits.disable.not_disabled"));

    private DisableCommand() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("disable").requires(s -> s.hasPermission(2))
                .executes(c -> disable(c, true))
                .then(Commands.literal("list").executes(DisableCommand::list))
                .then(Commands.argument("wipeInventories", BoolArgumentType.bool())
                        .executes(c -> disable(c, BoolArgumentType.getBool(c, "wipeInventories")))));
        event.getDispatcher().register(Commands.literal("enable").requires(s -> s.hasPermission(2))
                .executes(c -> enable(c, BuiltInRegistries.ITEM.getKey(held(c).getItem())))
                .then(Commands.argument("item", ResourceLocationArgument.id())
                        .suggests((c, b) -> SharedSuggestionProvider.suggestResource(DisabledItems.all().keySet(), b))
                        .executes(c -> enable(c, ResourceLocationArgument.getId(c, "item")))));
    }

    private static ItemStack held(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ItemStack stack = c.getSource().getPlayerOrException().getMainHandItem();
        if (stack.isEmpty())
            throw NO_ITEM.create();
        return stack;
    }

    private static int disable(CommandContext<CommandSourceStack> c, boolean wipe) throws CommandSyntaxException {
        ItemStack stack = held(c);
        Component name = stack.getItem().getDescription();
        Boolean before = DisabledItems.disable(stack.getItem(), wipe);
        if (before == null)
            ItemControl.onListChanged(c.getSource().getServer());
        c.getSource().sendSuccess(() -> Component.translatable(
                wipe ? "oredeposits.disable.done_wipe" : "oredeposits.disable.done_keep", name), true);
        return 1;
    }

    private static int enable(CommandContext<CommandSourceStack> c, ResourceLocation id) throws CommandSyntaxException {
        if (!DisabledItems.enable(id))
            throw NOT_DISABLED.create();
        ItemControl.onListChanged(c.getSource().getServer());
        c.getSource().sendSuccess(() -> Component.translatable("oredeposits.enable.done", name(id)), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> c) {
        int n = DisabledItems.all().size();
        MutableComponent text = Component.translatable(n == 0 ? "oredeposits.disable.list.empty" : "oredeposits.disable.list", n);
        DisabledItems.all().forEach((id, wipe) -> text.append("\n- ").append(name(id)).append(" (" + id + "): ")
                .append(Component.translatable(wipe ? "oredeposits.disable.list.wipe" : "oredeposits.disable.list.keep")));
        c.getSource().sendSuccess(() -> text, false);
        return n;
    }

    private static Component name(ResourceLocation id) {
        return BuiltInRegistries.ITEM.getOptional(id).map(i -> i.getDescription()).orElse(Component.literal(id.toString()));
    }
}
