package com.n55.menu;

import net.minecraft.client.gui.DrawContext;

/** Gokyuzu efekti onizlemesi: ayni cizim koduyla, tam parlaklikta, ayarlar canli degisir. */
public class SkyPreviewScreen extends Win {
	private final SkyMods.SkyMod mod;

	SkyPreviewScreen(SkyMods.SkyMod mod) {
		super("55N Gökyüzü Önizleme");
		this.mod = mod;
	}

	@Override
	void backdrop(DrawContext ctx) {
		ctx.fillGradient(0, 0, width, height, 0xFF03040A, 0xFF0B1020);
		mod.paint(ctx, width, height, 1f);
	}

	@Override
	int veil() {
		return 0x00;
	}

	@Override
	String heading() {
		return "ÖNİZLEME: " + mod.name.toUpperCase(java.util.Locale.forLanguageTag("tr"));
	}

	@Override
	int prefW() {
		return 280;
	}

	@Override
	int prefH() {
		return 300;
	}

	@Override
	String footer() {
		return "Ayarlar canlı uygulanır. Oyunda yukarı bakınca görünür.";
	}

	private int scroll;
	private int maxScroll;

	@Override
	void scrolled(double v) {
		scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (v * 20)));
	}

	@Override
	void content(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		boolean on = mod.enabled();
		int by = y;
		btn(ctx, x, by, on ? "OYUNDA: AÇIK" : "OYUNDA: KAPALI", mx, my, on, b -> {
			Modules.toggle(mod);
		});
		int oy0 = by + 26;
		int viewH = h - 26;
		int total = 0;
		for (Opt o : mod.opts) total += o.height() + 6;
		maxScroll = Math.max(0, total - viewH);
		scroll = Math.max(0, Math.min(scroll, maxScroll));
		int oy = oy0 - scroll;
		ctx.enableScissor(x - 2, oy0, x + w + 2, oy0 + viewH);
		for (Opt o : mod.opts) {
			int oh = o.height();
			if (oy + oh >= oy0 && oy <= oy0 + viewH) {
				boolean hov = my >= oy0 && my < oy0 + viewH && in(x, oy, w, oh, mx, my);
				o.draw(ctx, textRenderer, x, oy, w, hov);
				int y1 = Math.max(oy, oy0);
				int y2 = Math.min(oy + oh, oy0 + viewH);
				if (y2 > y1) hits.add(new Hit(x, y1, w, y2 - y1, null, o));
			}
			oy += oh + 6;
		}
		ctx.disableScissor();
	}

	@Override
	public void close() {
		N55Config.save();
		client.setScreen(new PanelScreen());
	}
}
