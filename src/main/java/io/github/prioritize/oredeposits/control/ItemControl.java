package io.github.prioritize.oredeposits.control;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import io.github.prioritize.oredeposits.Config;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

/** Keeps disabled items away from players who are not operators, and wires up the rest of this package. */
public final class ItemControl {
    private static final int SWEEP_TICKS = 5;
    /** Whether each online player was an operator at the last check, to notice /op and /deop. */
    private static final Map<UUID, Boolean> EXEMPT = new HashMap<>();

    private ItemControl() {}

    public static void register(IEventBus modBus, IEventBus bus) {
        modBus.addListener(ItemControl::registerPayloads);
        modBus.addListener(ItemControl::onConfigChanged);
        bus.addListener(ItemControl::onServerStart);
        bus.addListener(ItemControl::onServerStopped);
        bus.addListener(ItemControl::onDatapackSync);
        bus.addListener(DisableCommand::register);
        bus.addListener(Riptide::onGetLevel);
        bus.addListener(ItemControl::onPlayerTick);
        bus.addListener(ItemControl::onLogout);
        bus.addListener(ItemControl::onPickup);
        bus.addListener(ItemControl::onMobDrops);
        bus.addListener(ItemControl::onInteract);
        bus.addListener(ItemControl::onAttack);
    }

    /** Operators can hold, use and see disabled items. */
    public static boolean isExempt(ServerPlayer player) {
        return player.server.getPlayerList().isOp(player.getGameProfile());
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(DisabledItemsPayload.TYPE, DisabledItemsPayload.CODEC,
                (payload, ctx) -> HiddenItems.accept(payload));
    }

    private static void onServerStart(ServerAboutToStartEvent event) {
        DisabledItems.load(event.getServer());
        RecipeControl.onDataLoaded(event.getServer());
        Riptide.onDataLoaded(event.getServer().registryAccess());
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        DisabledItems.unload();
        RecipeControl.unload();
        Riptide.unload();
        EXEMPT.clear();
    }

    /** Without a player this is a /reload, after the new data is in place and before it is sent out. */
    private static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() != null)
            return;
        MinecraftServer server = event.getPlayerList().getServer();
        RecipeControl.onDataLoaded(server);
        Riptide.onDataLoaded(server.registryAccess());
    }

    private static void onConfigChanged(ModConfigEvent.Reloading event) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (event.getConfig().getSpec() != Config.SPEC || server == null)
            return;
        server.execute(() -> {
            Riptide.apply(server.registryAccess());
            RecipeControl.refresh(server);
        });
    }

    /** Call after the list of disabled items changed. */
    public static void onListChanged(MinecraftServer server) {
        RecipeControl.refresh(server);
        for (ServerPlayer player : server.getPlayerList().getPlayers())
            sendHidden(player);
    }

    private static void sendHidden(ServerPlayer player) {
        if (player.connection.hasChannel(DisabledItemsPayload.TYPE))
            PacketDistributor.sendToPlayer(player,
                    new DisabledItemsPayload(isExempt(player) ? List.of() : List.copyOf(DisabledItems.all().keySet())));
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % SWEEP_TICKS != 0)
            return;
        boolean exempt = isExempt(player);
        Boolean before = EXEMPT.put(player.getUUID(), exempt);
        if (before == null || before != exempt)
            sendHidden(player);
        sweep(player);
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        EXEMPT.remove(event.getEntity().getUUID());
    }

    /** Removes wiped items from the inventory, armour, off hand, cursor and crafting grid, and tells the player. */
    public static void sweep(ServerPlayer player) {
        if (DisabledItems.isEmpty() || isExempt(player))
            return;
        Map<Item, Integer> removed = new LinkedHashMap<>();
        Container inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (DisabledItems.isWiped(stack)) {
                removed.merge(stack.getItem(), stack.getCount(), Integer::sum);
                inventory.setItem(i, ItemStack.EMPTY);
            }
        }
        AbstractContainerMenu menu = player.containerMenu;
        if (DisabledItems.isWiped(menu.getCarried())) {
            removed.merge(menu.getCarried().getItem(), menu.getCarried().getCount(), Integer::sum);
            menu.setCarried(ItemStack.EMPTY);
        }
        for (Slot slot : menu.slots)
            if (slot.container instanceof CraftingContainer && DisabledItems.isWiped(slot.getItem())) {
                removed.merge(slot.getItem().getItem(), slot.getItem().getCount(), Integer::sum);
                slot.set(ItemStack.EMPTY);
            }
        if (removed.isEmpty())
            return;
        menu.broadcastChanges();
        removed.forEach((item, count) -> player.sendSystemMessage(
                Component.translatable("oredeposits.disable.wiped", count, item.getDescription()).withStyle(ChatFormatting.RED)));
    }

    /** Leave wiped items on the ground. With wiping off, existing copies can still change hands. */
    private static void onPickup(ItemEntityPickupEvent.Pre event) {
        if (DisabledItems.isWiped(event.getItemEntity().getItem())
                && event.getPlayer() instanceof ServerPlayer player && !isExempt(player))
            event.setCanPickup(TriState.FALSE);
    }

    /** Loot tables are handled by {@link ControlLootModifier}; this catches the gear mobs wear (a drowned's trident). */
    private static void onMobDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof Player) && !DisabledItems.isEmpty())
            event.getDrops().removeIf(e -> DisabledItems.isDisabled(e.getItem()));
    }

    /** Before the trade screen opens, mark offers for disabled items and core metals as sold out. */
    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof AbstractVillager villager) || !(event.getEntity() instanceof ServerPlayer player)
                || villager.isBaby())
            return;
        boolean exempt = isExempt(player), noMetal = Config.get(Config.DISABLE_METAL_FARMING);
        for (MerchantOffer offer : villager.getOffers())
            if (!exempt && DisabledItems.isDisabled(offer.getResult()) || noMetal && MetalFarming.isCoreMetal(offer.getResult()))
                offer.setToOutOfStock();
    }

    /** An item in a frame (an End ship's elytra) is not loot, so stop players from popping it out. */
    private static void onAttack(AttackEntityEvent event) {
        if (event.getTarget() instanceof ItemFrame frame && DisabledItems.isDisabled(frame.getItem())
                && event.getEntity() instanceof ServerPlayer player && !isExempt(player)) {
            event.setCanceled(true);
            player.displayClientMessage(Component.translatable("oredeposits.disable.frame"), true);
        }
    }
}
