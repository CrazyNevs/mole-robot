package de.bohrroboter.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.bohrroboter.client.screen.DrillRobotScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

/**
 * Laufen bei offenem Maulwurf-Menue: Solange genau dieser Bildschirm offen ist, werden die Bewegungstasten
 * (WASD, Springen, Schleichen, Sprinten) weiter aus dem echten Tastaturzustand gelesen. Minecraft laesst sie sonst
 * beim Oeffnen eines Bildschirms los. Das Menue schliesst der Server selbst, wenn man sich zu weit entfernt
 * ({@code DrillRobotMenu.stillValid}). Gilt nur fuer {@link DrillRobotScreen}; das Menue hat keine Textfelder.
 */
public final class MenuMovement {
	private MenuMovement() {
	}

	public static void register() {
		ClientTickEvents.START_CLIENT_TICK.register(MenuMovement::tick);
	}

	private static void tick(Minecraft minecraft) {
		if (minecraft.player == null || !(minecraft.gui.screen() instanceof DrillRobotScreen)) {
			return;
		}
		Options options = minecraft.options;
		for (KeyMapping mapping : new KeyMapping[] { options.keyUp, options.keyDown, options.keyLeft, options.keyRight,
				options.keyJump, options.keyShift, options.keySprint }) {
			InputConstants.Key key = InputConstants.getKey(mapping.saveString());
			if (key.getType() == InputConstants.Type.KEYBOARD) {
				mapping.setDown(InputConstants.isKeyDown(key.getValue()));
			}
		}
	}
}
