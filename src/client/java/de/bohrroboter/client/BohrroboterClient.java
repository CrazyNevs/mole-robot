package de.bohrroboter.client;

import de.bohrroboter.client.model.DrillRobotGlowModel;
import de.bohrroboter.client.model.DrillRobotModel;
import de.bohrroboter.client.render.DrillRobotRenderer;
import de.bohrroboter.client.screen.DrillRobotScreen;
import de.bohrroboter.registry.ModEntities;
import de.bohrroboter.registry.ModMenus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import de.bohrroboter.BohrroboterMod;
import de.bohrroboter.menu.DrillRobotMenu;
import net.minecraft.client.renderer.entity.EntityRenderers;

/** Einstiegspunkt nur fuer den Client (Renderer, Screens, Sounds). */
public class BohrroboterClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		// 1. Modell-Layer anmelden (Form des Modells)
		ModelLayerRegistry.registerModelLayer(DrillRobotModel.LAYER, DrillRobotModel::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(DrillRobotGlowModel.LAYER, DrillRobotGlowModel::createBodyLayer);
		ModelLayerRegistry.registerModelLayer(de.bohrroboter.client.model.DrillRobotHeatModel.LAYER, de.bohrroboter.client.model.DrillRobotHeatModel::createBodyLayer);
		// 2. Renderer fuer die Entity anmelden
		EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, ModEntities.DRILL_ROBOT, DrillRobotRenderer::new);
		// 3. Oberflaeche zum Menue anmelden
		// (MenuScreens.register verlangt eine WritableRegistry; Registry.register nimmt die normale Registry.)
		Registry.register(BuiltInClientRegistries.MENU_SCREEN,
				ResourceKey.create(ClientRegistries.MENU_SCREEN, BohrroboterMod.id("drill_robot")),
				(MenuScreens.ScreenConstructor<DrillRobotMenu, DrillRobotScreen>) DrillRobotScreen::new);
		// 4a. Laufen bei offenem Menue
		MenuMovement.register();
		// 4. Bohrton als Endlosschleife, sobald ein Roboter in die Welt kommt
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof de.bohrroboter.entity.DrillRobotEntity robot) {
				net.minecraft.client.Minecraft.getInstance().getSoundManager().play(de.bohrroboter.client.sound.DrillLoopSound.drilling(robot));
				net.minecraft.client.Minecraft.getInstance().getSoundManager().play(de.bohrroboter.client.sound.DrillLoopSound.driving(robot));
			}
		});
	}
}
