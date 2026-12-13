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
	private static final int SIDE = 124;
	private static final int RW = 214;
	private static final int TOP = 36;
	private static final int CARD_H = 38;
	private static final int GAP = 5;
	private static final String[] TABS = {"MODÜLLER", "HUD DÜZENİ", "AYARLAR", "PANEL"};
	private static final Locale TR = Locale.forLanguageTag("tr");

	private record Hit(int x, int y, int w, int h, IntConsumer click, Opt opt) {
	}

	private static final int BOT = 20;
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
	private Mod sel;
	private int view;
	private int dscroll;
	private int sort;
	private static final String[] SORTS = {"SIRA: VARSAYILAN", "SIRA: A-Z", "SIRA: AÇIKLAR ÖNCE"};
	private int dmax;
	private final java.util.Map<Mod, float[]> anim = new java.util.HashMap<>();
	private long lastAnim;
	private long listT;
	private String lastKey = "";
	private float ui = 1f;
	private int vw;
	private int vh;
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
		float u = Math.max(0.8f, Math.min(2f, N55Config.I.uiScale));
		u = Math.max(0.5f, Math.min(u, Math.min(width / 540f, height / 300f)));
		ui = u;
		vw = (int) (width / u);
		vh = (int) (height / u);
		int bw = Math.min(vw - 12, 800);
		int bh = Math.min(vh - 12, 440);
		ww = Math.min(vw, Math.max(440, (int) (bw * N55Config.I.winW / 100f)));
		wh = Math.min(vh, Math.max(260, (int) (bh * N55Config.I.winH / 100f)));
		wx = (vw - ww) / 2;
		wy = (vh - wh) / 2;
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
		if (!N55Config.I.animations || !N55Config.I.animClose || introRunning()) {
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
		search.visible = !running && tab == 0;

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
			m.scale(ui, ui);
			m.translate(wx + ww / 2f, wy + wh / 2f + (1f - slide) * 14f);
			m.scale(sc, sc);
			m.translate(-(wx + ww / 2f), -(wy + wh / 2f));
			drawWindow(ctx, (int) (mx / ui), (int) (my / ui));
			int veil = (int) (200 * (1f - slide));
			if (veil > 3) ctx.fill(wx - 2, wy - 2, wx + ww + 2, wy + wh + 2, Theme.alpha(0xFF050310, veil));
			m.popMatrix();
			if (search.visible && slide >= 1f) search.render(ctx, mx, my, delta);
		}

		// logo: buyuyerek belirir, kendi etrafinda doner, tiklaninca sol uste suzulur
		float fly = Fx.smooth((e - HOLD) / 1100f);
		float lx = Fx.lerp(cxC, (wx + 38) * ui, fly);
		float ly = Fx.lerp(cyC - 8f, (wy + 18) * ui, fly);
		float grow = Fx.easeOutBack(Fx.clamp01(e / 800f));
		float scale = Fx.lerp(7f, 1.5f * ui, fly) * grow;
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

		int tx = wx + 82;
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
					dscroll = 0;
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

	private static final String[] VIEWS = {"FAVORİLER", "SON KULLANILAN", "AKTİF"};
	private static final int[] VIEW_ICONS = {4, 5, 6};

	private static List<Mod> lookup(List<String> ids) {
		List<Mod> out = new ArrayList<>();
		for (String id : ids) {
			for (Mod m : Modules.ALL) {
				if (m.id.equals(id)) {
					out.add(m);
					break;
				}
			}
		}
		return out;
	}

	private List<Mod> currentList() {
		if (!query.isEmpty()) return Modules.search(query);
		switch (view) {
			case 1:
				return lookup(N55Config.I.favorites);
			case 2:
				return lookup(N55Config.I.recent);
			case 3: {
				List<Mod> out = new ArrayList<>();
				for (Mod m : Modules.ALL) if (m.enabled()) out.add(m);
				return out;
			}
			default:
				return Modules.byCat(cat);
		}
	}

	private List<Mod> visibleList() {
		List<Mod> base = currentList();
		if (sort == 0) return base;
		List<Mod> l = new ArrayList<>(base);
		if (sort == 1) l.sort((p, q) -> p.name.compareToIgnoreCase(q.name));
		else l.sort((p, q) -> Boolean.compare(q.enabled(), p.enabled()));
		return l;
	}

	private String currentTitle() {
		if (!query.isEmpty()) return "ARAMA";
		return view == 0 ? up(cat.label) : VIEWS[view - 1];
	}

	private void drawSidebar(DrawContext ctx, int mx, int my) {
		int x = wx + 8;
		int w = SIDE - 12;
		int y = wy + TOP + 8;
		// arama kutusu
		Ui.surface(ctx, x, y, w, 20, Ui.INSET, search.isFocused() ? Theme.accent() : Ui.LINE);
		Theme.outline(ctx, x + 6, y + 6, 7, 7, Ui.MUTED);
		ctx.fill(x + 12, y + 12, x + 14, y + 14, Ui.MUTED);
		search.setX((int) ((x + 20) * ui));
		search.setY((int) ((y + 6) * ui));
		search.setWidth((int) ((w - 24) * ui));
		y += 28;

		Ui.section(ctx, textRenderer, x, y, w, "KATEGORİLER");
		y += 13;
		for (Cat c : Cat.values()) {
			final Cat cc = c;
			boolean on = view == 0 && cat == c && query.isEmpty();
			y = sideRow(ctx, mx, my, x, y, w, c.label, Ui.catIcon(c), Ui.catColor(c), on, countOn(Modules.byCat(c)), b -> {
				cat = cc;
				view = 0;
				scroll = 0;
				search.setText("");
			});
		}
		y += 4;
		Ui.section(ctx, textRenderer, x, y, w, "GÖRÜNÜMLER");
		y += 13;
		for (int i = 0; i < VIEWS.length; i++) {
			final int v = i + 1;
			boolean on = view == v && query.isEmpty();
			y = sideRow(ctx, mx, my, x, y, w, VIEWS[i], VIEW_ICONS[i], i == 0 ? 0xFFFFD34D : Ui.MUTED, on, -1, b -> {
				view = v;
				scroll = 0;
				search.setText("");
			});
		}

		int ly = wy + wh - BOT - 30;
		if (y < ly - 2) {
			Ui.surface(ctx, x, ly, w, 22, Ui.CARD, Ui.LINE);
			Ui.icon(ctx, 2, x + 8, ly + 7, 0xFF4CE0A0);
			ctx.drawText(textRenderer, "ADİL OYUN", x + 21, ly + 7, Ui.MUTED, false);
		}
	}

	private static int countOn(List<Mod> l) {
		int n = 0;
		for (Mod m : l) if (m.enabled()) n++;
		return n;
	}

	private int sideRow(DrawContext ctx, int mx, int my, int x, int y, int w, String label, int icon, int col, boolean sel, int on, IntConsumer click) {
		boolean hov = live && in(x, y, w, 22, mx, my);
		if (sel) {
			Theme.round(ctx, x, y, w, 22, Ui.a(col, 0x28));
			ctx.fill(x, y + 3, x + 3, y + 19, col);
		} else if (hov) {
			Theme.round(ctx, x, y, w, 22, Ui.CARD_HI);
		}
		Ui.icon(ctx, icon, x + 9, y + 7, sel ? col : (hov ? Ui.TEXT : Ui.MUTED));
		ctx.drawText(textRenderer, textRenderer.trimToWidth(label, w - 52), x + 23, y + 7, sel || hov ? Ui.TEXT : Ui.MUTED, false);
		if (on >= 0) {
			String n = String.valueOf(on);
			ctx.drawText(textRenderer, n, x + w - 6 - textRenderer.getWidth(n), y + 7, on > 0 ? Theme.secondary() : Ui.DIM, false);
		}
		hit(x, y, w, 22, b -> {
			if (b == 0) click.accept(b);
		});
		return y + 24;
	}

	private int listX() {
		return tab == 0 ? wx + SIDE + 6 : wx + 12;
	}

	private int listW() {
		return ww - SIDE - RW - 24;
	}

	private void drawModules(DrawContext ctx, int mx, int my) {
		int accent = Theme.accent();
		int cx = listX();
		int cw = listW();
		int vy = wy + TOP + 36;
		int vh2 = wh - TOP - 40 - BOT;

		List<Mod> list = visibleList();
		if (sel == null && !list.isEmpty()) sel = list.get(0);
		long nowA = System.currentTimeMillis();
		float dtA = Math.min(0.05f, lastAnim == 0 ? 0.016f : (nowA - lastAnim) / 1000f);
		lastAnim = nowA;
		String key = view + ":" + cat + ":" + query;
		if (!key.equals(lastKey)) {
			lastKey = key;
			listT = nowA;
		}
		boolean animOn = N55Config.I.animations && N55Config.I.animHover;
		float enter = animOn ? Fx.smooth((nowA - listT) * speed() / 220f) : 1f;

		// baslik
		Ui.text(ctx, textRenderer, Text.literal(currentTitle()).styled(st -> st.withBold(true)), cx, wy + TOP + 12, Ui.TEXT, 1.15f);
		String cnt = list.size() + " MODÜL";
		int bwid = Ui.badge(ctx, textRenderer, cx + cw, wy + TOP + 11, cnt, Ui.MUTED);
		String sl = SORTS[sort];
		int sw2 = textRenderer.getWidth(sl) + 14;
		int sx2 = cx + cw - bwid - 6 - sw2;
		boolean sh = live && in(sx2, wy + TOP + 9, sw2, 16, mx, my);
		Ui.button(ctx, textRenderer, sx2, wy + TOP + 9, sw2, 16, sl, sh, sort != 0);
		hit(sx2, wy + TOP + 9, sw2, 16, b -> {
			if (b == 0) sort = (sort + 1) % SORTS.length;
		});
		if (view == 3 && query.isEmpty() && !list.isEmpty()) {
			String kl = "HEPSİNİ KAPAT";
			int kw = textRenderer.getWidth(kl) + 14;
			int kx = sx2 - 6 - kw;
			boolean kh = live && in(kx, wy + TOP + 9, kw, 16, mx, my);
			Ui.button(ctx, textRenderer, kx, wy + TOP + 9, kw, 16, kl, kh, false);
			final List<Mod> snap = new ArrayList<>(list);
			hit(kx, wy + TOP + 9, kw, 16, b -> {
				if (b != 0) return;
				for (Mod mm : snap) mm.setEnabled(false);
				Notify.push(Text.literal(snap.size() + " modül kapatıldı"));
			});
		}

		int total = Math.max(0, list.size() * (CARD_H + GAP) - GAP);
		maxScroll = Math.max(0, total - vh2);
		scroll = Math.max(0, Math.min(scroll, maxScroll));

		ctx.enableScissor(cx - 2, vy, cx + cw + 6, vy + vh2);
		for (int i = 0; i < list.size(); i++) {
			Mod m = list.get(i);
			int x = cx;
			float stag = animOn ? Fx.smooth(((nowA - listT) * speed() - i * 25f) / 200f) : 1f;
			int y = vy + i * (CARD_H + GAP) - scroll + (int) ((1f - Math.min(enter, stag)) * 10f * N55Config.I.animIntensity);
			if (y + CARD_H < vy || y > vy + vh2) continue;

			boolean on = m.enabled();
			float[] an = anim.computeIfAbsent(m, k -> new float[] {0f, on ? 1f : 0f});
			float stepA = animOn ? dtA * 9f * speed() : 1f;
			boolean hovNow = live && my >= vy && my < vy + vh2 && in(cx, y, cw, CARD_H, mx, my);
			an[0] = hovNow ? Math.min(1f, an[0] + stepA) : Math.max(0f, an[0] - stepA);
			an[1] = on ? Math.min(1f, an[1] + stepA) : Math.max(0f, an[1] - stepA);
			boolean isSel = m == sel;
			boolean inView = my >= vy && my < vy + vh2;
			boolean hov = live && inView && in(x, y, cw, CARD_H, mx, my);
			int base = Theme.lerp(Ui.CARD, Ui.CARD_HI, an[0]);
			Ui.surface(ctx, x, y, cw, CARD_H, base,
				isSel ? Ui.a(accent, 0xE0) : Theme.lerp(Theme.lerp(Ui.LINE, Ui.a(accent, 0x50), an[0]), Ui.a(accent, 0x70), an[1]));
			if (an[1] > 0.01f) Theme.round(ctx, x + 1, y + 1, cw - 2, CARD_H - 2, Ui.a(accent, (int) (0x1E * an[1])));
			if (on) {
				ctx.fill(x, y + 4, x + 3, y + CARD_H - 4, accent);
				Theme.round(ctx, x + 1, y + 1, cw - 2, CARD_H / 2, Ui.a(0xFFFFFF, 0x08));
			}
			int col = Ui.catColor(m.cat);
			Theme.round(ctx, x + 10, y + 8, 22, 22, Ui.a(col, on ? 0x55 : 0x26));
			String mono = m.name.isEmpty() ? "?" : m.name.substring(0, 1).toUpperCase(TR);
			ctx.drawText(textRenderer, mono, x + 21 - textRenderer.getWidth(mono) / 2, y + 15, on ? 0xFFFFFFFF : col, false);

			// sag: anahtar + ayar + favori
			int rx = x + cw - 10;
			Theme.pillT(ctx, rx - 22, y + (CARD_H - 10) / 2, an[1]);
			rx -= 30;
			int gx = rx - 16;
			int gy = y + (CARD_H - 16) / 2;
			boolean gh = live && inView && in(gx, gy, 16, 16, mx, my);
			Ui.surface(ctx, gx, gy, 16, 16, gh ? Ui.CARD_HI : Ui.INSET, isSel && !m.opts.isEmpty() ? Ui.a(accent, 0xA0) : Ui.LINE);
			Ui.icon(ctx, 6, gx + 4, gy + 4, m.opts.isEmpty() ? Ui.DIM : (gh ? Ui.TEXT : Ui.MUTED));
			rx = gx - 6;
			int fx = rx - 16;
			boolean fav = N55Config.I.favorites.contains(m.id);
			boolean fh = live && inView && in(fx, gy, 16, 16, mx, my);
			Ui.surface(ctx, fx, gy, 16, 16, fh ? Ui.CARD_HI : Ui.INSET, fav ? Ui.a(0xFFFFD34D, 0x90) : Ui.LINE);
			Ui.icon(ctx, 4, fx + 4, gy + 4, fav ? 0xFFFFD34D : (fh ? Ui.TEXT : Ui.DIM));
			rx = fx - 8;

			final boolean onNow = on;
			Text nameText = Text.literal(m.name).styled(st -> st.withBold(onNow));
			ctx.drawText(textRenderer, nameText, x + 40, y + 7, on ? Ui.TEXT : (hov ? Ui.TEXT : Ui.MUTED), false);
			String kh = keyHints.getOrDefault(m, "");
			int nx = x + 40 + textRenderer.getWidth(nameText) + 6;
			if (!kh.isEmpty() && nx + textRenderer.getWidth(kh) < rx) {
				ctx.drawText(textRenderer, kh, nx, y + 7, Theme.secondary(), false);
			}
			ctx.drawText(textRenderer, textRenderer.trimToWidth(m.desc, Math.max(20, rx - (x + 40))), x + 40, y + 21, Ui.DIM, false);

			int cy1 = Math.max(y, vy);
			int cy2 = Math.min(y + CARD_H, vy + vh2);
			if (live && cy2 > cy1) {
				final int fyy1 = Math.max(gy, vy);
				final int fyy2 = Math.min(gy + 16, vy + vh2);
				hit(x, cy1, cw, cy2 - cy1, b -> {
					sel = m;
					dscroll = 0;
					if (b == 0) Modules.toggle(m);
					else if (b == 2) Modules.toggleFav(m);
				});
				if (fyy2 > fyy1) {
					hit(gx, fyy1, 16, fyy2 - fyy1, b -> {
						if (b == 0) {
							sel = m;
							dscroll = 0;
						}
					});
					hit(fx, fyy1, 16, fyy2 - fyy1, b -> {
						if (b == 0) Modules.toggleFav(m);
					});
				}
			}
		}
		ctx.disableScissor();

		if (maxScroll > 0) {
			int tx = cx + cw + 2;
			ctx.fill(tx, vy, tx + 2, vy + vh2, 0x22FFFFFF);
			int th = Math.max(16, vh2 * vh2 / total);
			int ty = vy + (int) ((vh2 - th) * (scroll / (float) maxScroll));
			ctx.fill(tx, ty, tx + 2, ty + th, Theme.alpha(accent, 0xC0));
		}
		if (list.isEmpty()) {
			ctx.drawText(textRenderer, view == 1 && query.isEmpty() ? "Favori yok. Orta tık veya yıldız ile ekle." : "Eşleşen modül yok.", cx, vy + 6, Theme.GRAY, false);
		}
		drawDetail(ctx, mx, my);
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

	private void drawDetail(DrawContext ctx, int mx, int my) {
		int accent = Theme.accent();
		int dw = RW;
		int dx = wx + ww - dw - 8;
		int dy = wy + TOP + 8;
		int dh = wh - TOP - 16 - BOT;
		Ui.surface(ctx, dx, dy, dw, dh, Ui.PANEL, Ui.LINE);
		Mod m = sel;
		if (m == null) {
			ctx.drawText(textRenderer, "Bir modül seç", dx + 12, dy + 14, Ui.DIM, false);
			return;
		}
		int col = Ui.catColor(m.cat);
		ctx.fill(dx + 1, dy, dx + dw - 1, dy + 3, col);
		Ui.text(ctx, textRenderer, Text.literal(m.name).styled(st -> st.withBold(true)), dx + 12, dy + 12, Ui.TEXT, 1.2f);
		Ui.badge(ctx, textRenderer, dx + dw - 10, dy + 30, up(m.cat.label), col);
		int y = dy + 30;
		boolean on = m.enabled();
		Ui.badge(ctx, textRenderer, dx + 12 + 48, y, on ? "AÇIK" : "KAPALI", on ? 0xFF4CE0A0 : Ui.MUTED);
		y += 18;
		for (String l : wrap(m.desc, dw - 24)) {
			ctx.drawText(textRenderer, l, dx + 12, y, Ui.MUTED, false);
			y += 10;
		}
		y += 4;
		ctx.fill(dx + 10, y, dx + dw - 10, y + 1, Ui.LINE);
		y += 6;

		// durum satirlari
		boolean hov = live && in(dx + 8, y, dw - 16, 18, mx, my);
		if (hov) Theme.round(ctx, dx + 8, y, dw - 16, 18, Ui.CARD_HI);
		ctx.drawText(textRenderer, "Aktif", dx + 14, y + 5, Ui.TEXT, false);
		Theme.pill(ctx, dx + dw - 36, y + 4, on);
		hit(dx + 8, y, dw - 16, 18, b -> {
			if (b == 0) Modules.toggle(m);
		});
		y += 20;
		boolean fav = N55Config.I.favorites.contains(m.id);
		hov = live && in(dx + 8, y, dw - 16, 18, mx, my);
		if (hov) Theme.round(ctx, dx + 8, y, dw - 16, 18, Ui.CARD_HI);
		ctx.drawText(textRenderer, "Favori", dx + 14, y + 5, Ui.TEXT, false);
		Ui.icon(ctx, 4, dx + dw - 30, y + 5, fav ? 0xFFFFD34D : Ui.DIM);
		hit(dx + 8, y, dw - 16, 18, b -> {
			if (b == 0) Modules.toggleFav(m);
		});
		y += 20;
		String kh = keyHints.getOrDefault(m, "");
		ctx.drawText(textRenderer, "Tuş", dx + 14, y + 5, Ui.TEXT, false);
		String kt = kh.isEmpty() ? "atanmamış" : kh;
		ctx.drawText(textRenderer, kt, dx + dw - 14 - textRenderer.getWidth(kt), y + 5, kh.isEmpty() ? Ui.DIM : Theme.secondary(), false);
		hit(dx + 8, y, dw - 16, 18, b -> {
			if (b == 0) client.setScreen(new KeybindScreen());
		});
		y += 24;

		// ayarlar
		int resetH = 22;
		int top = y;
		int bottom = dy + dh - resetH - 14;
		Ui.section(ctx, textRenderer, dx + 12, top, dw - 24, m.opts.isEmpty() ? "AYAR YOK" : "AYARLAR");
		top += 14;
		int vh3 = Math.max(0, bottom - top);
		int total = 0;
		for (Opt o : m.visibleOpts()) total += o.height() + 5;
		dmax = Math.max(0, total - vh3);
		dscroll = Math.max(0, Math.min(dscroll, dmax));
		int oy = top - dscroll;
		ctx.enableScissor(dx + 2, top, dx + dw - 2, bottom);
		for (Opt o : m.visibleOpts()) {
			int h = o.height();
			if (oy + h >= top && oy <= bottom) {
				boolean oh = live && my >= top && my < bottom && in(dx + 12, oy, dw - 24, h, mx, my);
				o.draw(ctx, textRenderer, dx + 12, oy, dw - 24, oh);
				int y1 = Math.max(oy, top);
				int y2 = Math.min(oy + h, bottom);
				if (live && y2 > y1) hits.add(new Hit(dx + 12, y1, dw - 24, y2 - y1, null, o));
			}
			oy += h + 5;
		}
		ctx.disableScissor();
		if (dmax > 0) {
			int th = Math.max(12, vh3 * vh3 / total);
			int ty = top + (int) ((vh3 - th) * (dscroll / (float) dmax));
			ctx.fill(dx + dw - 5, top, dx + dw - 4, bottom, 0x22FFFFFF);
			ctx.fill(dx + dw - 5, ty, dx + dw - 4, ty + th, Ui.a(accent, 0xC0));
		}

		// varsayilana dondur
		int by = dy + dh - resetH - 6;
		boolean rh = live && in(dx + 10, by, dw - 20, resetH, mx, my);
		Ui.button(ctx, textRenderer, dx + 10, by, dw - 20, resetH, "VARSAYILANA DÖNDÜR", rh, false);
		hit(dx + 10, by, dw - 20, resetH, b -> {
			if (b == 0) {
				m.resetSettings();
				Notify.push(Text.literal(m.name + " ayarları sıfırlandı"));
			}
		});
	}

	// ---------------- girdi ----------------

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
		if (!introRunning() && closeT == 0L && tab == 0) {
			int k = input.key();
			boolean typing = search != null && search.isFocused();
			List<Mod> list = visibleList();
			if (!list.isEmpty() && (k == 265 || k == 264)) {
				int i = sel == null ? -1 : list.indexOf(sel);
				i = k == 264 ? Math.min(list.size() - 1, i + 1) : Math.max(0, i - 1);
				sel = list.get(i);
				dscroll = 0;
				int vh2 = wh - TOP - 40 - BOT;
				int top = i * (CARD_H + GAP);
				if (top < scroll) scroll = top;
				else if (top + CARD_H > scroll + vh2) scroll = top + CARD_H - vh2;
				return true;
			}
			if (!typing && sel != null && (k == 257 || k == 335 || k == 32)) {
				Modules.toggle(sel);
				return true;
			}
			if (!typing && (k == 263 || k == 262)) {
				Cat[] cs = Cat.values();
				int idx = view == 0 ? cat.ordinal() : (k == 262 ? -1 : 0);
				idx = Math.floorMod(idx + (k == 262 ? 1 : -1), cs.length);
				cat = cs[idx];
				view = 0;
				scroll = 0;
				sel = null;
				return true;
			}
		}
		return super.keyPressed(input);
	}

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
		double mx = click.x() / ui;
		double my = click.y() / ui;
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
			dragOpt.opt().drag(click.x() / ui, dragOpt.x(), dragOpt.w());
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
		if (tab == 0 || tab == 2) {
			double vx = mouseX / ui;
			boolean overDetail = tab == 0 && vx >= wx + ww - RW - 8;
			if (overDetail) dscroll = Math.max(0, Math.min(dmax, dscroll - (int) (verticalAmount * 18)));
			else scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (verticalAmount * 22)));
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
