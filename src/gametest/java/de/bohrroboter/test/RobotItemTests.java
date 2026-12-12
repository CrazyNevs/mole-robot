package de.bohrroboter.test;

import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.item.DrillRobotItem;
import de.bohrroboter.item.RobotContents;
import de.bohrroboter.registry.ModComponents;
import de.bohrroboter.registry.ModEntities;
import de.bohrroboter.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;

/** Tests fuer Phase 2: Setzen, Einsammeln, Speichern/Laden, keine Duplikation. */
public class RobotItemTests {

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	private static DrillRobotEntity placeOrFail(GameTestHelper helper, BlockPos relBase, Direction facing, ItemStack stack) {
		ServerLevel level = helper.getLevel();
		DrillRobotEntity robot = DrillRobotItem.place(level, helper.absolutePos(relBase), facing, stack);
		check(helper, robot != null, "Roboter konnte nicht gesetzt werden");
		return robot;
	}

	private static void fillSample(DrillRobotEntity robot) {
		robot.getInventories().yield().setItem(0, new ItemStack(Items.COBBLESTONE, 64));
		robot.getInventories().yield().setItem(13, new ItemStack(Items.DIAMOND, 3));
		robot.getInventories().supply().setItem(5, new ItemStack(Items.COAL, 32));
		robot.getInventories().supply().setItem(26, new ItemStack(Items.RAIL, 10));
		robot.getInventories().fuel().setItem(3, new ItemStack(Items.CHARCOAL, 7));
	}

	/** Setzen: Richtung stimmt, beide Bloecke sind belegt (Hitbox deckt 2x1x1 ab). */
	@GameTest
	public void placeSetsFacingAndOccupiesTwoBlocks(GameTestHelper helper) {
		BlockPos base = new BlockPos(3, 1, 3);
		DrillRobotEntity robot = placeOrFail(helper, base, Direction.EAST, new ItemStack(ModItems.DRILL_ROBOT));
		check(helper, robot.getFacing() == Direction.EAST, "Richtung nicht EAST");
		AABB box = robot.getBoundingBox();
		BlockPos abs = helper.absolutePos(base);
		check(helper, box.contains(abs.getX() + 0.5, abs.getY() + 0.5, abs.getZ() + 0.5), "hinterer Block nicht belegt");
		check(helper, box.contains(abs.getX() + 1.5, abs.getY() + 0.5, abs.getZ() + 0.5), "vorderer Block nicht belegt");
		check(helper, !box.contains(abs.getX() + 2.5, abs.getY() + 0.5, abs.getZ() + 0.5), "Hitbox zu lang");
		helper.succeed();
	}

	/** Ohne eigenen Namen bekommt jeder neue Roboter die naechste Nummer, sie bleibt beim Einsammeln erhalten; ein eigener Name hat Vorrang. */
	@GameTest
	public void robotsGetNumbersAndNames(GameTestHelper helper) {
		DrillRobotEntity first = placeOrFail(helper, new BlockPos(1, 1, 1), Direction.NORTH, new ItemStack(ModItems.DRILL_ROBOT));
		DrillRobotEntity second = placeOrFail(helper, new BlockPos(5, 1, 1), Direction.NORTH, new ItemStack(ModItems.DRILL_ROBOT));
		check(helper, first.getNumber() > 0 && second.getNumber() > first.getNumber(), "Nummern " + first.getNumber() + "/" + second.getNumber());
		int n = second.getNumber();
		ItemStack item = second.removeAsItem();
		DrillRobotEntity again = placeOrFail(helper, new BlockPos(5, 1, 1), Direction.NORTH, item);
		check(helper, again.getNumber() == n, "Nummer nicht erhalten: " + again.getNumber());
		ItemStack named = new ItemStack(ModItems.DRILL_ROBOT);
		named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Grubenhund"));
		DrillRobotEntity own = placeOrFail(helper, new BlockPos(9, 1, 1), Direction.NORTH, named);
		check(helper, own.getNumber() == 0 && own.getLabel().getString().equals("Grubenhund"), "Name " + own.getLabel().getString());
		ItemStack back = own.removeAsItem();
		check(helper, back.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME) != null, "Name nicht im Item");
		helper.succeed();
	}

	/** Ein Trichter unter dem Roboter zieht Items aus der Ertragskiste, Versorgung und Brennkammer bleiben unberuehrt, nichts wird eingelegt. */
	@GameTest(maxTicks = 160)
	public void hopperDrainsOnlyYieldChest(GameTestHelper helper) {
		BlockPos base = new BlockPos(3, 1, 3);
		DrillRobotEntity robot = placeOrFail(helper, base, Direction.NORTH, new ItemStack(ModItems.DRILL_ROBOT));
		robot.getInventories().yield().setItem(0, new ItemStack(Items.COBBLESTONE, 8));
		robot.getInventories().supply().setItem(0, new ItemStack(Items.COAL, 5));
		robot.getInventories().fuel().setItem(0, new ItemStack(Items.CHARCOAL, 3));
		helper.setBlock(new BlockPos(3, 0, 3), net.minecraft.world.level.block.Blocks.HOPPER.defaultBlockState()
				.setValue(net.minecraft.world.level.block.HopperBlock.FACING, Direction.EAST));
		helper.setBlock(new BlockPos(4, 0, 3), net.minecraft.world.level.block.Blocks.CHEST);
		helper.succeedWhen(() -> {
			var chest = (net.minecraft.world.Container) helper.getBlockEntity(new BlockPos(4, 0, 3), net.minecraft.world.level.block.entity.ChestBlockEntity.class);
			int moved = 0;
			for (int i = 0; i < chest.getContainerSize(); i++) {
				if (chest.getItem(i).is(Items.COBBLESTONE)) {
					moved += chest.getItem(i).getCount();
				}
				check(helper, !chest.getItem(i).is(Items.COAL) && !chest.getItem(i).is(Items.CHARCOAL), "Fremdes Item aus Vorrat/Brennkammer im Trichter");
			}
			check(helper, moved == 8, "Nur " + moved + " Bruchstein im Trichterziel");
			check(helper, robot.getInventories().yield().isEmpty(), "Ertragskiste nicht leer");
			check(helper, robot.getInventories().supply().getItem(0).getCount() == 5 && robot.getInventories().fuel().getItem(0).getCount() == 3, "Versorgung/Brennkammer angetastet");
		});
	}

	/** Trichter fuellen den Roboter nicht (nichts wird eingelegt). */
	@GameTest(maxTicks = 100)
	public void hopperDoesNotFillRobot(GameTestHelper helper) {
		BlockPos base = new BlockPos(3, 1, 3);
		DrillRobotEntity robot = placeOrFail(helper, base, Direction.NORTH, new ItemStack(ModItems.DRILL_ROBOT));
		check(helper, !robot.canPlaceItemThroughFace(0, new ItemStack(Items.COBBLESTONE), Direction.UP), "Roboter nimmt Items an");
		helper.succeed();
	}

	/** Filterplaetze sind Geisterplaetze: Klick mit Item am Cursor setzt ein Muster (nichts verbraucht), leerer Cursor loescht; sie bleiben im Item erhalten. */
	@GameTest
	public void filterSlotsAreGhostSlotsAndSurvivePickup(GameTestHelper helper) {
		DrillRobotEntity robot = placeOrFail(helper, new BlockPos(3, 1, 3), Direction.NORTH, new ItemStack(ModItems.DRILL_ROBOT));
		net.minecraft.world.entity.player.Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
		de.bohrroboter.menu.DrillRobotMenu menu = new de.bohrroboter.menu.DrillRobotMenu(1, player.getInventory(), robot);
		menu.setTab(de.bohrroboter.menu.DrillRobotMenu.TAB_OPTIONS);
		menu.setCarried(new ItemStack(Items.STONE, 5));
		menu.clicked(de.bohrroboter.menu.DrillRobotMenu.FILTER_START + 2, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
		check(helper, robot.getInventories().filter().getItem(2).is(Items.STONE) && robot.getInventories().filter().getItem(2).getCount() == 1, "Muster fehlt");
		check(helper, menu.getCarried().getCount() == 5, "Cursor wurde veraendert");
		robot.getController().toggleFilter();
		ItemStack item = robot.removeAsItem();
		DrillRobotEntity again = placeOrFail(helper, new BlockPos(3, 1, 3), Direction.NORTH, item);
		check(helper, again.getInventories().filter().getItem(2).is(Items.STONE) && again.getSettings().filter, "Filter ging beim Einsammeln verloren");
		de.bohrroboter.menu.DrillRobotMenu menu2 = new de.bohrroboter.menu.DrillRobotMenu(2, player.getInventory(), again);
		menu2.setTab(de.bohrroboter.menu.DrillRobotMenu.TAB_OPTIONS);
		menu2.setCarried(ItemStack.EMPTY);
		menu2.clicked(de.bohrroboter.menu.DrillRobotMenu.FILTER_START + 2, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
		check(helper, again.getInventories().filter().getItem(2).isEmpty(), "Muster nicht geloescht");
		helper.succeed();
	}

	/** Setzen ist nur moeglich, wenn beide Bloecke frei sind. */
	@GameTest
	public void placeFailsWhenBlocked(GameTestHelper helper) {
		BlockPos base = new BlockPos(3, 1, 3);
		helper.setBlock(base.east(), Blocks.STONE);
		DrillRobotEntity robot = DrillRobotItem.place(helper.getLevel(), helper.absolutePos(base), Direction.EAST,
				new ItemStack(ModItems.DRILL_ROBOT));
		check(helper, robot == null, "Roboter wurde trotz Block im Weg gesetzt");
		helper.succeed();
	}

	/** Einsammeln und erneutes Setzen erhalten auch alle Einstellungen (Querschnitt, Schalter), aber keine Richtung. */
	@GameTest
	public void pickUpAndPlaceKeepsSettings(GameTestHelper helper) {
		BlockPos base = new BlockPos(3, 1, 3);
		DrillRobotEntity robot = placeOrFail(helper, base, Direction.NORTH, new ItemStack(ModItems.DRILL_ROBOT));
		var c = robot.getController();
		c.setSize(5, 4);
		c.toggleGlass();
		c.toggleTorches(); // rechts -> links
		c.toggleTracks();
		c.getSettings().backward = true;
		ItemStack item = robot.removeAsItem();
		check(helper, item.get(de.bohrroboter.registry.ModComponents.ROBOT_SETTINGS) != null, "Einstellungen nicht im Item");
		DrillRobotEntity again = placeOrFail(helper, new BlockPos(3, 1, 5), Direction.NORTH, item);
		var s = again.getController().getSettings();
		check(helper, s.width() == 5 && s.height() == 4, "Querschnitt " + s.width() + "x" + s.height());
		check(helper, s.glass && s.torchSide == de.bohrroboter.logic.RobotSettings.TorchSide.LEFT && s.twoTracks, "Schalter verloren");
		check(helper, !s.backward, "Richtung darf nicht gespeichert werden");
		check(helper, again.getSettings().pack() == s.pack(), "Anzeige nicht synchronisiert");
		helper.succeed();
	}

	/** Einsammeln und erneutes Setzen erhalten Inhalt und Plaetze. Der Roboter verschwindet, nichts wird doppelt. */
	@GameTest
	public void pickUpAndPlaceKeepsContents(GameTestHelper helper) {
		BlockPos base = new BlockPos(3, 1, 3);
		DrillRobotEntity robot = placeOrFail(helper, base, Direction.NORTH, new ItemStack(ModItems.DRILL_ROBOT));
		fillSample(robot);
		RobotContents before = robot.getInventories().toContents();

		ItemStack item = robot.removeAsItem();
		check(helper, robot.isRemoved(), "Roboter wurde nicht entfernt");
		check(helper, robot.getInventories().isEmpty(), "Kisten des alten Roboters nicht geleert (Duplikationsgefahr)");
		check(helper, item.is(ModItems.DRILL_ROBOT), "falsches Item");
		RobotContents stored = item.get(ModComponents.ROBOT_CONTENTS);
		check(helper, stored != null && stored.equals(before), "Inhalt nicht im Item gespeichert");

		DrillRobotEntity again = placeOrFail(helper, new BlockPos(6, 1, 6), Direction.WEST, item);
		check(helper, again.getInventories().toContents().equals(before), "Inhalt nach erneutem Setzen anders");
		check(helper, again.getInventories().yield().getItem(13).is(Items.DIAMOND), "Platz 13 der Ertragskiste verschoben");
		check(helper, again.getInventories().supply().getItem(26).is(Items.RAIL), "Platz 26 der Versorgungskiste verschoben");
		helper.succeed();
	}

	/** Leerer Roboter erzeugt ein Item ohne Component (stapelt sauber, kein Tooltip). */
	@GameTest
	public void emptyRobotHasNoComponent(GameTestHelper helper) {
		DrillRobotEntity robot = placeOrFail(helper, new BlockPos(3, 1, 3), Direction.SOUTH, new ItemStack(ModItems.DRILL_ROBOT));
		ItemStack item = robot.removeAsItem();
		check(helper, !item.has(ModComponents.ROBOT_CONTENTS), "leeres Item traegt eine Component");
		helper.succeed();
	}

	/** Speichern und Laden (NBT) erhaelt Richtung und beide Kisten. */
	@GameTest
	public void saveAndLoadKeepsFacingAndContents(GameTestHelper helper) {
		DrillRobotEntity robot = placeOrFail(helper, new BlockPos(3, 1, 3), Direction.WEST, new ItemStack(ModItems.DRILL_ROBOT));
		fillSample(robot);
		RobotContents before = robot.getInventories().toContents();

		ServerLevel level = helper.getLevel();
		TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
		robot.saveWithoutId(out);

		DrillRobotEntity loaded = ModEntities.DRILL_ROBOT.create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
		check(helper, loaded != null, "Entity konnte nicht erzeugt werden");
		loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
		check(helper, loaded.getFacing() == Direction.WEST, "Richtung nach Laden anders");
		check(helper, loaded.getInventories().toContents().equals(before), "Inhalt nach Laden anders");
		helper.succeed();
	}
}
