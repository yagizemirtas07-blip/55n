package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Gokyuzu efektleri icin prosedurel dokular. Bir kez uretilir (fbm gurultu), sonra GPU'dan cizilir:
 * kare basina maliyet cok dusuk. Harici dosya/varlik kullanmaz, hepsi kodla uretilir.
 */
final class SkyTex {
	private SkyTex() {
	}

	static Identifier NEBULA;
	static Identifier NEBULA2;
	static Identifier CLOUD;
	static Identifier GALAXY;
	static Identifier GLOW;
	static final int NW = 512;
	static final int NH = 256;
	static final int GS = 256;
	static final int GL = 128;
	private static boolean ready;
	private static boolean failed;

	static String status() {
		return ready ? "hazir" : (failed ? "HATA (kurulamadi)" : "henuz istenmedi");
	}

	static boolean ensure() {
		if (ready) return true;
		if (failed) return false;
		try {
			MinecraftClient mc = MinecraftClient.getInstance();
			NEBULA = reg(mc, "sky/nebula", nebula(new int[] {0x18E0D0, 0x2B6BFF, 0x7B3DE0, 0xFF4FB8, 0xFFA0D8}, 0));
			NEBULA2 = reg(mc, "sky/nebula2", nebula(new int[] {0xFF4FB8, 0x7B3DE0, 0x2B6BFF, 0x18E0D0, 0x9FE8FF}, 100));
			CLOUD = reg(mc, "sky/cloud", cloud());
			GALAXY = reg(mc, "sky/galaxy", galaxy());
			GLOW = reg(mc, "sky/glow", glow());
			ready = true;
		} catch (Throwable e) {
			failed = true;
			Diag.error("Gokyuzu dokulari", e);
		}
		return ready;
	}

	private static Identifier reg(MinecraftClient mc, String path, NativeImage img) {
		Identifier id = Identifier.of("n55menu", path);
		mc.getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "n55menu_" + path, img));
		return id;
	}

	// ---------------------------------------------------------------- gurultu

	private static float h(int x, int y, int seed) {
		int n = x * 374761393 + y * 668265263 + seed * 1274126177;
		n = (n ^ (n >>> 13)) * 1274126177;
		n ^= n >>> 16;
		return (n & 0xFFFFFF) / (float) 0x1000000;
	}

	private static float vnoise(float x, float y, int period, int seed) {
		int xi = (int) Math.floor(x);
		int yi = (int) Math.floor(y);
		float fx = x - xi;
		float fy = y - yi;
		fx = fx * fx * (3 - 2 * fx);
		fy = fy * fy * (3 - 2 * fy);
		int x0 = Math.floorMod(xi, period);
		int x1 = Math.floorMod(xi + 1, period);
		float a = h(x0, yi, seed);
		float b = h(x1, yi, seed);
		float c = h(x0, yi + 1, seed);
		float d = h(x1, yi + 1, seed);
		return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy;
	}

	/** x yonunde periyodik fbm. scale = taban hucre sayisi (x'te). */
	private static float fbm(float u, float v, int baseCells, int seed) {
		float sum = 0;
		float amp = 0.5f;
		float norm = 0;
		int cells = baseCells;
		for (int o = 0; o < 6; o++) {
			sum += amp * vnoise(u * cells, v * cells * 0.5f, cells, seed + o * 31);
			norm += amp;
			amp *= 0.5f;
			cells *= 2;
		}
		return sum / norm;
	}

	private static float smooth(float a, float b, float x) {
		float t = Math.max(0f, Math.min(1f, (x - a) / (b - a)));
		return t * t * (3 - 2 * t);
	}

	private static int mix(int c1, int c2, float t) {
		int r = (int) (((c1 >> 16) & 255) * (1 - t) + ((c2 >> 16) & 255) * t);
		int g = (int) (((c1 >> 8) & 255) * (1 - t) + ((c2 >> 8) & 255) * t);
		int b = (int) ((c1 & 255) * (1 - t) + (c2 & 255) * t);
		return (r << 16) | (g << 8) | b;
	}

	private static int argb(int rgb, float a) {
		return (Math.max(0, Math.min(255, (int) (a * 255))) << 24) | (rgb & 0xFFFFFF);
	}

	// ---------------------------------------------------------------- dokular

	private static NativeImage nebula(int[] pal, int so) {
		NativeImage img = new NativeImage(NativeImage.Format.RGBA, NW, NH, false);
		for (int y = 0; y < NH; y++) {
			float v = y / (float) NH;
			float env = (float) Math.pow(1f - v, 0.8f);
			for (int x = 0; x < NW; x++) {
				float u = x / (float) NW;
				float warp = fbm(u, v, 3, 7 + so) * 0.35f;
				float d1 = fbm(u + warp, v + warp * 0.5f, 4, 11 + so);
				float d2 = fbm(u * 1.0f, v, 6, 23 + so);
				float cm = fbm(u + 0.3f, v, 2, 41 + so);
				float dens = smooth(0.38f, 0.78f, d1) * (0.55f + 0.9f * d2);
				float core = smooth(0.62f, 0.9f, d1);
				float f = cm * (pal.length - 1);
				int i0 = Math.min(pal.length - 2, (int) f);
				int col = mix(pal[i0], pal[i0 + 1], f - i0);
				col = mix(col, 0xFFFFFF, core * 0.55f);
				float alpha = Math.min(1f, dens * env * 0.95f);
				// yildiz kumeleri: yogun noktalar
				float st = h(x, y, 99 + so);
				if (st > 0.9975f) {
					col = 0xFFFFFF;
					alpha = Math.max(alpha, 0.9f * env);
				}
				img.setColorArgb(x, y, argb(col, alpha));
			}
		}
		return img;
	}

	private static NativeImage cloud() {
		NativeImage img = new NativeImage(NativeImage.Format.RGBA, NW, NH, false);
		for (int y = 0; y < NH; y++) {
			float v = y / (float) NH;
			float env = (float) Math.sin(Math.PI * Math.min(1f, v * 1.1f));
			for (int x = 0; x < NW; x++) {
				float u = x / (float) NW;
				float warp = fbm(u, v, 3, 5) * 0.3f;
				float d = fbm(u + warp, v, 3, 17);
				float soft = smooth(0.42f, 0.8f, d);
				float hi = smooth(0.6f, 0.9f, fbm(u, v, 5, 29));
				int col = mix(0x8FA2FF, 0xFFFFFF, hi * 0.6f);
				img.setColorArgb(x, y, argb(col, soft * env * 0.8f));
			}
		}
		return img;
	}

	private static NativeImage galaxy() {
		NativeImage img = new NativeImage(NativeImage.Format.RGBA, GS, GS, false);
		float c = GS / 2f;
		for (int y = 0; y < GS; y++) {
			for (int x = 0; x < GS; x++) {
				float dx = (x - c) / c;
				float dy = (y - c) / c;
				// hafif egik gorunum: dikey sikistir
				float r = (float) Math.sqrt(dx * dx + dy * dy * 3.2f);
				float th = (float) Math.atan2(dy * 1.8f, dx);
				float spiral = (float) Math.cos(2 * (th - 3.4f * Math.log(r + 0.05f)));
				float arms = smooth(0.15f, 1f, spiral) * (float) Math.exp(-r * 2.1f);
				float n = fbm(x / (float) GS, y / (float) GS, 8, 3) * 1.6f;
				float dust = smooth(0.55f, 0.75f, fbm(x / (float) GS, y / (float) GS, 14, 9));
				arms *= 1f - 0.45f * dust;
				float core = (float) Math.exp(-r * r * 22f);
				float disk = (float) Math.exp(-r * 3.0f) * 0.25f;
				float dens = (arms * (0.5f + n) + disk + core * 1.4f) * smooth(1.0f, 0.55f, r);
				int col = mix(0x7FA8FF, 0xFFE2B0, Math.min(1f, core * 1.5f + (1 - r) * 0.3f));
				col = mix(col, 0xFFFFFF, Math.min(1f, core));
				if (h(x, y, 5) > 0.992f - arms * 0.02f && r < 0.9f) {
					col = 0xFFFFFF;
					dens = Math.max(dens, 0.8f);
				}
				img.setColorArgb(x, y, argb(col, Math.min(1f, dens)));
			}
		}
		return img;
	}

	private static NativeImage glow() {
		NativeImage img = new NativeImage(NativeImage.Format.RGBA, GL, GL, false);
		float c = GL / 2f;
		for (int y = 0; y < GL; y++) {
			for (int x = 0; x < GL; x++) {
				float r = (float) Math.hypot((x - c) / c, (y - c) / c);
				float a = r >= 1f ? 0f : (float) Math.pow(1f - r, 2.3f);
				img.setColorArgb(x, y, argb(0xFFFFFF, a));
			}
		}
		return img;
	}
}
