package io.github.prioritize.oredeposits.ponder;

import io.github.prioritize.oredeposits.deposit.BottomlessDepositBlock;
import io.github.prioritize.oredeposits.drill.DepositDrillBlockEntity;
import io.github.prioritize.oredeposits.registry.ModBlocks;
import io.github.prioritize.oredeposits.registry.ModDataComponents;
import io.github.prioritize.oredeposits.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;

import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.Vec3;

/**
 * The scenes. Text here is the English source; tools/gen_ponder_lang.py copies it into the lang file
 * (oredeposits.ponder.&lt;scene&gt;.header / text_N), which is what Ponder actually shows.
 */
public final class DrillScenes {
    private DrillScenes() {}

    private static ItemStack stack(net.minecraft.world.level.ItemLike item) {
        return new ItemStack(item);
    }

    private static void step(CreateSceneBuilder scene, SceneBuildingUtil util, Vec3 at, ItemStack tool, String text) {
        scene.overlay().showControls(at, Pointing.DOWN, 50).withItem(tool);
        scene.overlay().showText(60).text(text).pointAt(at).placeNearTarget().attachKeyFrame();
        scene.idle(70);
    }

    // Layout of drill_core.nbt (5x5): saw facing up at x0; depots at x1, x3, x4 with spout, spout, press above.
    public static void drillCore(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("drill_core", "Making the Drill Core");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        scene.overlay().showText(70)
                .text("The Drill Core is made by sequenced assembly, starting from a Copper Sheet")
                .independent(20).attachKeyFrame();
        scene.idle(80);
        scene.world().showSection(util.select().fromTo(0, 1, 0, 4, 4, 4), Direction.DOWN);
        scene.idle(15);
        BlockPos saw = util.grid().at(0, 1, 2), lava = util.grid().at(1, 1, 2), water = util.grid().at(3, 1, 2),
                press = util.grid().at(4, 1, 2);
        scene.world().setKineticSpeed(util.select().everywhere(), 32);
        step(scene, util, util.vector().topOf(saw), new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create", "copper_sheet"))),
                "1. Cut it with a Mechanical Saw");
        step(scene, util, util.vector().topOf(lava), stack(Items.LAVA_BUCKET),
                "2. Fill it with 250 mB of Lava from a Spout");
        step(scene, util, util.vector().topOf(water), stack(Items.WATER_BUCKET),
                "3. Fill it with 250 mB of Water from a Spout");
        step(scene, util, util.vector().topOf(press), stack(ModItems.INCOMPLETE_DRILL_CORE.get()),
                "4. Press it with a Mechanical Press");
        scene.world().createItemOnBeltLike(press, Direction.UP, stack(ModItems.DRILL_CORE.get()));
        scene.overlay().showText(80)
                .text("Repeat all four steps 3 times. Most of the time you get a Drill Core; sometimes the copper is lost as scrap")
                .pointAt(util.vector().topOf(press)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.markAsFinished();
    }

    // Layout of drill_bit.nbt (5x5): depot at (1,1,2) with a press above it; saw facing up at (3,1,2).
    public static void drillBit(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("drill_bit", "Making the Diamond Drill Bit");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(0, 1, 0, 4, 4, 4), Direction.DOWN);
        scene.idle(15);
        scene.world().setKineticSpeed(util.select().everywhere(), 32);
        BlockPos depot = util.grid().at(1, 1, 2), saw = util.grid().at(3, 1, 2);
        scene.overlay().showText(70)
                .text("The Diamond Drill Bit is made by sequenced assembly on a Diamond, and always succeeds")
                .independent(20).attachKeyFrame();
        scene.idle(80);
        scene.world().createItemOnBeltLike(depot, Direction.UP, stack(Items.DIAMOND));
        step(scene, util, util.vector().topOf(depot), stack(Items.DIAMOND), "1. Press it");
        scene.world().removeItemsFromBelt(depot);
        scene.world().createItemEntity(util.vector().topOf(saw).add(0, 0.2, 0), Vec3.ZERO,
                stack(ModItems.INCOMPLETE_DIAMOND_DRILL_BIT.get()));
        step(scene, util, util.vector().topOf(saw), stack(ModItems.INCOMPLETE_DIAMOND_DRILL_BIT.get()), "2. Cut it");
        step(scene, util, util.vector().topOf(saw), stack(ModItems.INCOMPLETE_DIAMOND_DRILL_BIT.get()),
                "3. Cut it again, and the bit is done");
        scene.world().createItemEntity(util.vector().topOf(saw).add(0, 0.5, 0), Vec3.ZERO,
                stack(ModItems.DIAMOND_DRILL_BIT.get()));
        scene.idle(30);
        scene.markAsFinished();
    }

    // Layout of drill_assembly.nbt (5x5): an incomplete drill facing up at (2,1,2).
    public static void assembly(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("drill_assembly", "Assembling the Drill and Bit Durability");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos drill = util.grid().at(2, 1, 2);
        scene.world().showSection(util.select().position(drill), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(70)
                .text("The drill recipe makes an Incomplete Drill. It has no bit, so it can't dig yet")
                .pointAt(util.vector().centerOf(drill)).placeNearTarget().attachKeyFrame();
        scene.idle(80);
        scene.overlay().showControls(util.vector().topOf(drill), Pointing.DOWN, 40).rightClick()
                .withItem(stack(ModItems.DIAMOND_DRILL_BIT.get()));
        scene.idle(10);
        scene.world().setBlock(drill, ModBlocks.DEPOSIT_DRILL.get().defaultBlockState()
                .setValue(com.simibubi.create.content.kinetics.base.DirectionalKineticBlock.FACING, Direction.UP), true);
        scene.overlay().showText(70)
                .text("Right-click it with a Diamond Drill Bit to fit the bit, like Andesite Alloy on a casing")
                .pointAt(util.vector().topOf(drill)).placeNearTarget().attachKeyFrame();
        scene.idle(80);
        scene.overlay().showText(60)
                .text("You can also craft an Incomplete Drill with a Diamond Drill Bit to get a finished drill")
                .independent(20);
        scene.idle(70);

        scene.overlay().showText(80)
                .text("A new drill's bit is at 8/8, shown on the item's tooltip. Each time you mine the whole drill, the bit loses 1")
                .pointAt(util.vector().centerOf(drill)).placeNearTarget().attachKeyFrame();
        scene.idle(60);
        scene.world().destroyBlock(drill);
        ItemStack worn = stack(ModItems.DEPOSIT_DRILL.get());
        worn.set(ModDataComponents.BIT_USES.get(), 7);
        scene.world().createItemEntity(util.vector().centerOf(drill), util.vector().of(0, 0.2, 0), worn);
        scene.idle(40);
        scene.overlay().showText(80)
                .text("8/8, then 7/8, then 6/8... Mining a drill at 1/8 breaks the bit and gives back the Incomplete Drill")
                .independent(20).attachKeyFrame();
        scene.idle(90);
        scene.markAsFinished();
    }

    // Layout of drill_usage.nbt (5x5): iron deposit (2,1,2), drill facing down (2,2,2), shaft (2,3,2),
    // creative motor facing down (2,4,2), chest (3,2,2).
    public static void usage(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("drill_usage", "Mining Deposits with the Drill");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos deposit = util.grid().at(2, 1, 2), drill = util.grid().at(2, 2, 2), chest = util.grid().at(3, 2, 2);
        scene.world().showSection(util.select().position(deposit), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(70)
                .text("Ore deposits can only be mined with the Deposit Drill. Breaking one by hand drops nothing")
                .pointAt(util.vector().centerOf(deposit)).placeNearTarget().attachKeyFrame();
        scene.idle(80);
        scene.world().showSection(util.select().position(drill), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(60)
                .text("Place the drill so its head touches the deposit")
                .pointAt(util.vector().blockSurface(drill, Direction.DOWN)).placeNearTarget().attachKeyFrame();
        scene.idle(70);
        scene.world().showSection(util.select().fromTo(2, 3, 2, 2, 4, 2), Direction.DOWN);
        scene.idle(10);
        Selection kinetic = util.select().fromTo(2, 2, 2, 2, 4, 2);
        scene.world().setKineticSpeed(kinetic, 64);
        scene.world().modifyBlockEntityNBT(util.select().position(drill), DepositDrillBlockEntity.class,
                tag -> tag.putBoolean("Running", true));
        scene.overlay().showText(80)
                .text("Give it rotation. Drilling speed follows the RPM: at 256 RPM it digs 1 block per second, at 64 RPM a quarter of that")
                .pointAt(util.vector().centerOf(drill)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.world().setKineticSpeed(kinetic, 256);
        scene.idle(10);
        scene.world().showSection(util.select().position(chest), Direction.WEST);
        scene.idle(10);
        scene.overlay().showText(70)
                .text("Rich cobblestone goes into the drill's own storage, and from there into containers next to it. An Auger Shaft on top can carry it away too")
                .pointAt(util.vector().centerOf(chest)).placeNearTarget().attachKeyFrame();
        scene.idle(80);
        scene.overlay().showText(80)
                .text("Wear Engineer's or Aviator's Goggles to see its stress, the countdown to the next block and the blocks left")
                .pointAt(util.vector().topOf(drill)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.overlay().showText(70)
                .text("A finite deposit turns to stone when it runs out. Bottomless deposits never run out, but are 3 times slower")
                .pointAt(util.vector().centerOf(deposit)).placeNearTarget().attachKeyFrame();
        scene.idle(60);
        scene.world().setBlock(deposit, Blocks.STONE.defaultBlockState(), true);
        scene.world().setKineticSpeed(kinetic, 0);
        scene.idle(30);
        scene.markAsFinished();
    }

    // Layout of drill_docking.nbt (5x5): bottomless deposit (2,1,2). "Ship" floating at y3-4: oak plank beam (1..3,4,2),
    // drill facing down (2,3,2), lever on the side of the planks at (1,3,2) hanging from the ceiling.
    public static void screenAndDocking(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("drill_docking", "The Drill Screen and Docking Ships");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        BlockPos deposit = util.grid().at(2, 1, 2), drill = util.grid().at(2, 3, 2), lever = util.grid().at(1, 3, 2);
        scene.world().showSection(util.select().position(deposit), Direction.DOWN);
        ElementLink<WorldSectionElement> ship =
                scene.world().showIndependentSection(util.select().fromTo(1, 3, 1, 3, 4, 3), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showControls(util.vector().blockSurface(drill, Direction.WEST), Pointing.LEFT, 50).rightClick();
        scene.overlay().showText(90)
                .text("Right-click the drill to open its screen: status, RPM and drilling speed, stress, seconds per block, progress, the deposit, bit durability, and whether it is on a ship and powered")
                .pointAt(util.vector().centerOf(drill)).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(70)
                .text("A drill on a Sable / Aeronautics ship mines the deposit its head is touching while it turns")
                .independent(20).attachKeyFrame();
        scene.idle(20);
        scene.world().moveSection(ship, util.vector().of(0, -1, 0), 30);
        scene.idle(60);
        scene.overlay().showText(80)
                .text("Turn on Dock with redstone in the screen, then power the drill: the ship locks onto the deposit")
                .pointAt(util.vector().centerOf(lever)).placeNearTarget().attachKeyFrame();
        scene.idle(30);
        scene.world().modifyBlock(lever, s -> s.hasProperty(LeverBlock.POWERED) ? s.setValue(LeverBlock.POWERED, true) : s, false);
        scene.effects().indicateRedstone(lever.below());
        scene.overlay().showOutline(PonderPalette.GREEN, "dock", util.select().position(deposit), 60);
        scene.idle(60);
        scene.overlay().showText(70)
                .text("Turn the signal off to release the ship and fly on")
                .pointAt(util.vector().centerOf(lever)).placeNearTarget().attachKeyFrame();
        scene.idle(30);
        scene.world().modifyBlock(lever, s -> s.hasProperty(LeverBlock.POWERED) ? s.setValue(LeverBlock.POWERED, false) : s, false);
        scene.world().moveSection(ship, util.vector().of(0, 1, 0), 30);
        scene.idle(50);
        scene.markAsFinished();
    }

    // Layout of deposits.nbt (5x5): finite deposits x0..4 at (x,1,1); bottomless deposits x0..4 at (x,1,3).
    public static void deposits(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("deposits", "Ore Deposits");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.8f);
        scene.showBasePlate();
        scene.idle(10);
        Selection finite = util.select().fromTo(0, 1, 2, 6, 1, 2), bottomless = util.select().fromTo(0, 1, 4, 6, 1, 4);
        scene.world().showSection(finite, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80)
                .text("Finite deposits come in clusters, far from spawn. Which mineral you find depends on the biome: look for redstone in cave biomes")
                .pointAt(util.vector().topOf(3, 1, 2)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.overlay().showText(80)
                .text("Each holds a set amount: Small 128, Moderate 256, Large 512 or GIGANTIC 768 blocks of rich cobblestone")
                .pointAt(util.vector().topOf(3, 1, 2)).placeNearTarget();
        scene.idle(90);
        scene.world().showSection(bottomless, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80)
                .text("Bottomless deposits never run out. They are found at the bottom of ocean trenches and under big lava lakes in caves")
                .pointAt(util.vector().topOf(3, 1, 4)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        BottomlessDepositBlock.Palette[] palettes = {BottomlessDepositBlock.Palette.TUFF,
                BottomlessDepositBlock.Palette.BLACKSTONE, BottomlessDepositBlock.Palette.BEDROCK};
        for (int i = 0; i < palettes.length; i++) {
            BottomlessDepositBlock.Palette p = palettes[i];
            scene.world().modifyBlocks(bottomless, s -> s.hasProperty(BottomlessDepositBlock.PALETTE)
                    ? s.setValue(BottomlessDepositBlock.PALETTE, p) : s, false);
            scene.idle(30);
        }
        scene.overlay().showText(80)
                .text("They come in deepslate, tuff (trenches), blackstone (lava lakes) and bedrock, where one has replaced bedrock")
                .pointAt(util.vector().topOf(3, 1, 4)).placeNearTarget();
        scene.idle(90);
        scene.overlay().showText(70)
                .text("Deposits can't be moved by contraptions or ships, and breaking them drops nothing. Use the Deposit Drill")
                .independent(20).attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }

    public static void scanner(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("deposit_scanner", "Finding Deposits with the Prospector's Radar");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);
        Vec3 centre = util.vector().topOf(2, 0, 2);
        scene.overlay().showControls(centre, Pointing.DOWN, 60).rightClick().withItem(stack(ModItems.DEPOSIT_SCANNER.get()));
        scene.overlay().showText(80)
                .text("Right-click with the Prospector's Radar to open its screen. It scans the 16x16 chunks around you")
                .pointAt(centre).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        BlockPos[] spots = {new BlockPos(0, 1, 0), new BlockPos(4, 1, 1), new BlockPos(1, 1, 4), new BlockPos(4, 1, 4)};
        PonderPalette colour = PonderPalette.GREEN;
        for (int i = 0; i < spots.length; i++) {
            scene.world().showSection(util.select().position(spots[i]), Direction.DOWN);
            scene.idle(6);
            scene.overlay().chaseBoundingBoxOutline(colour, spots[i], new net.minecraft.world.phys.AABB(spots[i]), 140);
        }
        scene.idle(10);
        scene.overlay().showText(90)
                .text("Every deposit shows up as a dot. Its colour tells the size: green Small, yellow Moderate, orange Large, red GIGANTIC, purple Bottomless")
                .pointAt(util.vector().topOf(spots[1])).placeNearTarget().attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(80)
                .text("Hover a dot to see how far away it is and how far above or below you. The sweep lights dots up as it passes")
                .pointAt(util.vector().topOf(spots[3])).placeNearTarget();
        scene.idle(90);
        scene.overlay().showText(70)
                .text("The radar turns with you, so straight up on the screen is the way you are facing")
                .independent(20).attachKeyFrame();
        scene.idle(80);
        scene.markAsFinished();
    }
}
