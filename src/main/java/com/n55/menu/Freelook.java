package com.n55.menu;

/**
 * Freelook durumu: kamera acisi oyuncunun bakisindan bagimsiz tutulur.
 * Yalnizca kamera doner; oyuncunun govdesi, yuruyus yonu ve bakis yonu degismez.
 * Birakildiginda kamera istege bagli olarak yumusakca oyuncunun yonune doner.
 */
public final class Freelook {
	public static volatile boolean active;
	public static float yaw;
	public static float pitch;
	static float sens = 1f;
	static float limit = 90f;
	static boolean invert;

	/** Birakinca yumusak donus suruyor mu. */
	static boolean returning;
	static long retStart;
	static final long RET_MS = 220L;

	private Freelook() {
	}

	static void start(float y, float p) {
		yaw = y;
		pitch = p;
		active = true;
		returning = false;
	}

	/** ease: true ise kamera oyuncuya yumusakca doner; false ise aninda. */
	static void stop(boolean ease) {
		active = false;
		if (ease) {
			returning = true;
			retStart = System.currentTimeMillis();
		} else {
			returning = false;
		}
	}

	/** Fare hareketi (vanilla ile ayni 0.15 carpani; vanilla fare hassasiyetini zaten dx icinde tasir). */
	public static void turn(double dx, double dy) {
		yaw += (float) dx * 0.15f * sens;
		float dp = (float) dy * 0.15f * sens * (invert ? -1f : 1f);
		pitch = Math.max(-limit, Math.min(limit, pitch + dp));
	}

	/** Donus bitti mi (her karede tick'te cagrilir). */
	static void tick() {
		if (returning && System.currentTimeMillis() - retStart >= RET_MS) returning = false;
	}

	private static float ease() {
		float e = Math.min(1f, Math.max(0f, (System.currentTimeMillis() - retStart) / (float) RET_MS));
		return e * e * (3f - 2f * e);
	}

	private static float wrap180(float d) {
		d %= 360f;
		if (d > 180f) d -= 360f;
		if (d < -180f) d += 360f;
		return d;
	}

	/** Kamera yaw'i: aktifken serbest yaw, donus sirasinda gecis, degilse oyuncu yaw'i. */
	public static float cameraYaw(float playerYaw) {
		if (active) return yaw;
		if (!returning) return playerYaw;
		return yaw + wrap180(playerYaw - yaw) * ease();
	}

	/** Kamera pitch'i: cameraYaw ile ayni mantik. */
	public static float cameraPitch(float playerPitch) {
		if (active) return pitch;
		if (!returning) return playerPitch;
		return pitch + (playerPitch - pitch) * ease();
	}
}
