package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.*;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/**
 * Parcacik katmani: binlerce noktayi CPU'da bir dokuya yazar, tek bir dortgen olarak cizer.
 * Eskiden her parcacik ayri bir cizim cagrisiydi (kare basina binlerce cagri = FPS dususu).
 * Maske (yapilarin onunde kalmama) piksel bazinda uygulanir.
 */
final class SkyCanvas {
	private final String name;
	private final float scale;
	private Identifier id;
	private NativeImage img;
	private NativeImageBackedTexture tex;
	private int cw;
	private int ch;
	private int[] px = new int[0];
	private long last;

	SkyCanvas(String name, float scale) {
		this.name = name;
		this.scale = scale;
	}

	/** Guncelleme zamani geldi mi (ms). */
	boolean due(long now, int ms) {
		return ms <= 0 || now - last >= ms;
	}

	/** Yeni kare icin temizler; ekran boyutu degistiyse dokuyu yeniden kurar. */
	void clear(int screenW, int screenH) {
		int nw = Math.max(1, (int) (screenW * scale));
		int nh = Math.max(1, (int) (screenH * scale));
		if (img == null || nw != cw || nh != ch) rebuild(nw, nh);
		java.util.Arrays.fill(px, 0);
	}

	private void rebuild(int nw, int nh) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (id != null) mc.getTextureManager().destroyTexture(id);
		cw = nw;
		ch = nh;
		id = Identifier.of("n55menu", "sky/c_" + name + "_" + nw + "x" + nh);
		img = new NativeImage(NativeImage.Format.RGBA, nw, nh, false);
		tex = new NativeImageBackedTexture(() -> "n55menu_c_" + name, img);
		mc.getTextureManager().registerTexture(id, tex);
		px = new int[nw * nh];
	}

	/** Ekran koordinatinda dikdortgen yazar; maske ve saydamlik uygulanir. */
	void rect(int x, int y, int w, int h, int argb) {
		int a0 = (argb >>> 24) & 255;
		if (a0 == 0) return;
		int x0 = Math.max(0, (int) (x * scale));
		int y0 = Math.max(0, (int) (y * scale));
		int x1 = Math.min(cw, (int) Math.ceil((x + w) * scale));
		int y1 = Math.min(ch, (int) Math.ceil((y + h) * scale));
		if (x1 <= x0 || y1 <= y0) return;
		float m = SkyMods.maskAlpha(x, y);
		if (m < 0.06f) return;
		int a = Math.min(255, (int) (a0 * m));
		int c = (argb & 0xFFFFFF) | (a << 24);
		for (int yy = y0; yy < y1; yy++) {
			int row = yy * cw;
			for (int xx = x0; xx < x1; xx++) {
				int i = row + xx;
				if (((px[i] >>> 24)) < a) px[i] = c;
			}
		}
	}

	/** Yumusak daire (radyal dusum); bulut puflari icin. */
	void soft(int cx, int cy, int r, int argb) {
		int a0 = (argb >>> 24) & 255;
		if (a0 == 0 || r <= 0) return;
		float m = SkyMods.maskAlpha(cx, cy);
		if (m < 0.06f) return;
		int x0 = Math.max(0, (int) ((cx - r) * scale));
		int y0 = Math.max(0, (int) ((cy - r) * scale));
		int x1 = Math.min(cw, (int) Math.ceil((cx + r) * scale));
		int y1 = Math.min(ch, (int) Math.ceil((cy + r) * scale));
		float sx = cx * scale;
		float sy = cy * scale;
		float rs = r * scale;
		for (int yy = y0; yy < y1; yy++) {
			for (int xx = x0; xx < x1; xx++) {
				float dx = (xx + 0.5f - sx) / rs;
				float dy = (yy + 0.5f - sy) / rs;
				float d2 = dx * dx + dy * dy;
				if (d2 >= 1f) continue;
				float f = 1f - d2;
				int a = Math.min(255, (int) (a0 * m * f * f));
				int i = yy * cw + xx;
				int prev = px[i] >>> 24;
				if (a > prev) px[i] = (argb & 0xFFFFFF) | (a << 24);
			}
		}
	}

	/** Kareyi dokuya yukler (tek GPU yuklemesi). */
	void commit(long now) {
		if (img == null) return;
		for (int i = 0; i < px.length; i++) img.setColorArgb(i % cw, i / cw, px[i]);
		tex.upload();
		last = now;
	}

	/** Dokuyu ekrana tek dortgen olarak cizer. */
	void draw(DrawContext c, int sw, int sh) {
		if (img == null) return;
		c.drawTexture(RenderPipelines.GUI_TEXTURED, id, 0, 0, 0f, 0f, sw, sh, cw, ch, cw, ch, -1);
	}
}
