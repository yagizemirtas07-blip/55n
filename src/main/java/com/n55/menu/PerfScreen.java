package com.n55.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/** Performance Center: gercek FPS gecmisi, bellek ve kalite profilleri. Tahmini deger gostermez. */
public class PerfScreen extends Win {
	private static final int N = 90;
	private final int[] hist = new int[N];
	private int pos;
	private int count;
	private long lastSample;
	private static final String[] PROFILES = {"Dengeli", "Performans", "Görsel", "Özel"};

	public PerfScreen() {
		super("55N Performans");
	}

	@Override
	String heading() {
		return "PERFORMANS MERKEZİ";
	}

	@Override
	int prefW() {
		return 520;
	}

	@Override
	int prefH() {
		return 340;
	}

	@Override
	String footer() {
		return "FPS ve bellek değerleri anlık gerçek ölçümdür. Profiller yalnızca 55N ayarlarını değiştirir.";
	}

	private void apply(int p) {
		var c = N55Config.I;
		c.perfProfile = p;
		switch (p) {
			case 0 -> {
				c.fxQuality = 1f;
				c.nebula = true;
				c.animations = true;
			}
			case 1 -> {
				c.fxQuality = 0.4f;
				c.nebula = false;
				c.animations = false;
			}
			case 2 -> {
				c.fxQuality = 1.6f;
				c.nebula = true;
				c.animations = true;
			}
			default -> {
			}
		}
		N55Config.save();
		Notify.push(Text.literal("Profil: " + PROFILES[p]));
	}

	@Override
	void content(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		long now = System.currentTimeMillis();
		int fps = client.getCurrentFps();
		if (now - lastSample > 500) {
			lastSample = now;
			hist[pos] = fps;
			pos = (pos + 1) % N;
			count = Math.min(N, count + 1);
		}
		int min = Integer.MAX_VALUE;
		int max = 0;
		long sum = 0;
		for (int i = 0; i < count; i++) {
			int v = hist[(pos - 1 - i + N * 2) % N];
			min = Math.min(min, v);
			max = Math.max(max, v);
			sum += v;
		}
		int avg = count == 0 ? 0 : (int) (sum / count);
		Runtime rt = Runtime.getRuntime();
		long used = (rt.totalMemory() - rt.freeMemory()) >> 20;
		long maxMem = rt.maxMemory() >> 20;

		int half = (w - 10) / 2;
		// ust sol: sayilar
		Ui.surface(ctx, x, y, half, 64, Ui.CARD, Ui.LINE);
		Ui.text(ctx, textRenderer, Text.literal(String.valueOf(fps)).styled(st -> st.withBold(true)), x + 12, y + 10, Ui.TEXT, 2.4f);
		ctx.drawText(textRenderer, "FPS", x + 12, y + 36, Ui.DIM, false);
		String st = count == 0 ? "ölçülüyor" : "ort " + avg + "  min " + min + "  maks " + max;
		ctx.drawText(textRenderer, st, x + 12, y + 48, Theme.secondary(), false);
		// ust sag: bellek
		int rx = x + half + 10;
		Ui.surface(ctx, rx, y, half, 64, Ui.CARD, Ui.LINE);
		ctx.drawText(textRenderer, "BELLEK", rx + 12, y + 10, Ui.DIM, false);
		ctx.drawText(textRenderer, used + " / " + maxMem + " MB", rx + 12, y + 24, Ui.TEXT, false);
		int bw = half - 24;
		ctx.fill(rx + 12, y + 42, rx + 12 + bw, y + 48, Ui.INSET);
		int fillW = (int) (bw * Math.min(1f, used / (float) maxMem));
		ctx.fill(rx + 12, y + 42, rx + 12 + fillW, y + 48, used * 100 / maxMem > 85 ? 0xFFFF6B6B : Theme.accent());
		ctx.drawText(textRenderer, "Boş: " + (maxMem - used) + " MB", rx + 12, y + 52, Ui.MUTED, false);

		// FPS grafigi
		int gy = y + 74;
		int gh = 90;
		Ui.section(ctx, textRenderer, x, gy, w, "FPS GEÇMİŞİ (son " + (N / 2) + " sn)");
		gy += 14;
		Ui.surface(ctx, x, gy, w, gh, Ui.INSET, Ui.LINE);
		int top = Math.max(60, max + 10);
		for (int i = 0; i < count; i++) {
			int v = hist[(pos - count + i + N * 2) % N];
			int bh = (int) ((gh - 6) * (v / (float) top));
			int bx = x + 4 + i * (w - 8) / N;
			ctx.fill(bx, gy + gh - 3 - bh, bx + Math.max(1, (w - 8) / N - 1), gy + gh - 3, Ui.a(Theme.accent(), 0xC0));
		}
		ctx.drawText(textRenderer, String.valueOf(top), x + 6, gy + 3, Ui.DIM, false);

		// profiller
		int py = gy + gh + 10;
		Ui.section(ctx, textRenderer, x, py, w, "KALİTE PROFİLİ");
		py += 14;
		int bx = x;
		for (int i = 0; i < 3; i++) {
			final int idx = i;
			bx = btn(ctx, bx, py, PROFILES[i], mx, my, N55Config.I.perfProfile == i, b -> apply(idx));
		}
		int act = 0;
		for (SkyMods.SkyMod sm : Modules.SKY) if (sm.enabled()) act++;
		String info = "Efekt kalitesi " + Math.round(N55Config.I.fxQuality * 100) + "%  ·  Aktif gökyüzü efekti: " + act;
		ctx.drawText(textRenderer, info, x, py + 28, Ui.MUTED, false);
		String cost = act == 0 ? "Gökyüzü efekt maliyeti: efekt kapalı"
			: String.format("Gökyüzü efekt maliyeti (ölçülen CPU): %.2f ms/kare", SkyMods.costMs);
		ctx.drawText(textRenderer, cost, x, py + 42, Theme.secondary(), false);
	}
}
