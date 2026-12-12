package de.bohrroboter.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.bohrroboter.BohrroboterMod;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/** Tests zur Namensgebung (Phase 9): Sichtbare Texte heissen "Maulwurf" bzw. "Mole Robot", die Mod-ID bleibt. */
public class NamingTests {
	private static JsonObject lang(GameTestHelper helper, String file) throws Exception {
		try (InputStream in = BohrroboterMod.class.getResourceAsStream("/assets/bohrroboter/lang/" + file)) {
			if (in == null) {
				throw helper.assertionException(Component.literal("Sprachdatei fehlt: " + file));
			}
			return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	/** Kein sichtbarer Text nennt noch "Bohrroboter" oder "Drill Robot" (Befehl /bohrroboter ist technisch und bleibt). */
	@GameTest
	public void noVisibleTextUsesOldName(GameTestHelper helper) throws Exception {
		for (Map.Entry<String, String> file : Map.of("de_de.json", "Bohrroboter", "en_us.json", "drill robot").entrySet()) {
			JsonObject json = lang(helper, file.getKey());
			for (var entry : json.entrySet()) {
				String text = entry.getValue().getAsString().replace("/bohrroboter ", "").toLowerCase();
				if (text.contains(file.getValue().toLowerCase())) {
					throw helper.assertionException(Component.literal(file.getKey() + ": " + entry.getKey() + " enthaelt noch den alten Namen"));
				}
			}
		}
		helper.succeed();
	}

	/** Item- und Entity-Name stimmen in beiden Sprachen. */
	@GameTest
	public void itemNamesAreMole(GameTestHelper helper) throws Exception {
		JsonObject de = lang(helper, "de_de.json");
		JsonObject en = lang(helper, "en_us.json");
		String[][] expect = {
				{"item.bohrroboter.drill_robot", "Maulwurf", "Mole Robot"},
				{"entity.bohrroboter.drill_robot", "Maulwurf", "Mole Robot"},
				{"item.bohrroboter.drill_robot_spawn_egg", "Maulwurf-Spawn-Ei", "Mole Robot Spawn Egg"},
		};
		for (String[] e : expect) {
			if (!e[1].equals(de.get(e[0]).getAsString()) || !e[2].equals(en.get(e[0]).getAsString())) {
				throw helper.assertionException(Component.literal("Name falsch fuer " + e[0]));
			}
		}
		helper.succeed();
	}
}
