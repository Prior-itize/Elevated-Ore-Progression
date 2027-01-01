package io.github.prioritize.oredeposits.registry;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.deposit.DepositBlock;
import io.github.prioritize.oredeposits.deposit.DepositBlockEntity;
import io.github.prioritize.oredeposits.drill.DepositDrillBlockEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, OreDepositsMod.MOD_ID);

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DepositBlockEntity>> DEPOSIT =
            BLOCK_ENTITIES.register("deposit", () -> BlockEntityType.Builder.of(DepositBlockEntity::new,
                    ModBlocks.DEPOSITS.values().stream().map(b -> (DepositBlock) b.get()).toArray(DepositBlock[]::new))
                    .build(null));

    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DepositDrillBlockEntity>> DEPOSIT_DRILL =
            BLOCK_ENTITIES.register("deposit_drill", () -> BlockEntityType.Builder.of(
                    (pos, state) -> new DepositDrillBlockEntity(ModBlockEntities.DEPOSIT_DRILL.get(), pos, state),
                    ModBlocks.DEPOSIT_DRILL.get()).build(null));

    public static void registerCapabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, DEPOSIT_DRILL.get(),
                (drill, side) -> drill.getStorage().output());
    }

    private ModBlockEntities() {}
}
