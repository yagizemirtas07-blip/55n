package com.n55.menu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;

/** Tum modul tuslarini tek yerden yonetir: arama, kategori filtresi, cakisma uyarisi, atama ve kaldirma. */
public class KeybindScreen extends Screen {
	private static final Locale TR = Locale.forLanguageTag("tr");
	private static final int ROW = 16;

	private record Entry(String name, String cat, KeyBinding kb) {
	}

	private record Hit(int x, int y, int w, int h, IntConsumer click) {
	}

	private final List<Entry> all = new ArrayList<>();
	private final List<Hit> hits = new ArrayList<>();
	private TextFieldWidget search;
	private String query = "";
	private String catFilter = "";
	private int scroll;
	private int maxScroll;
	private Entry listening;

	public KeybindScreen() {
		super(Text.literal("55N Tuş Yöneticisi"));
		if (N55Mod.openKey != null) all.add(new Entry("Menüyü aç", "SİSTEM", N55Mod.openKey));
		if (N55Mod.zoomKey != null) all.add(new Entry("Zoom (basılı tut)", "SİSTEM", N55Mod.zoomKey));
		if (N55Mod.freelookKey != null) all.add(new Entry("Freelook", "SİSTEM", N55Mod.freelookKey));
		for (Map.Entry<Mod, KeyBinding> e : N55Mod.MOD_KEYS.entrySet()) {
			all.add(new Entry(e.getKey().name, e.getKey().cat.label, e.getValue()));
		}
	}

	@Override
	protected void init() {
		search = new TextFieldWidget(textRenderer, 0, 0, 100, 12, Text.literal("Ara"));
		search.setDrawsBackground(false);
		search.setMaxLength(24);
		search.setPlaceholder(Text.literal("Tuş / modül ara..."));
		search.setChangedListener(s -> {
			query = s.trim().toLowerCase(TR);
			scroll = 0;
		});
		addSelectableChild(search);
	}

	private static String keyName(KeyBinding kb) {
		return kb.isUnbound() ? "—" : kb.getBoundKeyLocalizedText().getString();
	}

	private static boolean in(int x, int y, int w, int h, int mx, int my) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		super.render(ctx, mx, my, delta);
		hits.clear();
		Fx.nebula(ctx, width, height, System.currentTimeMillis(), N55Config.I.nebula);
		int accent = Theme.accent();

		int pw = Math.min(width - 20, 360);
		int ph = Math.min(height - 24, 270);
		int px = (width - pw) / 2;
		int py = (height - ph) / 2;
		Theme.round(ctx, px - 1, py - 1, pw + 2, ph + 2, 0x66000000);
		Theme.round(ctx, px, py, pw, ph, 0xF0111726);
		Theme.roundOutline(ctx, px, py, pw, ph, Theme.alpha(accent, 0x90));
		ctx.drawText(textRenderer, Text.literal("TUŞ YÖNETİCİSİ").styled(s -> s.withBold(true)), px + 10, py + 8,
			Theme.accentLight(), false);

		// kapat
		ctx.drawText(textRenderer, "X", px + pw - 16, py + 8, Theme.GRAY, false);
		hits.add(new Hit(px + pw - 22, py + 4, 18, 16, b -> close()));

		// arama
		int sx = px + pw - 150;
		Theme.round(ctx, sx - 24, py + 5, 126, 16, 0xFF0F1218);
		Theme.roundOutline(ctx, sx - 24, py + 5, 126, 16, 0x40FFFFFF);
		search.setX(sx - 18);
		search.setY(py + 9);
		search.setWidth(114);
		search.render(ctx, mx, my, delta);

		// kategori filtresi
		List<String> cats = new ArrayList<>();
		cats.add("");
		for (Cat c : Cat.values()) cats.add(c.label);
		cats.add("SİSTEM");
		int fx = px + 10;
		for (String c : cats) {
			String label = c.isEmpty() ? "TÜMÜ" : c;
			int w = textRenderer.getWidth(label) + 10;
			boolean sel = catFilter.equals(c);
			Theme.round(ctx, fx, py + 26, w, 14, sel ? Theme.alpha(accent, 0x50) : 0x33FFFFFF);
			if (sel) Theme.roundOutline(ctx, fx, py + 26, w, 14, accent);
			ctx.drawText(textRenderer, label, fx + 5, py + 30, sel ? Theme.WHITE : Theme.GRAY, false);
			final String cc = c;
			hits.add(new Hit(fx, py + 26, w, 14, b -> {
				catFilter = cc;
				scroll = 0;
			}));
			fx += w + 4;
		}

		// cakisma sayimi
		Map<String, Integer> count = new HashMap<>();
		for (Entry e : all) {
			if (!e.kb().isUnbound()) count.merge(e.kb().getBoundKeyTranslationKey(), 1, Integer::sum);
		}

		List<Entry> list = new ArrayList<>();
		for (Entry e : all) {
			if (!catFilter.isEmpty() && !e.cat().equals(catFilter)) continue;
			if (!query.isEmpty() && !e.name().toLowerCase(TR).contains(query)
				&& !keyName(e.kb()).toLowerCase(TR).contains(query)) continue;
			list.add(e);
		}

		int vy = py + 46;
		int vh = ph - 46 - 22;
		int total = list.size() * ROW;
		maxScroll = Math.max(0, total - vh);
		scroll = Math.max(0, Math.min(scroll, maxScroll));
		int dups = 0;
		for (int n : count.values()) if (n > 1) dups += n;

		ctx.enableScissor(px + 1, vy, px + pw - 1, vy + vh);
		int y = vy - scroll;
		for (Entry e : list) {
			if (y + ROW >= vy && y <= vy + vh) {
				boolean dup = !e.kb().isUnbound() && count.getOrDefault(e.kb().getBoundKeyTranslationKey(), 0) > 1;
				boolean hov = my >= vy && my < vy + vh && in(px + 8, y, pw - 16, ROW - 1, mx, my);
				Theme.round(ctx, px + 8, y, pw - 16, ROW - 1, hov ? 0x44FFFFFF : 0x22FFFFFF);
				ctx.drawText(textRenderer, e.name(), px + 14, y + 4, Theme.WHITE, false);
				ctx.drawText(textRenderer, e.cat(), px + 14 + 130, y + 4, 0xFF8B93A6, false);

				boolean lis = listening == e;
				int bx = px + pw - 118;
				Theme.round(ctx, bx, y + 1, 84, ROW - 3, lis ? Theme.alpha(accent, 0x90) : 0xFF161A22);
				Theme.roundOutline(ctx, bx, y + 1, 84, ROW - 3, dup ? 0xFFFF5555 : Theme.alpha(accent, 0x80));
				String kn = lis ? "Bir tuşa bas..." : textRenderer.trimToWidth(keyName(e.kb()), 76);
				ctx.drawText(textRenderer, kn, bx + (84 - textRenderer.getWidth(kn)) / 2, y + 4,
					dup ? 0xFFFF8888 : Theme.WHITE, false);
				ctx.drawText(textRenderer, "x", px + pw - 24, y + 4, Theme.GRAY, false);

				int y1 = Math.max(y, vy);
				int y2 = Math.min(y + ROW, vy + vh);
				if (y2 > y1) {
					hits.add(new Hit(bx, y1, 84, y2 - y1, b -> listening = b == 0 ? e : null));
					hits.add(new Hit(px + pw - 30, y1, 16, y2 - y1, b -> {
						if (b == 0) setKey(e, InputUtil.UNKNOWN_KEY);
					}));
				}
			}
			y += ROW;
		}
		ctx.disableScissor();
		if (list.isEmpty()) ctx.drawText(textRenderer, "Eşleşen tuş yok.", px + 12, vy + 4, Theme.GRAY, false);

		String foot = dups > 0 ? "Uyarı: " + dups + " tuş çakışıyor (kırmızı çerçeve)"
			: "Tuşa tıkla, sonra yeni tuşa bas. Esc: vazgeç  Del: kaldır";
		ctx.drawText(textRenderer, foot, px + 10, py + ph - 14, dups > 0 ? 0xFFFF8888 : Theme.GRAY, false);
	}

	private void setKey(Entry e, InputUtil.Key key) {
		e.kb().setBoundKey(key);
		KeyBinding.updateKeysByCode();
		client.options.write();
		listening = null;
		Notify.push(Text.literal(e.name() + ": " + keyName(e.kb())));
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		if (listening != null) {
			int code = input.key();
			if (code == 256) { // Esc
				listening = null;
			} else if (code == 261 || code == 259) { // Del / Backspace
				setKey(listening, InputUtil.UNKNOWN_KEY);
			} else {
				setKey(listening, InputUtil.Type.KEYSYM.createFromCode(code));
			}
			return true;
		}
		return super.keyPressed(input);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		double mx = click.x();
		double my = click.y();
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (mx < h.x() || mx >= h.x() + h.w() || my < h.y() || my >= h.y() + h.h()) continue;
			h.click().accept(click.button());
			return true;
		}
		listening = null;
		return super.mouseClicked(click, doubled);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		scroll = Math.max(0, Math.min(maxScroll, scroll - (int) (verticalAmount * ROW)));
		return true;
	}

	@Override
	public void close() {
		client.setScreen(new PanelScreen());
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
