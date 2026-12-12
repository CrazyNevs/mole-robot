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
 * Gluehende Bohrspitze (Versuch): leicht vergroesserte Kopie des Bohrkopfs, die mit einer eigenen roten Textur und
 * ueber den Tint mit der Hitze einblendet. Die Bohrkopf-Textur selbst bleibt unveraendert.
 */
public class DrillRobotHeatModel extends EntityModel<DrillRobotRenderState> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(BohrroboterMod.id("drill_robot"), "heat");
	private final ModelPart drill;

	public DrillRobotHeatModel(ModelPart root) {
		super(root);
		this.drill = root.getChild("drill");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		CubeDeformation grow = new CubeDeformation(0.04F);
		PartDefinition drill = root.addOrReplaceChild("drill", CubeListBuilder.create(), PartPose.offset(0.0F, 40.0F - 24.0F, -DrillRobotModel.DRILL_SHIFT));
		drill.addOrReplaceChild("drill_base", CubeListBuilder.create().texOffs(0, 97).addBox(-6.0F, -6.0F, -10.0F, 12.0F, 12.0F, 4.0F, grow), PartPose.ZERO);
		drill.addOrReplaceChild("drill_mid", CubeListBuilder.create().texOffs(32, 97).addBox(-4.0F, -4.0F, -13.0F, 8.0F, 8.0F, 3.0F, grow), PartPose.ZERO);
		drill.addOrReplaceChild("drill_tip", CubeListBuilder.create().texOffs(32, 108).addBox(-2.0F, -2.0F, -16.0F, 4.0F, 4.0F, 3.0F, grow), PartPose.ZERO);
		return LayerDefinition.create(mesh, 128, 128);
	}

	@Override
	public void setupAnim(DrillRobotRenderState state) {
		super.setupAnim(state);
		this.drill.zRot = (float) Math.toRadians(state.drillAngle);
	}
}
