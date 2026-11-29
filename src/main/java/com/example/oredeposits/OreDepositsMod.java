package com.example.oredeposits;

import com.example.oredeposits.registry.ModBlockEntities;
import com.example.oredeposits.registry.ModBlocks;
import com.example.oredeposits.registry.ModCreativeTabs;
import com.example.oredeposits.registry.ModDataComponents;
import com.example.oredeposits.registry.ModItems;
import com.example.oredeposits.registry.ModMenus;
import com.example.oredeposits.worldgen.ModFeatures;
import com.example.oredeposits.worldgen.WorldgenConfig;
import com.simibubi.create.api.stress.BlockStressValues;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

@Mod(OreDepositsMod.MOD_ID)
public class OreDepositsMod {
    public static final String MOD_ID = "oredeposits";

    public OreDepositsMod(IEventBus modBus, ModContainer container) {
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModDataComponents.COMPONENTS.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModFeatures.register(modBus);
        ModItems.registerAliases();

        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, Config.CLIENT_SPEC);

        modBus.addListener(this::commonSetup);
        modBus.addListener(com.example.oredeposits.scanner.DepositScanner::registerPayloads);
        NeoForge.EVENT_BUS.addListener(com.example.oredeposits.scanner.DepositScanner::onPlayerTick);
        modBus.addListener((ModConfigEvent.Loading e) -> {
            if (e.getConfig().getSpec() == Config.SPEC)
                Config.migrate();
        });
        // The worldgen table (config/oredeposits-worldgen.json) is read when a server starts and again on /reload.
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> {
            WorldgenConfig.load();
            WorldgenConfig.get().reportUncovered(e.getServer().registryAccess());
        });
        NeoForge.EVENT_BUS.addListener(com.example.oredeposits.deposit.DepositBlock::onBreak);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) ->
                e.addListener((ResourceManagerReloadListener) rm -> WorldgenConfig.load()));

        if (FMLEnvironment.dist == Dist.CLIENT) {
            com.example.oredeposits.drill.client.ModPartialModels.init();
            com.example.oredeposits.drill.client.ClientSetup.registerConfigScreen(container);
        }
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        // Addons cannot use CStress.setImpact (Create asserts the builder is its own); use the API registry.
        event.enqueueWork(() -> BlockStressValues.IMPACTS.register(ModBlocks.DEPOSIT_DRILL.get(),
                () -> Config.get(Config.DRILL_STRESS_IMPACT)));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
