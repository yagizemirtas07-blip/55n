package com.n55.menu;

/**
 * Canli gokyuzu dokularinin piksel uretecleri. Minecraft'a bagimli DEGIL (saf Java): dokular kutupsal gurultu
 * tablolarindan her guncellemede yeniden hesaplanir, boylece kara delik diski ve galaksi gercekten doner
 * (diferansiyel donus). Tablolar bir kez uretilir; guncelleme basina maliyet sabittir ve bellek tahsisi yoktur.
 */
final class SkyLive {
	private SkyLive() {
	}

	// ------------------------------------------------------------ gurultu yardimcilari

	private static float hash(int x, int y, int seed) {
		int n = x * 374761393 + y * 668265263 + seed * 1274126177;
		n = (n ^ (n >>> 13)) * 1274126177;
		n ^= n >>> 16;
		return (n & 0xFFFFFF) / (float) 0x1000000;
	}

	/** x ekseninde px periyotlu deger gurultusu. */
	private static float vn(float x, float y, int px, int seed) {
		int xi = (int) Math.floor(x);
		int yi = (int) Math.floor(y);
		float fx = x - xi;
		float fy = y - yi;
		fx = fx * fx * (3 - 2 * fx);
		fy = fy * fy * (3 - 2 * fy);
		int x0 = Math.floorMod(xi, px);
		int x1 = Math.floorMod(xi + 1, px);
		float a = hash(x0, yi, seed);
		float b = hash(x1, yi, seed);
		float c = hash(x0, yi + 1, seed);
		float d = hash(x1, yi + 1, seed);
		return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy;
	}

	private static float fbm(float x, float y, int px, int seed, int oct) {
		float sum = 0;
		float amp = 0.5f;
		float norm = 0;
		int p = px;
		for (int i = 0; i < oct; i++) {
			sum += amp * vn(x, y, p, seed + i * 31);
			norm += amp;
			x *= 2;
			y *= 2;
			p *= 2;
			amp *= 0.5f;
		}
		return sum / norm;
	}

	private static float sm(float a, float b, float x) {
		float t = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
		return t * t * (3 - 2 * t);
	}

	private static final float TAU = (float) (Math.PI * 2);

	// ------------------------------------------------------------ renk

	/** 256 girisli renk tablosu: koyu dis renk -> dis renk -> ic renk -> sicak beyaz. */
	static void palette(int[] lut, int c0, int c1) {
		int[] stops = {scale(c0, 0.30f), c0, c1, mix(c1, 0xFFFFFF, 0.55f), 0xFFF4F8FF};
		float[] pos = {0f, 0.32f, 0.58f, 0.82f, 1f};
		for (int i = 0; i < 256; i++) {
			float u = i / 255f;
			int k = 0;
			while (k < pos.length - 2 && u > pos[k + 1]) k++;
			float f = (u - pos[k]) / (pos[k + 1] - pos[k]);
			lut[i] = mix(stops[k], stops[k + 1], f);
		}
	}

	private static int scale(int c, float f) {
		int r = (int) (((c >> 16) & 255) * f);
		int g = (int) (((c >> 8) & 255) * f);
		int b = (int) ((c & 255) * f);
		return (r << 16) | (g << 8) | b;
	}

	static int mix(int a, int b, float t) {
		t = Math.max(0f, Math.min(1f, t));
		int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
		int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
		int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
		return (r << 16) | (g << 8) | bl;
	}

	// ------------------------------------------------------------ kara delik

	static final class BlackHole {
		static final int N = 256;
		/** Dokunun yaricapi (olay ufku yaricapi biriminde). */
		static final float EXT = 6.2f;
		static final float RIN = 1.6f;
		static final float ROUT = 5.2f;
		private static final int RN = 96;
		private static final int AN = 256;
		private static final float K = 0.32f; // disk egimi (kenardan bakis)

		private final float[] gas = new float[RN * AN];
		private final float[] omega = new float[RN]; // indeks/saniye
		private final short[] dR = new short[N * N];
		private final float[] dPhi = new float[N * N];
		private final float[] dW = new float[N * N];
		private final short[] lR = new short[N * N];
		private final float[] lPhi = new float[N * N];
		private final float[] lW = new float[N * N];
		private final float[] ringW = new float[N * N];
		private final float[] shadow = new float[N * N];
		private final boolean[] front = new boolean[N * N];
		final int[] out = new int[N * N];
		private final int[] pal = new int[256];

		BlackHole() {
			for (int r = 0; r < RN; r++) {
				float rho = RIN + (ROUT - RIN) * r / (RN - 1f);
				// Kepler benzeri: ic kisim hizli doner
				omega[r] = (float) (1.15 * Math.pow(rho / RIN, -1.5)) / TAU * AN;
				for (int a = 0; a < AN; a++) {
					float ang = a / (float) AN;
					float lnr = (float) Math.log(rho);
					// spiral akim: aci + log(r) kaymasi
					float sa = ang * 6f + lnr * 3.1f;
					float g1 = fbm(sa, rho * 3.4f, 6, 11, 4);
					float g2 = fbm(ang * 18f + lnr * 5f, rho * 9f, 18, 29, 3);
					float streak = sm(0.45f, 0.8f, g1) * (0.6f + 0.8f * g2);
					gas[r * AN + a] = Math.max(0f, Math.min(1f, 0.15f + streak * 0.95f));
				}
			}
			for (int j = 0; j < N; j++) {
				for (int i = 0; i < N; i++) {
					int p = j * N + i;
					float x = (i + 0.5f - N / 2f) / (N / 2f) * EXT;
					float y = (j + 0.5f - N / 2f) / (N / 2f) * EXT;
					float s = (float) Math.hypot(x, y);
					front[p] = y > 0;
					// dogrudan disk goruntusu
					float yy = y / K;
					float rho = (float) Math.hypot(x, yy);
					float phi = (float) Math.atan2(yy, x);
					if (rho >= RIN && rho <= ROUT + 0.2f) {
						float ir = (float) Math.pow(RIN / rho, 1.45);
						ir *= sm(RIN, RIN + 0.3f, rho) * (1f - sm(ROUT - 1.6f, ROUT + 0.2f, rho));
						float dop = 1f + 0.42f * (float) -Math.cos(phi);
						dW[p] = ir * Math.max(0.4f, dop) * 2.1f;
						dR[p] = (short) Math.max(0, Math.min(RN - 1, (int) ((rho - RIN) / (ROUT - RIN) * (RN - 1))));
						dPhi[p] = phi / TAU * AN;
					} else {
						dR[p] = -1;
					}
					// mercekli (ustten/alttan bukulen) goruntu
					if (s > 1.12f) {
						float psi = (float) Math.atan2(y, x);
						float rl = RIN + (s - 1.2f) * 0.7f;
						float w = (float) Math.exp(-(s - 1.2f) * 0.8f) * sm(1.12f, 1.3f, s) * (1f - sm(4.0f, 5.6f, s));
						w *= 0.3f + 0.7f * Math.abs((float) Math.sin(psi));
						if (y > 0) w *= 0.55f;
						float dop = 1f + 0.42f * (float) -Math.cos(psi);
						lW[p] = w * Math.max(0.4f, dop) * 2.6f;
						lR[p] = (short) Math.max(0, Math.min(RN - 1, (int) ((rl - RIN) / (ROUT - RIN) * (RN - 1))));
						lPhi[p] = (psi + 3.1416f) / TAU * AN;
					} else {
						lR[p] = -1;
					}
					float d = (s - 1.24f) / 0.045f;
					float d2 = (s - 1.24f) / 0.22f;
					ringW[p] = (float) (Math.exp(-d * d) * 1.0 + Math.exp(-d2 * d2) * 0.28) * (s > 1.05f ? 1f : sm(0.95f, 1.05f, s));
					shadow[p] = 1f - sm(1.13f, 1.23f, s);
				}
			}
		}

		private float gas(int r, float af) {
			int a0 = (int) Math.floor(af);
			float f = af - a0;
			int i0 = a0 & (AN - 1);
			int i1 = (a0 + 1) & (AN - 1);
			float v0 = gas[r * AN + i0];
			float v1 = gas[r * AN + i1];
			return v0 + (v1 - v0) * f;
		}

		/**
		 * Dokuyu t saniyesindeki duruma gore yeniden hesaplar.
		 * @param c0 dis renk, c1 ic renk (RGB)
		 */
		void render(float t, float bright, float ringI, float haloI, boolean disk, boolean ring, int c0, int c1) {
			palette(pal, c0, c1);
			float pulse = 0.88f + 0.12f * (float) Math.sin(t * 1.3f) + 0.05f * (float) Math.sin(t * 3.1f + 1f);
			for (int p = 0; p < N * N; p++) {
				float pr = 0, pg = 0, pb = 0, pa = 0; // on-carpilmis birikim
				// 1) mercekli goruntu (arkadaki diskin ustten bukulmus hali)
				if (disk && lR[p] >= 0 && lW[p] > 0.004f) {
					float g = gas(lR[p], lPhi[p] - omega[lR[p]] * t);
					float in = lW[p] * (0.3f + 1.0f * g) * bright * pulse;
					int c = pal[Math.min(255, (int) (in * 255f))];
					float a = Math.min(1f, in * 1.1f);
					pr = ((c >> 16) & 255) / 255f * a;
					pg = ((c >> 8) & 255) / 255f * a;
					pb = (c & 255) / 255f * a;
					pa = a;
				}
				// 2) arka disk (yalniz ufkun arkasinda kalan kisim; golge sonradan ustunu kapatir)
				if (disk && !front[p] && dR[p] >= 0) {
					float g = gas(dR[p], dPhi[p] - omega[dR[p]] * t);
					float in = dW[p] * (0.25f + 1.05f * g) * bright * pulse;
					int c = pal[Math.min(255, (int) (in * 255f))];
					float a = Math.min(1f, in * 1.1f);
					float k = 1f - a;
					pr = ((c >> 16) & 255) / 255f * a + pr * k;
					pg = ((c >> 8) & 255) / 255f * a + pg * k;
					pb = (c & 255) / 255f * a + pb * k;
					pa = a + pa * k;
				}
				// 3) olay ufku (tam siyah)
				float sh = shadow[p];
				if (sh > 0f) {
					pr *= 1f - sh;
					pg *= 1f - sh;
					pb *= 1f - sh;
					pa = sh + pa * (1f - sh);
				}
				// 4) foton halkasi
				if (ring) {
					float rw = ringW[p] * ringI * bright * (0.9f + 0.1f * pulse);
					if (rw > 0.004f) {
						float a = Math.min(1f, rw);
						float k = 1f - a;
						pr = 1.0f * a + pr * k;
						pg = 0.93f * a + pg * k;
						pb = 0.82f * a + pb * k;
						pa = a + pa * k;
					}
				}
				// 5) on disk (ufkun onunden gecer)
				if (disk && front[p] && dR[p] >= 0) {
					float g = gas(dR[p], dPhi[p] - omega[dR[p]] * t);
					float in = dW[p] * (0.25f + 1.05f * g) * bright * pulse;
					int c = pal[Math.min(255, (int) (in * 255f))];
					float a = Math.min(1f, in * 1.15f);
					float k = 1f - a;
					pr = ((c >> 16) & 255) / 255f * a + pr * k;
					pg = ((c >> 8) & 255) / 255f * a + pg * k;
					pb = (c & 255) / 255f * a + pb * k;
					pa = a + pa * k;
				}
				if (pa < 0.004f) {
					out[p] = 0;
				} else {
					int a8 = Math.min(255, (int) (pa * 255f));
					int r8 = Math.min(255, (int) (pr / pa * 255f));
					int g8 = Math.min(255, (int) (pg / pa * 255f));
					int b8 = Math.min(255, (int) (pb / pa * 255f));
					out[p] = (a8 << 24) | (r8 << 16) | (g8 << 8) | b8;
				}
			}
		}
	}

	// ------------------------------------------------------------ galaksi

	static final class Galaxy {
		static final int N = 192;
		private static final int RN = 64;
		private static final int AN = 256;
		private final float[] clump = new float[RN * AN];
		private final float[] omega = new float[RN];
		private final float[] rho = new float[N * N];
		private final float[] theta = new float[N * N];
		private final short[] ridx = new short[N * N];
		private final float[] lnr = new float[N * N];
		private final float[] cosT = new float[1024];
		final int[] out = new int[N * N];

		Galaxy() {
			for (int i = 0; i < 1024; i++) cosT[i] = (float) Math.cos(i * TAU / 1024f);
			for (int r = 0; r < RN; r++) {
				float rr = (r + 0.5f) / RN;
				omega[r] = 0.42f / (0.12f + rr) / TAU * AN; // diferansiyel donus
				for (int a = 0; a < AN; a++) {
					float ang = a / (float) AN;
					float n1 = fbm(ang * 10f, rr * 12f, 10, 5, 4);
					float n2 = fbm(ang * 26f, rr * 30f, 26, 17, 3);
					clump[r * AN + a] = Math.max(0f, Math.min(1f, (n1 - 0.25f) * 1.6f * (0.6f + 0.8f * n2)));
				}
			}
			float ca = (float) Math.cos(-0.4);
			float sa = (float) Math.sin(-0.4);
			for (int j = 0; j < N; j++) {
				for (int i = 0; i < N; i++) {
					int p = j * N + i;
					float x = (i + 0.5f - N / 2f) / (N / 2f);
					float y = (j + 0.5f - N / 2f) / (N / 2f);
					float xr = x * ca - y * sa;
					float yr = (x * sa + y * ca) / 0.56f;
					float r = (float) Math.hypot(xr, yr);
					rho[p] = r;
					theta[p] = (float) Math.atan2(yr, xr);
					ridx[p] = (short) Math.max(0, Math.min(RN - 1, (int) (r * RN)));
					lnr[p] = (float) Math.log(r + 0.08f);
				}
			}
		}

		private float cos(float a) {
			int i = (int) (a * (1024f / TAU));
			return cosT[i & 1023];
		}

		private float clumpAt(int r, float af) {
			int a0 = (int) Math.floor(af);
			float f = af - a0;
			float v0 = clump[r * AN + (a0 & (AN - 1))];
			float v1 = clump[r * AN + ((a0 + 1) & (AN - 1))];
			return v0 + (v1 - v0) * f;
		}

		/** @param t donus zamani (saniye, yavas desen donusu), tc ayni zaman, gaz/yildiz kumeleri daha hizli akar. */
		void render(float t, float bright) {
			float pattern = t * 0.16f;
			for (int p = 0; p < N * N; p++) {
				float r = rho[p];
				if (r >= 1f) {
					out[p] = 0;
					continue;
				}
				float th = theta[p];
				float ph = 2f * (th - pattern) - 6.2f * lnr[p];
				float arm = 0.5f + 0.5f * cos(ph);
				float armS = arm * arm * (0.4f + 0.6f * arm);
				float g = clumpAt(ridx[p], th / TAU * AN - omega[ridx[p]] * t);
				float disk = (float) Math.exp(-r * 2.7f);
				float rb = r / 0.14f;
				float bulge = (float) Math.exp(-rb * rb) * 1.35f + (float) Math.exp(-r / 0.3f) * 0.28f;
				float dens = bulge + disk * (0.16f + 1.25f * armS * (0.5f + 0.95f * g));
				float lane = 0.5f + 0.5f * cos(ph + 1.15f);
				lane = lane * lane * lane * lane;
				dens *= 1f - 0.62f * lane * sm(0.1f, 0.38f, r) * (1f - sm(0.55f, 0.9f, r)) * (0.45f + g);
				dens *= 1f - sm(0.72f, 1f, r);
				dens *= bright;
				float core = Math.min(1f, bulge * 0.9f);
				int col = mix(0x86A8FF, 0xFFE3B4, core);
				float hii = sm(0.62f, 0.9f, g) * armS * (1f - core);
				col = mix(col, 0xFF7CC4, hii * 0.7f);
				col = mix(col, 0xFFFFFF, Math.min(1f, core * 0.9f));
				int a8 = Math.max(0, Math.min(255, (int) (dens * 255f)));
				out[p] = a8 == 0 ? 0 : (a8 << 24) | col;
			}
		}
	}
}
