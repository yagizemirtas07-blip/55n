package com.n55.menu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * Tema Studyosu ve Profil Yoneticisi (TENGO x ATSQ tasarim sistemi).
 * Iki sekme: TEMA (hazir/kayitli/ozel renkler) ve PROFIL (isimli ayar dosyalari).
 */
public class StudioScreen extends Screen {
	private record Hit(int x, int y, int w, int h, IntConsumer click) {
	}

	private final List<Hit> hits = new ArrayList<>();
	private int tab;
	private float eff = 1f;
	private TextFieldWidget nameField;
	private TextFieldWidget accField;
	private TextFieldWidget secField;
	private String selProfile;
	private String status = "";
	private long statusT;

	public StudioScreen() {
		super(Text.literal("Stüdyo"));
	}

	private float scale() {
		return Math.max(0.8f, Math.min(2f, N55Config.I.uiScale));
	}

	private TextFieldWidget field(String hint, int max) {
		TextFieldWidget f = new TextFieldWidget(textRenderer, 0, 0, 100, 12, Text.literal(hint));
		f.setDrawsBackground(false);
		f.setMaxLength(max);
		f.setPlaceholder(Text.literal(hint));
		addSelectableChild(f);
		return f;
	}

	@Override
	protected void init() {
		nameField = field("Profil adı", 24);
		accField = field("#RRGGBB", 7);
		secField = field("#RRGGBB", 7);
		accField.setText(hex(N55Config.I.customAccent));
		secField.setText(hex(N55Config.I.customSecondary));
	}

	private static String hex(int argb) {
		return String.format("#%06X", argb & 0xFFFFFF);
	}

	private static int parse(String s, int fallback) {
		try {
			String t = s.trim();
			if (t.startsWith("#")) t = t.substring(1);
			if (t.length() != 6) return fallback;
			return 0xFF000000 | Integer.parseInt(t, 16);
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private void say(String s) {
		status = s;
		statusT = System.currentTimeMillis();
	}

	private static boolean in(int x, int y, int w, int h, int mx, int my) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private int btn(DrawContext ctx, int x, int y, String label, int mx, int my, boolean active, IntConsumer click) {
		int w = textRenderer.getWidth(label) + 16;
		Ui.button(ctx, textRenderer, x, y, w, 20, label, in(x, y, w, 20, mx, my), active);
		hits.add(new Hit(x, y, w, 20, click));
		return x + w + 4;
	}

	@Override
	public void render(DrawContext ctx, int rmx, int rmy, float delta) {
		super.render(ctx, rmx, rmy, delta);
		hits.clear();
		Fx.nebula(ctx, width, height, System.currentTimeMillis(), N55Config.I.nebula);
		ctx.fill(0, 0, width, height, 0xAA070910);
		float s = Math.min(scale(), Math.min(width / 560f, height / 330f));
		eff = s;
		int vw = (int) (width / s);
		int vh = (int) (height / s);
		int mx = (int) (rmx / s);
		int my = (int) (rmy / s);
		int accent = Theme.accent();
		int ww = Math.min(vw - 16, 540);
		int wh = Math.min(vh - 16, 320);
		int wx = (vw - ww) / 2;
		int wy = (vh - wh) / 2;

		var m = ctx.getMatrices();
		m.pushMatrix();
		m.scale(s, s);
		Ui.window(ctx, wx, wy, ww, wh, Ui.PANEL, Ui.LINE);

		// ust cubuk
		ctx.fill(wx + 1, wy + 1, wx + ww - 1, wy + 31, Ui.SURFACE);
		ctx.fill(wx + 1, wy + 31, wx + ww - 1, wy + 32, Ui.LINE);
		Ui.mark(ctx, wx + 10, wy + 10);
		Ui.text(ctx, textRenderer, Ui.brandText(), wx + 30, wy + 11, Ui.TEXT, 1.2f);
		int bx = wx + 170;
		bx = btn(ctx, bx, wy + 6, "TEMA", mx, my, tab == 0, b -> tab = 0);
		bx = btn(ctx, bx, wy + 6, "PROFİL", mx, my, tab == 1, b -> tab = 1);
		int cw = textRenderer.getWidth("Geri") + 16;
		btn(ctx, wx + ww - cw - 8, wy + 6, "Geri", mx, my, false, b -> close());

		int cx = wx + 12;
		int cy = wy + 42;
		int cwid = ww - 24;
		nameField.visible = tab == 1;
		accField.visible = tab == 0;
		secField.visible = tab == 0;
		int fx = 0, fy = 0, fx2 = 0, fy2 = 0, fx3 = 0, fy3 = 0;
		if (tab == 0) {
			drawTheme(ctx, cx, cy, cwid, wh - 42 - 26, mx, my);
			fx = accFx; fy = accFy; fx2 = secFx; fy2 = secFy;
		} else {
			drawProfiles(ctx, cx, cy, cwid, wh - 42 - 26, mx, my);
			fx3 = nameFx; fy3 = nameFy;
		}

		// durum satiri
		ctx.fill(wx + 1, wy + wh - 22, wx + ww - 1, wy + wh - 1, Ui.SURFACE);
		ctx.fill(wx + 1, wy + wh - 22, wx + ww - 1, wy + wh - 21, Ui.LINE);
		boolean fresh = System.currentTimeMillis() - statusT < 4000;
		ctx.drawText(textRenderer, fresh ? status : "Değişiklikler anında kaydedilir.", wx + 10, wy + wh - 15, fresh ? Theme.secondary() : Ui.DIM, false);
		m.popMatrix();

		// metin kutulari (gercek koordinat)
		if (tab == 0) {
			place(ctx, accField, fx, fy, 70, rmx, rmy, delta, s);
			place(ctx, secField, fx2, fy2, 70, rmx, rmy, delta, s);
		} else {
			place(ctx, nameField, fx3, fy3, 150, rmx, rmy, delta, s);
		}
	}

	private int accFx, accFy, secFx, secFy, nameFx, nameFy;

	private void place(DrawContext ctx, TextFieldWidget f, int x, int y, int w, int rmx, int rmy, float delta, float s) {
		f.setX((int) ((x + 5) * s));
		f.setY((int) ((y + 6) * s));
		f.setWidth((int) ((w - 10) * s));
		f.render(ctx, rmx, rmy, delta);
	}

	private void drawTheme(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		int accent = Theme.accent();
		int half = (w - 10) / 2;
		// sol: hazir ve ozel
		Ui.section(ctx, textRenderer, x, y, half, "HAZIR TEMALAR");
		int ry = y + 14;
		for (int i = 0; i < Theme.count(); i++) {
			final int idx = i;
			boolean sel = Theme.index() == i;
			boolean hov = in(x, ry, half, 22, mx, my);
			Theme.round(ctx, x, ry, half, 22, sel ? Ui.a(accent, 0x2C) : (hov ? Ui.CARD_HI : Ui.CARD));
			if (sel) ctx.fill(x, ry + 3, x + 3, ry + 19, accent);
			int c1 = Theme.presetColor(i);
			Theme.round(ctx, x + 9, ry + 5, 12, 12, c1);
			ctx.drawText(textRenderer, Theme.NAMES[i], x + 28, ry + 7, sel ? Ui.TEXT : Ui.MUTED, false);
			if (sel) ctx.drawText(textRenderer, "AKTİF", x + half - 8 - textRenderer.getWidth("AKTİF"), ry + 7, Theme.secondary(), false);
			hits.add(new Hit(x, ry, half, 22, b -> {
				N55Config.I.themeIndex = idx;
				N55Config.save();
			}));
			ry += 25;
		}
		// ozel renk girisi
		ry += 4;
		Ui.section(ctx, textRenderer, x, ry, half, "ÖZEL RENK");
		ry += 14;
		ctx.drawText(textRenderer, "Ana", x, ry + 6, Ui.MUTED, false);
		accFx = x + 34; accFy = ry;
		Ui.surface(ctx, accFx, ry, 70, 20, Ui.INSET, accField.isFocused() ? accent : Ui.LINE);
		Theme.round(ctx, accFx + 76, ry + 4, 12, 12, N55Config.I.customAccent);
		ry += 26;
		ctx.drawText(textRenderer, "İkincil", x, ry + 6, Ui.MUTED, false);
		secFx = x + 34; secFy = ry;
		Ui.surface(ctx, secFx, ry, 70, 20, Ui.INSET, secField.isFocused() ? accent : Ui.LINE);
		Theme.round(ctx, secFx + 76, ry + 4, 12, 12, N55Config.I.customSecondary);
		btn(ctx, x + 34 + 96, ry - 13, "Uygula", mx, my, false, b -> {
			N55Config.I.customAccent = parse(accField.getText(), N55Config.I.customAccent);
			N55Config.I.customSecondary = parse(secField.getText(), N55Config.I.customSecondary);
			N55Config.I.themeIndex = Theme.CUSTOM;
			N55Config.save();
			say("Özel tema uygulandı.");
		});

		// sag: kayitli temalar + onizleme
		int rx = x + half + 10;
		Ui.section(ctx, textRenderer, rx, y, half, "KAYITLI TEMALARIM");
		int ty = y + 14;
		int bx = rx;
		bx = btn(ctx, bx, ty, "Mevcutu kaydet", mx, my, false, b -> {
			if (N55Config.I.themes.size() >= 8) {
				say("En fazla 8 tema saklanır.");
				return;
			}
			N55Config.I.themes.add("Tema " + (N55Config.I.themes.size() + 1) + "\t" + Theme.accent() + "\t" + Theme.secondary());
			N55Config.save();
			say("Tema kaydedildi.");
		});
		btn(ctx, bx, ty, "Panodan al", mx, my, false, b -> {
			String clip = client.keyboard.getClipboard();
			try {
				String[] p = clip.trim().split(",");
				int a = parse(p[0], 0);
				int c = parse(p[1], 0);
				if (a == 0 || c == 0) throw new IllegalArgumentException();
				N55Config.I.themes.add("İçe aktarılan\t" + a + "\t" + c);
				N55Config.save();
				say("Tema panodan alındı.");
			} catch (RuntimeException e) {
				say("Panoda '#RRGGBB,#RRGGBB' biçiminde tema yok.");
			}
		});
		ty += 26;
		List<String> th = new ArrayList<>(N55Config.I.themes);
		if (th.isEmpty()) ctx.drawText(textRenderer, "Henüz kayıtlı tema yok.", rx, ty + 4, Ui.DIM, false);
		for (int i = 0; i < th.size() && i < 6; i++) {
			final int idx = i;
			String[] p = th.get(i).split("\t");
			if (p.length < 3) continue;
			int a;
			int c;
			try {
				a = Integer.parseInt(p[1]);
				c = Integer.parseInt(p[2]);
			} catch (NumberFormatException e) {
				continue;
			}
			final int fa = a;
			final int fc = c;
			boolean hov = in(rx, ty, half, 20, mx, my);
			Theme.round(ctx, rx, ty, half, 20, hov ? Ui.CARD_HI : Ui.CARD);
			Theme.round(ctx, rx + 6, ty + 4, 12, 12, a);
			Theme.round(ctx, rx + 20, ty + 4, 12, 12, c);
			ctx.drawText(textRenderer, p[0], rx + 38, ty + 6, Ui.MUTED, false);
			int dx = rx + half - 16;
			ctx.drawText(textRenderer, "x", dx + 4, ty + 6, in(dx, ty, 16, 20, mx, my) ? 0xFFFF6B6B : Ui.DIM, false);
			hits.add(new Hit(dx, ty, 16, 20, b -> {
				if (idx < N55Config.I.themes.size()) N55Config.I.themes.remove(idx);
				N55Config.save();
			}));
			int ax = dx - 14;
			ctx.drawText(textRenderer, "↗", ax + 2, ty + 6, in(ax, ty, 14, 20, mx, my) ? Ui.TEXT : Ui.DIM, false);
			hits.add(new Hit(ax, ty, 14, 20, b -> {
				client.keyboard.setClipboard(hex(fa) + "," + hex(fc));
				say("Tema panoya kopyalandı.");
			}));
			hits.add(new Hit(rx, ty, half - 32, 20, b -> {
				N55Config.I.customAccent = fa;
				N55Config.I.customSecondary = fc;
				N55Config.I.themeIndex = Theme.CUSTOM;
				accField.setText(hex(fa));
				secField.setText(hex(fc));
				N55Config.save();
			}));
			ty += 23;
		}

		// canli onizleme
		int py = y + h - 70;
		Ui.section(ctx, textRenderer, rx, py, half, "CANLI ÖNİZLEME");
		py += 14;
		Ui.surface(ctx, rx, py, half, 50, Ui.INSET, Ui.LINE);
		Ui.mark(ctx, rx + 8, py + 8);
		Ui.text(ctx, textRenderer, Ui.brandText(), rx + 28, py + 9, Ui.TEXT, 1.1f);
		Theme.pill(ctx, rx + 8, py + 30, true);
		ctx.drawText(textRenderer, "Aktif modül", rx + 36, py + 31, Ui.TEXT, false);
		Ui.badge(ctx, textRenderer, rx + half - 8, py + 8, "12/24", Theme.secondary());
		ctx.fill(rx + half - 70, py + 33, rx + half - 10, py + 36, Ui.a(accent, 0xC0));
		ctx.fill(rx + half - 70, py + 38, rx + half - 30, py + 41, Ui.a(Theme.secondary(), 0xC0));
	}

	private void drawProfiles(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		int accent = Theme.accent();
		int half = (w - 10) / 2;
		Ui.section(ctx, textRenderer, x, y, half, "PROFİLLER");
		List<String> list = N55Config.listProfiles();
		int ry = y + 14;
		if (list.isEmpty()) ctx.drawText(textRenderer, "Profil yok. Sağdan oluştur.", x, ry + 4, Ui.DIM, false);
		for (int i = 0; i < list.size() && i < 9; i++) {
			final String n = list.get(i);
			boolean sel = n.equals(selProfile);
			boolean hov = in(x, ry, half, 22, mx, my);
			Theme.round(ctx, x, ry, half, 22, sel ? Ui.a(accent, 0x2C) : (hov ? Ui.CARD_HI : Ui.CARD));
			if (sel) ctx.fill(x, ry + 3, x + 3, ry + 19, accent);
			ctx.drawText(textRenderer, textRenderer.trimToWidth(n, half - 20), x + 10, ry + 7, sel ? Ui.TEXT : Ui.MUTED, false);
			hits.add(new Hit(x, ry, half, 22, b -> selProfile = n));
			ry += 25;
		}

		int rx = x + half + 10;
		Ui.section(ctx, textRenderer, rx, y, half, "YENİ PROFİL");
		nameFx = rx; nameFy = y + 14;
		Ui.surface(ctx, rx, y + 14, 150, 20, Ui.INSET, nameField.isFocused() ? accent : Ui.LINE);
		btn(ctx, rx + 154, y + 14, "Kaydet", mx, my, false, b -> {
			String n = nameField.getText().trim();
			if (n.isEmpty()) {
				say("Önce bir ad yaz.");
				return;
			}
			say(N55Config.saveProfileNamed(n) ? "Profil kaydedildi: " + n : "Kaydedilemedi.");
			selProfile = n.replaceAll("[^\\p{L}\\p{N}._-]", "_");
		});
		int ay = y + 48;
		Ui.section(ctx, textRenderer, rx, ay, half, selProfile == null ? "SEÇİLİ PROFİL YOK" : "SEÇİLİ: " + selProfile);
		ay += 14;
		if (selProfile != null) {
			final String sp = selProfile;
			int bx = rx;
			bx = btn(ctx, bx, ay, "Yükle", mx, my, false, b -> say(N55Config.loadProfileNamed(sp) ? "Profil yüklendi." : "Profil okunamadı."));
			bx = btn(ctx, bx, ay, "Üzerine yaz", mx, my, false, b -> say(N55Config.saveProfileNamed(sp) ? "Profil güncellendi." : "Yazılamadı."));
			ay += 24;
			bx = rx;
			bx = btn(ctx, bx, ay, "Çoğalt", mx, my, false, b -> {
				String c = N55Config.copyProfileNamed(sp);
				say(c == null ? "Çoğaltılamadı." : "Oluşturuldu: " + c);
			});
			bx = btn(ctx, bx, ay, "Sil", mx, my, false, b -> {
				say(N55Config.deleteProfileNamed(sp) ? "Profil silindi." : "Silinemedi.");
				selProfile = null;
			});
			ay += 24;
			bx = rx;
			btn(ctx, bx, ay, "Panoya kopyala", mx, my, false, b -> {
				client.keyboard.setClipboard(N55Config.exportJson());
				say("Mevcut ayarlar panoya kopyalandı.");
			});
			ay += 24;
		}
		ay += 4;
		Ui.section(ctx, textRenderer, rx, ay, half, "İÇE AKTAR");
		ay += 14;
		btn(ctx, rx, ay, "Panodan profil oluştur", mx, my, false, b -> {
			String n = nameField.getText().trim();
			if (n.isEmpty()) n = "ice-aktarilan";
			say(N55Config.importProfile(n, client.keyboard.getClipboard()) ? "İçe aktarıldı: " + n : "Panodaki veri geçerli değil.");
		});
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		double mx = click.x() / eff;
		double my = click.y() / eff;
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (mx < h.x() || mx >= h.x() + h.w() || my < h.y() || my >= h.y() + h.h()) continue;
			h.click().accept(click.button());
			return true;
		}
		return super.mouseClicked(click, doubled);
	}

	@Override
	public void close() {
		N55Config.save();
		client.setScreen(new PanelScreen());
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
