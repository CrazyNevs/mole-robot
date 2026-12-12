package de.bohrroboter.logic;

import de.bohrroboter.config.BohrConfig;
import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Sounds, Partikel und Statustext des Roboters (Phase 8). Alles laeuft auf dem Server und wird von dort an die
 * Clients geschickt; es aendert nichts an der Spiellogik. Die Sounds sind kurze Abschnitte, die in Abstaenden
 * wiederholt werden (kein Client-Code noetig, funktioniert auch auf dedizierten Servern).
 */
public final class RobotEffects {

	private RobotState lastState = RobotState.OFF;
	private StopReason lastReason = StopReason.NONE;
	private boolean nameSet;
	private boolean lastOverheated;

	/** Ein Tick Effekte; {@code state} ist der aktuelle Zustand der Zustandsmaschine. */
	public void tick(ServerLevel level, DrillRobotEntity robot) {
		RobotState state = robot.getRobotState();
		BohrConfig config = robot.getController().config();
		if (state != this.lastState) {
			onStateChange(level, robot, this.lastState, state, config);
		}
		StopReason reason = robot.getStopReason();
		boolean hot = robot.isOverheated();
		if (reason != this.lastReason || state != this.lastState || hot != this.lastOverheated) {
			updateStatusText(robot, state, reason, config);
		}
		this.lastOverheated = hot;
		this.lastState = state;
		this.lastReason = reason;

		long time = level.getGameTime();
		boolean burning = robot.getFuelTicks() > 0; // auch nach dem Ausschalten, solange das Brennstoff-Item brennt
		// Der Bohrton laeuft als Endlosschleife auf dem Client (DrillLoopSound), nicht mehr als Einzelabspielen vom Server.
		if (config.particles) {
			if (state == RobotState.MINE && time % 2 == 0) {
				drillDust(level, robot);
			}
			if (burning && time % 8 == 0) {
				smoke(level, robot);
			}
		}
	}

	/** true in allen Zustaenden, in denen der Roboter arbeitet (Motor laeuft). */
	public static boolean isActive(RobotState state) {
		return state != RobotState.OFF && state != RobotState.STOPPED;
	}

	private void onStateChange(ServerLevel level, DrillRobotEntity robot, RobotState from, RobotState to, BohrConfig config) {
		boolean wasActive = isActive(from);
		boolean nowActive = isActive(to);
		if (!wasActive && nowActive) {
			play(level, robot, ModSounds.START, 0.8F, 1.0F, config);
		} else if (wasActive && !nowActive) {
			play(level, robot, ModSounds.STOP, 0.8F, 1.0F, config);
		}
	}

	/** Zeigt den Stoppgrund als Namensschild ueber dem Roboter, solange er angehalten ist. */
	private void updateStatusText(DrillRobotEntity robot, RobotState state, StopReason reason, BohrConfig config) {
		if (config.statusText && state == RobotState.STOPPED && reason != StopReason.NONE) {
			robot.setCustomName(Component.translatable(reason.translationKey()).withStyle(ChatFormatting.RED));
			robot.setCustomNameVisible(true);
			this.nameSet = true;
		} else if (config.statusText && isActive(state) && robot.isOverheated()) {
			robot.setCustomName(Component.translatable("state.bohrroboter.overheated").withStyle(ChatFormatting.GOLD));
			robot.setCustomNameVisible(true);
			this.nameSet = true;
		} else if (this.nameSet || robot.hasCustomName()) {
			robot.setCustomName(null);
			robot.setCustomNameVisible(false);
			this.nameSet = false;
		}
	}

	private static void play(ServerLevel level, DrillRobotEntity robot, SoundEvent sound, float volume, float pitch, BohrConfig config) {
		if (!config.sounds || config.soundVolume <= 0.0) {
			return;
		}
		level.playSound(null, robot.getX(), robot.getY() + 0.5, robot.getZ(), sound, SoundSource.NEUTRAL,
				(float) (volume * config.soundVolume), pitch);
	}

	/** Staub am Bohrkopf in der Farbe des Blocks, an dem er gerade arbeitet (sonst weisses Puff). */
	private static void drillDust(ServerLevel level, DrillRobotEntity robot) {
		Direction f = robot.getFacing();
		double reach = robot.length() / 2.0 + 0.1;
		double x = robot.getX() + f.getStepX() * reach;
		double z = robot.getZ() + f.getStepZ() * reach;
		double y = robot.getY() + 0.5;
		BlockPos front = BlockPos.containing(x + f.getStepX() * 0.5, y, z + f.getStepZ() * 0.5);
		BlockState state = level.getBlockState(front);
		if (state.isAir() || state.getRenderShape() == net.minecraft.world.level.block.RenderShape.INVISIBLE) {
			level.sendParticles(ParticleTypes.POOF, x, y, z, 3, 0.4, 0.4, 0.4, 0.02);
		} else {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), x, y, z, 14, 0.45, 0.45, 0.45, 0.08);
			// Dicke Staubwolke: grosse Rauch- und Poof-Partikel (Wunsch aus dem Test: deutlich mehr und groesserer Qualm beim Bohren)
			level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 2, 0.4, 0.4, 0.4, 0.02);
			level.sendParticles(ParticleTypes.POOF, x, y, z, 3, 0.4, 0.4, 0.4, 0.03);
		}
	}

	/** Rauch aus den beiden Schornsteinen der Brennkammern (links und rechts auf Hoehe der Kabine). */
	private static void smoke(ServerLevel level, DrillRobotEntity robot) {
		Direction side = robot.getFacing().getClockWise();
		for (int sign = -1; sign <= 1; sign += 2) {
			double x = robot.getX() + side.getStepX() * 0.375 * sign;
			double z = robot.getZ() + side.getStepZ() * 0.375 * sign;
			level.sendParticles(ParticleTypes.SMOKE, x, robot.getY() + 1.2, z, 1, 0.03, 0.02, 0.03, 0.01);
		}
	}
}
