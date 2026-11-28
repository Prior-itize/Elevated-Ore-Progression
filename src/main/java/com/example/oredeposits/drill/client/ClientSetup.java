package com.example.oredeposits.drill.client;

import com.example.oredeposits.OreDepositsMod;
import com.example.oredeposits.registry.ModBlockEntities;
import com.example.oredeposits.registry.ModMenus;

import dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Client-only wiring. Nothing in this package is loaded on a dedicated server. */
@EventBusSubscriber(modid = OreDepositsMod.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        SimpleBlockEntityVisualizer.builder(ModBlockEntities.DEPOSIT_DRILL.get())
                .factory(DepositDrillVisual::new)
                .skipVanillaRender(be -> true)
                .apply();
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.DEPOSIT_DRILL.get(), DepositDrillRenderer::new);
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.DRILL.get(), DrillScreen::new);
    }
}
