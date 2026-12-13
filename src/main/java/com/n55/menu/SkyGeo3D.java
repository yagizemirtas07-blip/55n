package com.n55.menu;

/**
 * Kara delik ve galaksinin 3D geometrisi (saf Java, Minecraft'a bagli degil).
 * Parcaciklar dunyada 3D konumludur; SkyProj ile perspektif projeksiyonla ekrana alinir.
 * Ciktilar: out[] icinde 5'li kayitlar: sx, sy, derinlik, parlaklik, renk karisimi (0..1).
 */
final class SkyGeo3D {
	private SkyGeo3D() {
	}

	static final double FAR_BH = 1000.0;
	static final double FAR_GAL = 5000.0;

	/** Kara delik ekran yaricapi (piksel) ve merkezi; blackHole() cagrisindan sonra okunur. */
	static double bhCx;
	static double bhCy;
	static double bhR;

	static float hash(int n) {
		n = (n << 13) ^ n;
		n = n * (n * n * 15731 + 789221) + 1376312589;
		return (n & 0x7fffffff) / (float) 0x7fffffff;
	}

	static double[] dirVec(double yawDeg, double altDeg) {
		double y = Math.toRadians(yawDeg);
		double a = Math.toRadians(altDeg);
		return new double[] {-Math.sin(y) * Math.cos(a), Math.sin(a), Math.cos(y) * Math.cos(a)};
	}

	static double[] cross(double[] a, double[] b) {
		return new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
	}

	static double[] norm(double[] a) {
		double l = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
		return new double[] {a[0] / l, a[1] / l, a[2] / l};
	}

	/** N'e dik iki birim vektor (disk ekseni). */
	static double[][] basis(double[] n) {
		double[] a = Math.abs(n[2]) < 0.9 ? new double[] {0, 0, 1} : new double[] {1, 0, 0};
		double[] e1 = norm(cross(n, a));
		double[] e2 = cross(n, e1);
		return new double[][] {e1, e2};
	}

	/**
	 * Kara delik: donen akresyon diski (on ve arka), foton halkasi. Golge (siyah daire) bhCx/bhCy/bhR'de.
	 * @return yazilan kayit sayisi
	 */
	static int blackHole(float[] out, int maxRec, int sw, int sh, double ex, double ey, double ez,
						 double yaw, double alt, double size, double t, double speed, int n) {
		double[] dir = dirVec(yaw, alt);
		double[] B = {dir[0] * FAR_BH, dir[1] * FAR_BH, dir[2] * FAR_BH};
		double shadowR = 125.0 * size;
		double rIn = shadowR * 1.25;
		double rOut = shadowR * 2.6;
		double[] N = norm(new double[] {0.15, 1.0, 0.1});
		double[][] eb = basis(N);
		double[] e1 = eb[0];
		double[] e2 = eb[1];
		double[] view = norm(new double[] {B[0] - ex, B[1] - ey, B[2] - ez});
		double[][] ev = basis(view);
		double[] ex2 = ev[0];
		double[] ey2 = ev[1];
		int k = 0;
		// merkez ve golge
		double[] cp = SkyProj.project(B[0] - ex, B[1] - ey, B[2] - ez);
		if (cp == null) return 0;
		bhCx = cp[0];
		bhCy = cp[1];
		double[] edge = SkyProj.project(B[0] - ex + ex2[0] * shadowR, B[1] - ey + ex2[1] * shadowR, B[2] - ez + ex2[2] * shadowR);
		bhR = edge == null ? 0 : Math.abs(edge[0] - cp[0]);
		double depthC = cp[2];
		// disk parcaciklari
		for (int i = 0; i < n && k < maxRec; i++) {
			double h1 = hash(i * 3 + 1);
			double h2 = hash(i * 7 + 5);
			double rr = rIn + (rOut - rIn) * Math.pow(h1, 0.8);
			double th0 = h2 * Math.PI * 2;
			double w = 0.9 * Math.pow(rIn / rr, 1.5) * speed;
			double th = th0 + w * t;
			double c = Math.cos(th), s = Math.sin(th);
			double px = B[0] + rr * (c * e1[0] + s * e2[0]);
			double py = B[1] + rr * (c * e1[1] + s * e2[1]);
			double pz = B[2] + rr * (c * e1[2] + s * e2[2]);
			double[] p = SkyProj.project(px - ex, py - ey, pz - ez);
			if (p == null || p[0] < -4 || p[0] > sw + 4 || p[1] < -4 || p[1] > sh + 4) continue;
			// arka disk, golgenin arkasinda kalirsa gizlenir
			double dx = p[0] - cp[0], dy = p[1] - cp[1];
			boolean behind = p[2] > depthC;
			if (behind && dx * dx + dy * dy < bhR * bhR) continue;
			// Doppler: tanjant vektorunun kamera sagina iz dusumu
			double[] T = {-s * e1[0] + c * e2[0], -s * e1[1] + c * e2[1], -s * e1[2] + c * e2[2]};
			double dop = 1.0 + 0.55 * (T[0] * SkyProj.R[0] + T[1] * SkyProj.R[1] + T[2] * SkyProj.R[2]);
			dop = Math.max(0.25, Math.min(1.8, dop));
			float inten = (float) (Math.pow(rIn / rr, 1.6) * dop * (behind ? 0.6 : 1.0));
			float mix = (float) ((rr - rIn) / (rOut - rIn));
			int b = k * 5;
			out[b] = (float) p[0];
			out[b + 1] = (float) p[1];
			out[b + 2] = (float) p[2];
			out[b + 3] = Math.min(1f, inten);
			out[b + 4] = mix;
			k++;
		}
		// foton halkasi: golgenin hemen disinda, bakis duzlemine dik cember
		int ringN = 260;
		for (int j = 0; j < ringN && k < maxRec; j++) {
			double phi = j / (double) ringN * Math.PI * 2;
			double rr = shadowR * 1.04;
			double px = B[0] + rr * (Math.cos(phi) * ex2[0] + Math.sin(phi) * ey2[0]);
			double py = B[1] + rr * (Math.cos(phi) * ex2[1] + Math.sin(phi) * ey2[1]);
			double pz = B[2] + rr * (Math.cos(phi) * ex2[2] + Math.sin(phi) * ey2[2]);
			double[] p = SkyProj.project(px - ex, py - ey, pz - ez);
			if (p == null) continue;
			int b = k * 5;
			out[b] = (float) p[0];
			out[b + 1] = (float) p[1];
			out[b + 2] = (float) p[2];
			out[b + 3] = 1f;
			out[b + 4] = -1f; // -1: foton halkasi (renk: beyaz-amber)
			k++;
		}
		return k;
	}

	/**
	 * Spiral galaksi: 3D diskte iki kollu yildizlar, diferansiyel donus, kalin olmayan bir z dagilimi.
	 * Bulge (merkez) cagiran tarafta glow ile cizilir.
	 */
	static int galaxy(float[] out, int maxRec, int sw, int sh, double ex, double ey, double ez,
					  double yaw, double alt, double size, double t, double speed, int n) {
		double[] dir = dirVec(yaw, alt);
		double R = 2300.0 * size;
		double[] B = {dir[0] * FAR_GAL, dir[1] * FAR_GAL, dir[2] * FAR_GAL};
		double[] N = norm(new double[] {0.1, 1.0, 0.05});
		double[][] eb = basis(N);
		double[] e1 = eb[0];
		double[] e2 = eb[1];
		int k = 0;
		for (int i = 0; i < n && k < maxRec; i++) {
			double h1 = hash(i * 11 + 2);
			double h2 = hash(i * 13 + 7);
			double h3 = hash(i * 17 + 3);
			double h4 = hash(i * 19 + 9);
			double u = Math.pow(h1, 0.6);
			double r = R * (0.03 + 0.97 * u);
			double rn = r / R;
			int arm = i & 1;
			double phiArm = arm * Math.PI + 2.6 * Math.log(rn + 0.08) + (h3 - 0.5) * 0.7;
			double w = 0.08 * Math.pow(0.25 * R / Math.max(r, 1e-3), 0.8) * speed;
			double th = phiArm + w * t + h2 * 0.0;
			double c = Math.cos(th), s = Math.sin(th);
			double z = (h4 - 0.5) * 0.05 * R * (1.0 - rn);
			double px = B[0] + r * (c * e1[0] + s * e2[0]) + z * N[0];
			double py = B[1] + r * (c * e1[1] + s * e2[1]) + z * N[1];
			double pz = B[2] + r * (c * e1[2] + s * e2[2]) + z * N[2];
			double[] p = SkyProj.project(px - ex, py - ey, pz - ez);
			if (p == null || p[0] < -4 || p[0] > sw + 4 || p[1] < -4 || p[1] > sh + 4) continue;
			double arms = 0.5 + 0.5 * Math.cos(2 * (phiArm - 2.6 * Math.log(rn + 0.08)));
			float inten = (float) ((0.25 + 0.75 * arms) * Math.pow(1.0 - rn, 1.1) * (0.7 + 0.5 * h4));
			int b = k * 5;
			out[b] = (float) p[0];
			out[b + 1] = (float) p[1];
			out[b + 2] = (float) p[2];
			out[b + 3] = Math.min(1f, inten);
			out[b + 4] = (float) (1.0 - rn); // 1: merkez (sicak), 0: kenar (mavi)
			k++;
		}
		return k;
	}
}
