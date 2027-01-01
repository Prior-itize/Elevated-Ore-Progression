package io.github.prioritize.oredeposits.control.client;

import java.util.Set;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.control.HiddenItems;
import io.github.prioritize.oredeposits.control.Riptide;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = OreDepositsMod.MOD_ID, value = Dist.CLIENT)
public final class ControlClient {
    private ControlClient() {}

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        HiddenItems.set(Set.of());
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        Riptide.onTooltip(event);
    }
}
