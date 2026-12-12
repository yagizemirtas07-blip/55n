package com.n55.menu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/** 55N ana menusu: ust sekmeler, sol kategoriler, arama, iki sutun modul kartlari, nebula arka plan. */
public class ClickGuiScreen extends Screen {
	private static final float HOLD = 1400f;
	private static final float INTRO_END = 2650f;
	private static final int SIDE = 94;
	private static final int TOP = 32;
	private static final int CARD_H = 28;
	private static final int GAP = 5;
	private static final String[] TABS = {"MODÜLLER", "HUD DÜZENİ", "AYARLAR", "PANEL"};
	private static final Locale TR = Locale.forLanguageTag("tr");

	private record Hit(int x, int y, int w, int h, IntConsumer click, Opt opt) {
	}

	private static final int BOT = 16;
	private long closeT;
	private final java.util.Map<Mod, String> keyHints = new java.util.HashMap<>();
	private long lastKeyRefresh;
	private long clickT;
	private float effClick;
	private float a0;
	private final boolean intro;
	private long t0;
	private final List<Hit> hits = new ArrayList<>();
	private final List<Opt> globalOpts = new ArrayList<>();
	private Hit dragOpt;
	private TextFieldWidget search;
	private String query = "";
	private int tab;
	private Cat cat = Cat.HUD;
	private int scroll;
	private int maxScroll;
	private Mod openMod;
	private boolean themeOpen;
	private boolean live;
	private int wx;
	private int wy;
	private int ww;
	private int wh;

	public ClickGuiScreen(boolean playIntro) {
		super(Text.literal("55N Menü"));
		this.intro = playIntro && N55Config.I.introEnabled;
		this.t0 = System.currentTimeMillis();

		globalOpts.addAll(Settings.build());
	}

	private void layout() {
		int bw = Math.min(width, Math.max(360, Math.min(640, width - 30)));
		int bh = Math.min(height, Math.max(230, Math.min(350, height - 24)));
		ww = Math.min(width, Math.max(360, (int) (bw * N55Config.I.winW / 100f)));
		wh = Math.min(height, Math.max(230, (int) (bh * N55Config.I.winH / 100f)));
		wx = (width - ww) / 2;
		wy = (height - wh) / 2;
	}

	@Override
	protected void init() {
		layout();
		search = new TextFieldWidget(textRenderer, 0, 0, 100, 12, Text.literal("Ara"));
		search.setDrawsBackground(false);
		search.setMaxLength(24);
		search.setPlaceholder(Text.literal("Modül ara..."));
		search.setChangedListener(s -> {
			query = s.trim().toLowerCase(TR);
			scroll = 0;
		});
		addSelectableChild(search);
	}

	private static float speed() {
		return Math.max(0.5f, Math.min(2f, N55Config.I.animSpeed));
	}

	/** Giris zaman cizelgesi: tiklayana kadar HOLD'da bekler, sonra gecis oynar. */
	private float eff(long now) {
		if (clickT == 0L) return Math.min((now - t0) * speed(), HOLD);
		return Math.min(effClick + (now - clickT) * speed(), INTRO_END + 100f);
	}

	@Override
	public void close() {
		if (!N55Config.I.animations || introRunning()) {
			client.setScreen(null);
			return;
		}
		if (closeT == 0L) closeT = System.currentTimeMillis();
	}

	private boolean introRunning() {
		return intro && (clickT == 0L || eff(System.currentTimeMillis()) < INTRO_END);
	}

	private void hit(int x, int y, int w, int h, IntConsumer c) {
		if (live) hits.add(new Hit(x, y, w, h, c, null));
	}

	private static boolean in(int x, int y, int w, int h, int mx, int my) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	private String up(String s) {
		return s.toUpperCase(TR);
	}

	// ---------------- cizim ----------------

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		super.render(ctx, mx, my, delta);
		layout();
		hits.clear();

		long now = System.currentTimeMillis();
		float sp = speed();
		float e = intro ? eff(now) : INTRO_END + 5000f;
		boolean running = intro && (clickT == 0L || e < INTRO_END);
		live = !running;
		search.visible = !running && tab == 0 && openMod == null;

		Fx.nebula(ctx, width, height, now, N55Config.I.nebula);

		float cxC = width / 2f;
		float cyC = height / 2f;
		if (running) {
			float starA = clickT == 0L ? 1f : 1f - Fx.smooth((e - HOLD) / 700f);
			Fx.stars(ctx, width, height, cxC, cyC, (now - t0) / 1000f * sp, starA);
			Fx.shock(ctx, cxC, cyC, e, width, height);
		}

		// pencere: logo ucarken yumusakca buyuyerek acilir
		float slide = Fx.smooth((e - (HOLD + 50f)) / 900f);
		if (closeT != 0L) {
			float cl = Fx.smooth((now - closeT) * sp / 200f);
			if (cl >= 1f) {
				client.setScreen(null);
				return;
			}
			slide = Math.min(slide, 1f - cl);
			live = false;
		}
		if (now - lastKeyRefresh > 500L) {
			lastKeyRefresh = now;
			for (var en : N55Mod.MOD_KEYS.entrySet()) {
				var kb = en.getValue();
				keyHints.put(en.getKey(), kb.isUnbound() ? "" : textRenderer.trimToWidth(kb.getBoundKeyLocalizedText().getString(), 30));
			}
		}
		if (slide > 0f) {
			float sc = Fx.lerp(0.86f, 1f, Fx.easeOutQuint(slide));
			var m = ctx.getMatrices();
			m.pushMatrix();
			m.translate(wx + ww / 2f, wy + wh / 2f + (1f - slide) * 14f);
			m.scale(sc, sc);
			m.translate(-(wx + ww / 2f), -(wy + wh / 2f));
			drawWindow(ctx, mx, my);
			int veil = (int) (200 * (1f - slide));
			if (veil > 3) ctx.fill(wx - 2, wy - 2, wx + ww + 2, wy + wh + 2, Theme.alpha(0xFF050310, veil));
			m.popMatrix();
		}

		// logo: buyuyerek belirir, kendi etrafinda doner, tiklaninca sol uste suzulur
		float fly = Fx.smooth((e - HOLD) / 1100f);
		float lx = Fx.lerp(cxC, wx + 32, fly);
		float ly = Fx.lerp(cyC - 8f, wy + 16, fly);
		float grow = Fx.easeOutBack(Fx.clamp01(e / 800f));
		float scale = Fx.lerp(7f, 1.5f, fly) * grow;
		float tau = (float) (Math.PI * 2.0);
		float angle;
		if (e < HOLD) {
			angle = -(float) (Math.PI * 3.0) * (1f - Fx.easeOutQuint(e / HOLD));
		} else if (clickT == 0L) {
			angle = ((now - t0) * sp - HOLD) / 3200f * tau;
		} else {
			float target = a0 + (a0 % tau < 0.05f ? 0f : tau - a0 % tau);
			angle = Fx.lerp(a0, target, Fx.smooth((now - clickT) * sp / 800f));
		}
		float swayAmp = running ? (clickT == 0L ? 0f : Fx.smooth((e - 1900f) / 700f)) : 1f;
		float sway = 0.4f * (float) Math.sin(now / 800.0) * swayAmp;
		Fx.logo(ctx, textRenderer, lx, ly, scale, angle + sway, 1f);

		if (running && clickT == 0L && e >= HOLD * 0.6f) {
			float a = Fx.smooth((e - HOLD * 0.6f) / (HOLD * 0.4f));
			float pulse = 0.6f + 0.4f * (float) Math.sin(now / 380.0);
			Text s = Text.literal("GEÇMEK İÇİN TIKLA").styled(st -> st.withBold(true));
			int ty = (int) (cyC + 62f);
			ctx.drawText(textRenderer, s, (width - textRenderer.getWidth(s)) / 2, ty,
				Theme.alpha(Theme.WHITE, (int) (255 * a * pulse)), false);
			ctx.fill(width / 2 - 36, ty + 12, width / 2 + 36, ty + 13, Theme.alpha(Theme.accent(), (int) (200 * a * pulse)));
		}
	}

	private void drawWindow(DrawContext ctx, int mx, int my) {
		int accent = Theme.accent();

		Ui.window(ctx, wx, wy, ww, wh, Ui.SURFACE, Ui.LINE);
		Theme.round(ctx, wx + 1, wy + 1, ww - 2, TOP - 1, 0xFF0E1015);
		ctx.fill(wx + 1, wy + TOP, wx + ww - 1, wy + TOP + 1, Ui.LINE);

		int tx = wx + 64;
		for (int i = 0; i < TABS.length; i++) {
			final int idx = i;
			Text label = Text.literal(TABS[i]).styled(s -> s.withBold(true));
			int tw = textRenderer.getWidth(label) + 16;
			int ty = wy + 7;
			boolean sel = tab == i;
			boolean hov = live && in(tx, ty, tw, 18, mx, my);
			if (sel) ctx.fill(tx + 2, wy + TOP - 2, tx + tw - 2, wy + TOP, accent);
			else if (hov) Theme.round(ctx, tx, ty, tw, 18, 0x14FFFFFF);
			ctx.drawText(textRenderer, label, tx + 8, ty + 5, sel || hov ? Ui.TEXT : Ui.MUTED, false);
			hit(tx, ty, tw, 18, b -> {
				if (b != 0) return;
				if (idx == 3) {
					client.setScreen(new PanelScreen());
				} else if (idx == 1) {
					client.setScreen(new HudEditScreen());
				} else {
					tab = idx;
					scroll = 0;
					openMod = null;
				}
			});
			tx += tw + 6;
		}

		// tema acilir menusu + kapat
		int dx = wx + ww - 128;
		Theme.round(ctx, dx, wy + 7, 92, 18, 0xFF161A22);
		Theme.roundOutline(ctx, dx, wy + 7, 92, 18, Theme.alpha(accent, 0x80));
		String tn = textRenderer.trimToWidth("TEMA: " + up(Theme.NAMES[Theme.index()]), 76);
		ctx.drawText(textRenderer, tn, dx + 6, wy + 12, Theme.WHITE, false);
		ctx.drawText(textRenderer, "v", dx + 82, wy + 12, Theme.accentLight(), false);
		hit(dx, wy + 7, 92, 18, b -> themeOpen = !themeOpen);

		ctx.drawText(textRenderer, "X", wx + ww - 18, wy + 12, Theme.GRAY, false);
		hit(wx + ww - 24, wy + 7, 18, 18, b -> close());

		if (tab == 0) {
			drawSidebar(ctx, mx, my);
			drawModules(ctx, mx, my);
		} else if (tab == 2) {
			drawGlobal(ctx, mx, my);
		}

		int act = 0;
		for (Mod md : Modules.ALL) if (md.enabled()) act++;
		Ui.statusBar(ctx, textRenderer, wx + 1, wy + wh - BOT - 1, ww - 2, BOT, act);

		if (openMod != null) drawDrawer(ctx, mx, my);

		if (themeOpen) {
			for (int i = 0; i < Theme.count(); i++) {
				final int idx = i;
				int iy = wy + 27 + i * 16;
				boolean hov = live && in(dx, iy, 92, 16, mx, my);
				Theme.round(ctx, dx, iy, 92, 16, hov ? 0xFF222836 : 0xFF161A22);
				Theme.rect(ctx, dx + 5, iy + 4, 8, 8, Theme.presetColor(i));
				ctx.drawText(textRenderer, up(Theme.NAMES[i]), dx + 17, iy + 4, Theme.WHITE, false);
				hit(dx, iy, 92, 16, b -> {
					N55Config.I.themeIndex = idx;
					N55Config.save();
					themeOpen = false;
				});
			}
		}
	}

	private void drawSidebar(DrawContext ctx, int mx, int my) {
		int accent = Theme.accent();
		int x = wx + 8;
		int y = wy + TOP + 10;
		int w = SIDE - 12;
		for (Cat c : Cat.values()) {
			final Cat cc = c;
			boolean sel = cat == c && query.isEmpty();
			boolean hov = live && in(x, y, w, 22, mx, my);
			int col = Ui.catColor(c);
			if (sel) {
				Theme.round(ctx, x, y, w, 22, Ui.a(col, 0x20));
				ctx.fill(x, y + 3, x + 2, y + 19, col);
			} else if (hov) {
				Theme.round(ctx, x, y, w, 22, Ui.CARD_HI);
			}
			Ui.icon(ctx, Ui.catIcon(c), x + 8, y + 7, sel ? col : (hov ? Ui.TEXT : Ui.MUTED));
			ctx.drawText(textRenderer, c.label, x + 21, y + 7, sel || hov ? Ui.TEXT : Ui.MUTED, false);
			int onCount = 0;
			for (Mod mm : Modules.byCat(c)) if (mm.enabled()) onCount++;
			String n = onCount + "/" + Modules.byCat(c).size();
			ctx.drawText(textRenderer, n, x + w - 5 - textRenderer.getWidth(n), y + 7, Ui.DIM, false);
			hit(x, y, w, 22, b -> {
				cat = cc;
				scroll = 0;
				search.setText("");
			});
			y += 26;
		}

		int ly = wy + wh - BOT - 30;
		Ui.surface(ctx, x, ly, w, 22, Ui.CARD, Ui.LINE);
		Ui.icon(ctx, 2, x + 8, ly + 7, 0xFF4CE0A0);
		ctx.drawText(textRenderer, "ADİL OYUN", x + 21, ly + 7, Ui.MUTED, false);
	}

	private void drawModules(DrawContext ctx, int mx, int my) {
		int accent = Theme.accent();
		int cx = wx + SIDE + 10;
		int cw = ww - SIDE - 20;
		int vy = wy + TOP + 34;
		int vh = wh - TOP - 38 - BOT;

		List<Mod> list = query.isEmpty() ? Modules.byCat(cat) : Modules.search(query);

		// arama kutusu
		int sw = Math.min(180, cw - 80);
		int sy = wy + TOP + 8;
		Theme.round(ctx, cx, sy, sw, 18, 0xFF0F1218);
		Theme.roundOutline(ctx, cx, sy, sw, 18, 0x40FFFFFF);
		Theme.outline(ctx, cx + 5, sy + 5, 6, 6, Theme.GRAY);
		ctx.fill(cx + 10, sy + 10, cx + 12, sy + 12, Theme.GRAY);
		search.setX(cx + 17);
		search.setY(sy + 5);
		search.setWidth(sw - 22);
		if (search.visible) search.render(ctx, mx, my, 0f);
		String cnt = list.size() + " MODÜL";
		ctx.drawText(textRenderer, cnt, cx + cw - textRenderer.getWidth(cnt), sy + 5, Theme.GRAY, false);

		int cardW = (cw - 6) / 2;
		int rows = (list.size() + 1) / 2;
		int total = Math.max(0, rows * (CARD_H + GAP) - GAP);
		maxScroll = Math.max(0, total - vh);
		scroll = Math.max(0, Math.min(scroll, maxScroll));

		ctx.enableScissor(cx - 2, vy, cx + cw + 2, vy + vh);
		for (int i = 0; i < list.size(); i++) {
			Mod m = list.get(i);
			int x = cx + (i % 2) * (cardW + 6);
			int y = vy + (i / 2) * (CARD_H + GAP) - scroll;
			if (y + CARD_H < vy || y > vy + vh) continue;

			boolean on = m.enabled();
			boolean inView = my >= vy && my < vy + vh;
			boolean hov = live && inView && in(x, y, cardW, CARD_H, mx, my);
			Ui.surface(ctx, x, y, cardW, CARD_H, on ? Ui.a(accent, 0x1C) : (hov ? Ui.CARD_HI : Ui.CARD),
				on ? Ui.a(accent, 0x90) : (hov ? Ui.a(accent, 0x50) : Ui.LINE));
			if (on) ctx.fill(x, y + 3, x + 2, y + CARD_H - 3, accent);

			final boolean onNow = on;
			Text nameText = Text.literal(m.name).styled(s -> s.withBold(onNow));
			ctx.drawText(textRenderer, nameText, x + 9, y + 5, Ui.TEXT, false);
			int nx = x + 9 + textRenderer.getWidth(nameText) + 5;
			if (N55Config.I.favorites.contains(m.id)) {
				Ui.icon(ctx, 4, nx, y + 5, 0xFFFFD34D);
				nx += 11;
			}
			String kh = keyHints.getOrDefault(m, "");
			if (!kh.isEmpty() && nx + textRenderer.getWidth(kh) < x + cardW - 56) {
				ctx.drawText(textRenderer, kh, nx, y + 5, Ui.DIM, false);
			}
			ctx.drawText(textRenderer, textRenderer.trimToWidth(m.desc, cardW - 62), x + 9, y + 16, Ui.MUTED, false);

			int bx = x + cardW - 52;
			int by = y + (CARD_H - 14) / 2;
			boolean bh = live && inView && in(bx, by, 14, 14, mx, my);
			Ui.surface(ctx, bx, by, 14, 14, bh ? Ui.CARD_HI : Ui.INSET, Ui.LINE);
			Ui.icon(ctx, 6, bx + 3, by + 3, bh ? Ui.TEXT : Ui.MUTED);
			Theme.pill(ctx, x + cardW - 30, y + (CARD_H - 10) / 2, on);

			// tiklama bolgeleri (gorunur alana kirpilmis)
			int cy1 = Math.max(y, vy);
			int cy2 = Math.min(y + CARD_H, vy + vh);
			if (cy2 > cy1) {
				hit(x, cy1, cardW, cy2 - cy1, b -> {
					if (b == 0) Modules.toggle(m);
					else if (b == 1 && !m.opts.isEmpty()) openMod = m;
					else if (b == 2) Modules.toggleFav(m);
				});
				int by1 = Math.max(by, vy);
				int by2 = Math.min(by + 14, vy + vh);
				if (by2 > by1) {
					hit(bx, by1, 14, by2 - by1, b -> {
						if (b == 0 && !m.opts.isEmpty()) openMod = m;
					});
				}
			}
		}
		ctx.disableScissor();

		if (maxScroll > 0) {
			int tx = wx + ww - 7;
			ctx.fill(tx, vy, tx + 3, vy + vh, 0x22FFFFFF);
			int th = Math.max(16, vh * vh / total);
			int ty = vy + (int) ((vh - th) * (scroll / (float) maxScroll));
			ctx.fill(tx, ty, tx + 3, ty + th, Theme.alpha(accent, 0xC0));
		}
		if (list.isEmpty()) {
			ctx.drawText(textRenderer, "Eşleşen modül yok.", cx, vy + 6, Theme.GRAY, false);
		}
	}

	private void drawGlobal(DrawContext ctx, int mx, int my) {
		int cx = wx + SIDE + 10;
		int cw = Math.min(ww - SIDE - 20, 320);
		int vy = wy + TOP + 6;
		int vh = wh - TOP - 12 - BOT;
		int total = 0;
		for (Opt o : globalOpts) total += o.height() + 15;
		maxScroll = Math.max(0, total - vh);
		scroll = Math.max(0, Math.min(scroll, maxScroll));
		int y = vy - scroll;
		ctx.enableScissor(wx + 1, vy, wx + ww - 1, vy + vh);
		for (Opt o : globalOpts) {
			int h = o.height() + 10;
			if (y + h >= vy && y <= vy + vh) {
				Theme.round(ctx, cx, y, cw, h, 0xFF161A22);
				Theme.roundOutline(ctx, cx, y, cw, h, 0x30FFFFFF);
				boolean hov = live && my >= vy && my < vy + vh && in(cx + 10, y + 5, cw - 20, o.height(), mx, my);
				o.draw(ctx, textRenderer, cx + 10, y + 5, cw - 20, hov);
				int y1 = Math.max(y + 5, vy);
				int y2 = Math.min(y + 5 + o.height(), vy + vh);
				if (live && y2 > y1) hits.add(new Hit(cx + 10, y1, cw - 20, y2 - y1, null, o));
			}
			y += h + 5;
		}
		ctx.disableScissor();
	}

	private List<String> wrap(String s, int w) {
		List<String> out = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : s.split(" ")) {
			String test = line.length() == 0 ? word : line + " " + word;
			if (textRenderer.getWidth(test) > w && line.length() > 0) {
				out.add(line.toString());
				line = new StringBuilder(word);
			} else {
				line = new StringBuilder(test);
			}
		}
		if (line.length() > 0) out.add(line.toString());
		return out;
	}

	private void drawDrawer(DrawContext ctx, int mx, int my) {
		Mod m = openMod;
		int accent = Theme.accent();
		ctx.fill(wx + 1, wy + TOP + 1, wx + ww - 1, wy + wh - 1, 0xAA000000);
		hit(wx, wy + TOP, ww, wh - TOP, b -> openMod = null);

		int dw = Math.min(214, ww - 40);
		int dx = wx + ww - dw - 10;
		int dy = wy + TOP + 8;
		int dh = wh - TOP - 18 - BOT;
		Theme.round(ctx, dx, dy, dw, dh, 0xF7111419);
		Theme.roundOutline(ctx, dx, dy, dw, dh, Theme.alpha(accent, 0xB0));
		hit(dx, dy, dw, dh, b -> {
		});

		ctx.drawText(textRenderer, Text.literal(up(m.name)).styled(s -> s.withBold(true)), dx + 10, dy + 8,
			Theme.accentLight(), false);
		ctx.drawText(textRenderer, "X", dx + dw - 16, dy + 8, Theme.GRAY, false);
		hit(dx + dw - 22, dy + 4, 18, 16, b -> openMod = null);

		int y = dy + 22;
		for (String l : wrap(m.desc, dw - 20)) {
			ctx.drawText(textRenderer, l, dx + 10, y, 0xFF8B93A6, false);
			y += 10;
		}
		y += 4;
		ctx.fill(dx + 8, y, dx + dw - 8, y + 1, Theme.alpha(accent, 0x50));
		y += 6;

		boolean on = m.enabled();
		boolean hov = live && in(dx + 10, y, dw - 20, 16, mx, my);
		ctx.drawText(textRenderer, "Aktif", dx + 10, y + 4, hov ? Theme.WHITE : Theme.GRAY, false);
		Theme.pill(ctx, dx + dw - 32, y + 3, on);
		hit(dx + 10, y, dw - 20, 16, b -> {
			if (b == 0) Modules.toggle(m);
		});
		y += 20;

		ctx.enableScissor(dx, y, dx + dw, dy + dh - 2);
		for (Opt o : m.opts) {
			int h = o.height();
			boolean oh = live && in(dx + 10, y, dw - 20, h, mx, my);
			o.draw(ctx, textRenderer, dx + 10, y, dw - 20, oh);
			if (live) hits.add(new Hit(dx + 10, y, dw - 20, h, null, o));
			y += h + 4;
		}
		ctx.disableScissor();
		ctx.drawText(textRenderer, "Tuş: Ayarlar > Kontroller > 55N Menü", dx + 10, dy + dh - 12, 0xFF8B93A6, false);
	}

	// ---------------- girdi ----------------

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (introRunning()) {
			long now = System.currentTimeMillis();
			if (clickT == 0L) {
				float sp = speed();
				effClick = Math.min((now - t0) * sp, HOLD);
				float ang = ((now - t0) * sp - HOLD) / 3200f * (float) (Math.PI * 2.0);
				a0 = ang > 0f ? ang : 0f;
				clickT = now;
			} else {
				effClick = INTRO_END;
				clickT = now;
			}
			return true;
		}
		double mx = click.x();
		double my = click.y();
		int btn = click.button();
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (mx < h.x() || mx >= h.x() + h.w() || my < h.y() || my >= h.y() + h.h()) continue;
			if (h.opt() != null) {
				h.opt().click(mx, h.x(), h.w(), btn);
				if (btn == 0 && h.opt().draggable()) dragOpt = h;
			} else {
				h.click().accept(btn);
			}
			return true;
		}
		return super.mouseClicked(click, doubled);
	}

	@Override
	public boolean mouseDragged(Click click, double offsetX, double offsetY) {
		if (dragOpt != null) {
			dragOpt.opt().drag(click.x(), dragOpt.x(), dragOpt.w());
			return true;
		}
		return super.mouseDragged(click, offsetX, offsetY);
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (dragOpt != null) {
			dragOpt = null;
			N55Config.save();
			return true;
		}
		return super.mouseReleased(click);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		if ((tab == 0 || tab == 2) && openMod == null) {
			scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (verticalAmount * 18)));
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void removed() {
		N55Config.save();
	}
}
