package de.bohrroboter.net;

import de.bohrroboter.BohrroboterMod;
import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.logic.RobotSettings;
import de.bohrroboter.menu.DrillRobotMenu;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Befehl der Oberflaeche an den Server (einziger Weg GUI -> Server). Der Server prueft, dass der Spieler
 * genau das Menue dieses Roboters offen hat und noch in Reichweite ist.
 */
public record RobotCommandPayload(int robotId, Action action) implements CustomPacketPayload {
	public enum Action {
		START,
		STOP,
		MOVE_FORWARD,
		MOVE_BACKWARD,
		WIDTH_DEC,
		WIDTH_INC,
		HEIGHT_DEC,
		HEIGHT_INC,
		TOGGLE_MODE,
		TOGGLE_SKIP_HARD,
		TURN_LEFT,
		TURN_RIGHT,
		TOGGLE_BRIDGES,
		TOGGLE_FLUIDS,
		TOGGLE_GLASS,
		TOGGLE_RAILS,
		TOGGLE_TRACKS,
		TOGGLE_TORCHES,
		TOGGLE_FILTER,
		TOGGLE_AUTO_COOL,
		TOGGLE_CHAT,
		/** Der Spieler wechselt den Tab; der Server braucht ihn fuer Umschalt + Klick (siehe DrillRobotMenu.quickMoveStack). Reihenfolge wie die TAB_-Konstanten. */
		SHOW_TAB_YIELD,
		SHOW_TAB_SUPPLY,
		SHOW_TAB_CONTROL,
		SHOW_TAB_OPTIONS
	}

	public static final Type<RobotCommandPayload> TYPE = new Type<>(BohrroboterMod.id("robot_command"));

	public static final StreamCodec<RegistryFriendlyByteBuf, RobotCommandPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, RobotCommandPayload::robotId,
			ByteBufCodecs.idMapper(i -> Action.values()[Math.floorMod(i, Action.values().length)], Action::ordinal), RobotCommandPayload::action,
			RobotCommandPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			context.server().execute(() -> handle(player, payload));
		});
	}

	/** Fuehrt den Befehl aus, wenn der Spieler berechtigt ist. */
	public static void handle(ServerPlayer player, RobotCommandPayload payload) {
		if (!(player.containerMenu instanceof DrillRobotMenu menu) || menu.getRobotId() != payload.robotId()
				|| !menu.stillValid(player)) {
			return;
		}
		if (!(player.level().getEntity(payload.robotId()) instanceof DrillRobotEntity robot)) {
			return;
		}
		switch (payload.action()) {
			case SHOW_TAB_YIELD -> menu.setTab(DrillRobotMenu.TAB_YIELD);
			case SHOW_TAB_SUPPLY -> menu.setTab(DrillRobotMenu.TAB_SUPPLY);
			case SHOW_TAB_CONTROL -> menu.setTab(DrillRobotMenu.TAB_CONTROL);
			case SHOW_TAB_OPTIONS -> menu.setTab(DrillRobotMenu.TAB_OPTIONS);
			case START -> robot.getController().start();
			case STOP -> robot.getController().stop();
			case MOVE_FORWARD -> robot.getController().move(false);
			case MOVE_BACKWARD -> robot.getController().move(true);
			case WIDTH_DEC -> robot.getController().changeWidth(-1);
			case WIDTH_INC -> robot.getController().changeWidth(1);
			case HEIGHT_DEC -> robot.getController().changeHeight(-1);
			case HEIGHT_INC -> robot.getController().changeHeight(1);
			case TOGGLE_MODE -> robot.getController().toggleMode();
			case TOGGLE_SKIP_HARD -> robot.getController().toggleSkipHard();
			case TURN_LEFT -> robot.getController().requestTurn(RobotSettings.Turn.LEFT);
			case TOGGLE_BRIDGES -> robot.getController().toggleBridges();
			case TOGGLE_FLUIDS -> robot.getController().toggleFluids();
			case TOGGLE_GLASS -> robot.getController().toggleGlass();
			case TOGGLE_RAILS -> robot.getController().toggleRails();
			case TOGGLE_TRACKS -> robot.getController().toggleTracks();
			case TOGGLE_TORCHES -> robot.getController().toggleTorches();
			case TOGGLE_FILTER -> robot.getController().toggleFilter();
			case TOGGLE_AUTO_COOL -> robot.getController().toggleAutoCool();
			case TOGGLE_CHAT -> robot.getController().toggleChat();
			case TURN_RIGHT -> robot.getController().requestTurn(RobotSettings.Turn.RIGHT);
		}
	}
}
