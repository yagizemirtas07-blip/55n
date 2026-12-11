package com.n55.menu;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 55N ana menusu: Meteor tarzi suruklenebilir kategori pencereleri.
 * Sol tik: ac/kapat, sag tik: modulun ayarlarini ac, baslik: pencereyi tasi.
 * Acilista 3D donen 55N logosu oynar.
 */
public class ClickGuiScreen extends Screen {
	private static final int WIN_W = 138;
	private static final int GAP = 12;
	private static final int TITLE_H = 18;
	private static final int MOD_H = 17;
	private static final float INTRO_MS = 2800f;

	private static final Set<String> OPEN = new HashSet<>();

	// ---------------- model ----------------

	interface Setting {
		int height();

		void draw(DrawContext c, TextRenderer tr, int x, int y, int w, boolean hover);

		void click(double mx, int x, int w, int button);

		default void drag(double mx, int x, int w) {
		}
	}

	static final class Check implements Setting {
		final String label;
		final BooleanSupplier get;
		final Consumer<Boolean> set;

		Check(String label, BooleanSupplier get, Consumer<Boolean> set) {
			this.label = label;
			this.get = get;
			this.set = set;
		}

		public int height() {
			return 14;
		}

		public void draw(DrawContext c, TextRenderer tr, int x, int y, int w, boolean hover) {
			boolean on = get.getAsBoolean();
			Theme.rect(c, x, y + 2, 8, 8, 0xFF1A1A24);
			Theme.outline(c, x, y + 2, 8, 8, on ? Theme.accent() : 0xFF4A4A5A);
			if (on) Theme.rect(c, x + 2, y + 4, 4, 4, Theme.accentLight());
			c.drawText(tr, label, x + 13, y + 2, hover ? Theme.WHITE : Theme.GRAY, false);
		}

		public void click(double mx, int x, int w, int button) {
			if (button == 0) set.accept(!get.getAsBoolean());
		}
	}

	static final class Slider implements Setting {
		final String label;
		final float min;
		final float max;
		final float step;
		final Supplier<Float> get;
		final Consumer<Float> set;

		Slider(String label, float min, float max, float step, Supplier<Float> get, Consumer<Float> set) {
			this.label = label;
			this.min = min;
			this.max = max;
			this.step = step;
			this.get = get;
			this.set = set;
		}

		public int height() {
			return 22;
		}

		public void draw(DrawContext c, TextRenderer tr, int x, int y, int w, boolean hover) {
			float v = get.get();
			float t = Fx.clamp01((v - min) / (max - min));
			c.drawText(tr, label, x, y + 1, hover ? Theme.WHITE : Theme.GRAY, false);
			String val = String.format("%.1fx", v);
			c.drawText(tr, val, x + w - tr.getWidth(val), y + 1, Theme.accentLight(), false);
			int bw = (int) (w * t);
			Theme.rect(c, x, y + 12, w, 5, 0xFF1A1A24);
			Theme.rect(c, x, y + 12, bw, 5, Theme.accent());
			Theme.rect(c, Math.max(x, x + bw - 1), y + 10, 3, 9, Theme.accentLight());
		}

		public void click(double mx, int x, int w, int button) {
			if (button == 0) apply(mx, x, w);
		}

		@Override
		public void drag(double mx, int x, int w) {
			apply(mx, x, w);
		}

		private void apply(double mx, int x, int w) {
			float t = Fx.clamp01((float) ((mx - x) / w));
			float v = min + t * (max - min);
			v = Math.round(v / step) * step;
			set.accept(Math.max(min, Math.min(max, v)));
		}
	}

	static final class Btn implements Setting {
		final String label;
		final Runnable run;

		Btn(String label, Runnable run) {
			this.label = label;
			this.run = run;
		}

		public int height() {
			return 17;
		}

		public void draw(DrawContext c, TextRenderer tr, int x, int y, int w, boolean hover) {
			Theme.rect(c, x, y + 1, w, 13, hover ? Theme.alpha(Theme.accent(), 0x90) : 0xFF1A1A24);
			Theme.outline(c, x, y + 1, w, 13, Theme.alpha(Theme.accent(), 0x80));
			c.drawText(tr, label, x + (w - tr.getWidth(label)) / 2, y + 3, Theme.WHITE, false);
		}

		public void click(double mx, int x, int w, int button) {
			if (button == 0) run.run();
		}
	}

	static final class Themes implements Setting {
		public int height() {
			return 30;
		}

		public void draw(DrawContext c, TextRenderer tr, int x, int y, int w, boolean hover) {
			c.drawText(tr, "Tema: " + Theme.NAMES[Theme.index()], x, y + 1, Theme.GRAY, false);
			for (int i = 0; i < Theme.count(); i++) {
				int sx = x + i * 17;
				Theme.rect(c, sx, y + 13, 14, 10, Theme.presetColor(i));
				if (i == Theme.index()) Theme.outline(c, sx - 1, y + 12, 16, 12, Theme.WHITE);
			}
		}

		public void click(double mx, int x, int w, int button) {
			if (button != 0) return;
			int i = (int) ((mx - x) / 17);
			if (i >= 0 && i < Theme.count()) {
				N55Config.I.themeIndex = i;
				N55Config.save();
			}
		}
	}

	static final class Module {
		final String name;
		final BooleanSupplier on;
		final Consumer<Boolean> set;
		final Runnable action;
		final List<Setting> settings = new ArrayList<>();

		private Module(String name, BooleanSupplier on, Consumer<Boolean> set, Runnable action) {
			this.name = name;
			this.on = on;
			this.set = set;
			this.action = action;
		}

		static Module toggle(String name, BooleanSupplier on, Consumer<Boolean> set) {
			return new Module(name, on, set, null);
		}

		static Module action(String name, Runnable action) {
			return new Module(name, null, null, action);
		}

		static Module group(String name) {
			return new Module(name, null, null, null);
		}
	}

	static final class Win {
		final String title;
		final List<Module> mods = new ArrayList<>();

		Win(String title) {
			this.title = title;
		}
	}

	private enum Kind {
		TITLE, MODULE, SETTING
	}

	private record Hit(Kind kind, int x, int y, int w, int h, Win win, Module mod, Setting setting) {
	}

	// ---------------- durum ----------------

	private final List<Win> wins = new ArrayList<>();
	private final List<Win> order = new ArrayList<>();
	private final List<Hit> hits = new ArrayList<>();
	private final boolean intro;
	private long t0;
	private Win dragWin;
	private int grabX;
	private int grabY;
	private Hit dragSlider;

	public ClickGuiScreen(boolean playIntro) {
		super(Text.literal("55N Menü"));
		this.intro = playIntro && N55Config.I.introEnabled;
		this.t0 = System.currentTimeMillis();
		build();
	}

	private void build() {
		Win panels = new Win("PANELLER");

		Module inv = Module.toggle("Envanter Paneli", () -> N55Config.I.inventoryEnabled, v -> {
			N55Config.I.inventoryEnabled = v;
			N55Config.save();
		});
		inv.settings.add(new Check("Hotbar satırı", () -> N55Config.I.showHotbarRow, v -> {
			N55Config.I.showHotbarRow = v;
			N55Config.save();
		}));
		inv.settings.add(new Slider("Boyut", 0.5f, 2f, 0.1f, () -> N55Config.I.invScale,
			v -> N55Config.I.invScale = N55Config.clampScale(v)));
		inv.settings.add(new Btn("Konumu ayarla", this::openEdit));
		panels.mods.add(inv);

		Module staff = Module.toggle("Yetkili Listesi", () -> N55Config.I.staffEnabled, v -> {
			N55Config.I.staffEnabled = v;
			N55Config.save();
			StaffTracker.refreshNow(client);
		});
		staff.settings.add(new Check("Rütbeden otomatik bul", () -> N55Config.I.autoKeywords, v -> {
			N55Config.I.autoKeywords = v;
			N55Config.save();
			StaffTracker.refreshNow(client);
		}));
		staff.settings.add(new Slider("Boyut", 0.5f, 2f, 0.1f, () -> N55Config.I.staffScale,
			v -> N55Config.I.staffScale = N55Config.clampScale(v)));
		staff.settings.add(new Btn("Rütbeleri seç", this::openRanks));
		staff.settings.add(new Btn("Konumu ayarla", this::openEdit));
		panels.mods.add(staff);

		Win tools = new Win("ARAÇLAR");
		tools.mods.add(Module.toggle("Yetkili Uyarısı", () -> N55Config.I.staffAlert, v -> {
			N55Config.I.staffAlert = v;
			N55Config.save();
		}));
		tools.mods.add(Module.action("Rütbeleri Seç", this::openRanks));
		tools.mods.add(Module.action("Konumları Düzenle", this::openEdit));

		Win settings = new Win("AYARLAR");
		settings.mods.add(Module.toggle("Açılış Animasyonu", () -> N55Config.I.introEnabled, v -> {
			N55Config.I.introEnabled = v;
			N55Config.save();
		}));
		Module theme = Module.group("Renk Teması");
		theme.settings.add(new Themes());
		settings.mods.add(theme);
		settings.mods.add(Module.action("Düzeni Sıfırla", () -> N55Config.I.resetLayout()));

		wins.add(panels);
		wins.add(tools);
		wins.add(settings);
		order.addAll(wins);
	}

	private void openEdit() {
		client.setScreen(new HudEditScreen());
	}

	private void openRanks() {
		StaffTracker.refreshNow(client);
		client.setScreen(new RankScreen());
	}

	// ---------------- yerlesim ----------------

	private boolean isOpen(Module m) {
		return !m.settings.isEmpty() && OPEN.contains(m.name);
	}

	private void toggleOpen(Module m) {
		if (m.settings.isEmpty()) return;
		if (!OPEN.remove(m.name)) OPEN.add(m.name);
	}

	private int winX(Win w) {
		int i = wins.indexOf(w);
		int total = wins.size() * WIN_W + (wins.size() - 1) * GAP;
		int def = Math.max(8, (width - total) / 2) + i * (WIN_W + GAP);
		int v = N55Config.I.winX[i];
		int x = v >= 0 ? v : def;
		return Math.max(0, Math.min(x, Math.max(0, width - WIN_W)));
	}

	private int winY(Win w) {
		int i = wins.indexOf(w);
		int v = N55Config.I.winY[i];
		int y = v >= 0 ? v : 56;
		return Math.max(0, Math.min(y, Math.max(0, height - TITLE_H)));
	}

	private void setWinPos(Win w, int x, int y) {
		int i = wins.indexOf(w);
		N55Config.I.winX[i] = x;
		N55Config.I.winY[i] = y;
	}

	private int contentH(Win w) {
		int h = 0;
		for (Module m : w.mods) {
			h += MOD_H;
			if (isOpen(m)) {
				for (Setting s : m.settings) h += s.height();
			}
		}
		return h;
	}

	// ---------------- cizim ----------------

	private boolean introRunning() {
		return intro && System.currentTimeMillis() - t0 < INTRO_MS;
	}

	private void skipIntro() {
		t0 = System.currentTimeMillis() - (long) INTRO_MS - 50L;
	}

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		long now = System.currentTimeMillis();
		float e = intro ? (float) (now - t0) : INTRO_MS + 5000f;
		boolean running = intro && e < INTRO_MS;

		float dimA = Fx.lerp(0xDD, 0x99, Fx.clamp01(e / INTRO_MS));
		ctx.fill(0, 0, width, height, ((int) dimA << 24) | 0x02050D);

		float cxC = width / 2f;
		float cyC = height / 2f;
		float fly = Fx.easeInOut(Fx.clamp01((e - 1500f) / 800f));
		float cy = Fx.lerp(cyC, 30f, fly);
		float grow = Fx.easeOutBack(Fx.clamp01(e / 900f));
		float scale = Fx.lerp(7f, 2.4f, fly) * grow;
		float spinP = Fx.clamp01(e / 1500f);
		float spin = -(float) (Math.PI * 3.0) * (1f - Fx.easeOutCubic(spinP));
		float sway = 0.45f * (float) Math.sin(now / 800.0) * (running ? spinP : 1f);

		if (running) {
			float starA = 1f - Fx.clamp01((e - 1900f) / 700f);
			Fx.stars(ctx, width, height, cxC, cyC, e / 1000f, starA);
			Fx.shock(ctx, cxC, cyC, e, width, height);
		}
		Fx.logo(ctx, textRenderer, cxC, cy, scale, spin + sway, 1f);

		hits.clear();
		float slide = Fx.easeOutCubic(Fx.clamp01((e - 2000f) / 800f));
		if (slide > 0f) {
			int yOff = (int) ((1f - slide) * -28f);
			for (Win w : order) {
				drawWindow(ctx, w, mx, my, yOff, !running);
			}
			if (!running) {
				String hint = "Sol tık: aç/kapat   |   Sağ tık: ayarlar   |   Başlığı sürükle: pencereyi taşı";
				ctx.drawText(textRenderer, hint, Math.max(0, (width - textRenderer.getWidth(hint)) / 2),
					height - 14, Theme.GRAY, false);
			}
		} else if (running) {
			String skip = "Atlamak için tıkla";
			ctx.drawText(textRenderer, skip, (width - textRenderer.getWidth(skip)) / 2, height - 14, Theme.GRAY, false);
		}
	}

	private void drawWindow(DrawContext ctx, Win w, int mx, int my, int yOff, boolean live) {
		int x = winX(w);
		int y = winY(w) + yOff;
		int ch = contentH(w);
		int accent = Theme.accent();

		Theme.rect(ctx, x - 1, y - 1, WIN_W + 2, TITLE_H + ch + 2, 0x66000000);
		Theme.rect(ctx, x, y, WIN_W, TITLE_H + ch, 0xE60B0D14);
		Theme.rect(ctx, x, y, WIN_W, TITLE_H, 0xFF12141E);
		Theme.rect(ctx, x, y + TITLE_H - 1, WIN_W, 1, accent);
		Theme.rect(ctx, x + 6, y + 5, 3, 7, accent);
		ctx.drawText(textRenderer, Text.literal(w.title).styled(s -> s.withBold(true)),
			x + 13, y + 5, Theme.accentLight(), false);
		if (live) hits.add(new Hit(Kind.TITLE, x, y, WIN_W, TITLE_H, w, null, null));

		int ry = y + TITLE_H;
		for (Module m : w.mods) {
			boolean hover = live && mx >= x && mx < x + WIN_W && my >= ry && my < ry + MOD_H;
			boolean on = m.on != null && m.on.getAsBoolean();
			if (on) Theme.rect(ctx, x, ry, WIN_W, MOD_H, Theme.alpha(accent, 0x38));
			if (hover) Theme.rect(ctx, x, ry, WIN_W, MOD_H, 0x22FFFFFF);
			if (on) Theme.rect(ctx, x, ry, 2, MOD_H, accent);
			int tc = on ? Theme.WHITE : (m.on == null ? Theme.accentLight() : Theme.GRAY);
			ctx.drawText(textRenderer, m.name, x + 8, ry + 5, tc, false);
			if (!m.settings.isEmpty()) {
				ctx.drawText(textRenderer, isOpen(m) ? "v" : ">", x + WIN_W - 11, ry + 5, Theme.GRAY, false);
			}
			if (live) hits.add(new Hit(Kind.MODULE, x, ry, WIN_W, MOD_H, w, m, null));
			ry += MOD_H;

			if (isOpen(m)) {
				for (Setting s : m.settings) {
					int sh = s.height();
					Theme.rect(ctx, x, ry, WIN_W, sh, 0xB0080A10);
					int sx = x + 7;
					int sw = WIN_W - 14;
					boolean sHover = live && mx >= sx && mx < sx + sw && my >= ry && my < ry + sh;
					s.draw(ctx, textRenderer, sx, ry + 1, sw, sHover);
					if (live) hits.add(new Hit(Kind.SETTING, sx, ry, sw, sh, w, m, s));
					ry += sh;
				}
			}
		}
		Theme.outline(ctx, x, y, WIN_W, TITLE_H + ch, Theme.alpha(accent, 0x90));
	}

	// ---------------- girdi ----------------

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (introRunning()) {
			skipIntro();
			return true;
		}
		double mx = click.x();
		double my = click.y();
		int btn = click.button();

		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (mx < h.x() || mx >= h.x() + h.w() || my < h.y() || my >= h.y() + h.h()) continue;

			switch (h.kind()) {
				case TITLE -> {
					if (btn == 0) {
						order.remove(h.win());
						order.add(h.win());
						dragWin = h.win();
						grabX = (int) mx - h.x();
						grabY = (int) my - h.y();
					}
				}
				case MODULE -> {
					Module m = h.mod();
					if (btn == 0) {
						if (m.action != null) {
							m.action.run();
						} else if (m.set != null) {
							m.set.accept(!m.on.getAsBoolean());
						} else {
							toggleOpen(m);
						}
					} else if (btn == 1) {
						toggleOpen(m);
					}
				}
				case SETTING -> {
					h.setting().click(mx, h.x(), h.w(), btn);
					if (btn == 0 && h.setting() instanceof Slider) dragSlider = h;
				}
			}
			return true;
		}
		return super.mouseClicked(click, doubled);
	}

	@Override
	public boolean mouseDragged(Click click, double offsetX, double offsetY) {
		if (dragWin != null) {
			int nx = (int) click.x() - grabX;
			int ny = (int) click.y() - grabY;
			nx = Math.max(0, Math.min(nx, Math.max(0, width - WIN_W)));
			ny = Math.max(0, Math.min(ny, Math.max(0, height - TITLE_H)));
			setWinPos(dragWin, nx, ny);
			return true;
		}
		if (dragSlider != null) {
			dragSlider.setting().drag(click.x(), dragSlider.x(), dragSlider.w());
			return true;
		}
		return super.mouseDragged(click, offsetX, offsetY);
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (dragWin != null || dragSlider != null) {
			dragWin = null;
			dragSlider = null;
			N55Config.save();
			return true;
		}
		return super.mouseReleased(click);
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
