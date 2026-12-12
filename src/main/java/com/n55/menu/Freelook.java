package com.n55.menu;

/** Freelook durumu: kamera acisi oyuncunun bakisindan bagimsiz tutulur. */
public final class Freelook {
	public static volatile boolean active;
	public static float yaw;
	public static float pitch;
	static float sens = 1f;
	static float limit = 90f;
	static boolean invert;

	private Freelook() {
	}

	static void start(float y, float p) {
		yaw = y;
		pitch = p;
		active = true;
	}

	static void stop() {
		active = false;
	}

	/** Fare hareketi (vanilla ile ayni 0.15 carpani). */
	public static void turn(double dx, double dy) {
		yaw += (float) dx * 0.15f * sens;
		float dp = (float) dy * 0.15f * sens * (invert ? -1f : 1f);
		pitch = Math.max(-limit, Math.min(limit, pitch + dp));
	}
}
