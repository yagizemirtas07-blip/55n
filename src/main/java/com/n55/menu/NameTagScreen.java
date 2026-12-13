package com.n55.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/** NameTag Studio: ayarlar + ayni stil kodunu kullanan canli onizleme (3 farkli mesafe). */
public class NameTagScreen extends Win {
	private int scroll;
	private int maxScroll;

	public NameTagScreen() {
		super("55N Etiket Stüdyosu");
	}

	@Override
	String heading() {
		return "İSİM ETİKETİ STÜDYOSU";
	}

	@Override
	int prefW() {
		return 560;
	}

	@Override
	int prefH() {
		return 340;
	}

	@Override
	String footer() {
		return "Yalnızca zaten görünen etiketleri etkiler. Gizli oyuncu veya duvar arkası gösterimi yoktur.";
	}

	@Override
	void scrolled(double v) {
		scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (v * 20)));
	}

	@Override
	void content(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		NameTagMod m = Modules.NAMETAG;
		int lw = 250;
		boolean on = m.enabled();
		int bx = x;
		bx = btn(ctx, bx, y, on ? "AKTİF" : "KAPALI", mx, my, on, b -> Modules.toggle(m));
		btn(ctx, bx, y, "Varsayılana döndür", mx, my, false, b -> {
			m.resetSettings();
			Notify.push(Text.literal("Etiket ayarları sıfırlandı"));
		});
		int oy0 = y + 28;
		int viewH = h - 28;
		int total = 0;
		for (Opt o : m.opts) total += o.height() + 6;
		maxScroll = Math.max(0, total - viewH);
		scroll = Math.max(0, Math.min(scroll, maxScroll));
		int oy = oy0 - scroll;
		ctx.enableScissor(x - 2, oy0, x + lw + 2, oy0 + viewH);
		for (Opt o : m.opts) {
			int oh = o.height();
			if (oy + oh >= oy0 && oy <= oy0 + viewH) {
				boolean hov = my >= oy0 && my < oy0 + viewH && in(x, oy, lw, oh, mx, my);
				o.draw(ctx, textRenderer, x, oy, lw, hov);
				int y1 = Math.max(oy, oy0);
				int y2 = Math.min(oy + oh, oy0 + viewH);
				if (y2 > y1) hits.add(new Hit(x, y1, lw, y2 - y1, null, o));
			}
			oy += oh + 6;
		}
		ctx.disableScissor();

		// onizleme: oyun ici etiketin arka plani gibi koyu zemin, ayni stil
		int rx = x + lw + 14;
		int rw = w - lw - 14;
		Ui.surface(ctx, rx, y, rw, h, 0xFF14181F, Ui.LINE);
		ctx.fillGradient(rx + 1, y + 1, rx + rw - 1, y + h - 1, 0xFF1B2433, 0xFF0A0D14);
		ctx.drawText(textRenderer, "ÖNİZLEME (3 mesafe)", rx + 10, y + 8, Ui.DIM, false);
		double[] dists = {4, 20, 40};
		String[] names = {"YakınOyuncu", "OrtaOyuncu", "UzakOyuncu"};
		int py = y + 34;
		for (int i = 0; i < 3; i++) {
			float s = m.scaleFor(dists[i]);
			if (m.num("maxdist") < 100f && dists[i] > m.num("maxdist")) {
				ctx.drawText(textRenderer, (int) dists[i] + " blok: gizli (en fazla mesafe aşıldı)", rx + 10, py, Ui.DIM, false);
				py += 30;
				continue;
			}
			Text base = Text.literal(names[i]);
			Text st = m.style(base);
			Text shown = st == null ? base : st;
			int tw = (int) (textRenderer.getWidth(shown) * s);
			int cx = rx + (rw - tw) / 2;
			Theme.round(ctx, cx - 4, py - 3, tw + 8, (int) (10 * s) + 6, 0x66000000);
			Ui.text(ctx, textRenderer, shown, cx, py, 0xFFFFFFFF, s);
			ctx.drawText(textRenderer, (int) dists[i] + " blok", rx + 10, py + (int) (10 * s) + 6, Ui.DIM, false);
			py += (int) (10 * s) + 26;
		}
	}
}
