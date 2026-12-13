package de.bohrroboter.test;

import de.bohrroboter.config.BohrConfig;
import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.item.DrillRobotItem;
import de.bohrroboter.logic.RobotState;
import de.bohrroboter.logic.StopReason;
import de.bohrroboter.net.RobotCommandPayload;
import de.bohrroboter.registry.ModEntities;
import de.bohrroboter.registry.ModItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;

/**
 * Tests fuer Phase 3: Bohren, Zustandsmaschine, Stoppgruende, Befehle, Speichern.
 *
 * Aufbau: Der Roboter steht bei x=1/2 (y=2, z=4) und schaut nach Osten. Die Tunnellagen liegen bei x=3, 4, 5.
 * Der Querschnitt ist 3x3 (y=2..4, z=3..5), Boden bei y=1.
 */
public class DrillTests {
	private static final BlockPos BASE = new BlockPos(1, 2, 4);

	private static void check(GameTestHelper helper, boolean condition, String message) {
		if (!condition) {
			throw helper.assertionException(Component.literal(message));
		}
	}

	/** Schnelle Config, damit die Tests wenige Ticks brauchen. */
	private static void fastConfig() {
		BohrConfig config = new BohrConfig();
		config.miningSpeedFactor = 100.0;
		config.driveTicksPerBlock = 2;
		config.settleTicks = 3;
		config.retryTicks = 2;
		BohrConfig.set(config);
	}

	private static void fill(GameTestHelper helper, int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
		for (int x = x1; x <= x2; x++) {
			for (int y = y1; y <= y2; y++) {
				for (int z = z1; z <= z2; z++) {
					helper.setBlock(new BlockPos(x, y, z), block);
				}
			}
		}
	}

	/** Massiver Stein um die Strecke, Platz fuer den Roboter frei. */
	private static void solidStone(GameTestHelper helper) {
		fill(helper, 0, 0, 1, 7, 7, 7, Blocks.STONE);
		fill(helper, 1, 2, 4, 2, 2, 4, Blocks.AIR);
	}

	private static DrillRobotEntity robot(GameTestHelper helper, ItemStack... supply) {
		DrillRobotEntity robot = DrillRobotItem.place(helper.getLevel(), helper.absolutePos(BASE), Direction.EAST,
				new ItemStack(ModItems.DRILL_ROBOT));
		check(helper, robot != null, "Roboter konnte nicht gesetzt werden");
		for (int i = 0; i < supply.length; i++) {
			robot.getInventories().supply().setItem(i, supply[i]);
		}
		robot.getController().setFuelTicks(1_000_000, 1_000_000); // Brennstoff ist hier kein Thema (siehe ConsumptionTests)
		return robot;
	}

	private static int count(DrillRobotEntity robot, net.minecraft.world.item.Item item) {
		int total = 0;
		for (ItemStack stack : robot.getInventories().yield().getItems()) {
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static void expectStopped(GameTestHelper helper, DrillRobotEntity robot, StopReason reason) {
		check(helper, robot.getController().getState() == RobotState.STOPPED,
				"Zustand ist " + robot.getController().getState() + ", erwartet STOPPED");
		check(helper, robot.getController().getStopReason() == reason,
				"Stoppgrund ist " + robot.getController().getStopReason() + ", erwartet " + reason);
	}

	/** Kern: zwei Lagen 3x3 werden abgebaut, alles landet in der Ertragskiste, der Roboter faehrt 2 Bloecke vor. */
	@GameTest(maxTicks = 400)
	public void minesTwoLayersAndCollectsEverything(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		helper.setBlock(new BlockPos(5, 4, 3), Blocks.BEDROCK); // Ende der Strecke (erste Zelle der dritten Lage)
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		double startX = robot.getX();
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			for (int x = 3; x <= 4; x++) {
				for (int y = 2; y <= 4; y++) {
					for (int z = 3; z <= 5; z++) {
						TestSupport.assertAirOrLight(helper, new BlockPos(x, y, z));
					}
				}
			}
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 1, 4)); // Boden bleibt
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 5, 4)); // Decke bleibt
			check(helper, count(robot, Items.COBBLESTONE) == 18, "Erwartet 18 Bruchstein, gefunden " + count(robot, Items.COBBLESTONE));
			check(helper, Math.abs(robot.getX() - (startX + 2.0)) < 1e-6, "Roboter steht nicht 2 Bloecke weiter: " + robot.getX());
		});
	}

	/** Ohne Spitzhacke baut er nichts ab und meldet den Grund. */
	@GameTest(maxTicks = 100)
	public void stopsWithoutPickaxe(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper);
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.NO_PICKAXE);
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 3, 4));
		});
	}

	/** Eine Steinspitzhacke an Diamanterz loest den Stopp aus, das Erz bleibt stehen. */
	@GameTest(maxTicks = 100)
	public void stopsWhenPickaxeTooWeak(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		helper.setBlock(new BlockPos(3, 3, 4), Blocks.DIAMOND_ORE);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.STONE_PICKAXE));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.NO_SUITABLE_TOOL);
			helper.assertBlockPresent(Blocks.DIAMOND_ORE, new BlockPos(3, 3, 4));
		});
	}

	/** Volle Ertragskiste: Stopp, bevor ein Block abgebaut wird (nichts geht verloren). */
	@GameTest(maxTicks = 100)
	public void stopsWhenYieldFull(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		for (int i = 0; i < robot.getInventories().yield().getContainerSize(); i++) {
			robot.getInventories().yield().setItem(i, new ItemStack(Items.DIAMOND, 64));
		}
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.YIELD_FULL);
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 3, 4));
			check(helper, count(robot, Items.COBBLESTONE) == 0, "Es wurde trotz voller Kiste etwas eingelagert");
		});
	}

	/** Lava im Ring um die naechste Lage: Er faehrt nicht hinein. */
	@GameTest(maxTicks = 100)
	public void stopsAtLavaInRing(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		helper.setBlock(new BlockPos(3, 5, 4), Blocks.LAVA);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().toggleFluids(); // Abdichten aus (ab Phase 6): im Zweifel anhalten
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.FLUID_AHEAD);
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 3, 4));
		});
	}

	/** Ein Behaelter mit Inhalt wird nie abgebaut, der Roboter meldet ihn. */
	@GameTest(maxTicks = 100)
	public void stopsAtFilledContainer(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		BlockPos chest = new BlockPos(3, 3, 4);
		helper.setBlock(chest, Blocks.CHEST);
		if (helper.getBlockEntity(chest, net.minecraft.world.level.block.entity.ChestBlockEntity.class) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity be) {
			be.setItem(0, new ItemStack(Items.DIAMOND));
		} else {
			throw helper.assertionException(Component.literal("Kiste ohne BlockEntity"));
		}
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.CONTAINER_OBSTACLE);
			helper.assertBlockPresent(Blocks.CHEST, chest);
		});
	}

	/** Nachrutschender Kies wird abgewartet und vollstaendig abgebaut. */
	@GameTest(maxTicks = 400)
	public void clearsFallingGravel(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		fill(helper, 3, 5, 4, 3, 6, 4, Blocks.GRAVEL); // zwei Kies ueber der obersten Reihe
		fill(helper, 3, 7, 4, 3, 7, 4, Blocks.STONE);
		helper.setBlock(new BlockPos(4, 3, 4), Blocks.BEDROCK); // Ende nach der ersten Lage
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COBBLESTONE, 8)); // Baublock fuer das Loch (Phase 6)
		robot.getController().start();
		helper.succeedWhen(() -> {
			expectStopped(helper, robot, StopReason.UNBREAKABLE);
			int gravel = count(robot, Items.GRAVEL) + count(robot, Items.FLINT); // Kies droppt zufaellig auch Feuerstein
			check(helper, gravel == 2, "Kies/Feuerstein: " + gravel + " statt 2, Bruchstein " + count(robot, Items.COBBLESTONE)
					+ ", Block oben " + helper.getBlockState(new BlockPos(3, 5, 4)));
			for (int y = 2; y <= 4; y++) {
				TestSupport.assertAirOrLight(helper, new BlockPos(3, y, 4));
			}
		});
	}

	/** Stopp per Befehl: Es wird danach nichts mehr abgebaut. */
	@GameTest(maxTicks = 60)
	public void stopCommandHaltsRobot(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		robot.getController().start();
		robot.getController().stop();
		helper.runAfterDelay(20, () -> {
			check(helper, robot.getController().getState() == RobotState.OFF, "Zustand nicht OFF");
			helper.assertBlockPresent(Blocks.STONE, new BlockPos(3, 3, 4));
			helper.succeed();
		});
	}

	/** Der Server fuehrt Befehle nur aus, wenn der Spieler das Menue dieses Roboters offen hat. */
	@GameTest(maxTicks = 40)
	public void commandRequiresOpenMenu(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.snapTo(robot.getX(), robot.getY(), robot.getZ() + 1.0);
		RobotCommandPayload start = new RobotCommandPayload(robot.getId(), RobotCommandPayload.Action.START);

		RobotCommandPayload.handle(player, start);
		check(helper, robot.getController().getState() == RobotState.OFF, "Befehl ohne offenes Menue wurde ausgefuehrt");

		player.openMenu(robot);
		RobotCommandPayload.handle(player, start);
		check(helper, robot.getController().getState() == RobotState.PRECHECK, "Befehl mit offenem Menue wurde nicht ausgefuehrt");
		helper.succeed();
	}

	/** Der Zustand (Stopp mit Grund, laufende Fahrt) uebersteht Speichern und Laden. */
	@GameTest(maxTicks = 100)
	public void stateSurvivesSaveAndLoad(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper); // ohne Spitzhacke -> Stopp
		robot.getController().start();
		helper.runAfterDelay(10, () -> {
			expectStopped(helper, robot, StopReason.NO_PICKAXE);
			ServerLevel level = helper.getLevel();
			TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
			robot.saveWithoutId(out);
			DrillRobotEntity loaded = ModEntities.DRILL_ROBOT.create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
			check(helper, loaded != null, "Entity konnte nicht erzeugt werden");
			loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), out.buildResult()));
			expectStopped(helper, loaded, StopReason.NO_PICKAXE);
			check(helper, loaded.getRobotState() == RobotState.STOPPED, "synchronisierter Zustand stimmt nicht");
			check(helper, loaded.isIdle(), "gestoppter Roboter muss einsammelbar sein");
			helper.succeed();
		});
	}

	/** Fester Koerper: kollidierbar, und beim Fahren wartet der Roboter, statt ein Lebewesen einzuklemmen. */
	@GameTest(maxTicks = 120)
	public void collidesAndWaitsForEntitiesAhead(GameTestHelper helper) {
		BohrConfig config = new BohrConfig();
		config.driveTicksPerBlock = 20;
		config.retryTicks = 2;
		BohrConfig.set(config);
		fill(helper, 0, 1, 3, 7, 1, 5, Blocks.STONE); // Boden, damit das Lebewesen nicht faellt
		DrillRobotEntity robot = robot(helper); // freier Tunnel, kein Gestein
		check(helper, robot.canBeCollidedWith(null), "Roboter ist nicht kollidierbar");
		double startX = robot.getX();
		robot.getController().start();
		helper.runAfterDelay(2, () -> {
			net.minecraft.world.entity.animal.pig.Pig pig = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.PIG, new BlockPos(3, 2, 4));
			helper.runAfterDelay(30, () -> {
				check(helper, robot.getX() < startX + 0.3, "Roboter fuhr in das Lebewesen: x=" + (robot.getX() - startX));
				check(helper, !robot.getBoundingBox().intersects(pig.getBoundingBox()), "Roboter ueberlappt das Lebewesen");
				pig.discard();
				helper.runAfterDelay(40, () -> {
					check(helper, robot.getX() >= startX + 1.0 - 1e-6, "Roboter fuhr nach Freigabe nicht weiter");
					helper.succeed();
				});
			});
		});
	}

	/** Der Befehl kommt ueber den echten Paketweg (Fabric-Receiver, Codec) beim Roboter an. */
	@GameTest(maxTicks = 60)
	public void commandArrivesThroughPacketPath(GameTestHelper helper) {
		fastConfig();
		solidStone(helper);
		DrillRobotEntity robot = robot(helper, new ItemStack(Items.IRON_PICKAXE));
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.snapTo(robot.getX(), robot.getY(), robot.getZ() + 1.0);
		player.openMenu(robot);

		// Codec-Rundlauf wie im Netzwerk
		net.minecraft.network.RegistryFriendlyByteBuf buf = new net.minecraft.network.RegistryFriendlyByteBuf(
				io.netty.buffer.Unpooled.buffer(), helper.getLevel().registryAccess());
		RobotCommandPayload.CODEC.encode(buf, new RobotCommandPayload(robot.getId(), RobotCommandPayload.Action.START));
		RobotCommandPayload decoded = RobotCommandPayload.CODEC.decode(buf);
		check(helper, decoded.robotId() == robot.getId() && decoded.action() == RobotCommandPayload.Action.START, "Codec-Rundlauf fehlerhaft");

		check(helper, net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.getGlobalReceivers().contains(RobotCommandPayload.TYPE.id()),
				"kein Receiver fuer " + RobotCommandPayload.TYPE.id() + " registriert");
		// Paket-Rundlauf mit dem echten Spielprotokoll (C2S), so wie es auf der Leitung laeuft
		net.minecraft.network.ProtocolInfo<net.minecraft.network.protocol.game.ServerGamePacketListener> protocol =
				net.minecraft.network.protocol.game.GameProtocols.SERVERBOUND_TEMPLATE.bind(
						net.minecraft.network.RegistryFriendlyByteBuf.decorator(helper.getLevel().getServer().registryAccess()),
						new net.minecraft.network.protocol.game.GameProtocols.Context() {
							public boolean hasInfiniteMaterials() { return false; }
							public boolean canUseCommandBlocks() { return false; }
						});
		io.netty.buffer.ByteBuf wire = io.netty.buffer.Unpooled.buffer();
		protocol.codec().encode(wire, new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(decoded));
		net.minecraft.network.protocol.Packet<? super net.minecraft.network.protocol.game.ServerGamePacketListener> received = protocol.codec().decode(wire);
		check(helper, received instanceof net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket p
				&& p.payload() instanceof RobotCommandPayload, "Paket kommt als " + received + " an");
		player.connection.handleCustomPayload((net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket) received);
		helper.runAfterDelay(5, () -> {
			check(helper, robot.getController().getState() != RobotState.OFF, "Paket wurde nicht verarbeitet, Zustand " + robot.getController().getState());
			helper.succeed();
		});
	}

	/** Ertragskiste hat 54 Plaetze; Inhalt eines aelteren Items mit 27 Eintraegen wird aufgefuellt, nichts geht verloren. */
	@GameTest(maxTicks = 5)
	public void yieldChestHas54SlotsAndOldItemsLoad(GameTestHelper helper) {
		var inventories = new de.bohrroboter.entity.RobotInventories();
		check(helper, inventories.yield().getContainerSize() == 54, "Ertragskiste " + inventories.yield().getContainerSize());
		java.util.List<ItemStack> old = new java.util.ArrayList<>();
		for (int i = 0; i < 27; i++) {
			old.add(i == 26 ? new ItemStack(Items.DIAMOND, 3) : ItemStack.EMPTY);
		}
		var contents = new de.bohrroboter.item.RobotContents(old, java.util.List.of());
		check(helper, contents.yield().size() == 54, "Liste " + contents.yield().size());
		inventories.fromContents(contents);
		check(helper, inventories.yield().getItem(26).is(Items.DIAMOND) && inventories.yield().getItem(26).getCount() == 3, "Diamanten fehlen");
		inventories.yield().setItem(53, new ItemStack(Items.GOLD_INGOT, 2));
		check(helper, inventories.toContents().yield().get(53).is(Items.GOLD_INGOT), "Platz 53 geht verloren");
		helper.succeed();
	}

	/** Versorgungskiste ist eine halbe Kiste (27); Items aus Plaetzen ab 28 (Version 1.0) wandern in die Ertragskiste. */
	@GameTest(maxTicks = 5)
	public void supplyChestHas27SlotsAndOldItemsMove(GameTestHelper helper) {
		var inventories = new de.bohrroboter.entity.RobotInventories();
		check(helper, inventories.supply().getContainerSize() == 27, "Versorgungskiste " + inventories.supply().getContainerSize());
		java.util.List<ItemStack> old = new java.util.ArrayList<>();
		for (int i = 0; i < 54; i++) {
			old.add(i == 5 ? new ItemStack(Items.RAIL, 7) : i == 40 ? new ItemStack(Items.TORCH, 5) : ItemStack.EMPTY);
		}
		var contents = new de.bohrroboter.item.RobotContents(java.util.List.of(), old);
		check(helper, contents.supply().size() == 54, "Liste " + contents.supply().size());
		inventories.fromContents(contents);
		check(helper, inventories.supply().getItem(5).is(Items.RAIL) && inventories.supply().getItem(5).getCount() == 7, "Schienen fehlen");
		check(helper, inventories.yield().getItem(0).is(Items.TORCH) && inventories.yield().getItem(0).getCount() == 5, "Fackeln aus Platz 41 nicht in der Ertragskiste");
		check(helper, inventories.takePendingDrops().isEmpty(), "Unerwartete Abwurfliste");
		check(helper, inventories.toContents().supply().size() == 27, "Neue Items speichern 27 Plaetze");
		helper.succeed();
	}
}
