package de.bohrroboter.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import de.bohrroboter.BohrroboterMod;
import de.bohrroboter.client.model.DrillRobotGlowModel;
import de.bohrroboter.client.model.DrillRobotModel;
import de.bohrroboter.logic.RobotState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.Direction;
import de.bohrroboter.entity.DrillRobotEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import com.mojang.math.Axis;

/** Zeichnet den Bohrroboter. */
public class DrillRobotRenderer extends EntityRenderer<DrillRobotEntity, DrillRobotRenderState> {
	private static final Identifier TEXTURE = BohrroboterMod.id("textures/entity/drill_robot.png");
	private static final Identifier GLOW_TEXTURE = BohrroboterMod.id("textures/entity/drill_robot_glow.png");
	private final DrillRobotModel model;
	private final DrillRobotGlowModel glowModel;
	private final de.bohrroboter.client.model.DrillRobotHeatModel heatModel;
	private static final Identifier HEAT_TEXTURE = BohrroboterMod.id("textures/entity/drill_heat.png");

	public DrillRobotRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.shadowRadius = 0.7F;
		this.model = new DrillRobotModel(context.bakeLayer(DrillRobotModel.LAYER));
		this.glowModel = new DrillRobotGlowModel(context.bakeLayer(DrillRobotGlowModel.LAYER));
		this.heatModel = new de.bohrroboter.client.model.DrillRobotHeatModel(context.bakeLayer(de.bohrroboter.client.model.DrillRobotHeatModel.LAYER));
	}

	@Override
	public DrillRobotRenderState createRenderState() {
		return new DrillRobotRenderState();
	}

	/** Kopiert die noetigen Werte aus der Entity in den State. */
	@Override
	public void extractRenderState(DrillRobotEntity entity, DrillRobotRenderState state, float partialTicks) {
		super.extractRenderState(entity, state, partialTicks);
		state.facing = entity.getFacing();
		state.drilling = entity.isDrilling();
		state.drillAngle = entity.getDrillAngle(partialTicks);
		RobotState robotState = entity.getRobotState();
		state.active = robotState != RobotState.OFF && robotState != RobotState.STOPPED;
		state.stopped = robotState == RobotState.STOPPED;
		state.burning = entity.getFuelTicks() > 0;
		state.heat = entity.getHeat(partialTicks);
		state.statusLine = (state.stopped || entity.isOverheated()) && entity.isCustomNameVisible() ? entity.getCustomName() : null;
		state.blink = Math.floorMod((long) (state.ageInTicks / 6.0F), 2L) == 0;
		// Die Ketten laufen mit dem Boden: alle 2 Pixel Fahrstrecke wechselt das Bild (Gliederabstand 4 Pixel).
		double along = state.facing.getAxis() == Direction.Axis.X ? state.x : state.z;
		state.trackFrame = (int) Math.floorMod((long) Math.floor(along * 8.0), 2L);
	}

	@Override
	public void submit(DrillRobotRenderState state, PoseStack poseStack,
			SubmitNodeCollector collector, CameraRenderState camera) {
		poseStack.pushPose();
		// Wie bei Vanilla-Mobs: Modell ausrichten und auf den Kopf stellen (Modell-Y zeigt nach unten).
		poseStack.rotateDegrees(Axis.YP, 180.0F - state.facing.toYRot());
		poseStack.scale(-1.0F, -1.0F, 1.0F);
		poseStack.translate(0.0F, -1.501F, 0.0F);
		collector.submitModel(this.model, state, poseStack, TEXTURE,
				state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		// Leuchtende Teile ohne Schattierung darueber (wie die Augen der Spinne).
		collector.order(1).submitModel(this.glowModel, state, poseStack, RenderTypes.eyes(GLOW_TEXTURE),
				state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
		if (state.heat > 0.01F) {
			// Gluehende Bohrspitze: rote Ebene ohne Schattierung, Staerke ueber den Tint (Alpha) nach Hitze
			// Stufen siehe glow(): Vorwarnung ab der Schwelle, bei 100 % (Ueberhitzt) kraeftig rot
			int alpha = (int) (glow(state.heat) * 255.0F);
			collector.order(2).submitModel(this.heatModel, state, poseStack, RenderTypes.eyes(HEAT_TEXTURE),
					state.lightCoords, OverlayTexture.NO_OVERLAY, (alpha << 24) | 0x00FFFFFF, null, state.outlineColor);
		}
		poseStack.popPose();
		super.submit(state, poseStack, collector, camera);
	}

	/** Der Namensschild-Text ist der Anzeigename ("Maulwurf", "Maulwurf #3" oder eigener Name), er erscheint auch, wenn man den Roboter ansieht; der Stoppgrund (Anzeigename vom Server) steht rot darunter. */
	@Override
	protected net.minecraft.network.chat.Component getNameTag(DrillRobotEntity entity) {
		return entity.getLabel();
	}

	@Override
	protected boolean shouldShowName(DrillRobotEntity entity, double distanceToCameraSq) {
		return entity.isCustomNameVisible() || entity == this.entityRenderDispatcher.crosshairPickEntity;
	}

	@Override
	protected void submitNameDisplay(DrillRobotRenderState state, PoseStack poseStack, SubmitNodeCollector collector,
			CameraRenderState camera) {
		super.submitNameDisplay(state, poseStack, collector, camera);
		if (state.statusLine != null && state.nameTag != null) {
			poseStack.pushPose();
			poseStack.translate(0.0F, -9.0F * 1.15F * 0.025F, 0.0F);
			// Stoppgrund kleiner als der Name darueber
			poseStack.scale(0.75F, 0.75F, 0.75F);
			collector.submitNameTag(poseStack, state.nameTagAttachment, 0, state.statusLine, !state.isDiscrete, state.lightCoords, camera);
			poseStack.popPose();
		}
	}

	/**
	 * Deckkraft der Gluehschicht: unter der Schwelle (Standard 70 %) nur ein leichtes Glimmen, darueber deutlich
	 * sichtbar (Vorwarnung), bei 100 % kraeftig rot.
	 */
	static float glow(float heat) {
		float h = Math.max(0.0F, Math.min(1.0F, heat));
		float threshold = (float) de.bohrroboter.config.BohrConfig.get().heatGlowThreshold;
		if (h < threshold) {
			float f = h / threshold;
			return 0.3F * f * f;
		}
		return 0.3F + 0.7F * (h - threshold) / Math.max(0.01F, 1.0F - threshold);
	}
}
