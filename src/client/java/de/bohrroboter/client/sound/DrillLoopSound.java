package de.bohrroboter.client.sound;

import de.bohrroboter.config.BohrConfig;
import de.bohrroboter.entity.DrillRobotEntity;
import de.bohrroboter.registry.ModSounds;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;

/**
 * Durchgehender Bohr- bzw. Fahrton als Endlosschleife, die dem Roboter folgt. Der Ton ist immer derselbe (ein Bohrer aendert
 * seinen Klang nicht), nur die Lautstaerke blendet beim Anhalten und Starten sanft aus und ein. So gibt es kein
 * Stocken zwischen den Lagen mehr, wie es beim wiederholten Einzelabspielen vom Server auftrat.
 */
public class DrillLoopSound extends AbstractTickableSoundInstance {
	private static final float FADE_PER_TICK = 0.12F;
	private final DrillRobotEntity robot;
	private final java.util.function.Predicate<DrillRobotEntity> condition;
	private final float gain;
	private float level;

	/** Bohrton: nur solange der Roboter bohrt. */
	public static DrillLoopSound drilling(DrillRobotEntity robot) {
		return new DrillLoopSound(robot, ModSounds.DRILL, DrillRobotEntity::isDrilling, 1.0F);
	}

	/** Motorgeraeusch: solange der Roboter arbeitet, auch gleichzeitig mit dem Bohrton. */
	public static DrillLoopSound driving(DrillRobotEntity robot) {
		return new DrillLoopSound(robot, ModSounds.DRIVE, DrillRobotEntity::isDriving, 0.8F);
	}

	private DrillLoopSound(DrillRobotEntity robot, net.minecraft.sounds.SoundEvent sound,
			java.util.function.Predicate<DrillRobotEntity> condition, float gain) {
		super(sound, SoundSource.NEUTRAL, robot.level().getRandom());
		this.condition = condition;
		this.gain = gain;
		this.robot = robot;
		this.looping = true;
		this.delay = 0;
		this.volume = 0.0F;
		this.pitch = 1.0F;
		this.x = robot.getX();
		this.y = robot.getY();
		this.z = robot.getZ();
	}

	@Override
	public void tick() {
		if (this.robot.isRemoved()) {
			stop();
			return;
		}
		this.x = this.robot.getX();
		this.y = this.robot.getY() + 0.5;
		this.z = this.robot.getZ();
		BohrConfig config = BohrConfig.get();
		boolean on = config.sounds && this.condition.test(this.robot);
		float target = on ? (float) Math.max(0.0, Math.min(1.0, config.soundVolume)) * this.gain : 0.0F;
		this.level += Math.max(-FADE_PER_TICK, Math.min(FADE_PER_TICK, target - this.level));
		this.volume = this.level;
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}
}
