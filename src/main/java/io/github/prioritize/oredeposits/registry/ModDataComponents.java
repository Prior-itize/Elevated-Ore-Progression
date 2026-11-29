package io.github.prioritize.oredeposits.registry;

import io.github.prioritize.oredeposits.OreDepositsMod;
import com.mojang.serialization.Codec;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(OreDepositsMod.MOD_ID);

    /** Uses left on the drill's Diamond Drill Bit, out of {@link #MAX_BIT_USES}. One is lost each time the drill is mined. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> BIT_USES =
            COMPONENTS.registerComponentType("drill_bit_uses", b -> b
                    .persistent(Codec.intRange(0, 64))
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final int MAX_BIT_USES = 8;

    private ModDataComponents() {}
}
