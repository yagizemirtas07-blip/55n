package com.n55.menu;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/** 55N tema renkleri ve cizim yardimcilari. Renk presetlerini PRESETS icinde degistirebilirsin. */
public final class Theme {
	public static final String[] NAMES = {"55N Mavi", "Cyan", "Mor", "Kırmızı", "Yeşil"};

	/** {ana renk, acik renk, koyu renk} */
	private static final int[][] PRESETS = {
		{0xFF1E6BFF, 0xFF5CA0FF, 0xFF0B2A6B},
		{0xFF00C8D7, 0xFF6BEBF5, 0xFF04424A},
		{0xFF8A3DFF, 0xFFB98AFF, 0xFF2D1066},
		{0xFFE5384A, 0xFFFF8A96, 0xFF5A0F1A},
		{0xFF2FCB6A, 0xFF7DF0A6, 0xFF0C4A26}
	};

	public static final int BG = 0xE60A0F1C;
	public static final int SLOT_BG = 0x66143A7A;
	public static final int WHITE = 0xFFFFFFFF;
	public static final int GRAY = 0xFFAAB4C8;
	public static final int GREEN = 0xFF4CE06A;

	public static final int HEADER = 14;

	private Theme() {
	}

	public static int index() {
		return Math.floorMod(N55Config.I.themeIndex, PRESETS.length);
	}

	public static int accent() {
		return PRESETS[index()][0];
	}

	public static int accentLight() {
		return PRESETS[index()][1];
	}

	public static int accentDark() {
		return PRESETS[index()][2];
	}

	public static int presetColor(int i) {
		return PRESETS[Math.floorMod(i, PRESETS.length)][0];
	}

	public static int count() {
		return PRESETS.length;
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

	/** Dolu daire (yumusak parlama icin). */
	public static void disc(DrawContext c, int cx, int cy, int r, int color) {
		if (r < 2) return;
		for (int dy = -r; dy <= r; dy += 2) {
			int w = (int) Math.sqrt((double) r * r - (double) dy * dy);
			c.fill(cx - w, cy + dy, cx + w, cy + dy + 2, color);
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
		return Text.literal("55N").styled(s -> s.withColor(rgb).withBold(true));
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
