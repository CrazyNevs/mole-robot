package de.bohrroboter.client.render;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.Direction;

/**
 * Daten, die der Renderer pro Bild braucht. Seit Minecraft 1.21.2 liest der Renderer
 * die Entity nicht mehr direkt, sondern kopiert vorher alles Noetige in so einen "State".
 */
public class DrillRobotRenderState extends EntityRenderState {
	public Direction facing = Direction.NORTH;
	/** Drehwinkel des Bohrkopfs in Grad (ab Phase 3 animiert). */
	public float drillAngle;
	/** true, solange der Roboter bohrt (ab Phase 3). */
	public boolean drilling;
	/** Roboter arbeitet (Motor laeuft): Scheinwerfer, Ruecklichter und Warnleuchte an. */
	public boolean active;
	/** Roboter ist angehalten (Stopp mit Grund): Warnleuchte blinkt rot. */
	public boolean stopped;
	/** Feuer in den Brennkammern: arbeitet und hat Brennzeit im Puffer. */
	public boolean burning;
	/** Blinktakt der Warnleuchte (gleich fuer alle Roboter, etwa 1,5 Hz). */
	public boolean blink;
	/** Welches der beiden Kettenbilder gezeigt wird (0 oder 1), richtet sich nach der gefahrenen Strecke. */
	public int trackFrame;
	/** Hitze der Bohrspitze 0..1 (Gluehen). */
	public float heat;
	/** Stoppgrund in Rot (vom Server als Anzeigename gesetzt), wird unter dem Namen "Maulwurf" gezeigt; sonst null. */
	public net.minecraft.network.chat.Component statusLine;
}
