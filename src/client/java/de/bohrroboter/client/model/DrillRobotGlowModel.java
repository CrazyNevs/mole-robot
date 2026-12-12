package de.bohrroboter.client.model;

import de.bohrroboter.BohrroboterMod;
import de.bohrroboter.client.render.DrillRobotRenderState;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * Leuchtende Teile des Roboters (werden ein zweites Mal ohne Schattierung ueber das Modell gezeichnet, so wie
 * die Augen der Spinne): Brennkammertueren (nur bei Feuer), Scheinwerfer und Ruecklichter (nur bei Betrieb),
 * Warnleuchte (orange blinkend bei Betrieb, rot blinkend bei Stopp). Alles ist leicht groesser als das
 * Grundmodell, damit es nicht flackert (z-Fighting).
 */
public class DrillRobotGlowModel extends EntityModel<DrillRobotRenderState> {
	public static final ModelLayerLocation LAYER =
			new ModelLayerLocation(BohrroboterMod.id("drill_robot"), "glow");

	private final ModelPart doorLeft, doorRight, lensLeft, lensRight, tailLeft, tailRight, beacon, beaconRed;

	public DrillRobotGlowModel(ModelPart root) {
		super(root);
		this.doorLeft = root.getChild("door_left");
		this.doorRight = root.getChild("door_right");
		this.lensLeft = root.getChild("headlight_left");
		this.lensRight = root.getChild("headlight_right");
		this.tailLeft = root.getChild("tail_left");
		this.tailRight = root.getChild("tail_right");
		this.beacon = root.getChild("beacon_lamp");
		this.beaconRed = root.getChild("beacon_lamp_red");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartPose ground = PartPose.offset(0.0F, 24.0F, 0.0F);
		CubeDeformation grow = new CubeDeformation(0.05F);
		root.addOrReplaceChild("door_left", CubeListBuilder.create().texOffs(64, 38).addBox(-8.0F, -12.0F, -3.0F, 1.0F, 3.0F, 5.0F, grow), ground);
		root.addOrReplaceChild("door_right", CubeListBuilder.create().texOffs(76, 38).addBox(7.0F, -12.0F, -3.0F, 1.0F, 3.0F, 5.0F, grow), ground);
		root.addOrReplaceChild("headlight_left", CubeListBuilder.create().texOffs(96, 38).addBox(-5.0F, -18.0F, -8.0F, 3.0F, 3.0F, 3.0F, grow), ground);
		root.addOrReplaceChild("headlight_right", CubeListBuilder.create().texOffs(96, 38).addBox(2.0F, -18.0F, -8.0F, 3.0F, 3.0F, 3.0F, grow), ground);
		root.addOrReplaceChild("tail_left", CubeListBuilder.create().texOffs(72, 46).addBox(-4.0F, -6.0F, 16.0F, 2.0F, 2.0F, 1.0F, grow), ground);
		root.addOrReplaceChild("tail_right", CubeListBuilder.create().texOffs(72, 46).addBox(2.0F, -6.0F, 16.0F, 2.0F, 2.0F, 1.0F, grow), ground);
		root.addOrReplaceChild("beacon_lamp", CubeListBuilder.create().texOffs(64, 46).addBox(-1.0F, -18.0F, -2.0F, 2.0F, 2.0F, 2.0F, grow), ground);
		root.addOrReplaceChild("beacon_lamp_red", CubeListBuilder.create().texOffs(96, 46).addBox(-1.0F, -18.0F, -2.0F, 2.0F, 2.0F, 2.0F, grow), ground);
		return LayerDefinition.create(mesh, 128, 128);
	}

	@Override
	public void setupAnim(DrillRobotRenderState state) {
		super.setupAnim(state);
		this.doorLeft.visible = state.burning;
		this.doorRight.visible = state.burning;
		this.lensLeft.visible = state.active;
		this.lensRight.visible = state.active;
		this.tailLeft.visible = state.active;
		this.tailRight.visible = state.active;
		this.beacon.visible = state.active && state.blink;
		this.beaconRed.visible = state.stopped && state.blink;
	}
}
