package io.github.prioritize.oredeposits.gametest;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import com.mojang.authlib.GameProfile;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;

import io.github.prioritize.oredeposits.OreDepositsMod;
import io.github.prioritize.oredeposits.control.DisabledItems;
import io.github.prioritize.oredeposits.control.ItemControl;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Checks for the farming limits and {@code /disable}. Each test that disables an item uses its own, as tests overlap. */
@GameTestHolder(OreDepositsMod.MOD_ID)
@PrefixGameTestTemplate(false)
public class ControlGameTests {
    private static final BlockPos MIDDLE = new BlockPos(2, 2, 2);

    private static boolean hasRecipe(GameTestHelper h, String id) {
        return h.getLevel().getRecipeManager().byKey(ResourceLocation.parse(id)).isPresent();
    }

    private static List<Item> outputs(GameTestHelper h, String id) {
        RecipeHolder<?> r = h.getLevel().getRecipeManager().byKey(ResourceLocation.parse(id)).orElseThrow();
        return ((ProcessingRecipe<?, ?>) r.value()).getRollableResults().stream().map(o -> o.getStack().getItem()).toList();
    }

    private static Item create(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create", path));
    }

    private static void disable(GameTestHelper h, Item item, boolean wipe) {
        DisabledItems.disable(item, wipe);
        ItemControl.onListChanged(h.getLevel().getServer());
    }

    private static void enable(GameTestHelper h, Item item) {
        DisabledItems.enable(BuiltInRegistries.ITEM.getKey(item));
        ItemControl.onListChanged(h.getLevel().getServer());
    }

    /** Runs a check with a stand-in player. (A mock player that joins is refused by Create's login packets.) */
    private static void withPlayer(GameTestHelper h, Consumer<ServerPlayer> check) {
        ServerPlayer player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "control-test"));
        try {
            check.accept(player);
        } finally {
            h.getLevel().getServer().getPlayerList().deop(player.getGameProfile());
        }
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    @GameTest(template = "empty")
    public static void washingLosesMetalButKeepsTheRest(GameTestHelper h) {
        h.assertTrue(outputs(h, "create:splashing/gravel").equals(List.of(Items.FLINT)), "gravel should only give flint");
        h.assertTrue(outputs(h, "create:splashing/red_sand").equals(List.of(Items.DEAD_BUSH)), "red sand should only give dead bushes");
        h.assertTrue(outputs(h, "create:splashing/soul_sand").equals(List.of(Items.QUARTZ)), "soul sand should only give quartz");
        h.assertTrue(!hasRecipe(h, "minecraft:iron_nugget_from_smelting"), "iron gear should not melt");
        h.assertTrue(!hasRecipe(h, "minecraft:gold_nugget_from_blasting"), "gold gear should not melt");
        // Real ore processing and this mod's own recipes are untouched.
        h.assertTrue(outputs(h, "create:splashing/crushed_raw_iron").contains(Items.IRON_NUGGET), "ore washing should still work");
        h.assertTrue(outputs(h, "oredeposits:crushing/iron_rich_cobblestone").contains(Items.RAW_IRON), "deposit crushing should still work");
        h.assertTrue(hasRecipe(h, "minecraft:iron_ingot_from_smelting_raw_iron"), "smelting should still work");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void mobsAndPiglinsGiveNoMetal(GameTestHelper h) {
        for (EntityType<? extends LivingEntity> type : List.of(EntityType.IRON_GOLEM, EntityType.DROWNED, EntityType.ZOMBIFIED_PIGLIN)) {
            LivingEntity mob = (LivingEntity) h.spawn(type, MIDDLE);
            var source = h.getLevel().damageSources().playerAttack(h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL));
            LootParams params = new LootParams.Builder(h.getLevel()).withParameter(LootContextParams.THIS_ENTITY, mob)
                    .withParameter(LootContextParams.ORIGIN, mob.position()).withParameter(LootContextParams.DAMAGE_SOURCE, source)
                    .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, (net.minecraft.world.entity.player.Player) source.getEntity())
                    .create(LootContextParamSets.ENTITY);
            assertNoMetal(h, mob.getLootTable(), params, 200);
            mob.discard();
        }
        Entity piglin = h.spawn(EntityType.PIGLIN, MIDDLE);
        assertNoMetal(h, BuiltInLootTables.PIGLIN_BARTERING, new LootParams.Builder(h.getLevel())
                .withParameter(LootContextParams.THIS_ENTITY, piglin).create(LootContextParamSets.PIGLIN_BARTER), 1000);
        piglin.discard();
        // Chests are finite, so they keep their metal.
        LootParams chest = new LootParams.Builder(h.getLevel()).withParameter(LootContextParams.ORIGIN, Vec3.ZERO).create(LootContextParamSets.CHEST);
        boolean metal = false;
        for (int i = 0; i < 200; i++)
            metal |= loot(h, BuiltInLootTables.SIMPLE_DUNGEON, chest).stream().anyMatch(s -> s.is(Items.IRON_INGOT));
        h.assertTrue(metal, "dungeon chests should still have iron");
        h.succeed();
    }

    private static List<ItemStack> loot(GameTestHelper h, ResourceKey<net.minecraft.world.level.storage.loot.LootTable> table, LootParams params) {
        return h.getLevel().getServer().reloadableRegistries().getLootTable(table).getRandomItems(params);
    }

    private static void assertNoMetal(GameTestHelper h, ResourceKey<net.minecraft.world.level.storage.loot.LootTable> table, LootParams params, int rolls) {
        int other = 0;
        for (int i = 0; i < rolls; i++)
            for (ItemStack s : loot(h, table, params)) {
                h.assertTrue(!s.is(Items.IRON_INGOT) && !s.is(Items.IRON_NUGGET) && !s.is(Items.GOLD_NUGGET)
                        && !s.is(Items.GOLD_INGOT) && !s.is(Items.COPPER_INGOT), table.location() + " dropped " + s);
                other++;
            }
        h.assertTrue(other > 0, table.location() + " should still drop its other items");
    }

    @GameTest(template = "empty")
    public static void riptideDoesNothingAndCantBeRolled(GameTestHelper h) {
        var registry = h.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> riptide = registry.getHolderOrThrow(Enchantments.RIPTIDE), loyalty = registry.getHolderOrThrow(Enchantments.LOYALTY);
        ItemStack trident = new ItemStack(Items.TRIDENT);
        trident.enchant(riptide, 3);
        LivingEntity cow = h.spawn(EntityType.COW, MIDDLE);
        h.assertTrue(EnchantmentHelper.getTridentSpinAttackStrength(trident, cow) == 0, "Riptide should not launch");
        h.assertTrue(!riptide.is(EnchantmentTags.IN_ENCHANTING_TABLE) && !riptide.is(EnchantmentTags.TRADEABLE)
                && !riptide.is(EnchantmentTags.ON_RANDOM_LOOT), "Riptide should not be obtainable");
        h.assertTrue(loyalty.is(EnchantmentTags.IN_ENCHANTING_TABLE), "Loyalty should still be obtainable");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void disableRemovesRecipesAndEnableRestoresThem(GameTestHelper h) {
        int before = h.getLevel().getRecipeManager().getRecipes().size();
        Item cogwheel = create("cogwheel");
        disable(h, cogwheel, true);
        try {
            h.assertTrue(!hasRecipe(h, "create:crafting/kinetics/cogwheel"), "cogwheel recipe should be gone");
            SequencedAssemblyRecipe precision = (SequencedAssemblyRecipe) h.getLevel().getRecipeManager()
                    .byKey(ResourceLocation.parse("create:sequenced_assembly/precision_mechanism")).orElseThrow().value();
            h.assertTrue(precision.resultPool.stream().noneMatch(o -> o.getStack().is(cogwheel)) && precision.resultPool.size() > 1,
                    "precision mechanism should only lose its cogwheel salvage");
        } finally {
            enable(h, cogwheel);
        }
        h.assertTrue(hasRecipe(h, "create:crafting/kinetics/cogwheel"), "cogwheel recipe should be back");
        h.assertTrue(h.getLevel().getRecipeManager().getRecipes().size() == before, "recipe count should be back to normal");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void wipeOnlyHitsPlayersWhoAreNotOps(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        disable(h, Items.ELYTRA, true);
        try {
            withPlayer(h, player -> {
                player.getInventory().add(new ItemStack(Items.ELYTRA));
                player.getInventory().armor.set(2, new ItemStack(Items.ELYTRA));
                player.containerMenu.setCarried(new ItemStack(Items.ELYTRA));
                player.getInventory().add(new ItemStack(Items.DIRT, 5));
                ItemControl.sweep(player);
                h.assertTrue(count(player, Items.ELYTRA) == 0 && player.containerMenu.getCarried().isEmpty(), "elytra should be wiped");
                h.assertTrue(count(player, Items.DIRT) == 5, "other items should stay");

                ItemEntity ground = new ItemEntity(h.getLevel(), player.getX(), player.getY(), player.getZ(), new ItemStack(Items.ELYTRA));
                ground.setNoPickUpDelay();
                ground.playerTouch(player);
                h.assertTrue(count(player, Items.ELYTRA) == 0, "a player should not pick it up");

                server.getPlayerList().op(player.getGameProfile());
                ground.playerTouch(player);
                ItemControl.sweep(player);
                h.assertTrue(count(player, Items.ELYTRA) == 1, "an operator should pick it up and keep it");
            });
        } finally {
            enable(h, Items.ELYTRA);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void wipeCanBeTurnedOff(GameTestHelper h) {
        disable(h, Items.CLOCK, false);
        try {
            withPlayer(h, player -> {
                player.getInventory().add(new ItemStack(Items.CLOCK));
                ItemControl.sweep(player);
                h.assertTrue(count(player, Items.CLOCK) == 1, "the clock should stay");
                h.assertTrue(!hasRecipe(h, "minecraft:clock"), "the clock recipe should still be gone");
            });
        } finally {
            enable(h, Items.CLOCK);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void tradesFramesAndMobGearAreClosed(GameTestHelper h) {
        disable(h, Items.TRIDENT, false);
        try {
            withPlayer(h, player -> {
                Villager villager = h.spawn(EntityType.VILLAGER, MIDDLE);
                MerchantOffers offers = new MerchantOffers();
                for (Item item : List.of(Items.TRIDENT, Items.IRON_INGOT, Items.BREAD))
                    offers.add(new MerchantOffer(new ItemCost(Items.EMERALD), new ItemStack(item), 5, 1, 1));
                villager.setOffers(offers);
                NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, villager));
                h.assertTrue(offers.get(0).isOutOfStock(), "the disabled item should be sold out");
                h.assertTrue(offers.get(1).isOutOfStock(), "iron should be sold out");
                h.assertTrue(!offers.get(2).isOutOfStock(), "bread should still be for sale");

                h.setBlock(MIDDLE.north(), Blocks.STONE);
                ItemFrame frame = new ItemFrame(h.getLevel(), h.absolutePos(MIDDLE), Direction.SOUTH);
                frame.setItem(new ItemStack(Items.TRIDENT));
                h.getLevel().addFreshEntity(frame);
                player.attack(frame);
                h.assertTrue(frame.getItem().is(Items.TRIDENT), "the framed trident should stay in its frame");
                frame.discard();
            });
            Drowned drowned = h.spawn(EntityType.DROWNED, MIDDLE);
            drowned.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TRIDENT));
            drowned.setGuaranteedDrop(EquipmentSlot.MAINHAND);
            drowned.hurt(h.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
            h.assertTrue(drowned.isDeadOrDying(), "the drowned should be dead");
            h.assertItemEntityNotPresent(Items.TRIDENT, MIDDLE, 3);
        } finally {
            enable(h, Items.TRIDENT);
        }
        h.succeed();
    }

    /** The real commands, as an operator and as a player. */
    @GameTest(template = "empty")
    public static void commandsUseTheHeldItem(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ItemStack spyglass = new ItemStack(Items.SPYGLASS);
        try {
            withPlayer(h, player -> {
                player.getInventory().setItem(player.getInventory().selected, spyglass.copy());
                server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "disable");
                h.assertTrue(!DisabledItems.isDisabled(spyglass), "a player should not be able to run /disable");
                // The test server gives its operators level 0, so set the normal level by hand.
                CommandSourceStack op = player.createCommandSourceStack().withPermission(2);
                server.getCommands().performPrefixedCommand(op, "disable");
                h.assertTrue(DisabledItems.isWiped(spyglass), "/disable should wipe by default");
                server.getCommands().performPrefixedCommand(op, "disable false");
                h.assertTrue(DisabledItems.isDisabled(spyglass) && !DisabledItems.isWiped(spyglass), "/disable false should not wipe");
                server.getCommands().performPrefixedCommand(op, "enable minecraft:spyglass");
                h.assertTrue(!DisabledItems.isDisabled(spyglass), "/enable should undo it");
            });
        } finally {
            enable(h, Items.SPYGLASS);
        }
        h.succeed();
    }
}
