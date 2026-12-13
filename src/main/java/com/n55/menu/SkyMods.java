package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * Gokyuzu Efektleri: yerel, yalnizca gorsel. Bilgi gostermez, dunyadan veri okumaz (sadece bakis acisi ve
 * gunun saati). Ekran uzerine cizilen bir katmandir: yukari bakinca belirir, asagi bakinca solar.
 */
final class SkyMods {
	private SkyMods() {
	}

	static final String[] COLORS = {"Tema", "Mavi", "Mor", "Yeşil", "Amber", "Beyaz", "Kırmızı"};
	private static final int[] RGB = {0, 0x4D9BFF, 0xB47CFF, 0x4CE0A0, 0xFFA23D, 0xFFFFFF, 0xFF5566};

	static int color(int pick) {
		return pick <= 0 || pick >= RGB.length ? Theme.accent() : 0xFF000000 | RGB[pick];
	}

	// ---- gokyuzu maskesi -----------------------------------------------------------
	// Panorama onbellegi: gokyuzu bilgisi EKRANA degil BAKIS YONUNE (yaw/pitch izgarasi) kaydedilir.
	// Kamera donunce onceden hesaplanmis yonler aninda kullanilir (gecikme yok); sadece yeni yonler isin atar.
	// Oyuncu 1.5 blok hareket edince onbellek gecersiz olur. Kenarlar bilineer yumusatilir.
	private static final int CELL = 8;
	private static final int PY = 180; // 2 derece
	private static final int PP = 90;
	private static final byte[] panoVal = new byte[PY * PP];
	private static final int[] panoEpoch = new int[PY * PP];
	private static final long[] panoTime = new long[PY * PP];
	private static int epoch = 1;
	private static net.minecraft.util.math.Vec3d epochEye = net.minecraft.util.math.Vec3d.ZERO;
	private static boolean masking;
	/** Olculen: gokyuzu efektlerinin kare basina ortalama CPU suresi (ms, ussel ortalama). */
	static volatile double costMs;
	private static int gw;
	private static int gh;
	private static float[] cov = new float[0];

	static void updateMask(MinecraftClient mc, int w, int h) {
		var player = mc.player;
		var world = mc.world;
		if (player == null || world == null) return;
		var eye = player.getEyePos();
		if (eye.squaredDistanceTo(epochEye) > 2.25) {
			epoch++;
			epochEye = eye;
		}
		int nw = (w + CELL - 1) / CELL;
		int nh = (h + CELL - 1) / CELL;
		if (nw != gw || nh != gh || cov.length != nw * nh) {
			gw = nw;
			gh = nh;
			cov = new float[nw * nh];
		}
		var cam = mc.gameRenderer.getCamera();
		double yaw = Math.toRadians(cam.getYaw());
		double pitch = Math.toRadians(cam.getPitch());
		double cp = Math.cos(pitch);
		double fx = -Math.sin(yaw) * cp;
		double fy = -Math.sin(pitch);
		double fz = Math.cos(yaw) * cp;
		double rx = -Math.cos(yaw);
		double rz = -Math.sin(yaw);
		double ux = -rz * fy;
		double uy = rz * fx - rx * fz;
		double uz = rx * fy;
		double tanY = Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2.0);
		double tanX = tanY * w / (double) h;
		long now = System.currentTimeMillis();
		long deadline = System.nanoTime() + 1_500_000L;
		int rays = 0;
		// merkezden disa dogru degil, basit sirayla; butce dolunca kalanlar sonraki kareye
		for (int idx = 0; idx < gw * gh; idx++) {
			int cx = idx % gw;
			int cy = idx / gw;
			double nx = ((cx + 0.5) * CELL / w) * 2.0 - 1.0;
			double ny = 1.0 - ((cy + 0.5) * CELL / h) * 2.0;
			double dx = fx + rx * nx * tanX + ux * ny * tanY;
			double dy = fy + uy * ny * tanY;
			double dz = fz + rz * nx * tanX + uz * ny * tanY;
			double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
			double yawDeg = Math.toDegrees(Math.atan2(-dx, dz));
			double pitchDeg = Math.toDegrees(-Math.asin(Math.max(-1.0, Math.min(1.0, dy / len))));
			int yi = Math.floorMod((int) Math.floor((yawDeg + 180.0) / 2.0), PY);
			int pi = Math.max(0, Math.min(PP - 1, (int) Math.floor((pitchDeg + 90.0) / 2.0)));
			int pidx = pi * PY + yi;
			if (panoEpoch[pidx] != epoch || now - panoTime[pidx] > 1500L) {
				if (rays < 400 && System.nanoTime() < deadline) {
					double cyw = Math.toRadians(yi * 2.0 - 180.0 + 1.0);
					double cpt = Math.toRadians(pi * 2.0 - 90.0 + 1.0);
					double cpc = Math.cos(cpt);
					var dir = new net.minecraft.util.math.Vec3d(-Math.sin(cyw) * cpc, -Math.sin(cpt), Math.cos(cyw) * cpc);
					var end = eye.add(dir.multiply(96));
					var hit = world.raycast(new net.minecraft.world.RaycastContext(eye, end,
						net.minecraft.world.RaycastContext.ShapeType.COLLIDER, net.minecraft.world.RaycastContext.FluidHandling.NONE, player));
					panoVal[pidx] = (byte) (hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS ? 1 : 0);
					panoEpoch[pidx] = epoch;
					panoTime[pidx] = now;
					rays++;
				}
			}
			// hic hesaplanmamis yon: gokyuzu degil say (guvenli taraf)
			float target = panoEpoch[pidx] != 0 && panoVal[pidx] == 1 ? 1f : 0f;
			cov[idx] += (target - cov[idx]) * 0.5f;
		}
	}

	/** Hucre merkezindeki gokyuzu orani (komsularla yumusatilmis, 0..1). */
	private static float coverage(int cx, int cy) {
		if (!masking) return 1f;
		if (cx < 0 || cy < 0 || cx >= gw || cy >= gh) return 0f;
		float sum = cov[cy * gw + cx] * 4f;
		float n = 4f;
		if (cx > 0) { sum += cov[cy * gw + cx - 1]; n++; }
		if (cx < gw - 1) { sum += cov[cy * gw + cx + 1]; n++; }
		if (cy > 0) { sum += cov[(cy - 1) * gw + cx]; n++; }
		if (cy < gh - 1) { sum += cov[(cy + 1) * gw + cx]; n++; }
		return sum / n;
	}

	private static int scaleA(int col, float f) {
		int al = (int) (((col >>> 24) & 255) * f);
		return (Math.max(0, Math.min(255, al)) << 24) | (col & 0xFFFFFF);
	}

	private static void fill(DrawContext c, int x1, int y1, int x2, int y2, int col) {
		if (!masking) {
			c.fill(x1, y1, x2, y2, col);
			return;
		}
		for (int y = y1; y < y2; ) {
			int rowCell = Math.floorDiv(y, CELL);
			int ny = Math.min(y2, (rowCell + 1) * CELL);
			for (int x = x1; x < x2; ) {
				int cell = Math.floorDiv(x, CELL);
				int nx = Math.min(x2, (cell + 1) * CELL);
				float cv = coverage(cell, rowCell);
				if (cv > 0.06f) c.fill(x, y, nx, ny, scaleA(col, cv));
				x = nx;
			}
			y = ny;
		}
	}

	private static void disc(DrawContext c, int cx, int cy, int r, int color, int step) {
		if (r < 2) return;
		for (int dy = -r; dy <= r; dy += step) {
			int w = (int) Math.sqrt((double) r * r - (double) dy * dy);
			fill(c, cx - w, cy + dy, cx + w, cy + dy + step, color);
		}
	}

	private static void ring(DrawContext c, float cx, float cy, float r, int color) {
		int n = Math.max(48, (int) (r * 2.5f));
		for (int i = 0; i < n; i++) {
			double ang = i * Math.PI * 2.0 / n;
			int x = (int) (cx + Math.cos(ang) * r);
			int y = (int) (cy + Math.sin(ang) * r);
			fill(c, x, y, x + 2, y + 2, color);
		}
	}

	/** Maskeli doku cizimi: sadece gokyuzu hucrelerinde, esit orandaki hucreler birlestirilerek. */
	private static void tex(DrawContext c, net.minecraft.util.Identifier id, int x, int y, int w, int h, int tw, int th, int color) {
		if (w < 2 || h < 2 || ((color >>> 24) & 255) < 3) return;
		var pipe = net.minecraft.client.gl.RenderPipelines.GUI_TEXTURED;
		if (!masking) {
			c.drawTexture(pipe, id, x, y, 0f, 0f, w, h, tw, th, tw, th, color);
			return;
		}
		int cy0 = Math.floorDiv(Math.max(0, y), CELL);
		int cy1 = Math.floorDiv(y + h - 1, CELL);
		for (int cy = cy0; cy <= cy1; cy++) {
			int ry0 = Math.max(y, cy * CELL);
			int ry1 = Math.min(y + h, (cy + 1) * CELL);
			if (ry1 <= ry0) continue;
			int cx = Math.floorDiv(Math.max(0, x), CELL);
			int cxEnd = Math.floorDiv(x + w - 1, CELL);
			while (cx <= cxEnd) {
				int q = Math.round(coverage(cx, cy) * 5f);
				if (q <= 0) {
					cx++;
					continue;
				}
				int start = cx;
				while (cx + 1 <= cxEnd && Math.round(coverage(cx + 1, cy) * 5f) == q) cx++;
				int sx0 = Math.max(x, start * CELL);
				int sx1 = Math.min(x + w, (cx + 1) * CELL);
				cx++;
				if (sx1 <= sx0) continue;
				float u = (sx0 - x) * tw / (float) w;
				float v = (ry0 - y) * th / (float) h;
				int rw = Math.max(1, Math.round((sx1 - sx0) * tw / (float) w));
				int rh = Math.max(1, Math.round((ry1 - ry0) * th / (float) h));
				c.drawTexture(pipe, id, sx0, ry0, u, v, sx1 - sx0, ry1 - ry0, rw, rh, tw, th, scaleA(color, q / 5f));
			}
		}
	}

	private static void glow(DrawContext c, int cx, int cy, int rw, int rh, int color) {
		tex(c, SkyTex.GLOW, cx - rw, cy - rh, rw * 2, rh * 2, SkyTex.GL, SkyTex.GL, color);
	}

	private static float hash(int n) {
		int x = n * 0x9E3779B1;
		x ^= x >>> 15;
		x *= 0x85EBCA6B;
		x ^= x >>> 13;
		return (x & 0xFFFFFF) / (float) 0x1000000;
	}

	private static int a(int c, float alpha) {
		return Theme.alpha(c, Math.max(0, Math.min(255, (int) (255 * alpha))));
	}

	static final String[] IDS = {"sky_blackhole", "sky_aurora", "sky_stars", "sky_galaxy", "sky_nebula", "sky_meteor", "sky_shoot", "sky_dust", "sky_clouds"};

	static SkyMod[] createAll() {
		return new SkyMod[] {
			new SkyMod(0, "Kara Delik", "Gökyüzünde dönen ışık halkalı ve parçacıklı kara delik.", 2),
			new SkyMod(1, "Aurora", "Dalgalanan renkli ışık katmanları.", 3),
			new SkyMod(2, "Yıldız Alanı", "Üç katmanlı, derinlik hissi veren yıldızlar.", 5),
			new SkyMod(3, "Galaksi", "Dönen spiral kollu galaksi.", 0),
			new SkyMod(4, "Nebula", "Yumuşak renkli gaz bulutları.", 0),
			new SkyMod(5, "Meteor Yağmuru", "Çapraz geçen meteorlar.", 4),
			new SkyMod(6, "Kayan Yıldız", "Ara sıra geçen parlak kayan yıldızlar.", 5),
			new SkyMod(7, "Kozmik Toz", "Yavaşça süzülen ışıltılı toz zerreleri.", 5),
			new SkyMod(8, "Uzay Bulutları", "Geniş ve yumuşak uzay bulutları.", 1)
		};
	}

	static final class SkyMod extends Mod {
		final int kind;

		SkyMod(int kind, String name, String desc, int defColor) {
			super(IDS[kind], name, Cat.GOKYUZU, desc + " (Yalnızca görsel, yerel.)", false);
			this.kind = kind;
			addChoice("color", "Renk", COLORS, defColor);
			addNum("size", "Boyut", 20, 200, 10, 100, 0, "%");
			addNum("speed", "Hız", 0.2f, 3f, 0.1f, 1f, 1, "x");
			addNum("density", "Yoğunluk", 10, 200, 10, 100, 0, "%");
			addNum("bright", "Parlaklık", 20, 100, 5, 80, 0, "%");
			addNum("opacity", "Opaklık", 10, 100, 5, 70, 0, "%");
			if (kind == 0) {
				addChoice("color2", "Disk dış rengi", COLORS, 4);
				addNum("rot", "Disk dönüşü", -3f, 3f, 0.25f, 1f, 2, "x");
				addNum("ring", "Halka yoğunluğu", 0, 200, 10, 100, 0, "%");
				addNum("halo", "Halo parlaklığı", 0, 200, 10, 100, 0, "%");
				addBool("showdisk", "Akresyon diski", true);
				addBool("showring", "Foton halkası", true);
				addBool("showhalo", "Işık halesi", true);
			}
			addChoice("quality", "Kalite", new String[] {"Düşük", "Orta", "Yüksek"}, 1);
			addBool("anim", "Animasyon", true);
			addBool("lookup", "Sadece yukarı bakınca", true);
			addBool("night", "Sadece gece", false);
			opts.add(new Opt.Action("Önizleme", () -> MinecraftClient.getInstance().setScreen(new SkyPreviewScreen(this))));
		}

		@Override
		void overlay(DrawContext ctx, MinecraftClient mc) {
			if (mc.currentScreen != null || mc.player == null || mc.world == null) return;
			float g = 1f;
			if (flag("lookup")) g = Math.max(0f, Math.min(1f, (-mc.player.getPitch() - 5f) / 35f));
			if (flag("night")) {
				long t = mc.world.getTimeOfDay() % 24000L;
				float n = t >= 12800 && t <= 23200 ? 1f : (t > 11800 && t < 12800 ? (t - 11800) / 1000f : (t > 23200 && t < 24000 ? (24000 - t) / 800f : 0f));
				g *= n;
			}
			if (g < 0.02f) return;
			masking = true;
			try {
				paint(ctx, mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(), g);
			} finally {
				masking = false;
			}
		}

		/** Cizim: hem oyun icinde hem onizlemede kullanilir. g = 0..1 dis carpan. */
		void paint(DrawContext ctx, int w, int h, float g) {
			if (!SkyTex.ensure()) return;
			float t = (flag("anim") ? System.currentTimeMillis() % 3_600_000L : 0L) / 1000f * num("speed");
			int col = color(pick("color"));
			float al = num("opacity") / 100f * g * N55Config.I.skyOpacity;
			float br = num("bright") / 100f;
			float size = num("size") / 100f;
			float den = num("density") / 100f * N55Config.I.fxQuality * new float[] {0.5f, 1f, 1.5f}[Math.max(0, Math.min(2, pick("quality")))];
			switch (kind) {
				case 0 -> blackHole(ctx, w, h, t, this, col, al, br, size, den);
				case 1 -> aurora(ctx, w, h, t, col, al * br, den, size);
				case 2 -> stars(ctx, w, h, t, col, al * br, den, size);
				case 3 -> galaxy(ctx, w, h, t, col, al * br, den, size, pick("color") == 0);
				case 4 -> nebula(ctx, w, h, t, col, al * br, den, size, pick("color") == 0);
				case 5 -> meteors(ctx, w, h, t, col, al * br, den, size, 1.0f);
				case 6 -> meteors(ctx, w, h, t, col, al * br, den * 0.25f, size * 1.3f, 2.0f);
				case 7 -> dust(ctx, w, h, t, col, al * br, den, size);
				default -> clouds(ctx, w, h, t, col, al * br, size);
			}
		}
	}

	// ---------------------------------------------------------------- cizimler

	private static void stars(DrawContext c, int w, int h, float t, int col, float al, float den, float size) {
		int n = (int) (220 * den);
		int[] tints = {0xFFFFFFFF, 0xFFFFE9C4, 0xFFC4D8FF};
		for (int i = 0; i < n; i++) {
			float layer = 0.4f + hash(i * 7 + 1) * 0.6f; // derinlik: 0.4 uzak, 1 yakin
			float x = (hash(i * 3) * w + t * 6f * layer) % w;
			float y = hash(i * 5 + 2) * h * 0.85f;
			float tw = 0.55f + 0.45f * (float) Math.sin(t * (1.5f + hash(i + 9) * 2f) + i);
			int s = Math.max(1, Math.round(size * (layer > 0.85f ? 2f : 1f)));
			int px = (int) x;
			int py = (int) y;
			int tint = layer > 0.7f ? tints[i % 3] : col;
			fill(c, px, py, px + s, py + s, a(tint, al * tw * layer));
			if (layer > 0.93f) glow(c, px, py, 7, 7, a(tint, al * tw * 0.35f));
		}
	}

	private static void aurora(DrawContext c, int w, int h, float t, int col, float al, float den, float size) {
		int step = 5;
		int layers = Math.max(1, Math.min(3, Math.round(den * 2f)));
		for (int l = 0; l < layers; l++) {
			int shade = l == 0 ? col : Theme.lerp(col, 0xFF7B3DFF, 0.4f * l);
			for (int x = 0; x < w; x += step) {
				float wave = (float) (Math.sin(x * 0.012 + t * 0.6 + l * 1.7) + 0.6 * Math.sin(x * 0.03 - t * 0.9 + l));
				float top = h * (0.10f + 0.06f * l) + wave * 14f * size;
				float len = (h * 0.22f + 18f * (float) Math.sin(x * 0.02 + t * 0.4 + l)) * size;
				int segs = 7;
				for (int sgm = 0; sgm < segs; sgm++) {
					float f = sgm / (float) segs;
					float fade = (1f - f) * (1f - f);
					int y0 = (int) (top + len * f);
					int y1 = (int) (top + len * (f + 1f / segs)) + 1;
					fill(c, x, y0, x + step, y1, a(Theme.lerp(shade, 0xFFB47CFF, f * 0.7f), al * 0.55f * fade * (0.5f + 0.5f * (float) Math.sin(x * 0.11 + t * 0.7 + l))));
				}
			}
		}
	}

	private static int tint(boolean natural, int col, float a) {
		return natural ? a(0xFFFFFFFF, a) : a(Theme.lerp(0xFFFFFFFF, col, 0.75f), a);
	}

	private static void nebula(DrawContext c, int w, int h, float t, int col, float al, float den, float size, boolean natural) {
		int th = (int) (h * 0.75f * size);
		int tw = (int) (th * 2.1f);
		tw = Math.max(tw, w);
		float breathe = 0.85f + 0.15f * (float) Math.sin(t * 0.4f);
		// uc paralaks katmani: uzak/yavas, orta, yakin/hizli
		for (int l = 0; l < 3; l++) {
			float sc = 0.8f + l * 0.25f;
			int lw = (int) (tw * sc);
			int lh = (int) (th * sc);
			int off = (int) ((t * (2.5f + l * 3.5f) + l * 170f) % lw);
			float la = al * den * breathe * (l == 0 ? 0.55f : (l == 1 ? 0.7f : 0.45f));
			int y0 = (int) (-lh * 0.12f + l * 6f);
			for (int k = -1; k <= (w / lw) + 1; k++) {
				int x0 = k * lw - off;
				if (x0 > w || x0 + lw < 0) continue;
				tex(c, SkyTex.NEBULA, x0, y0, lw, lh, SkyTex.NW, SkyTex.NH, tint(natural, col, Math.min(1f, la)));
			}
		}
		// uzak yildiz kumeleri
		for (int k = 0; k < 4; k++) {
			float ccx = (hash(k * 31 + 1) * w + t * 1.2f) % w;
			float ccy = h * (0.08f + hash(k * 17) * 0.4f);
			int cnt = (int) (28 * den);
			for (int i = 0; i < cnt; i++) {
				float gx = (hash(k * 100 + i * 2) + hash(k * 100 + i * 2 + 1) + hash(k * 100 + i + 500) - 1.5f) * 34f * size;
				float gy = (hash(k * 200 + i * 3) + hash(k * 200 + i * 3 + 1) - 1f) * 20f * size;
				float tw2 = 0.5f + 0.5f * (float) Math.sin(t * 1.7f + i * 2.1f + k);
				fill(c, (int) (ccx + gx), (int) (ccy + gy), (int) (ccx + gx) + 1, (int) (ccy + gy) + 1, a(0xFFFFFFFF, al * (0.35f + 0.5f * tw2)));
			}
			glow(c, (int) ccx, (int) ccy, 26, 16, a(0xFFB8C8FF, al * 0.18f));
		}
		// hareketli kozmik toz
		dust(c, w, h, t, col, al * 0.5f, den * 0.8f, size);
	}

	private static void clouds(DrawContext c, int w, int h, float t, int col, float al, float size) {
		int th = (int) (h * 0.55f * size);
		int tw = (int) (th * 2.4f);
		tw = Math.max(tw, w);
		for (int l = 0; l < 2; l++) {
			int lw = (int) (tw * (1f + l * 0.35f));
			int lh = (int) (th * (1f + l * 0.35f));
			int off = (int) ((t * (3f + l * 5f) + l * 90f) % lw);
			for (int k = -1; k <= (w / lw) + 1; k++) {
				int x0 = k * lw - off;
				if (x0 > w || x0 + lw < 0) continue;
				tex(c, SkyTex.CLOUD, x0, (int) (h * 0.02f + l * 14), lw, lh, SkyTex.NW, SkyTex.NH,
					tint(false, col, Math.min(1f, al * (l == 0 ? 0.6f : 0.4f))));
			}
		}
	}

	private static void galaxy(DrawContext c, int w, int h, float t, int col, float al, float den, float size, boolean natural) {
		int s = (int) (Math.min(w, h) * 0.95f * size);
		int cx = w / 2;
		int cy = (int) (h * 0.30f);
		float pulse = 0.9f + 0.1f * (float) Math.sin(t * 0.5f);
		glow(c, cx, cy, s / 2, (int) (s * 0.3f), tint(false, col, Math.min(1f, al * 0.35f * pulse)));
		tex(c, SkyTex.GALAXY, cx - s / 2, cy - s / 2, s, s, SkyTex.GS, SkyTex.GS, tint(natural, col, Math.min(1f, al * pulse)));
		// uzerine hareketli yildizlar
		int n = (int) (90 * den);
		for (int i = 0; i < n; i++) {
			float ang = hash(i * 3) * 6.2832f + t * 0.05f;
			float r = (float) Math.pow(hash(i * 5 + 1), 0.6f) * s * 0.45f;
			int x = (int) (cx + Math.cos(ang) * r);
			int y = (int) (cy + Math.sin(ang) * r * 0.55f);
			float tw = 0.5f + 0.5f * (float) Math.sin(t * 2f + i);
			fill(c, x, y, x + 1, y + 1, a(0xFFFFFFFF, al * tw));
		}
	}

	private static void blobs(DrawContext c, int w, int h, float t, int col, float al, float den, float size, int count, int baseR) {
		int n = Math.max(1, (int) (count * den));
		for (int i = 0; i < n; i++) {
			float x = (hash(i * 11) * w + t * (3f + hash(i) * 4f)) % (w + 120f) - 60f;
			float y = h * (0.05f + hash(i * 13) * 0.4f) + 8f * (float) Math.sin(t * 0.3 + i);
			float r = baseR * size * (3f + hash(i * 17) * 3f);
			int cc = i % 2 == 0 ? col : Theme.lerp(col, 0xFF7B3DFF, 0.5f);
			for (int k = 3; k >= 1; k--) {
				disc(c, (int) x, (int) y, (int) (r * k / 3f), a(cc, al * (4 - k) * 0.4f), 4);
			}
		}
	}

	private static void meteors(DrawContext c, int w, int h, float t, int col, float al, float den, float size, float spd) {
		int n = Math.max(1, (int) (6 * den));
		for (int i = 0; i < n; i++) {
			float period = 3.5f + hash(i * 5) * 4f;
			float ph = ((t * spd + hash(i) * 20f) % period) / period;
			if (ph > 0.35f) continue;
			float p = ph / 0.35f;
			float sx = hash(i * 7 + (int) ((t * spd + hash(i) * 20f) / period)) * w * 0.9f + w * 0.1f;
			float sy = hash(i * 9) * h * 0.2f;
			float x = sx - p * w * 0.45f;
			float y = sy + p * h * 0.4f;
			int tail = Math.round(22 * size);
			glow(c, (int) x, (int) y, 9, 9, a(col, al * (1f - p * 0.5f) * 0.6f));
			for (int k = 0; k < tail; k++) {
				float f = 1f - k / (float) tail;
				fill(c, (int) (x + k * 3f), (int) (y - k * 1.8f), (int) (x + k * 3f) + 2, (int) (y - k * 1.8f) + 2,
					a(k == 0 ? 0xFFFFFFFF : col, al * f * (1f - p * 0.5f)));
			}
		}
	}

	private static void dust(DrawContext c, int w, int h, float t, int col, float al, float den, float size) {
		int n = (int) (90 * den);
		for (int i = 0; i < n; i++) {
			float x = (hash(i * 3) * w + t * 4f * (0.3f + hash(i))) % w;
			float y = (hash(i * 5) * h * 0.7f + (float) Math.sin(t * 0.5 + i) * 6f);
			float tw = 0.4f + 0.6f * (float) Math.sin(t * 2 + i * 1.3f) * (float) Math.sin(t * 2 + i * 1.3f);
			int s = Math.max(1, Math.round(size));
			fill(c, (int) x, (int) y, (int) x + s, (int) y + s, a(col, al * tw));
		}
	}

	private static void blackHole(DrawContext c, int w, int h, float t, SkyMod m, int col, float al, float br, float size, float den) {
		float cx = w * 0.5f;
		float cy = h * 0.24f;
		float r = Math.min(w, h) * 0.06f * size;
		int col2 = color(m.pick("color2"));
		float rot = m.num("rot");
		float ringI = m.num("ring") / 100f;
		float haloI = m.num("halo") / 100f;
		if (m.flag("showhalo")) {
			glow(c, (int) cx, (int) cy, (int) (r * 7.5f), (int) (r * 7.5f), a(col, Math.min(1f, al * br * haloI * 0.55f)));
			glow(c, (int) cx, (int) cy, (int) (r * 4.2f), (int) (r * 4.2f), a(Theme.lerp(col, col2, 0.5f), Math.min(1f, al * br * haloI * 0.45f)));
		}
		if (m.flag("showdisk")) {
			// ince, genis enerji diski parlamasi (arkadan)
			glow(c, (int) cx, (int) cy, (int) (r * 6.4f), (int) (r * 1.1f), a(col2, Math.min(1f, al * br * 0.9f)));
			glow(c, (int) cx, (int) cy, (int) (r * 4.0f), (int) (r * 0.6f), a(0xFFFFFFFF, Math.min(1f, al * br * 0.7f)));
		}
		int n = (int) (260 * den);
		boolean disk = m.flag("showdisk");
		// arka disk (olay ufkunun arkasinda)
		if (disk) {
			for (int i = 0; i < n; i++) {
				float k = hash(i);
				float rr = r * (1.4f + k * 2.6f);
				float ang = hash(i + 77) * 6.2832f + t * rot * (1.6f / (0.5f + k * 2f));
				float sy = (float) Math.sin(ang);
				if (sy > 0) continue;
				float x = cx + (float) Math.cos(ang) * rr;
				float y = cy + sy * rr * 0.28f;
				fill(c, (int) x, (int) y, (int) x + 1, (int) y + 1, a(Theme.lerp(col2, col, k), al * br * (1f - k * 0.5f)));
			}
		}
		// olay ufku
		disc(c, (int) cx, (int) cy, (int) r, a(0xFF000000, Math.min(1f, al * 1.4f)), 2);
		if (m.flag("showring")) {
			ring(c, cx, cy, r * 1.08f, a(0xFFFFFFFF, al * br * 0.9f * Math.min(1f, ringI)));
			ring(c, cx, cy, r * 1.2f, a(col, al * br * 0.6f * ringI));
		}
		// on disk: olay ufkunun onunden gecen parlak serit
		if (disk) {
			glow(c, (int) cx, (int) (cy + r * 0.45f), (int) (r * 5.4f), (int) (r * 0.55f), a(col2, Math.min(1f, al * br * 0.8f)));
			glow(c, (int) cx, (int) (cy + r * 0.45f), (int) (r * 3.2f), (int) (r * 0.3f), a(0xFFFFFFFF, Math.min(1f, al * br * 0.6f)));
		}
		if (disk) {
			for (int i = 0; i < n; i++) {
				float k = hash(i);
				float rr = r * (1.4f + k * 2.6f);
				float ang = hash(i + 77) * 6.2832f + t * rot * (1.6f / (0.5f + k * 2f));
				float sy = (float) Math.sin(ang);
				if (sy <= 0) continue;
				float x = cx + (float) Math.cos(ang) * rr;
				float y = cy + sy * rr * 0.28f;
				fill(c, (int) x, (int) y, (int) x + 2, (int) y + 1, a(Theme.lerp(col2, col, k), al * br * (1f - k * 0.4f)));
			}
		}
	}
}
