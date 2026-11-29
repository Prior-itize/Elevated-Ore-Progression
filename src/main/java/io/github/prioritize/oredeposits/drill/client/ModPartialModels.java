package io.github.prioritize.oredeposits.drill.client;

import io.github.prioritize.oredeposits.OreDepositsMod;

import dev.engine_room.flywheel.lib.model.baked.PartialModel;

/** Client-only partial models. Loaded from the mod constructor on the client, before models bake. */
public final class ModPartialModels {
    public static final PartialModel DRILL_HEAD = PartialModel.of(OreDepositsMod.id("block/deposit_drill/head"));

    private ModPartialModels() {}

    public static void init() {}
}
