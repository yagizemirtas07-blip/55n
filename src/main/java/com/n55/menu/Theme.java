package com.n55.menu;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/** 55N tema renkleri ve cizim yardimcilari. Renk presetlerini PRESETS icinde degistirebilirsin. */
public final class Theme {
	public static final String[] NAMES = {"55N", "Nebula", "Cyan", "Kırmızı", "Yeşil", "Özel"};

	/** {ana renk, acik renk, koyu renk, ikincil renk (nebula icin)} */
	private static final int[][] PRESETS = {
		{0xFF2F7BFF, 0xFF6BA8FF, 0xFF0B2A6B, 0xFFFFA23D},
		{0xFFFF5FB8, 0xFFFF9AD5, 0xFF5A1244, 0xFF7A3DFF},
		{0xFF00C8D7, 0xFF6BEBF5, 0xFF04424A, 0xFF1E6BFF},
		{0xFFE5384A, 0xFFFF8A96, 0xFF5A0F1A, 0xFFFF8A2A},
		{0xFF2FCB6A, 0xFF7DF0A6, 0xFF0C4A26, 0xFF00C8D7}
	};

	/** Son isim: kullanicinin RGB ile sectigi ozel tema. */
	public static final int CUSTOM = 5;

	public static final int BG = 0xF20B0D12;
	public static final int SLOT_BG = 0x66143A7A;
	public static final int WHITE = 0xFFFFFFFF;
	public static final int GRAY = 0xFF8B93A6;
	public static final int GREEN = 0xFF4CE06A;

	public static final int HEADER = 14;

	private Theme() {
	}

	public static int index() {
		return Math.floorMod(N55Config.I.themeIndex, NAMES.length);
	}

	public static int accent() {
		return index() == CUSTOM ? N55Config.I.customAccent : PRESETS[index()][0];
	}

	public static int accentLight() {
		return index() == CUSTOM ? lerp(N55Config.I.customAccent, 0xFFFFFFFF, 0.4f) : PRESETS[index()][1];
	}

	public static int accentDark() {
		return index() == CUSTOM ? lerp(N55Config.I.customAccent, 0xFF000000, 0.65f) : PRESETS[index()][2];
	}

	public static int secondary() {
		return index() == CUSTOM ? N55Config.I.customSecondary : PRESETS[index()][3];
	}

	public static int presetColor(int i) {
		int k = Math.floorMod(i, NAMES.length);
		return k == CUSTOM ? N55Config.I.customAccent : PRESETS[k][0];
	}

	public static int count() {
		return NAMES.length;
	}

	public static int alpha(int color, int a) {
		return (Math.max(0, Math.min(255, a)) << 24) | (color & 0xFFFFFF);
	}

	public static int lerp(int a, int b, float t) {
		t = Math.max(0f, Math.min(1f, t));
		int r = (int) (((a >> 16) & 255) + ((((b >> 16) & 255) - ((a >> 16) & 255)) * t));
		int g = (int) (((a >> 8) & 255) + ((((b >> 8) & 255) - ((a >> 8) & 255)) * t));
		int bl = (int) ((a & 255) + (((b & 255) - (a & 255)) * t));
		return 0xFF000000 | (r << 16) | (g << 8) | bl;
	}

	public static void rect(DrawContext c, int x, int y, int w, int h, int color) {
		c.fill(x, y, x + w, y + h, color);
	}

	public static void outline(DrawContext c, int x, int y, int w, int h, int color) {
		c.fill(x, y, x + w, y + 1, color);
		c.fill(x, y + h - 1, x + w, y + h, color);
		c.fill(x, y, x + 1, y + h, color);
		c.fill(x + w - 1, y, x + w, y + h, color);
	}

	/** Koseleri kesik (yuvarlak gorunumlu) dolu dikdortgen. */
	public static void round(DrawContext c, int x, int y, int w, int h, int color) {
		c.fill(x + 1, y, x + w - 1, y + h, color);
		c.fill(x, y + 1, x + w, y + h - 1, color);
	}

	/** Koseleri kesik 1 piksel cerceve. */
	public static void roundOutline(DrawContext c, int x, int y, int w, int h, int color) {
		c.fill(x + 1, y, x + w - 1, y + 1, color);
		c.fill(x + 1, y + h - 1, x + w - 1, y + h, color);
		c.fill(x, y + 1, x + 1, y + h - 1, color);
		c.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	/** Acik/kapali anahtar (duz tasarim). 22x10 piksel. */
	public static void pill(DrawContext c, int x, int y, boolean on) {
		int w = 22;
		int h = 10;
		round(c, x, y, w, h, on ? alpha(accent(), 0x55) : Ui.CARD_HI);
		roundOutline(c, x, y, w, h, on ? accent() : Ui.LINE);
		int kx = on ? x + w - 8 : x + 2;
		rect(c, kx, y + 2, 6, 6, on ? accentLight() : Ui.MUTED);
	}

	/** Animasyonlu anahtar: t 0..1 (kapali..acik). */
	public static void pillT(DrawContext c, int x, int y, float t) {
		int w = 22;
		int h = 10;
		round(c, x, y, w, h, lerp(Ui.CARD_HI, alpha(accent(), 0x55), t));
		roundOutline(c, x, y, w, h, lerp(Ui.LINE, accent(), t));
		int kx = x + 2 + Math.round(t * 12f);
		rect(c, kx, y + 2, 6, 6, lerp(Ui.MUTED, accentLight(), t));
	}

	/** Dolu daire (yumusak parlama icin). */
	public static void disc(DrawContext c, int cx, int cy, int r, int color) {
		discStep(c, cx, cy, r, color, 2);
	}

	public static void discStep(DrawContext c, int cx, int cy, int r, int color, int step) {
		if (r < 2) return;
		for (int dy = -r; dy <= r; dy += step) {
			int w = (int) Math.sqrt((double) r * r - (double) dy * dy);
			c.fill(cx - w, cy + dy, cx + w, cy + dy + step, color);
		}
	}

	/** Halka (sok dalgasi icin). */
	public static void ring(DrawContext c, float cx, float cy, float r, int color) {
		int n = Math.max(48, (int) (r * 0.9f));
		for (int k = 0; k < n; k++) {
			double a = k * (Math.PI * 2.0 / n);
			int x = (int) (cx + Math.cos(a) * r);
			int y = (int) (cy + Math.sin(a) * r);
			c.fill(x - 1, y - 1, x + 1, y + 1, color);
		}
	}

	public static Text brand() {
		int rgb = accentLight() & 0xFFFFFF;
		String t = "55N";
		return Text.literal(t).styled(s -> s.withColor(rgb).withBold(true));
	}

	/** Baslikli panel govdesi (0,0 noktasindan baslar, matris ile konumlandirilir). */
	public static void panel(DrawContext c, TextRenderer tr, int w, int h, Text title) {
		rect(c, 0, 0, w, h, BG);
		rect(c, 0, 0, w, HEADER, accentDark());
		rect(c, 0, HEADER, w, 1, accent());
		outline(c, 0, 0, w, h, accent());
		Text brand = brand();
		c.drawText(tr, brand, 4, 3, WHITE, false);
		c.drawText(tr, title, 4 + tr.getWidth(brand) + 4, 3, WHITE, false);
	}
}
