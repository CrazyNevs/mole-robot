package de.bohrroboter.client.model;

import de.bohrroboter.BohrroboterMod;
import de.bohrroboter.client.render.DrillRobotRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * 3D-Modell des Bohrroboters (Phase 8, detailliert):
 * zwei Raupenketten mit Laufrollen (zwei Texturbilder im Wechsel, damit die Glieder beim Fahren "laufen"),
 * gelber Rumpf, Fuehrerstand mit Glasscheiben und Dach, zwei Brennkammern mit Tuer und Schornstein,
 * zwei Mini-Kisten mit Deckel und Verschluss (links Ertrag, rechts Versorgung), zwei Scheinwerfer,
 * Warnleuchte, Ruecklichter und vorne der Bohrkopf mit Zahnkranz und Spiralnut.
 *
 * Koordinaten im Modell sind Pixel (16 Pixel = 1 Block). Y=24 ist der Boden, die Vorderseite zeigt nach -Z.
 * Der Roboter ist 32 Pixel lang (-16..16). Die Textur ist 128x128 und kommt aus tools/gen_textures.py; jeder
 * Quader liest aus seinem eigenen Feld (texOffs), die Werte stehen dort bei den Zeichenfunktionen.
 */
public class DrillRobotModel extends EntityModel<DrillRobotRenderState> {
	/** Eindeutiger Name dieses Modells; unter dieser Kennung wird es registriert. */
	public static final ModelLayerLocation LAYER =
			new ModelLayerLocation(BohrroboterMod.id("drill_robot"), "main");

	/** Verschiebung des Bohrkopfs nach vorn in Pixeln (gegenueber den Ketten). */
	public static final float DRILL_SHIFT = 4.0F;

	/** Bohrkopf; dreht sich um die Laengsachse (Z). */
	private final ModelPart drill;
	/** Je Kette zwei Texturbilder (A/B), im Wechsel sichtbar. */
	private final ModelPart[] tracksA;
	private final ModelPart[] tracksB;

	public DrillRobotModel(ModelPart root) {
		super(root);
		this.drill = root.getChild("drill");
		this.tracksA = new ModelPart[] { root.getChild("track_left_a"), root.getChild("track_right_a") };
		this.tracksB = new ModelPart[] { root.getChild("track_left_b"), root.getChild("track_right_b") };
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartPose ground = PartPose.offset(0.0F, 24.0F, 0.0F);

		// Ketten (zwei Bilder, A bei 0/29, B bei 0/63)
		root.addOrReplaceChild("track_left_a", CubeListBuilder.create().texOffs(0, 29).addBox(-8.0F, -8.0F, -10.0F, 4.0F, 8.0F, 26.0F), ground);
		root.addOrReplaceChild("track_left_b", CubeListBuilder.create().texOffs(0, 63).addBox(-8.0F, -8.0F, -10.0F, 4.0F, 8.0F, 26.0F), ground);
		root.addOrReplaceChild("track_right_a", CubeListBuilder.create().texOffs(0, 29).addBox(4.0F, -8.0F, -10.0F, 4.0F, 8.0F, 26.0F), ground);
		root.addOrReplaceChild("track_right_b", CubeListBuilder.create().texOffs(0, 63).addBox(4.0F, -8.0F, -10.0F, 4.0F, 8.0F, 26.0F), ground);
		// Rumpf
		root.addOrReplaceChild("hull", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -9.0F, -6.0F, 10.0F, 7.0F, 22.0F, new net.minecraft.client.model.geom.builders.CubeDeformation(0.15F)), ground);
		// Fuehrerstand und Dach
		root.addOrReplaceChild("cabin", CubeListBuilder.create().texOffs(64, 0).addBox(-4.0F, -14.0F, -5.0F, 8.0F, 5.0F, 8.0F), ground);
		root.addOrReplaceChild("roof", CubeListBuilder.create().texOffs(64, 13).addBox(-5.0F, -15.0F, -6.0F, 10.0F, 1.0F, 10.0F), ground);
		// Brennkammern links und rechts mit Tuer (aussen) und Schornstein
		root.addOrReplaceChild("furnace_left", CubeListBuilder.create().texOffs(64, 24).addBox(-7.0F, -14.0F, -4.0F, 3.0F, 6.0F, 8.0F), ground);
		root.addOrReplaceChild("furnace_right", CubeListBuilder.create().texOffs(86, 24).addBox(4.0F, -14.0F, -4.0F, 3.0F, 6.0F, 8.0F), ground);
		root.addOrReplaceChild("door_left", CubeListBuilder.create().texOffs(64, 38).addBox(-8.0F, -12.0F, -3.0F, 1.0F, 3.0F, 5.0F), ground);
		root.addOrReplaceChild("door_right", CubeListBuilder.create().texOffs(76, 38).addBox(7.0F, -12.0F, -3.0F, 1.0F, 3.0F, 5.0F), ground);
		root.addOrReplaceChild("stack_left", CubeListBuilder.create().texOffs(88, 38).addBox(-7.0F, -18.0F, -1.0F, 2.0F, 4.0F, 2.0F), ground);
		root.addOrReplaceChild("stack_right", CubeListBuilder.create().texOffs(88, 38).addBox(5.0F, -18.0F, -1.0F, 2.0F, 4.0F, 2.0F), ground);
		// Scheinwerfer, Warnleuchte, Ruecklichter
		root.addOrReplaceChild("headlight_left", CubeListBuilder.create().texOffs(96, 38).addBox(-5.0F, -18.0F, -8.0F, 3.0F, 3.0F, 3.0F), ground);
		root.addOrReplaceChild("headlight_right", CubeListBuilder.create().texOffs(96, 38).addBox(2.0F, -18.0F, -8.0F, 3.0F, 3.0F, 3.0F), ground);
		root.addOrReplaceChild("beacon_base", CubeListBuilder.create().texOffs(80, 46).addBox(-2.0F, -16.0F, -3.0F, 4.0F, 1.0F, 4.0F), ground);
		root.addOrReplaceChild("beacon_lamp", CubeListBuilder.create().texOffs(64, 46).addBox(-1.0F, -18.0F, -2.0F, 2.0F, 2.0F, 2.0F), ground);
		root.addOrReplaceChild("tail_left", CubeListBuilder.create().texOffs(72, 46).addBox(-4.0F, -6.0F, 16.0F, 2.0F, 2.0F, 1.0F), ground);
		root.addOrReplaceChild("tail_right", CubeListBuilder.create().texOffs(72, 46).addBox(2.0F, -6.0F, 16.0F, 2.0F, 2.0F, 1.0F), ground);
		// Mini-Kisten hinten: zwei identische Kisten (gleiche Texturfelder, Eiche mit goldenem Verschluss)
		root.addOrReplaceChild("chest_left", CubeListBuilder.create().texOffs(64, 52).addBox(-7.0F, -13.0F, 6.0F, 6.0F, 4.0F, 8.0F), ground);
		root.addOrReplaceChild("chest_left_lid", CubeListBuilder.create().texOffs(92, 52).addBox(-7.0F, -15.0F, 6.0F, 6.0F, 2.0F, 8.0F), ground);
		root.addOrReplaceChild("chest_left_latch", CubeListBuilder.create().texOffs(120, 52).addBox(-5.0F, -14.0F, 14.0F, 2.0F, 2.0F, 1.0F), ground);
		root.addOrReplaceChild("chest_right", CubeListBuilder.create().texOffs(64, 52).addBox(1.0F, -13.0F, 6.0F, 6.0F, 4.0F, 8.0F), ground);
		root.addOrReplaceChild("chest_right_lid", CubeListBuilder.create().texOffs(92, 52).addBox(1.0F, -15.0F, 6.0F, 6.0F, 2.0F, 8.0F), ground);
		root.addOrReplaceChild("chest_right_latch", CubeListBuilder.create().texOffs(120, 52).addBox(3.0F, -14.0F, 14.0F, 2.0F, 2.0F, 1.0F), ground);
		// Bohrkopf: Drehpunkt in der Mitte der Stirnflaeche (y = 24 - 8)
		// Der Bohrkopf sitzt 4 Pixel weiter vorn als die Ketten (Kettenfront bei z = -10), damit er sie nicht schneidet;
		// eine feste Welle (nicht drehend) verbindet ihn mit dem Rumpf.
		root.addOrReplaceChild("drill_shaft", CubeListBuilder.create().texOffs(32, 97).addBox(-3.0F, -3.0F, -10.0F, 6.0F, 6.0F, 4.0F), PartPose.offset(0.0F, 16.0F, 0.0F));
		PartDefinition drill = root.addOrReplaceChild("drill", CubeListBuilder.create(), PartPose.offset(0.0F, 16.0F, -DRILL_SHIFT));
		drill.addOrReplaceChild("drill_base", CubeListBuilder.create().texOffs(0, 97).addBox(-6.0F, -6.0F, -10.0F, 12.0F, 12.0F, 4.0F), PartPose.ZERO);
		drill.addOrReplaceChild("drill_mid", CubeListBuilder.create().texOffs(32, 97).addBox(-4.0F, -4.0F, -13.0F, 8.0F, 8.0F, 3.0F), PartPose.ZERO);
		drill.addOrReplaceChild("drill_tip", CubeListBuilder.create().texOffs(32, 108).addBox(-2.0F, -2.0F, -16.0F, 4.0F, 4.0F, 3.0F), PartPose.ZERO);
		return LayerDefinition.create(mesh, 128, 128); // Texturgroesse 128x128
	}

	/** Dreht den Bohrkopf und waehlt das Kettenbild; beides kommt aus dem Render-State. */
	@Override
	public void setupAnim(DrillRobotRenderState state) {
		super.setupAnim(state);
		this.drill.zRot = (float) Math.toRadians(state.drillAngle);
		boolean b = state.trackFrame == 1;
		for (int i = 0; i < 2; i++) {
			this.tracksA[i].visible = !b;
			this.tracksB[i].visible = b;
		}
	}
}
