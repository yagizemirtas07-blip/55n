package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;

/**
 * TENGO x ATSQ tasarim sistemi. Tum ekranlar ayni renkleri, ayni kose kesimini,
 * ayni satir yuksekliklerini ve ayni bilesenleri buradan kullanir.
 *
 * Dil: grafit zemin, 1 piksel ince cizgiler, duz (golgesiz) yuzeyler, tek vurgu rengi.
 */
final class Ui {
	static final int SURFACE = 0xF20B0D12;
	static final int PANEL = 0xF2111419;
	static final int CARD = 0xFF161A22;
	static final int CARD_HI = 0xFF1D222D;
	static final int INSET = 0xFF0D1015;
	static final int LINE = 0xFF262C3A;
	static final int TEXT = 0xFFE9ECF3;
	static final int MUTED = 0xFF8B93A6;
	static final int DIM = 0xFF5B6377;
	static final String VERSION = "1.0.0";

	private Ui() {
	}

	static int a(int argb, int alpha) {
		return (Math.max(0, Math.min(255, alpha)) << 24) | (argb & 0xFFFFFF);
	}

	/** Kategori rengi: her kategori kendi tonunu tasir, vurgu rengi ayridir. */
	static int catColor(Cat c) {
		return switch (c) {
			case HUD -> 0xFF4D9BFF;
			case GORSEL -> 0xFFB47CFF;
			case YETKILI -> 0xFFFFC857;
			case YARDIMCI -> 0xFF4CE0A0;
		};
	}

	static int catIcon(Cat c) {
		return switch (c) {
			case HUD -> 0;
			case GORSEL -> 1;
			case YETKILI -> 2;
			case YARDIMCI -> 3;
		};
	}

	/** Yuzey: ince cerceveli, koseleri 1 piksel kesik. */
	static void surface(DrawContext c, int x, int y, int w, int h, int fill, int line) {
		Theme.round(c, x, y, w, h, fill);
		Theme.roundOutline(c, x, y, w, h, line);
	}

	/** Sutun/pencere govdesi: hafif dis golge + yuzey. */
	static void window(DrawContext c, int x, int y, int w, int h, int fill, int line) {
		Theme.round(c, x - 1, y - 1, w + 2, h + 2, 0x44000000);
		surface(c, x, y, w, h, fill, line);
	}

	/** 8x8 ikonlar: 0 HUD, 1 gorsel, 2 yetkili, 3 yardimci, 4 favori, 5 son, 6 ayarlar. */
	static void icon(DrawContext c, int kind, int x, int y, int col) {
		switch (kind) {
			case 0 -> {
				c.fill(x, y + 1, x + 8, y + 3, col);
				c.fill(x, y + 4, x + 6, y + 6, col);
				c.fill(x, y + 7, x + 4, y + 8, col);
			}
			case 1 -> {
				c.fill(x + 2, y + 1, x + 6, y + 2, col);
				c.fill(x + 2, y + 6, x + 6, y + 7, col);
				c.fill(x, y + 3, x + 1, y + 5, col);
				c.fill(x + 7, y + 3, x + 8, y + 5, col);
				c.fill(x + 3, y + 3, x + 5, y + 5, col);
			}
			case 2 -> {
				c.fill(x, y, x + 8, y + 4, col);
				c.fill(x + 1, y + 4, x + 7, y + 5, col);
				c.fill(x + 2, y + 5, x + 6, y + 6, col);
				c.fill(x + 3, y + 6, x + 5, y + 8, col);
			}
			case 3 -> {
				c.fill(x + 3, y, x + 5, y + 8, col);
				c.fill(x, y + 3, x + 8, y + 5, col);
			}
			case 4 -> {
				for (int r = 0; r < 7; r++) {
					int w = 2 * (r <= 3 ? r + 1 : 7 - r);
					c.fill(x + 4 - w / 2, y + r, x + 4 + w / 2, y + r + 1, col);
				}
			}
			case 5 -> {
				Theme.outline(c, x, y, 8, 8, col);
				c.fill(x + 4, y + 2, x + 5, y + 5, col);
				c.fill(x + 4, y + 4, x + 6, y + 5, col);
			}
			default -> {
				Theme.outline(c, x + 1, y + 1, 6, 6, col);
				c.fill(x + 3, y + 3, x + 5, y + 5, col);
				c.fill(x + 3, y, x + 5, y + 1, col);
				c.fill(x + 3, y + 7, x + 5, y + 8, col);
				c.fill(x, y + 3, x + 1, y + 5, col);
				c.fill(x + 7, y + 3, x + 8, y + 5, col);
			}
		}
	}

	/** Duz buton: aktifse vurgu tonu, uzerine gelince bir ton acik. */
	static void button(DrawContext c, TextRenderer tr, int x, int y, int w, int h, String label, boolean hover, boolean active) {
		int acc = Theme.accent();
		surface(c, x, y, w, h, active ? a(acc, 0x30) : (hover ? CARD_HI : CARD), active ? a(acc, 0xB0) : LINE);
		c.drawText(tr, label, x + (w - tr.getWidth(label)) / 2, y + (h - 8) / 2 + 1, active ? TEXT : (hover ? TEXT : MUTED), false);
	}

	/** Ustte ince bir cizgi, solda marka, sagda bilgi: ekranin altindaki durum cubugu. */
	static void statusBar(DrawContext c, TextRenderer tr, int x, int y, int w, int h, int activeMods) {
		MinecraftClient mc = MinecraftClient.getInstance();
		c.fill(x, y, x + w, y + h, SURFACE);
		c.fill(x, y, x + w, y + 1, LINE);
		MutableText brand = Text.literal("TENGO").styled(s -> s.withBold(true).withColor(0xE9ECF3))
			.append(Text.literal(" × ").styled(s -> s.withColor(Theme.accent() & 0xFFFFFF)))
			.append(Text.literal("ATSQ").styled(s -> s.withBold(true).withColor(Theme.accentLight() & 0xFFFFFF)));
		int ty = y + (h - 8) / 2 + 1;
		c.drawText(tr, brand, x + 8, ty, TEXT, false);
		c.drawText(tr, "v" + VERSION, x + 12 + tr.getWidth(brand), ty, DIM, false);

		String ping = "-";
		var handler = mc.getNetworkHandler();
		if (handler != null && mc.player != null) {
			var e = handler.getPlayerListEntry(mc.player.getUuid());
			if (e != null) ping = e.getLatency() + " ms";
		}
		String info = "FPS " + mc.getCurrentFps() + "   PING " + ping + "   " + activeMods + "/" + Modules.ALL.size() + " aktif";
		c.drawText(tr, info, x + w - 8 - tr.getWidth(info), ty, MUTED, false);
	}
}
