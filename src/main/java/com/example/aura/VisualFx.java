package com.example.aura;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;

/**
 * Client-side particle visuals: wings behind the back and shooting stars.
 * (Sky, moon, stars and fog are done by EnvironmentAttributeProbeMixin.)
 * Nothing here touches the camera, so there is no screen shake.
 */
public final class VisualFx {

	private VisualFx() {
	}

	public static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		ClientLevel level = mc.level;
		if (p == null || level == null || mc.isPaused() || p.isSpectator()) return;
		RandomSource r = p.getRandom();

		if (AuraClient.wings) wings(level, p, r);
		if (AuraClient.stars) shootingStar(level, p, r);
	}

	// Bat/angel-like wing outline in wing space (u = outwards, v = up), shoulder at (0, 0)
	private static final double[][] EDGE = {
			{1.75, 1.15}, {1.50, 0.25}, {1.00, -0.30}, {0.55, -0.60}, {0.08, -0.75}};

	/** Black-purple wings: a bony arm to the tip and a scalloped membrane, slowly flapping. */
	private static void wings(ClientLevel level, LocalPlayer p, RandomSource r) {
		double yaw = Math.toRadians(p.yBodyRot);
		double fx = -Math.sin(yaw);
		double fz = Math.cos(yaw);
		double rx = -Math.cos(yaw);
		double rz = -Math.sin(yaw);
		double shoulderY = p.getY() + (p.isCrouching() ? 1.15 : 1.40);
		double flap = Math.sin(p.tickCount * 0.15) * 0.35;

		for (int side = -1; side <= 1; side += 2) {
			// arm (bone): bright and dense
			for (int i = 0; i < 3; i++) {
				double t = r.nextDouble();
				wingPoint(level, p, r, side, EDGE[0][0] * t, EDGE[0][1] * t, flap,
						rx, rz, fx, fz, shoulderY, false);
			}
			// trailing edge
			for (int i = 0; i < 3; i++) {
				int seg = r.nextInt(EDGE.length - 1);
				double t = r.nextDouble();
				double u = EDGE[seg][0] + (EDGE[seg + 1][0] - EDGE[seg][0]) * t;
				double v = EDGE[seg][1] + (EDGE[seg + 1][1] - EDGE[seg][1]) * t;
				wingPoint(level, p, r, side, u, v, flap, rx, rz, fx, fz, shoulderY, true);
			}
			// membrane: random points inside the triangles (shoulder, edge[i], edge[i+1])
			for (int i = 0; i < 6; i++) {
				int seg = r.nextInt(EDGE.length - 1);
				double r1 = Math.sqrt(r.nextDouble());
				double r2 = r.nextDouble();
				double u = r1 * (1 - r2) * EDGE[seg][0] + r1 * r2 * EDGE[seg + 1][0];
				double v = r1 * (1 - r2) * EDGE[seg][1] + r1 * r2 * EDGE[seg + 1][1];
				wingPoint(level, p, r, side, u, v, flap, rx, rz, fx, fz, shoulderY, r.nextInt(100) < 25);
			}
		}
	}

	private static void wingPoint(ClientLevel level, LocalPlayer p, RandomSource r, int side,
			double u, double v, double flap, double rx, double rz, double fx, double fz,
			double shoulderY, boolean purple) {
		// flap = rotation of the wing plane around the shoulder
		double cu = u * Math.cos(flap) - v * Math.sin(flap);
		double cv = u * Math.sin(flap) + v * Math.cos(flap);
		double back = 0.18 + 0.12 * cu;
		double x = p.getX() + rx * side * (0.12 + cu) - fx * back;
		double z = p.getZ() + rz * side * (0.12 + cu) - fz * back;
		double y = shoulderY + cv;
		level.addParticle(purple ? ParticleTypes.WITCH : ParticleTypes.SQUID_INK, x, y, z, 0.0, 0.0, 0.0);
	}

	/** Every now and then a bright streak crosses the sky above the player. */
	private static void shootingStar(ClientLevel level, LocalPlayer p, RandomSource r) {
		if (r.nextInt(240) != 0) return;
		double ang = r.nextDouble() * Math.PI * 2.0;
		double d = 12.0 + r.nextDouble() * 10.0;
		double sx = p.getX() + Math.cos(ang) * d;
		double sz = p.getZ() + Math.sin(ang) * d;
		double sy = p.getY() + 18.0 + r.nextDouble() * 8.0;

		double dirAng = ang + Math.PI / 2.0 + (r.nextDouble() - 0.5);
		double dx = Math.cos(dirAng);
		double dz = Math.sin(dirAng);
		double dy = -0.35;

		for (int i = 0; i < 24; i++) {
			double t = i * 0.7;
			level.addParticle(ParticleTypes.END_ROD,
					sx + dx * t, sy + dy * t, sz + dz * t,
					dx * 0.35, dy * 0.35, dz * 0.35);
		}
	}
}
