package com.n55.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * Tasarim Onizleme Merkezi + Animasyon Studyosu + Render Studyosu tek pencerede.
 * Tum onizlemeler gercek ayarlari ve gercek cizim kodlarini kullanir; degisiklikler aninda uygulanir.
 */
public class StudioHub extends Win {
	private static final String[] TABS = {"TEMA", "MENÜ", "HUD", "ANİMASYON", "RENDER", "GÖKYÜZÜ"};
	private int tab;
	private final List<Opt> animOpts = new ArrayList<>();
	private final List<Opt> renderOpts = new ArrayList<>();
	private boolean demoOn;
	private long demoT;
	private int scroll;
	private int maxScroll;

	public StudioHub(int tab) {
		super("55N Stüdyo");
		this.tab = tab;
		var c = N55Config.I;
		animOpts.add(new Opt.Bool("Tüm animasyonlar", () -> c.animations, v -> c.animations = v));
		animOpts.add(new Opt.Bool("Menü açılış animasyonu", () -> c.animOpen, v -> c.animOpen = v));
		animOpts.add(new Opt.Bool("Menü kapanış animasyonu", () -> c.animClose, v -> c.animClose = v));
		animOpts.add(new Opt.Bool("Hover ve açma/kapama geçişleri", () -> c.animHover, v -> c.animHover = v));
		animOpts.add(new Opt.Bool("Bildirim kayma animasyonu", () -> c.animNotify, v -> c.animNotify = v));
		animOpts.add(new Opt.Num("Geçiş hızı", 0.5f, 2f, 0.1f, 1, "x", () -> c.animSpeed, v -> c.animSpeed = v));
		animOpts.add(new Opt.Num("Animasyon yoğunluğu", 0f, 2f, 0.25f, 2, "x", () -> c.animIntensity, v -> c.animIntensity = v));
		animOpts.add(new Opt.Bool("Nebula arka plan hareketi", () -> c.nebula, v -> c.nebula = v));
		animOpts.add(new Opt.Action("Animasyonları varsayılana döndür", () -> {
			c.animations = true;
			c.animOpen = true;
			c.animClose = true;
			c.animHover = true;
			c.animNotify = true;
			c.animSpeed = 1f;
			c.animIntensity = 1f;
			c.nebula = true;
		}));
		renderOpts.add(new Opt.Num("Efekt kalitesi (gökyüzü yoğunluğu)", 0.25f, 2f, 0.25f, 2, "x", () -> c.fxQuality, v -> {
			c.fxQuality = v;
			c.perfProfile = 3;
		}));
		renderOpts.add(new Opt.Num("Gökyüzü genel saydamlık", 0.1f, 1f, 0.05f, 2, "x", () -> c.skyOpacity, v -> c.skyOpacity = v));
		renderOpts.add(new Opt.Num("Arayüz opaklığı", 40, 100, 5, 0, "%", () -> c.uiAlpha, v -> c.uiAlpha = v));
		renderOpts.add(new Opt.Num("Menü ölçeği", 0.8f, 2f, 0.05f, 2, "x", () -> c.uiScale, v -> c.uiScale = v));
		renderOpts.add(new Opt.Action("Render ayarlarını varsayılana döndür", () -> {
			c.fxQuality = 1f;
			c.skyOpacity = 1f;
			c.uiAlpha = 95;
			c.uiScale = 1.25f;
			c.perfProfile = 0;
		}));
	}

	@Override
	String heading() {
		return "STÜDYO";
	}

	@Override
	int prefW() {
		return 600;
	}

	@Override
	int prefH() {
		return 360;
	}

	@Override
	String footer() {
		return "Önizlemeler gerçek ayarları ve gerçek çizim kodunu kullanır. Değişiklikler anında kaydedilir.";
	}

	@Override
	void scrolled(double v) {
		scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (v * 20)));
	}

	private void optList(DrawContext ctx, List<Opt> list, int x, int y, int w, int h, int mx, int my) {
		int total = 0;
		for (Opt o : list) total += o.height() + 8;
		maxScroll = Math.max(0, total - h);
		scroll = Math.max(0, Math.min(scroll, maxScroll));
		int oy = y - scroll;
		ctx.enableScissor(x - 2, y, x + w + 2, y + h);
		for (Opt o : list) {
			int oh = o.height();
			if (oy + oh >= y && oy <= y + h) {
				boolean hov = my >= y && my < y + h && in(x, oy, w, oh, mx, my);
				o.draw(ctx, textRenderer, x, oy, w, hov);
				int y1 = Math.max(oy, y);
				int y2 = Math.min(oy + oh, y + h);
				if (y2 > y1) hits.add(new Hit(x, y1, w, y2 - y1, null, o));
			}
			oy += oh + 8;
		}
		ctx.disableScissor();
	}

	@Override
	void content(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		int tx = x;
		for (int i = 0; i < TABS.length; i++) {
			final int idx = i;
			tx = btn(ctx, tx, y, TABS[i], mx, my, tab == i, b -> {
				tab = idx;
				scroll = 0;
			});
		}
		int cy = y + 28;
		int ch = h - 28;
		int half = (w - 12) / 2;
		switch (tab) {
			case 0 -> themeTab(ctx, x, cy, w, ch, mx, my);
			case 1 -> menuTab(ctx, x, cy, half, ch, mx, my);
			case 2 -> hudTab(ctx, x, cy, w, ch, mx, my);
			case 3 -> animTab(ctx, x, cy, w, ch, half, mx, my);
			case 4 -> renderTab(ctx, x, cy, w, ch, half, mx, my);
			default -> skyTab(ctx, x, cy, w, ch, mx, my);
		}
	}

	// ---- TEMA: gercek temalar, anlik uygulama, ornek bilesenler
	private void themeTab(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		Ui.section(ctx, textRenderer, x, y, w, "TEMA SEÇ (anında uygulanır)");
		int cx = x;
		int cy = y + 16;
		for (int i = 0; i < Theme.count(); i++) {
			final int idx = i;
			boolean sel = Theme.index() == i;
			int bw = (w - 5 * 6) / 6;
			boolean hov = in(cx, cy, bw, 40, mx, my);
			Ui.surface(ctx, cx, cy, bw, 40, hov ? Ui.CARD_HI : Ui.CARD, sel ? Theme.accent() : Ui.LINE);
			Theme.round(ctx, cx + 6, cy + 6, bw - 12, 12, Theme.presetColor(i));
			ctx.drawText(textRenderer, textRenderer.trimToWidth(Theme.NAMES[i], bw - 10), cx + 6, cy + 25, sel ? Ui.TEXT : Ui.MUTED, false);
			hit(cx, cy, bw, 40, b -> {
				N55Config.I.themeIndex = idx;
				N55Config.save();
			});
			cx += bw + 6;
		}
		Ui.section(ctx, textRenderer, x, y + 66, w, "ÖRNEK BİLEŞENLER (seçili temayla)");
		sampleCard(ctx, x, y + 84, Math.min(240, w / 2 - 6), "Örnek Modül", true);
		sampleCard(ctx, x + Math.min(240, w / 2 - 6) + 12, y + 84, Math.min(240, w / 2 - 6), "Kapalı Modül", false);
		btn(ctx, x, y + h - 22, "Tema Stüdyosu", mx, my, false, b -> client.setScreen(new StudioScreen()));
	}

	private void sampleCard(DrawContext ctx, int x, int y, int w, String name, boolean on) {
		Ui.surface(ctx, x, y, w, 38, on ? Ui.a(Theme.accent(), 0x1E) : Ui.CARD, on ? Ui.a(Theme.accent(), 0x90) : Ui.LINE);
		if (on) ctx.fill(x, y + 4, x + 3, y + 34, Theme.accent());
		Theme.round(ctx, x + 10, y + 8, 22, 22, Ui.a(Ui.catColor(Cat.HUD), on ? 0x55 : 0x26));
		ctx.drawText(textRenderer, name.substring(0, 1), x + 18, y + 15, on ? 0xFFFFFFFF : Ui.catColor(Cat.HUD), false);
		ctx.drawText(textRenderer, name, x + 40, y + 8, on ? Ui.TEXT : Ui.MUTED, false);
		ctx.drawText(textRenderer, "Örnek açıklama metni", x + 40, y + 21, Ui.DIM, false);
		Theme.pill(ctx, x + w - 32, y + 14, on);
	}

	// ---- MENU: gercek menulere gecis + olcek
	private void menuTab(DrawContext ctx, int x, int y, int half, int h, int mx, int my) {
		Ui.section(ctx, textRenderer, x, y, half * 2 + 12, "GERÇEK MENÜLERİ AÇ");
		int by = y + 18;
		int bx = x;
		bx = btn(ctx, bx, by, "KLASİK menü", mx, my, false, b -> client.setScreen(new ClickGuiScreen(false)));
		bx = btn(ctx, bx, by, "PANEL menü", mx, my, false, b -> client.setScreen(new PanelScreen()));
		bx = btn(ctx, bx, by, "Hızlı ayarlar", mx, my, false, b -> client.setScreen(new QuickScreen()));
		by += 24;
		bx = x;
		bx = btn(ctx, bx, by, "Yardım", mx, my, false, b -> client.setScreen(new HelpScreen()));
		bx = btn(ctx, bx, by, "Performans", mx, my, false, b -> client.setScreen(new PerfScreen()));
		bx = btn(ctx, bx, by, "Eklentiler", mx, my, false, b -> client.setScreen(new AddonScreen()));
		bx = btn(ctx, bx, by, "Tuşlar", mx, my, false, b -> client.setScreen(new KeybindScreen()));
		btn(ctx, bx, by, "İsim etiketi", mx, my, false, b -> client.setScreen(new NameTagScreen()));
		List<Opt> o = List.of(
			new Opt.Num("Menü ölçeği", 0.8f, 2f, 0.05f, 2, "x", () -> N55Config.I.uiScale, v -> N55Config.I.uiScale = v),
			new Opt.Num("Sütun genişliği (PANEL)", 120, 200, 2, 0, " px", () -> N55Config.I.colW, v -> N55Config.I.colW = v),
			new Opt.Num("Klasik genişlik", 70, 100, 5, 0, "%", () -> N55Config.I.winW, v -> N55Config.I.winW = v),
			new Opt.Num("Klasik yükseklik", 70, 100, 5, 0, "%", () -> N55Config.I.winH, v -> N55Config.I.winH = v));
		int oy = y + 76;
		for (Opt op : o) {
			drawOpt(ctx, op, x, oy, half * 2 + 12, mx, my);
			oy += op.height() + 8;
		}
		sampleCard(ctx, x, oy + 4, Math.min(260, half * 2), "Ölçek önizleme", true);
	}

	// ---- HUD: gercek HUD modulleri gercek cizimle
	private void hudTab(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		Ui.section(ctx, textRenderer, x, y, w, "HUD MODÜLLERİ (gerçek çizim, tıkla aç/kapat)");
		int cx = x;
		int cy = y + 18;
		int shown = 0;
		var mc = client;
		for (Mod m : Modules.ALL) {
			if (!(m instanceof HudMod hm) || shown >= 18) continue;
			int[] sz = hm.size(mc);
			int bw = Math.max(sz[0], 60) + 8;
			int bh = sz[1] + 8;
			if (cx + bw > x + w) {
				cx = x;
				cy += 70;
			}
			if (cy + bh > y + h - 24) break;
			boolean on = hm.enabled();
			Ui.surface(ctx, cx, cy, bw, Math.min(66, bh), Ui.INSET, on ? Ui.a(Theme.accent(), 0x90) : Ui.LINE);
			try {
				var mat = ctx.getMatrices();
				mat.pushMatrix();
				mat.translate(cx + 4, cy + 4);
				hm.paint(ctx, mc, sz[0], sz[1]);
				mat.popMatrix();
			} catch (RuntimeException e) {
				ctx.drawText(textRenderer, "önizleme yok", cx + 4, cy + 4, Ui.DIM, false);
			}
			hit(cx, cy, bw, Math.min(66, bh), b -> Modules.toggle(hm));
			cx += bw + 6;
			shown++;
		}
		btn(ctx, x, y + h - 22, "HUD Düzenleyici", mx, my, false, b -> client.setScreen(new HudEditScreen()));
	}

	// ---- ANIMASYON
	private void animTab(DrawContext ctx, int x, int y, int w, int h, int half, int mx, int my) {
		optList(ctx, animOpts, x, y, half + 40, h, mx, my);
		int rx = x + half + 52;
		int rw = w - half - 52;
		Ui.section(ctx, textRenderer, rx, y, rw, "CANLI ÖNİZLEME");
		btn(ctx, rx, y + 16, demoOn ? "Kapat" : "Aç", mx, my, demoOn, b -> {
			demoOn = !demoOn;
			demoT = System.currentTimeMillis();
		});
		// ayni parametrelerle: kart gecisi + anahtar
		boolean anim = N55Config.I.animations && N55Config.I.animHover;
		float tt = anim ? Fx.smooth((System.currentTimeMillis() - demoT) * Math.max(0.5f, N55Config.I.animSpeed) / 250f) : 1f;
		float p = demoOn ? tt : 1f - tt;
		if (!anim) p = demoOn ? 1f : 0f;
		int cy = y + 46;
		for (int i = 0; i < 3; i++) {
			float stag = anim ? Fx.smooth(((System.currentTimeMillis() - demoT) * Math.max(0.5f, N55Config.I.animSpeed) - i * 60f) / 220f) : 1f;
			float pp = demoOn ? stag : 1f - stag;
			if (!anim) pp = demoOn ? 1f : 0f;
			int off = (int) ((1f - pp) * 12f * N55Config.I.animIntensity);
			Ui.surface(ctx, rx + off, cy, rw - off, 34, Theme.lerp(Ui.CARD, Ui.CARD_HI, pp), Theme.lerp(Ui.LINE, Ui.a(Theme.accent(), 0x90), pp));
			ctx.drawText(textRenderer, "Önizleme kartı " + (i + 1), rx + off + 10, cy + 13, Ui.TEXT, false);
			Theme.pillT(ctx, rx + rw - 32, cy + 12, pp);
			cy += 40;
		}
	}

	// ---- RENDER
	private void renderTab(DrawContext ctx, int x, int y, int w, int h, int half, int mx, int my) {
		optList(ctx, renderOpts, x, y, half + 40, h, mx, my);
		int rx = x + half + 52;
		int rw = w - half - 52;
		Ui.section(ctx, textRenderer, rx, y, rw, "DURUM");
		int act = 0;
		for (SkyMods.SkyMod sm : Modules.SKY) if (sm.enabled()) act++;
		String[] lines = {
			"FPS: " + client.getCurrentFps(),
			"Aktif gökyüzü efekti: " + act + " / " + Modules.SKY.length,
			"Efekt kalitesi: " + Math.round(N55Config.I.fxQuality * 100) + "%",
			"Gökyüzü saydamlığı: " + Math.round(N55Config.I.skyOpacity * 100) + "%",
			"Profil: " + new String[] {"Dengeli", "Performans", "Görsel", "Özel"}[Math.max(0, Math.min(3, N55Config.I.perfProfile))]};
		int ty = y + 18;
		for (String l : lines) {
			ctx.drawText(textRenderer, l, rx, ty, Ui.MUTED, false);
			ty += 13;
		}
		btn(ctx, rx, ty + 8, "Performans merkezi", mx, my, false, b -> client.setScreen(new PerfScreen()));
	}

	// ---- GOKYUZU
	private void skyTab(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		Ui.section(ctx, textRenderer, x, y, w, "GÖKYÜZÜ EFEKTLERİ (önizlemeyi aç, oyunda aç/kapat)");
		btn(ctx, x + w - 150, y - 4, "GÖKYÜZÜ STÜDYOSU", mx, my, false, b -> client.setScreen(new SkyStudioScreen()));
		int cx = x;
		int cy = y + 22;
		for (SkyMods.SkyMod sm : Modules.SKY) {
			int bw = (w - 12) / 3;
			if (cx + bw > x + w + 1) {
				cx = x;
				cy += 44;
			}
			boolean on = sm.enabled();
			boolean hov = in(cx, cy, bw, 38, mx, my);
			Ui.surface(ctx, cx, cy, bw, 38, hov ? Ui.CARD_HI : Ui.CARD, on ? Ui.a(Theme.accent(), 0x90) : Ui.LINE);
			ctx.drawText(textRenderer, sm.name, cx + 10, cy + 8, on ? Ui.TEXT : Ui.MUTED, false);
			ctx.drawText(textRenderer, on ? "AÇIK  ·  tıkla: önizleme" : "KAPALI  ·  tıkla: önizleme", cx + 10, cy + 22, on ? Theme.secondary() : Ui.DIM, false);
			hit(cx, cy, bw, 38, b -> client.setScreen(new SkyPreviewScreen(sm)));
			cx += bw + 6;
		}
	}
}
