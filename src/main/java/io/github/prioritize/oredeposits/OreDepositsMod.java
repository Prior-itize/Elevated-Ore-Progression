package io.github.prioritize.oredeposits;

import io.github.prioritize.oredeposits.control.ControlLootModifier;
import io.github.prioritize.oredeposits.control.ItemControl;
import io.github.prioritize.oredeposits.registry.ModBlockEntities;
import io.github.prioritize.oredeposits.registry.ModBlocks;
import io.github.prioritize.oredeposits.registry.ModCreativeTabs;
import io.github.prioritize.oredeposits.registry.ModDataComponents;
import io.github.prioritize.oredeposits.registry.ModItems;
import io.github.prioritize.oredeposits.registry.ModMenus;
import io.github.prioritize.oredeposits.worldgen.ModFeatures;
import io.github.prioritize.oredeposits.worldgen.WorldgenConfig;
import com.mojang.serialization.MapCodec;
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
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

@Mod(OreDepositsMod.MOD_ID)
public class OreDepositsMod {
    public static final String MOD_ID = "oredeposits";
    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MOD_ID);

    public OreDepositsMod(IEventBus modBus, ModContainer container) {
        io.github.prioritize.oredeposits.compat.RadarCompat.register();
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modBus);
        ModCreativeTabs.TABS.register(modBus);
        ModDataComponents.COMPONENTS.register(modBus);
        ModMenus.MENUS.register(modBus);
        ModFeatures.register(modBus);
        ModItems.registerAliases();
        LOOT_MODIFIERS.register("item_control", () -> ControlLootModifier.CODEC);
        LOOT_MODIFIERS.register(modBus);
        ItemControl.register(modBus, NeoForge.EVENT_BUS);

        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, Config.CLIENT_SPEC);

        modBus.addListener(this::commonSetup);
        modBus.addListener(io.github.prioritize.oredeposits.scanner.DepositScanner::registerPayloads);
        NeoForge.EVENT_BUS.addListener(io.github.prioritize.oredeposits.scanner.DepositScanner::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(io.github.prioritize.oredeposits.scanner.DepositIndex::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(io.github.prioritize.oredeposits.scanner.DepositIndex::onLevelTick);
        modBus.addListener(ModBlockEntities::registerCapabilities);
        modBus.addListener((ModConfigEvent.Loading e) -> {
            if (e.getConfig().getSpec() == Config.SPEC)
                Config.migrate();
        });
        // The worldgen table (config/oredeposits-worldgen.json) is read when a server starts and again on /reload.
        NeoForge.EVENT_BUS.addListener((ServerAboutToStartEvent e) -> {
            WorldgenConfig.load();
            WorldgenConfig.get().reportUncovered(e.getServer().registryAccess());
        });
        NeoForge.EVENT_BUS.addListener(io.github.prioritize.oredeposits.deposit.DepositBlock::onBreak);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) ->
                e.addListener((ResourceManagerReloadListener) rm -> WorldgenConfig.load()));

        if (FMLEnvironment.dist == Dist.CLIENT) {
            io.github.prioritize.oredeposits.drill.client.ModPartialModels.init();
            io.github.prioritize.oredeposits.drill.client.ClientSetup.registerConfigScreen(container);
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
