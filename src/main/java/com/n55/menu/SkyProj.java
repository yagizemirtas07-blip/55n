package com.n55.menu;

/** 3D yerel projeksiyon: dunya yonu/konumu -> ekran. Minecraft yaw/pitch konvansiyonu. */
final class SkyProj {
	private SkyProj() {
	}

	/** Son hesaplanan kamera tabani: sag, yukari, ileri. */
	static double[] R = new double[3], U = new double[3], F = new double[3];
	static double FOCAL, CX, CY;

	static void camera(double yawDeg, double pitchDeg, double fovDeg, int w, int h) {
		double y = Math.toRadians(yawDeg), p = Math.toRadians(pitchDeg);
		double sy = Math.sin(y), cy = Math.cos(y), sp = Math.sin(p), cp = Math.cos(p);
		F[0] = -sy * cp; F[1] = -sp; F[2] = cy * cp;
		R[0] = -cy; R[1] = 0; R[2] = -sy;
		U[0] = -sy * sp; U[1] = cp; U[2] = cy * sp;
		FOCAL = (h / 2.0) / Math.tan(Math.toRadians(fovDeg) / 2.0);
		CX = w / 2.0; CY = h / 2.0;
	}

	/** v: dunya vektoru (kamera/gozlemci merkezli). Doner {sx, sy, depth} ya da null (arkada). */
	static double[] project(double vx, double vy, double vz) {
		double z = vx * F[0] + vy * F[1] + vz * F[2];
		if (z < 0.2) return null;
		double x = vx * R[0] + vy * R[1] + vz * R[2];
		double yv = vx * U[0] + vy * U[1] + vz * U[2];
		return new double[] {CX + x / z * FOCAL, CY - yv / z * FOCAL, z};
	}
}
