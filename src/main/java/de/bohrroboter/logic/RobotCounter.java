package de.bohrroboter.logic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.bohrroboter.BohrroboterMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Zaehler pro Welt fuer die automatische Nummer ("Maulwurf #3") von Robotern ohne eigenen Namen. */
public class RobotCounter extends SavedData {
	public static final Codec<RobotCounter> CODEC = RecordCodecBuilder.create(
			i -> i.group(Codec.INT.optionalFieldOf("last", 0).forGetter(c -> c.last)).apply(i, RobotCounter::new));
	public static final SavedDataType<RobotCounter> TYPE = new SavedDataType<>(
			BohrroboterMod.id("robot_counter"), RobotCounter::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

	private int last;

	public RobotCounter() {
		this(0);
	}

	private RobotCounter(int last) {
		this.last = last;
	}

	/** Naechste freie Nummer der Welt (beginnt bei 1). Immer der Zaehler der Oberwelt, damit alle Dimensionen gemeinsam zaehlen. */
	public static int next(ServerLevel level) {
		ServerLevel overworld = level.getServer().overworld();
		RobotCounter counter = overworld.getDataStorage().computeIfAbsent(TYPE);
		counter.last++;
		counter.setDirty();
		return counter.last;
	}
}
