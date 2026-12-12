package de.bohrroboter.logic;

import de.bohrroboter.entity.DrillRobotEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;

import java.util.Optional;

/**
 * Brennstoff wie bei einem Ofen. In 26.4 gibt es keine Fuel-Registry mehr ({@code level.fuelValues()}): Der Brennwert
 * steht als Data Component {@code COOKING_FUEL} am Item (so liest ihn auch der Ofen). Damit gelten automatisch
 * die Werte von Vanilla und von Datenpaketen, ohne eigene Liste.
 */
public final class FuelService {
	private FuelService() {
	}

	/**
	 * Ob das Item als Brennstoff gilt. Werkzeuge und andere haltbare Gegenstaende (z. B. Holzspitzhacke, Holzschwert) brennen im
	 * Ofen, sind hier aber nie Brennstoff: Sie gehoeren in die Versorgungskiste (Spitzhacke) und nicht in die Brennkammer.
	 */
	public static boolean isFuel(ItemStack stack) {
		return !stack.isEmpty() && stack.has(DataComponents.COOKING_FUEL) && !stack.isDamageableItem();
	}

	/** Echte Brennstoffe, die beim Verschieben automatisch in die Brennkammer sortiert werden (Kohle, Lavaeimer usw.). */
	public static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> AUTO_FUELS = net.minecraft.tags.TagKey.create(
			net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.Identifier.fromNamespaceAndPath("bohrroboter", "auto_fuels"));

	/**
	 * Ob ein Item beim Verschieben (Umschalt + Klick) automatisch in die Brennkammer geht. Holz und Bretter brennen zwar auch,
	 * bleiben dabei aber in der Kiste (Baumaterial); von Hand dürfen sie trotzdem in die Brennkammer gelegt werden.
	 */
	public static boolean isAutoFuel(ItemStack stack) {
		return isFuel(stack) && stack.is(AUTO_FUELS);
	}

	/** Brennzeit eines Items in Ticks, 0 wenn es kein Brennstoff ist. */
	public static int burnTime(ServerLevel level, ItemStack stack) {
		if (!isFuel(stack)) {
			return 0;
		}
		LootContext context = new LootContext.Builder(new LootParams.Builder(level).create(LootContextParamSets.EMPTY))
				.create(Optional.empty());
		return ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime, context, 0);
	}

	/**
	 * Verbrennt ein Stueck des ersten Brennstoffs der Brennkammer und liefert seine Brennzeit (0 = nichts gefunden).
	 * Ein Rest (z. B. leerer Eimer nach dem Lavaeimer) bleibt im Platz, sonst kommt er in die Versorgungskiste, wie beim Ofen.
	 */
	public static int burnNext(ServerLevel level, DrillRobotEntity robot, Container fuel) {
		for (int i = 0; i < fuel.getContainerSize(); i++) {
			ItemStack stack = fuel.getItem(i);
			int time = burnTime(level, stack);
			if (time <= 0) {
				continue;
			}
			ItemStackTemplate remainder = stack.getItem().getCraftingRemainder();
			stack.shrink(1);
			if (remainder != null) {
				ItemStack rest = remainder.create();
				if (stack.isEmpty()) {
					fuel.setItem(i, rest);
				} else {
					ItemStack left = robot.getInventories().supply().addItem(rest);
					if (!left.isEmpty()) {
						Containers.dropItemStack(level, robot.getX(), robot.getY(), robot.getZ(), left);
					}
				}
			}
			fuel.setChanged();
			return time;
		}
		return 0;
	}
}
