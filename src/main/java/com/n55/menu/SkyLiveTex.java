package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

/**
 * Canli (yeniden hesaplanan) gokyuzu dokulari: kara delik ve galaksi. Her biri tek bir sabit dokudur;
 * icerigi belirli aralikla guncellenip yuklenir (yeni doku uretilmez, bellek sabit).
 */
final class SkyLiveTex {
	private SkyLiveTex() {
	}

	static Identifier BH;
	static Identifier GAL;
	private static NativeImage bhImg;
	private static NativeImage galImg;
	private static NativeImageBackedTexture bhTex;
	private static NativeImageBackedTexture galTex;
	private static SkyLive.BlackHole bh;
	private static SkyLive.Galaxy gal;
	private static long bhLast;
	private static long galLast;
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
			bh = new SkyLive.BlackHole();
			gal = new SkyLive.Galaxy();
			bhImg = new NativeImage(NativeImage.Format.RGBA, SkyLive.BlackHole.N, SkyLive.BlackHole.N, false);
			galImg = new NativeImage(NativeImage.Format.RGBA, SkyLive.Galaxy.N, SkyLive.Galaxy.N, false);
			bhTex = new NativeImageBackedTexture(() -> "n55menu_sky_bh", bhImg);
			galTex = new NativeImageBackedTexture(() -> "n55menu_sky_gal", galImg);
			BH = Identifier.of("n55menu", "sky/bh");
			GAL = Identifier.of("n55menu", "sky/gal");
			mc.getTextureManager().registerTexture(BH, bhTex);
			mc.getTextureManager().registerTexture(GAL, galTex);
			bh.render(0f, 0.8f, 1f, 1f, true, true, 0xB47CFF, 0xFFA23D);
			gal.render(0f, 0.9f);
			copy(bh.out, bhImg, SkyLive.BlackHole.N);
			copy(gal.out, galImg, SkyLive.Galaxy.N);
			bhTex.upload();
			galTex.upload();
			ready = true;
		} catch (Throwable e) {
			failed = true;
			Diag.error("Canli gokyuzu dokulari", e);
		}
		return ready;
	}

	private static void copy(int[] px, NativeImage img, int n) {
		for (int y = 0; y < n; y++) {
			for (int x = 0; x < n; x++) img.setColorArgb(x, y, px[y * n + x]);
		}
	}

	/** Kara delik dokusunu (gerekirse) yeniler. interval: ms. */
	static void blackHole(float t, float bright, float ringI, float haloI, boolean disk, boolean ring, int c0, int c1, int interval) {
		long now = System.currentTimeMillis();
		if (now - bhLast < interval) return;
		bhLast = now;
		bh.render(t, bright, ringI, haloI, disk, ring, c0 & 0xFFFFFF, c1 & 0xFFFFFF);
		copy(bh.out, bhImg, SkyLive.BlackHole.N);
		bhTex.upload();
	}

	static void galaxy(float t, float bright, int interval) {
		long now = System.currentTimeMillis();
		if (now - galLast < interval) return;
		galLast = now;
		gal.render(t, bright);
		copy(gal.out, galImg, SkyLive.Galaxy.N);
		galTex.upload();
	}
}
