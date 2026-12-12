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

	// ---- gokyuzu maskesi: ekranin hangi bolgeleri gokyuzu? (gorus yonunden isin atilarak kaba bir izgara)
	private static final int CELL = 12;
	private static boolean masking;
	private static int gw;
	private static int gh;
	private static boolean[] sky = new boolean[0];
	private static int cursor;

	static void updateMask(MinecraftClient mc, int w, int h) {
		var player = mc.player;
		var world = mc.world;
		if (player == null || world == null) return;
		int nw = (w + CELL - 1) / CELL;
		int nh = (h + CELL - 1) / CELL;
		if (nw != gw || nh != gh || sky.length != nw * nh) {
			gw = nw;
			gh = nh;
			sky = new boolean[nw * nh];
			cursor = 0;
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
		// up = right x forward
		double ux = 0 * fz - rz * fy;
		double uy = rz * fx - rx * fz;
		double uz = rx * fy - 0 * fx;
		double tanY = Math.tan(Math.toRadians(mc.options.getFov().getValue()) / 2.0);
		double tanX = tanY * w / (double) h;
		var eye = player.getEyePos();
		int total = gw * gh;
		int budget = Math.min(total, 110);
		for (int i = 0; i < budget; i++) {
			int idx = cursor;
			cursor = (cursor + 1) % total;
			int cx = idx % gw;
			int cy = idx / gw;
			double sx = (cx + 0.5) * CELL;
			double sy = (cy + 0.5) * CELL;
			double nx = (sx / w) * 2.0 - 1.0;
			double ny = 1.0 - (sy / h) * 2.0;
			double dx = fx + rx * nx * tanX + ux * ny * tanY;
			double dy = fy + 0 * nx * tanX + uy * ny * tanY;
			double dz = fz + rz * nx * tanX + uz * ny * tanY;
			double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
			dx /= len;
			dy /= len;
			dz /= len;
			var end = eye.add(dx * 96, dy * 96, dz * 96);
			var hit = world.raycast(new net.minecraft.world.RaycastContext(eye, end,
				net.minecraft.world.RaycastContext.ShapeType.COLLIDER, net.minecraft.world.RaycastContext.FluidHandling.NONE, player));
			sky[idx] = hit.getType() == net.minecraft.util.hit.HitResult.Type.MISS;
		}
	}

	private static boolean isSky(int cx, int cy) {
		if (!masking) return true;
		if (cx < 0 || cy < 0 || cx >= gw || cy >= gh) return false;
		return sky[cy * gw + cx];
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
				if (isSky(cell, rowCell)) c.fill(x, y, nx, ny, col);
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
			new SkyMod(0, "Kara Delik", "Gökyüzünde dönen ışık halkalı ve parçacıklı kara delik.", 4),
			new SkyMod(1, "Aurora", "Dalgalanan renkli ışık katmanları.", 3),
			new SkyMod(2, "Yıldız Alanı", "Üç katmanlı, derinlik hissi veren yıldızlar.", 5),
			new SkyMod(3, "Galaksi", "Dönen spiral kollu galaksi.", 2),
			new SkyMod(4, "Nebula", "Yumuşak renkli gaz bulutları.", 2),
			new SkyMod(5, "Meteor Yağmuru", "Çapraz geçen meteorlar.", 4),
			new SkyMod(6, "Kayan Yıldız", "Ara sıra geçen parlak kayan yıldızlar.", 5),
			new SkyMod(7, "Kozmik Toz", "Yavaşça süzülen ışıltılı toz zerreleri.", 5),
			new SkyMod(8, "Uzay Bulutları", "Geniş ve yumuşak uzay bulutları.", 1)
		};
	}

	static final class SkyMod extends Mod {
		final int kind;

		SkyMod(int kind, String name, String desc, int defColor) {
			super(IDS[kind], name, Cat.GORSEL, desc + " (Yalnızca görsel, yerel.)", false);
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
			float t = (flag("anim") ? System.currentTimeMillis() % 3_600_000L : 0L) / 1000f * num("speed");
			int col = color(pick("color"));
			float al = num("opacity") / 100f * g;
			float br = num("bright") / 100f;
			float size = num("size") / 100f;
			float den = num("density") / 100f * N55Config.I.fxQuality;
			switch (kind) {
				case 0 -> blackHole(ctx, w, h, t, this, col, al, br, size, den);
				case 1 -> aurora(ctx, w, h, t, col, al * br, den, size);
				case 2 -> stars(ctx, w, h, t, col, al * br, den, size);
				case 3 -> galaxy(ctx, w, h, t, col, al * br, den, size);
				case 4 -> blobs(ctx, w, h, t, col, al * br * 0.35f, den, size, 5, 14);
				case 5 -> meteors(ctx, w, h, t, col, al * br, den, size, 1.0f);
				case 6 -> meteors(ctx, w, h, t, col, al * br, den * 0.25f, size * 1.3f, 2.0f);
				case 7 -> dust(ctx, w, h, t, col, al * br, den, size);
				default -> blobs(ctx, w, h, t, col, al * br * 0.22f, den, size, 4, 26);
			}
		}
	}

	// ---------------------------------------------------------------- cizimler

	private static void stars(DrawContext c, int w, int h, float t, int col, float al, float den, float size) {
		int n = (int) (120 * den);
		for (int i = 0; i < n; i++) {
			float layer = 0.4f + hash(i * 7 + 1) * 0.6f; // derinlik: 0.4 uzak, 1 yakin
			float x = (hash(i * 3) * w + t * 6f * layer) % w;
			float y = hash(i * 5 + 2) * h * 0.8f;
			float tw = 0.55f + 0.45f * (float) Math.sin(t * (1.5f + hash(i + 9) * 2f) + i);
			int s = Math.max(1, Math.round(size * (layer > 0.85f ? 2f : 1f)));
			int px = (int) x;
			int py = (int) y;
			fill(c, px, py, px + s, py + s, a(layer > 0.9f ? 0xFFFFFFFF : col, al * tw * layer));
		}
	}

	private static void aurora(DrawContext c, int w, int h, float t, int col, float al, float den, float size) {
		int step = 8;
		int layers = Math.max(1, Math.min(3, Math.round(den * 2f)));
		for (int l = 0; l < layers; l++) {
			int shade = l == 0 ? col : Theme.lerp(col, 0xFF7B3DFF, 0.4f * l);
			for (int x = 0; x < w; x += step) {
				float wave = (float) (Math.sin(x * 0.012 + t * 0.6 + l * 1.7) + 0.6 * Math.sin(x * 0.03 - t * 0.9 + l));
				float top = h * (0.10f + 0.06f * l) + wave * 14f * size;
				float len = (h * 0.22f + 18f * (float) Math.sin(x * 0.02 + t * 0.4 + l)) * size;
				int segs = 5;
				for (int sgm = 0; sgm < segs; sgm++) {
					float f = sgm / (float) segs;
					float fade = (1f - f) * (1f - f);
					int y0 = (int) (top + len * f);
					int y1 = (int) (top + len * (f + 1f / segs)) + 1;
					fill(c, x, y0, x + step, y1, a(shade, al * 0.5f * fade * (0.6f + 0.4f * (float) Math.sin(x * 0.05 + t))));
				}
			}
		}
	}

	private static void galaxy(DrawContext c, int w, int h, float t, int col, float al, float den, float size) {
		float cx = w * 0.5f;
		float cy = h * 0.28f;
		float rmax = Math.min(w, h) * 0.30f * size;
		int n = (int) (260 * den);
		for (int i = 0; i < n; i++) {
			float k = (i + 1f) / n;
			float r = rmax * (float) Math.pow(k, 0.7);
			int arm = i & 1;
			float ang = r / rmax * 5.2f + arm * 3.14159f + t * 0.12f + (hash(i) - 0.5f) * 0.5f;
			float x = cx + (float) Math.cos(ang) * r;
			float y = cy + (float) Math.sin(ang) * r * 0.42f;
			float core = 1f - k;
			fill(c, (int) x, (int) y, (int) x + 1 + (core > 0.8f ? 1 : 0), (int) y + 1 + (core > 0.8f ? 1 : 0),
				a(Theme.lerp(col, 0xFFFFFFFF, core), al * (0.35f + 0.65f * core)));
		}
		disc(c, (int) cx, (int) cy, (int) (rmax * 0.12f), a(0xFFFFFFFF, al * 0.25f), 2);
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
			int tail = Math.round(14 * size);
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
			for (int i = 4; i >= 1; i--) {
				disc(c, (int) cx, (int) cy, (int) (r * (1.6f + i * 0.55f)), a(col, al * br * haloI * 0.05f * (5 - i)), 4);
			}
		}
		int n = (int) (150 * den);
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
		// on disk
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
