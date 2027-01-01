package io.github.prioritize.oredeposits.control;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

/** Takes disabled items out of all loot, and core metals out of loot that can be farmed. */
public class ControlLootModifier extends LootModifier {
    public static final MapCodec<ControlLootModifier> CODEC =
            RecordCodecBuilder.mapCodec(i -> codecStart(i).apply(i, ControlLootModifier::new));

    public ControlLootModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!DisabledItems.isEmpty())
            loot.removeIf(s -> DisabledItems.isDisabled(s) && !isPlacedCopy(s, context));
        if (MetalFarming.isRenewableLoot(context.getQueriedLootTableId()))
            loot.removeIf(MetalFarming::isCoreMetal);
        return loot;
    }

    /** A placed block that drops itself is not a new copy: operators and "don't wipe" items get it back. */
    private static boolean isPlacedCopy(ItemStack stack, LootContext context) {
        BlockState state = context.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (state == null || !stack.is(state.getBlock().asItem()))
            return false;
        return !DisabledItems.isWiped(stack)
                || context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer p && ItemControl.isExempt(p);
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
