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

	/** Piksel icin maske katsayisi (0..1). Maske kapaliyken 1. */
	static float maskAlpha(int x, int y) {
		if (!masking) return 1f;
		return coverage(Math.floorDiv(x, CELL), Math.floorDiv(y, CELL));
	}

	/** 3D katmanlar icin guncelleme araligi (ms); kaliteye bagli. */
	static int updMs = 33;

	static final SkyCanvas CV_STARS = new SkyCanvas("stars", 0.5f);
	static final SkyCanvas CV_DUST = new SkyCanvas("dust", 0.5f);
	static final SkyCanvas CV_GAL = new SkyCanvas("gal", 0.5f);
	static final SkyCanvas CV_BH = new SkyCanvas("bh", 0.5f);
	static final SkyCanvas CV_CLOUD = new SkyCanvas("cloud", 0.5f);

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

	/** Tum gokyuzu animasyonlarini dondurur (efektler gorunur ama hareket etmez). */
	static boolean frozen() {
		return N55Config.I.flags.getOrDefault("sky.freeze", false);
	}

	static void setFrozen(boolean v) {
		N55Config.I.flags.put("sky.freeze", v);
		N55Config.save();
	}

	// ---- gokyuzune sabitleme: efektler ekrana degil gokyuzundeki yone baglidir ----
	// Dunya koordinati: x = yon(derece) * ppd, y = (90 - yukseklik) * ppd. Kamera donunce nesneler yerinde kalir.
	// ppd (derece basina piksel) merkezde FOV'dan hesaplanir; kenarlarda dogrusal yaklasimdir (sapma <%13).
	private static float vW;
	private static float vH;
	private static float vP = 1f;
	private static float vHd = 1f;
	private static float vPpd = 3f;
	private static float vCamX;
	private static float vCamY;
	/** Gozlemci (oyuncu goz) konumu; 3D yildiz/toz paralaksi icin. Onizlemede 0. */
	private static double eX;
	private static double eY;
	private static double eZ;

	private static void view(int w, int h, double fov, float yaw, float pitch) {
		vW = w;
		vH = h;
		vPpd = (float) ((h / 2.0) / Math.tan(Math.toRadians(Math.max(20.0, fov)) / 2.0) * Math.PI / 180.0);
		vP = Math.max(360f * vPpd, w + 64f);
		vHd = Math.max(90f * vPpd, h + 64f);
		vCamX = yaw * vPpd;
		vCamY = (90f + pitch) * vPpd;
		SkyProj.camera(yaw, pitch, fov, w, h);
	}

	private static float wrapC(float v, float period) {
		float d = v % period;
		if (d < -period / 2f) d += period;
		else if (d >= period / 2f) d -= period;
		return d;
	}

	private static float sX(float sx) {
		return vW / 2f + wrapC(sx - vCamX, vP);
	}

	private static float sY(float sy) {
		return vH / 2f + sy - vCamY;
	}

	private static boolean vis(float x, float y, float m) {
		return x >= -m && x <= vW + m && y >= -m && y <= vH + m;
	}

	static SkyMod[] createAll() {
		return new SkyMod[] {
			new SkyMod(0, "Kara Delik", "Dönen akresyon diskli, ışığı büken, parçacıklı kara delik.", 2),
			new SkyMod(1, "Aurora", "Dalgalanan renkli ışık perdeleri.", 3),
			new SkyMod(2, "Yıldız Alanı", "Üç katmanlı, parıldayan, derinlik hissi veren yıldızlar.", 5),
			new SkyMod(3, "Galaksi", "Kendi ekseninde dönen spiral kollu galaksi.", 0),
			new SkyMod(4, "Nebula", "Üst üste kayan, nefes alan renkli gaz bulutları.", 0),
			new SkyMod(5, "Meteor Yağmuru", "Uzun kuyruklu, rastgele beliren meteorlar.", 4),
			new SkyMod(6, "Kayan Yıldız", "Ara sıra geçen parlak kayan yıldızlar.", 5),
			new SkyMod(7, "Kozmik Toz", "Farklı derinliklerde süzülen ışıltılı toz zerreleri.", 5),
			new SkyMod(8, "Uzay Bulutları", "Geniş, yarı saydam, renk değiştiren uzay bulutları.", 1)
		};
	}

	static final class SkyMod extends Mod {
		final int kind;

		SkyMod(int kind, String name, String desc, int defColor) {
			super(IDS[kind], name, Cat.GOKYUZU, desc + " (Yalnızca görsel, yerel.)", false);
			this.kind = kind;
			addChoice("color", "Renk profili", COLORS, defColor);
			addNum("size", "Boyut", 20, 200, 10, 100, 0, "%");
			addNum("speed", "Hareket hızı", 0.2f, 3f, 0.1f, 1f, 1, "x");
			if (kind == 0) {
				addChoice("color2", "Disk iç rengi", COLORS, 4);
				addNum("rot", "Dönüş hızı", -3f, 3f, 0.25f, 1f, 2, "x");
				addNum("ring", "Halka yoğunluğu", 0, 200, 10, 100, 0, "%");
				addNum("halo", "Halo parlaklığı", 0, 200, 10, 100, 0, "%");
				addBool("showdisk", "Akresyon diski", true);
				addBool("showring", "Foton halkası", true);
				addBool("showhalo", "Işık halesi", true);
			}
			if (kind == 3) addNum("spin", "Dönüş hızı", -3f, 3f, 0.25f, 1f, 2, "x");
			if (kind == 0 || kind == 3) {
				addNum("dir", "Yön (derece)", 0, 359, 5, kind == 0 ? 0 : 140, 0, "°");
				addNum("elev", "Yükseklik (derece)", 10, 80, 5, kind == 0 ? 38 : 48, 0, "°");
			}
			addNum("density", "Yoğunluk", 10, 200, 10, 100, 0, "%");
			if (kind != 1 && kind != 8) addNum("particles", "Parçacık sayısı", 10, 200, 10, 100, 0, "%");
			addNum("bright", "Parlaklık", 20, 100, 5, 80, 0, "%");
			addNum("opacity", "Saydamlık", 10, 100, 5, 70, 0, "%");
			addChoice("quality", "Animasyon kalitesi", new String[] {"Düşük", "Orta", "Yüksek"}, 1);
			addBool("anim", "Animasyon", true);
			addBool("lookup", "Sadece yukarı bakınca", true);
			addBool("night", "Sadece gece", false);
			opts.add(new Opt.Action("Önizleme", () -> MinecraftClient.getInstance().setScreen(new SkyPreviewScreen(this))));
			java.util.Set<String> basic = java.util.Set.of("Renk profili", "Boyut", "Hareket hızı", "Dönüş hızı", "Yoğunluk",
				"Parlaklık", "Saydamlık", "Animasyon kalitesi", "Animasyon", "Sadece yukarı bakınca", "Sadece gece",
				"Parçacık sayısı", "Yön (derece)", "Yükseklik (derece)", "Önizleme");
			for (Opt o : opts) o.adv = !basic.contains(o.label);
		}

		float dirDeg() {
			return num("dir");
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
			var cam = mc.gameRenderer.getCamera();
			var eye = mc.player.getEyePos();
			eX = eye.x;
			eY = eye.y;
			eZ = eye.z;
			view(mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight(), mc.options.getFov().getValue(), cam.getYaw(), cam.getPitch());
			masking = true;
			try {
				draw(ctx, g);
			} finally {
				masking = false;
			}
		}

		/** Onizleme: kamera yok; nesne varsa ona bakar, yoksa sabit bir yone. */
		void paint(DrawContext ctx, int w, int h, float g) {
			eX = 0;
			eY = 0;
			eZ = 0;
			float yaw = kind == 0 || kind == 3 ? dirDeg() : 0f;
			float pitch = kind == 0 || kind == 3 ? -num("elev") : -45f;
			view(w, h, 70.0, yaw, pitch);
			draw(ctx, g);
		}

		private void draw(DrawContext ctx, float g) {
			if (!SkyTex.ensure()) return;
			int w = (int) vW;
			int h = (int) vH;
			boolean still = !flag("anim") || frozen();
			float t = (still ? 37_000L : System.currentTimeMillis() % 7_200_000L) / 1000f * num("speed");
			int col = color(pick("color"));
			float al = num("opacity") / 100f * g * N55Config.I.skyOpacity;
			float br = num("bright") / 100f;
			int q = Math.max(0, Math.min(2, pick("quality")));
			float den = num("density") / 100f * N55Config.I.fxQuality * new float[] {0.5f, 1f, 1.5f}[q];
			float pc = kind == 1 || kind == 8 ? 1f : num("particles") / 100f;
			int interval = (int) (new int[] {100, 50, 33}[q] / Math.max(0.5f, N55Config.I.fxQuality));
			if (still) interval = 1_000_000;
			updMs = still ? 1_000_000 : new int[] {66, 33, 0}[q];
			switch (kind) {
				case 0 -> blackHole3d(ctx, w, h, t, this, col, al, br, den, pc);
				case 1 -> aurora(ctx, w, h, t, col, al * br, den);
				case 2 -> stars3d(ctx, w, h, t, col, al * br, den * pc);
				case 3 -> galaxy3d(ctx, w, h, t, this, col, al * br, den, pc);
				case 4 -> nebula(ctx, w, h, t, col, al * br, den, num("size") / 100f, pick("color") == 0, pc);
				case 5 -> meteors(ctx, w, h, t, col, al * br, den * pc, num("size") / 100f, 1.0f);
				case 6 -> meteors(ctx, w, h, t, col, al * br, den * pc * 0.25f, num("size") / 100f * 1.3f, 2.0f);
				case 7 -> dust3d(ctx, w, h, t, col, al * br, den * pc, num("size") / 100f);
				default -> clouds3d(ctx, w, h, t, col, al * br, den, num("size") / 100f);
			}
		}
	}

	// ---------------------------------------------------------------- cizimler

	private static float areaK(int w, int h) {
		return Math.min(8f, vP * vHd / Math.max(1f, (float) w * h));
	}

	private static void stars(DrawContext c, int w, int h, float t, int col, float al, float den) {
		int n = (int) Math.min(2600, 230 * den * areaK(w, h));
		int[] tints = {0xFFFFFFFF, 0xFFFFE9C4, 0xFFC4D8FF};
		for (int i = 0; i < n; i++) {
			float layer = 0.4f + hash(i * 7 + 1) * 0.6f;
			float x = sX((hash(i * 3) * vP + t * 1.5f * layer) % vP);
			float y = sY(hash(i * 5 + 2) * vHd * 0.95f);
			if (!vis(x, y, 8f)) continue;
			float tw = 0.55f + 0.45f * (float) Math.sin(t * (1.5f + hash(i + 9) * 2f) + i);
			int s = layer > 0.85f ? 2 : 1;
			int px = (int) x;
			int py = (int) y;
			int tint = layer > 0.7f ? tints[i % 3] : col;
			fill(c, px, py, px + s, py + s, a(tint, al * tw * layer));
			if (layer > 0.93f) glow(c, px, py, 7, 7, a(tint, al * tw * 0.35f));
		}
	}

	/** 3D yildizlar: her yildizin dunyada bir yonu ve uzakligi var; gozlemci kayinca yakinlar paralaksla kayar. */
	private static void stars3d(DrawContext c, int w, int h, float t, int col, float al, float den) {
		SkyCanvas cv = CV_STARS;
		long now = System.currentTimeMillis();
		if (cv.due(now, updMs)) {
			cv.clear(w, h);
			int n = (int) Math.min(2600, 260 * den * areaK(w, h));
			int[] tints = {0xFFFFFFFF, 0xFFFFE9C4, 0xFFC4D8FF};
			for (int i = 0; i < n; i++) {
				float u = hash(i * 3) * 2f - 1f;
				float ph = hash(i * 5 + 2) * 6.2832f;
				float rr = (float) Math.sqrt(Math.max(0f, 1f - u * u));
				float dist = 220f + hash(i * 7 + 1) * 520f;
				double px = rr * Math.cos(ph) * dist - eX;
				double py = u * dist - eY;
				double pz = rr * Math.sin(ph) * dist - eZ;
				double[] s = SkyProj.project(px, py, pz);
				if (s == null || !vis((float) s[0], (float) s[1], 8f)) continue;
				float depthK = (float) Math.min(1.0, 320.0 / s[2]);
				float tw = 0.55f + 0.45f * (float) Math.sin(t * (1.5f + hash(i + 9) * 2f) + i);
				int sz = hash(i * 13) > 0.92f ? 2 : 1;
				int tint = hash(i * 17) > 0.7f ? tints[i % 3] : col;
				cv.rect((int) s[0], (int) s[1], sz, sz, a(tint, al * tw * (0.4f + 0.6f * depthK)));
			}
			cv.commit(now);
		}
		cv.draw(c, w, h);
	}

	/** 3D toz: kamera etrafinda 80 blokluk kutuda, kendi derinligiyle; yakin zerreler belirgin ve buyuk, uzak olanlar soluk. */
	private static void dust3d(DrawContext c, int w, int h, float t, int col, float al, float den, float size) {
		SkyCanvas cv = CV_DUST;
		long now = System.currentTimeMillis();
		if (cv.due(now, updMs)) {
			cv.clear(w, h);
			int n = (int) Math.min(900, 90 * den * areaK(w, h));
			for (int i = 0; i < n; i++) {
				double vx = (hash(i * 3) * 80.0 + t * (0.2 + hash(i) * 0.4)) % 80.0;
				double vy = hash(i * 5) * 80.0 + Math.sin(t * 0.5 + i) * 1.5;
				double vz = hash(i * 7 + 3) * 80.0;
				double rx = wrap80(vx - eX);
				double ry = wrap80(vy - eY);
				double rz = wrap80(vz - eZ);
				double[] s = SkyProj.project(rx, ry, rz);
				if (s == null || s[2] > 60 || !vis((float) s[0], (float) s[1], 4f)) continue;
				float fade = (float) Math.max(0.0, Math.min(1.0, (60.0 - s[2]) / 50.0));
				float tw = (float) Math.sin(t * 2 + i * 1.3f);
				tw = 0.4f + 0.6f * tw * tw;
				int sz = Math.max(1, Math.round(size * (float) Math.min(2.0, 14.0 / s[2])));
				cv.rect((int) s[0], (int) s[1], sz, sz, a(col, al * tw * fade));
			}
			cv.commit(now);
		}
		cv.draw(c, w, h);
	}

	private static double wrap80(double v) {
		double d = v % 80.0;
		if (d < -40.0) d += 80.0;
		else if (d >= 40.0) d -= 80.0;
		return d;
	}

	/** 3D bulutlar: dunyada yerlesik puflar, ruzgarla yavasca suruklenir; gozlemci hareketiyle paralaksli. */
	private static void clouds3d(DrawContext c, int w, int h, float t, int col, float al, float den, float size) {
		SkyCanvas cv = CV_CLOUD;
		long now = System.currentTimeMillis();
		if (cv.due(now, updMs)) {
			cv.clear(w, h);
			int n = (int) Math.min(320, 110 * den * areaK(w, h));
			for (int i = 0; i < n; i++) {
				double yaw = hash(i * 3) * 360.0 + t * (0.4 + hash(i * 5) * 0.6);
				double elev = 6.0 + hash(i * 7 + 1) * 40.0;
				double dist = 500.0 + hash(i * 11) * 900.0;
				double rad = (30.0 + hash(i * 13) * 60.0) * size;
				double[] d = SkyGeo3D.dirVec(yaw, elev);
				double[] p = SkyProj.project(d[0] * dist - eX, d[1] * dist - eY, d[2] * dist - eZ);
				if (p == null) continue;
				int r = (int) Math.round(rad / dist * vPpd * 3.0 * Math.max(0.5, Math.min(1.5, vW / 854.0)));
				if (r < 2) r = 2;
				float tone = 0.55f + 0.45f * hash(i * 17);
				int tint = Theme.lerp(0xFFFFFFFF, col, 0.25f * hash(i * 19));
				cv.soft((int) p[0], (int) p[1], Math.min(r, 160), a(tint, al * tone * 0.7f));
			}
			cv.commit(now);
		}
		cv.draw(c, w, h);
	}

	private static void aurora(DrawContext c, int w, int h, float t, int col, float al, float den) {
		int step = 5;
		int layers = Math.max(1, Math.min(3, Math.round(den * 2f)));
		float ppd = vPpd;
		for (int l = 0; l < layers; l++) {
			int shade = l == 0 ? col : Theme.lerp(col, 0xFF7B3DFF, 0.4f * l);
			for (int x = 0; x < w; x += step) {
				float ang = (x - vW / 2f + vCamX) / vP * 6.2832f;
				float wave = (float) (Math.sin(ang * 5 + t * 0.6 + l * 1.7) + 0.6 * Math.sin(ang * 13 - t * 0.9 + l));
				float topSy = (90f - 50f + 6f * l) * ppd + wave * 2.2f * ppd;
				float len = (14f + 5f * (float) Math.sin(ang * 9 + t * 0.4 + l)) * ppd;
				int segs = 7;
				float ray = 0.5f + 0.5f * (float) Math.sin(ang * 41 + t * 0.7 + l);
				for (int sg = 0; sg < segs; sg++) {
					float f = sg / (float) segs;
					float fade = (1f - f) * (1f - f);
					int y0 = (int) sY(topSy + len * f);
					int y1 = (int) sY(topSy + len * (f + 1f / segs)) + 1;
					if (y1 < 0 || y0 > h) continue;
					int cc = Theme.lerp(shade, 0xFFB47CFF, f * 0.7f);
					fill(c, x, y0, x + step, y1, a(cc, al * 0.55f * fade * (0.4f + 0.6f * ray)));
				}
			}
		}
	}

	private static int tint(boolean natural, int col, float a) {
		return natural ? a(0xFFFFFFFF, a) : a(Theme.lerp(0xFFFFFFFF, col, 0.75f), a);
	}

	/** Dokulu katman: dunyaya (yone) bagli, yatayda dongulu; f = paralaks carpani. */
	private static void layer(DrawContext c, net.minecraft.util.Identifier id, float lw, float lh, float sy0, float drift, float f, int color) {
		if (lw < 8) return;
		float x0 = (-(vCamX * f) - drift) % lw;
		if (x0 > 0) x0 -= lw;
		int y0 = (int) (vH / 2f + sy0 - vCamY * f);
		if (y0 > vH || y0 + lh < 0) return;
		for (float x = x0; x < vW; x += lw) {
			tex(c, id, (int) x, y0, (int) lw + 1, (int) lh, SkyTex.NW, SkyTex.NH, color);
		}
	}

	private static void nebula(DrawContext c, int w, int h, float t, int col, float al, float den, float size, boolean natural, float pc) {
		float ppd = vPpd;
		for (int l = 0; l < 3; l++) {
			float sc = 0.85f + l * 0.2f;
			float breathe = 1f + 0.035f * (float) Math.sin(t * 0.22f + l * 2.1f);
			float lh = 82f * ppd * size * sc * breathe;
			float lw = lh * 2.1f;
			float f = 0.9f + l * 0.06f;
			float drift = t * (1.6f + l * 2.4f) + l * 170f;
			float dens = 0.8f + 0.2f * (float) Math.sin(t * (0.3f + l * 0.11f) + l * 2.1f);
			float la = al * den * dens * (l == 0 ? 0.55f : (l == 1 ? 0.7f : 0.45f));
			var id = l == 1 ? SkyTex.NEBULA2 : SkyTex.NEBULA;
			layer(c, id, lw, lh, 3f * ppd - l * 2f, drift, f, tint(natural, col, Math.min(1f, la)));
		}
		// capraz geciste ikinci doku: katmanlar birbirinin uzerinden gecer
		float xf = 0.5f + 0.5f * (float) Math.sin(t * 0.07f);
		float lh2 = 70f * ppd * size;
		layer(c, SkyTex.NEBULA2, lh2 * 2.1f, lh2, 8f * ppd, -t * 1.1f, 1.0f, tint(natural, col, Math.min(1f, al * den * 0.45f * xf)));
		// hareketli yildiz kumeleri
		int clusters = Math.max(2, (int) (6 * areaK(w, h) * 0.5f));
		for (int k = 0; k < clusters; k++) {
			float ccx = sX((hash(k * 31 + 1) * vP + t * 0.9f) % vP);
			float ccy = sY(hash(k * 17) * vHd * 0.7f + 6f * ppd);
			if (!vis(ccx, ccy, 60f)) continue;
			int cnt = (int) (30 * den * pc);
			for (int i = 0; i < cnt; i++) {
				float gx = (hash(k * 100 + i * 2) + hash(k * 100 + i * 2 + 1) + hash(k * 100 + i + 500) - 1.5f) * 34f * size;
				float gy = (hash(k * 200 + i * 3) + hash(k * 200 + i * 3 + 1) - 1f) * 20f * size;
				float tw2 = 0.5f + 0.5f * (float) Math.sin(t * 1.7f + i * 2.1f + k);
				int px = (int) (ccx + gx);
				int py = (int) (ccy + gy);
				fill(c, px, py, px + 1, py + 1, a(0xFFFFFFFF, al * (0.35f + 0.5f * tw2)));
			}
			glow(c, (int) ccx, (int) ccy, 26, 16, a(0xFFB8C8FF, al * 0.18f));
		}
		dust(c, w, h, t, col, al * 0.5f, den * 0.8f * pc, size);
	}

	private static void clouds(DrawContext c, int w, int h, float t, int col, float al, float size) {
		float ppd = vPpd;
		for (int l = 0; l < 2; l++) {
			float lh = 60f * ppd * size * (1f + l * 0.35f);
			float lw = lh * 2.4f;
			float mixv = 0.5f + 0.5f * (float) Math.sin(t * 0.08f + l * 1.7f);
			int cc = Theme.lerp(col, l == 0 ? 0xFF7B3DFF : 0xFF18E0D0, mixv * 0.55f);
			layer(c, SkyTex.CLOUD, lw, lh, (10f + l * 8f) * ppd, t * (2.4f + l * 3.6f) + l * 90f, 0.92f + l * 0.08f,
				tint(false, cc, Math.min(1f, al * (l == 0 ? 0.6f : 0.4f))));
		}
	}

	private static void meteors(DrawContext c, int w, int h, float t, int col, float al, float den, float size, float spd) {
		int n = Math.max(1, (int) (6 * den * areaK(w, h) * 0.6f));
		n = Math.min(n, 60);
		for (int i = 0; i < n; i++) {
			float period = 3.5f + hash(i * 5) * 4f;
			float ph = ((t * spd + hash(i) * 20f) % period) / period;
			if (ph > 0.35f) continue;
			float p = ph / 0.35f;
			int cycle = (int) ((t * spd + hash(i) * 20f) / period);
			float sx = hash(i * 7 + cycle) * vP;
			float sy = hash(i * 9 + cycle * 3) * vHd * 0.6f;
			float x = sX(sx - p * vPpd * 14f);
			float y = sY(sy + p * vPpd * 6.5f);
			if (!vis(x, y, 90f)) continue;
			int tail = Math.round(22 * size);
			float fa = al * (1f - p * 0.5f);
			glow(c, (int) x, (int) y, 9, 9, a(col, fa * 0.6f));
			for (int k = 0; k < tail; k++) {
				float f = 1f - k / (float) tail;
				int px = (int) (x + k * 3f);
				int py = (int) (y - k * 1.8f);
				fill(c, px, py, px + 2, py + 2, a(k == 0 ? 0xFFFFFFFF : col, fa * f));
			}
		}
	}

	private static void dust(DrawContext c, int w, int h, float t, int col, float al, float den, float size) {
		int n = (int) Math.min(900, 80 * den * areaK(w, h));
		for (int i = 0; i < n; i++) {
			float depth = 1f + hash(i * 19) * 0.35f; // yakin zerreler kamerayla daha cok kayar (paralaks)
			float sx = hash(i * 3) * vP + t * 3f * (0.3f + hash(i));
			float sy = hash(i * 5) * vHd + (float) Math.sin(t * 0.5 + i) * 6f;
			float x = vW / 2f + wrapC(sx - vCamX * depth, vP);
			float y = vH / 2f + wrapC(sy - vCamY * depth, vHd);
			if (!vis(x, y, 4f)) continue;
			float tw = (float) Math.sin(t * 2 + i * 1.3f);
			tw = 0.4f + 0.6f * tw * tw;
			int s = Math.max(1, Math.round(size * (depth > 1.2f ? 1.5f : 1f)));
			fill(c, (int) x, (int) y, (int) x + s, (int) y + s, a(col, al * tw));
		}
	}

	private static final float[] G3 = new float[5 * 4700];

	/** 3D spiral galaksi: SkyGeo3D'nin 3D yildiz diski, kanvas dokusuna yazilir. */
	private static void galaxy3d(DrawContext c, int w, int h, float t, SkyMod m, int col, float al, float den, float pc) {
		float size = m.num("size") / 100f;
		float spin = m.num("spin");
		float s = 60f * vPpd * size;
		float cx0 = sX(m.num("dir") * vPpd);
		float cy0 = sY((90f - m.num("elev")) * vPpd);
		if (!vis(cx0, cy0, s * 1.2f)) return;
		SkyCanvas cv = CV_GAL;
		long now = System.currentTimeMillis();
		if (cv.due(now, updMs)) {
			cv.clear(w, h);
			int n = (int) Math.min(4200, 4200 * den * pc);
			int k = SkyGeo3D.galaxy(G3, 4700, w, h, eX, eY, eZ, m.num("dir"), m.num("elev"), size, t, spin, n);
			boolean natural = m.pick("color") == 0;
			for (int i = 0; i < k; i++) {
				float x = G3[i * 5];
				float y = G3[i * 5 + 1];
				float inten = G3[i * 5 + 3];
				float mix = G3[i * 5 + 4];
				int tint = natural ? Theme.lerp(0x86A8FF, 0xFFE3B4, mix) : Theme.lerp(col, 0xFFFFFF, mix * 0.5f);
				cv.rect((int) x, (int) y, 2, 2, a(tint, Math.min(1f, al * inten)));
			}
			cv.commit(now);
		}
		cv.draw(c, w, h);
		glow(c, (int) cx0, (int) cy0, (int) (s * 0.14f), (int) (s * 0.1f), a(0xFFFFE8C8, Math.min(1f, al * 0.6f)));
	}

	/** 3D kara delik: donen akresyon diski (on/arka), foton halkasi ve golge; kanvas dokusu. */
	private static void blackHole3d(DrawContext c, int w, int h, float t, SkyMod m, int col, float al, float br, float den, float pc) {
		float size = m.num("size") / 100f;
		float speed = m.num("rot");
		int col2 = color(m.pick("color2"));
		float ringI = m.num("ring") / 100f;
		float haloI = m.num("halo") / 100f;
		boolean disk = m.flag("showdisk");
		boolean ring = m.flag("showring");
		SkyCanvas cv = CV_BH;
		long now = System.currentTimeMillis();
		if (cv.due(now, updMs)) {
			cv.clear(w, h);
			int n = disk ? (int) Math.min(2400, 2400 * den * pc) : 0;
			int k = SkyGeo3D.blackHole(G3, 2700, w, h, eX, eY, eZ, m.num("dir"), m.num("elev"), size, t, speed, n);
			float cx = (float) SkyGeo3D.bhCx;
			float cy = (float) SkyGeo3D.bhCy;
			float r = (float) SkyGeo3D.bhR;
			float pulse = 0.9f + 0.1f * (float) Math.sin(t * 1.1f);
			for (int i = 0; i < k; i++) {
				float x = G3[i * 5];
				float y = G3[i * 5 + 1];
				float inten = G3[i * 5 + 3] * br;
				float mix = G3[i * 5 + 4];
				if (mix < 0f) {
					if (!ring) continue;
					float ra = Math.min(1f, al * ringI * 1.2f * pulse);
					cv.rect((int) x, (int) y, 2, 2, a(Theme.lerp(0xFFFFE9CC, col, 0.15f), ra));
				} else {
					cv.rect((int) x, (int) y, 2, 2, a(Theme.lerp(col2, col, mix), Math.min(1f, al * inten * 1.2f)));
				}
			}
			// golge: tam siyah daire, satir satir dikdortgen
			int rr = Math.round(r);
			for (int dy = -rr; dy <= rr; dy++) {
				int span = (int) Math.round(Math.sqrt(Math.max(0, r * r - dy * dy)));
				cv.rect((int) cx - span, (int) cy + dy, 2 * span + 1, 1, 0xFF000000);
			}
			cv.commit(now);
		}
		cv.draw(c, w, h);
		float cx = (float) SkyGeo3D.bhCx;
		float cy = (float) SkyGeo3D.bhCy;
		float r = (float) SkyGeo3D.bhR;
		if (m.flag("showhalo")) {
			glow(c, (int) cx, (int) cy, (int) (r * 2.6f), (int) (r * 2.2f), a(col, Math.min(1f, al * br * haloI * 0.35f)));
		}
	}
}
