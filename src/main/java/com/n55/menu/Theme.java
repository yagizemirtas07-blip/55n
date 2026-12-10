package com.n55.menu;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/** 55N mavi tema renkleri ve cizim yardimcilari. Logo rengini degistirmek icin buradaki sabitleri duzenle. */
public final class Theme {
	public static final int BLUE = 0xFF1E6BFF;
	public static final int BLUE_LIGHT = 0xFF5CA0FF;
	public static final int BLUE_DARK = 0xFF0B2A6B;
	public static final int BG = 0xE6081428;
	public static final int SLOT_BG = 0x66143A7A;
	public static final int WHITE = 0xFFFFFFFF;
	public static final int GRAY = 0xFFAAB4C8;
	public static final int GREEN = 0xFF4CE06A;

	public static final int HEADER = 14;

	private Theme() {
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

	public static Text brand() {
		return Text.literal("55N").styled(s -> s.withColor(0x5CA0FF).withBold(true));
	}

	/** Kare rozet icinde "55N" logosu. */
	public static void logo(DrawContext c, TextRenderer tr, int x, int y, int size) {
		rect(c, x, y, size, size, BLUE_DARK);
		outline(c, x, y, size, size, BLUE_LIGHT);
		Text t = Text.literal("55N").styled(s -> s.withBold(true));
		int tw = tr.getWidth(t);
		float k = (size - 6) / (float) tw;
		var m = c.getMatrices();
		m.pushMatrix();
		m.translate(x + 3, y + (size - 8 * k) / 2f);
		m.scale(k, k);
		c.drawText(tr, t, 0, 0, WHITE, false);
		m.popMatrix();
	}

	/** Baslikli panel govdesi (0,0 noktasindan baslar, matris ile konumlandirilir). */
	public static void panel(DrawContext c, TextRenderer tr, int w, int h, Text title) {
		rect(c, 0, 0, w, h, BG);
		rect(c, 0, 0, w, HEADER, BLUE_DARK);
		rect(c, 0, HEADER, w, 1, BLUE);
		outline(c, 0, 0, w, h, BLUE);
		Text brand = brand();
		c.drawText(tr, brand, 4, 3, WHITE, false);
		c.drawText(tr, title, 4 + tr.getWidth(brand) + 4, 3, WHITE, false);
	}
}
