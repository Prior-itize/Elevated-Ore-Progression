package io.github.prioritize.oredeposits.drill.client;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.registry.ModBlockEntities;
import io.github.prioritize.oredeposits.registry.ModMenus;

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
        if (io.github.prioritize.oredeposits.compat.RadarCompat.loaded())
            event.enqueueWork(() -> {
                try {
                    io.github.prioritize.oredeposits.compat.radar.GeoRadarOverlay.register();
                } catch (LinkageError e) {
                    io.github.prioritize.oredeposits.compat.RadarCompat.warn(e);
                }
            });
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.DEPOSIT_DRILL.get(), DepositDrillRenderer::new);
    }

    /** The Mods list's "Config" button opens Create's config screen for this mod. */
    public static void registerConfigScreen(net.neoforged.fml.ModContainer container) {
        net.createmod.ponder.foundation.PonderIndex.addPlugin(new io.github.prioritize.oredeposits.ponder.OreDepositsPonderPlugin());
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                (mod, parent) -> new net.createmod.catnip.config.ui.BaseConfigScreen(parent, OreDepositsMod.MOD_ID));
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.DRILL.get(), DrillScreen::new);
    }
}
