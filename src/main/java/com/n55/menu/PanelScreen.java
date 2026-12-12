package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * Meteor tarzi panel gorunumu: her kategori ayri, surukleyilebilir bir sutun.
 * Sol tik: ac/kapat. Sag tik: ayarlari modulun altinda ac. Ustte arama; konumlar kaydedilir.
 * Son sutun menunun genel ayarlaridir (tema, renk, olcek, profil, FPS testi).
 */
public class PanelScreen extends Screen {
	private static final int HEAD = 18;
	private static final int ROW = 15;
	private static final int GAP = 8;
	private static final int SETTINGS_W = 156;
	private static final Locale TR = Locale.forLanguageTag("tr");

	private record Hit(int x, int y, int w, int h, IntConsumer click, Opt opt) {
	}

	private record Col(String id, String title, List<Mod> mods, List<Opt> opts, int w) {
	}

	private final List<Hit> hits = new ArrayList<>();
	private final List<Opt> settings = Settings.build();
	private final Map<String, Integer> scrolls = new HashMap<>();
	private final Map<String, int[]> rects = new HashMap<>();
	private final Map<String, Integer> maxScrolls = new HashMap<>();
	private float effScale = 1f;
	private final Map<Mod, List<Opt>> optCache = new HashMap<>();
	private Mod expanded;
	private Hit dragOpt;
	private String dragCol;
	private int grabX;
	private int grabY;
	private double lastX;
	private double lastY;
	private TextFieldWidget search;
	private String query = "";
	private final long t0 = System.currentTimeMillis();

	public PanelScreen() {
		super(Text.literal("55N Panel"));
	}

	private float scale() {
		return Math.max(0.7f, Math.min(1.5f, N55Config.I.menuScale));
	}

	@Override
	protected void init() {
		search = new TextFieldWidget(textRenderer, width / 2 - 54, 11, 108, 12, Text.literal("Ara"));
		search.setDrawsBackground(false);
		search.setMaxLength(24);
		search.setPlaceholder(Text.literal("Modül ara..."));
		search.setChangedListener(s -> {
			query = s.trim().toLowerCase(TR);
			scrolls.clear();
		});
		addSelectableChild(search);
	}

	private static boolean in(int x, int y, int w, int h, int mx, int my) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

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

	/** Modulun ayarlari + sonda "Ayarlari sifirla" dugmesi. */
	private List<Opt> optsOf(Mod m) {
		return optCache.computeIfAbsent(m, mod -> {
			List<Opt> l = new ArrayList<>(mod.opts);
			l.add(new Opt.Action("Ayarları sıfırla", () -> {
				mod.resetSettings();
				Notify.push(Text.literal(mod.name + " ayarları sıfırlandı"));
			}));
			return l;
		});
	}

	private void toggleFav(Mod m) {
		var f = N55Config.I.favorites;
		boolean added = !f.remove(m.id);
		if (added) f.add(m.id);
		N55Config.save();
		Notify.push(Text.literal(m.name + (added ? " favorilere eklendi" : " favorilerden çıkarıldı")));
	}

	private List<Col> columns() {
		int pw = (int) Math.max(100f, Math.min(170f, N55Config.I.panelWidth));
		List<Col> cols = new ArrayList<>();
		if (query.isEmpty()) {
			List<Mod> fav = lookup(N55Config.I.favorites);
			if (!fav.isEmpty()) cols.add(new Col("FAV", "FAVORİLER", fav, null, pw));
			List<Mod> rec = lookup(N55Config.I.recent);
			if (!rec.isEmpty()) cols.add(new Col("RECENT", "SON KULLANILAN", rec, null, pw));
		}
		for (Cat c : Cat.values()) {
			List<Mod> ms = new ArrayList<>();
			for (Mod m : Modules.byCat(c)) {
				if (query.isEmpty() || m.name.toLowerCase(TR).contains(query) || m.desc.toLowerCase(TR).contains(query)) {
					ms.add(m);
				}
			}
			if (!ms.isEmpty()) cols.add(new Col(c.name(), c.label, ms, null, pw));
		}
		if (query.isEmpty()) cols.add(new Col("SETTINGS", "AYARLAR", null, settings, SETTINGS_W));
		return cols;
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

	@Override
	public void render(DrawContext ctx, int rmx, int rmy, float delta) {
		super.render(ctx, rmx, rmy, delta);
		hits.clear();
		rects.clear();
		long now = System.currentTimeMillis();
		Fx.nebula(ctx, width, height, now, N55Config.I.nebula);

		List<Col> cols = columns();
		float s = scale();
		int need = 8 - GAP;
		for (Col c0 : cols) need += c0.w() + GAP;
		if (need > width / s) s = Math.max(0.5f, width / (float) need);
		effScale = s;
		int vw = (int) (width / s);
		int vh = (int) (height / s);
		int mx = (int) (rmx / s);
		int my = (int) (rmy / s);
		float open = Fx.smooth((now - t0) * Math.max(0.5f, Math.min(2f, N55Config.I.animSpeed)) / 350f);
		int accent = Theme.accent();
		int pa = (int) (0xF4 * Math.max(40f, Math.min(100f, N55Config.I.uiAlpha)) / 100f);

		var m = ctx.getMatrices();
		m.pushMatrix();
		m.scale(s, s);

		int totalW = -GAP;
		for (Col c : cols) totalW += c.w() + GAP;
		int defX = Math.max(4, (vw - totalW) / 2);

		String tipTitle = null;
		String tipDesc = null;
		int tipX = 0;
		int tipY = 0;

		for (Col c : cols) {
			int[] saved = N55Config.I.panelPos.get(c.id());
			int x = saved != null ? saved[0] : defX;
			int y = saved != null ? saved[1] : 34;
			x = Math.max(0, Math.min(x, vw - c.w()));
			y = Math.max(0, Math.min(y, vh - 60));
			defX += c.w() + GAP;
			int dy = y + (int) ((1f - open) * 12f);

			int content = 0;
			if (c.mods() != null) {
				for (Mod md : c.mods()) {
					content += ROW;
					if (md == expanded) for (Opt o : optsOf(md)) content += o.height() + 2;
				}
			} else {
				for (Opt o : c.opts()) content += o.height() + 4;
			}
			int maxBody = Math.max(ROW * 3, vh - dy - HEAD - 34);
			int body = Math.min(content, maxBody);
			int maxScroll = Math.max(0, content - body);
			int scroll = Math.max(0, Math.min(scrolls.getOrDefault(c.id(), 0), maxScroll));
			scrolls.put(c.id(), scroll);
			maxScrolls.put(c.id(), maxScroll);
			int h = HEAD + 3 + body + 3;
			rects.put(c.id(), new int[] {x, dy, c.w(), h});

			Theme.round(ctx, x - 1, dy - 1, c.w() + 2, h + 2, 0x55000000);
			Theme.round(ctx, x, dy, c.w(), h, (pa << 24) | 0x111726);
			Theme.roundOutline(ctx, x, dy, c.w(), h, Theme.alpha(accent, 0x80));
			ctx.fill(x + 6, dy + HEAD, x + c.w() - 6, dy + HEAD + 1, Theme.alpha(accent, 0x90));
			ctx.drawText(textRenderer, Text.literal(c.title()).styled(st -> st.withBold(true)), x + 8, dy + 5,
				Theme.accentLight(), false);
			if (c.mods() != null) {
				int on = 0;
				for (Mod md : c.mods()) if (md.enabled()) on++;
				String cnt = on + "/" + c.mods().size();
				ctx.drawText(textRenderer, cnt, x + c.w() - 8 - textRenderer.getWidth(cnt), dy + 5, Theme.GRAY, false);
			}
			final String id = c.id();
			final int hx = x;
			final int hy = dy;
			hits.add(new Hit(x, dy, c.w(), HEAD, b -> {
				if (b == 0) {
					dragCol = id;
					grabX = (int) lastX - hx;
					grabY = (int) lastY - hy;
				}
			}, null));

			int bt = dy + HEAD + 3;
			int bb = bt + body;
			int ry = bt - scroll;
			if (c.mods() != null) {
				for (Mod md : c.mods()) {
					if (ry >= bt && ry + ROW <= bb) {
						boolean isOn = md.enabled();
						boolean hov = dragCol == null && in(x + 3, ry, c.w() - 6, ROW - 1, mx, my);
						if (isOn) Theme.round(ctx, x + 3, ry, c.w() - 6, ROW - 1, Theme.alpha(accent, 0x50));
						else if (hov) Theme.round(ctx, x + 3, ry, c.w() - 6, ROW - 1, 0x33FFFFFF);
						if (isOn) ctx.fill(x + 3, ry + 2, x + 5, ry + ROW - 3, accent);
						ctx.drawText(textRenderer, textRenderer.trimToWidth(md.name, c.w() - 28), x + 9, ry + 3,
							isOn ? Theme.WHITE : 0xFFB4B8CC, false);
						if (N55Config.I.favorites.contains(md.id)) {
							ctx.drawText(textRenderer, "*", x + c.w() - 22, ry + 3, 0xFFFFD34D, false);
						}
						ctx.drawText(textRenderer, md == expanded ? "-" : "+", x + c.w() - 13, ry + 3, Theme.GRAY, false);
						final Mod mm = md;
						hits.add(new Hit(x + 3, ry, c.w() - 6, ROW - 1, b -> {
							if (b == 0) Modules.toggle(mm);
							else if (b == 1) expanded = expanded == mm ? null : mm;
							else if (b == 2) toggleFav(mm);
						}, null));
						if (hov) {
							tipTitle = md.name;
							tipDesc = md.desc + "  [Sağ tık: ayarlar | Orta tık: favori]";
							tipX = mx;
							tipY = my;
						}
					}
					ry += ROW;
					if (md == expanded) {
						for (Opt o : optsOf(md)) {
							int oh = o.height();
							if (ry >= bt && ry + oh <= bb) {
								boolean oh2 = in(x + 8, ry, c.w() - 16, oh, mx, my);
								o.draw(ctx, textRenderer, x + 8, ry, c.w() - 16, oh2);
								hits.add(new Hit(x + 8, ry, c.w() - 16, oh, null, o));
							}
							ry += oh + 2;
						}
					}
				}
			} else {
				for (Opt o : c.opts()) {
					int oh = o.height();
					if (ry >= bt && ry + oh <= bb) {
						boolean oh2 = in(x + 8, ry, c.w() - 16, oh, mx, my);
						o.draw(ctx, textRenderer, x + 8, ry, c.w() - 16, oh2);
						hits.add(new Hit(x + 8, ry, c.w() - 16, oh, null, o));
					}
					ry += oh + 4;
				}
			}
			if (maxScroll > 0) {
				int th = Math.max(10, body * body / content);
				int ty = bt + (int) ((body - th) * (scroll / (float) maxScroll));
				ctx.fill(x + c.w() - 4, bt, x + c.w() - 2, bb, 0x22FFFFFF);
				ctx.fill(x + c.w() - 4, ty, x + c.w() - 2, ty + th, Theme.alpha(accent, 0xC0));
			}
		}

		if (cols.size() <= (query.isEmpty() ? 1 : 0)) {
			ctx.drawText(textRenderer, "Eşleşen modül yok.", vw / 2 - 40, 60, Theme.GRAY, false);
		}

		// ipucu: aciklama kutusu
		if (tipTitle != null && dragCol == null) {
			List<String> lines = wrap(tipDesc, 150);
			int tw = textRenderer.getWidth(tipTitle);
			for (String ln : lines) tw = Math.max(tw, textRenderer.getWidth(ln));
			int bw = tw + 12;
			int bh = 14 + lines.size() * 10;
			int bx = Math.min(tipX + 10, vw - bw - 4);
			int by = Math.min(tipY + 12, vh - bh - 4);
			Theme.round(ctx, bx, by, bw, bh, 0xF0090C16);
			Theme.roundOutline(ctx, bx, by, bw, bh, Theme.alpha(accent, 0xA0));
			ctx.drawText(textRenderer, Text.literal(tipTitle).styled(st -> st.withBold(true)), bx + 6, by + 4,
				Theme.accentLight(), false);
			for (int i = 0; i < lines.size(); i++) {
				ctx.drawText(textRenderer, lines.get(i), bx + 6, by + 15 + i * 10, Theme.GRAY, false);
			}
		}

		// alt cubuk
		int act = 0;
		for (Mod md : Modules.ALL) if (md.enabled()) act++;
		String bar = "55N MENÜ  |  " + act + "/" + Modules.ALL.size() + " modül  |  FPS "
			+ MinecraftClient.getInstance().getCurrentFps()
			+ "  |  Sol tık: aç/kapat  Sağ tık: ayarlar  Başlık: sürükle";
		int bw2 = textRenderer.getWidth(bar) + 16;
		int bx2 = Math.max(2, (vw - bw2) / 2);
		Theme.round(ctx, bx2, vh - 22, bw2, 16, 0xDD0B0F1A);
		Theme.roundOutline(ctx, bx2, vh - 22, bw2, 16, Theme.alpha(accent, 0x60));
		ctx.drawText(textRenderer, bar, bx2 + 8, vh - 18, Theme.GRAY, false);

		// klasik gorunume don
		String back = "< KLASİK MENÜ";
		int kw = textRenderer.getWidth(back) + 14;
		Theme.round(ctx, 8, 8, kw, 16, 0xDD0B0F1A);
		Theme.roundOutline(ctx, 8, 8, kw, 16, Theme.alpha(accent, 0x80));
		ctx.drawText(textRenderer, back, 15, 12, Theme.WHITE, false);
		hits.add(new Hit(8, 8, kw, 16, b -> client.setScreen(new ClickGuiScreen(false)), null));

		String keys = "TUŞLAR";
		int tw2 = textRenderer.getWidth(keys) + 14;
		int tx2 = 8 + kw + 6;
		Theme.round(ctx, tx2, 8, tw2, 16, 0xDD0B0F1A);
		Theme.roundOutline(ctx, tx2, 8, tw2, 16, Theme.alpha(accent, 0x80));
		ctx.drawText(textRenderer, keys, tx2 + 7, 12, Theme.WHITE, false);
		hits.add(new Hit(tx2, 8, tw2, 16, b -> client.setScreen(new KeybindScreen()), null));

		m.popMatrix();

		// arama kutusu (olceksiz, ekranin ustunde)
		int sx = width / 2 - 62;
		Theme.round(ctx, sx, 6, 124, 18, 0xDD0B0F1A);
		Theme.roundOutline(ctx, sx, 6, 124, 18, Theme.alpha(accent, 0x80));
		Theme.outline(ctx, sx + 5, 11, 6, 6, Theme.GRAY);
		ctx.fill(sx + 10, 16, sx + 12, 18, Theme.GRAY);
		search.setX(sx + 17);
		search.setY(11);
		search.setWidth(100);
		search.render(ctx, rmx, rmy, delta);
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		float s = effScale;
		double mx = click.x() / s;
		double my = click.y() / s;
		lastX = mx;
		lastY = my;
		int btn = click.button();
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (mx < h.x() || mx >= h.x() + h.w() || my < h.y() || my >= h.y() + h.h()) continue;
			if (h.opt() != null) {
				h.opt().click(mx, h.x(), h.w(), btn);
				if (h.opt().draggable()) dragOpt = h;
				N55Config.save();
			} else {
				h.click().accept(btn);
			}
			return true;
		}
		return super.mouseClicked(click, doubled);
	}

	@Override
	public boolean mouseDragged(Click click, double offsetX, double offsetY) {
		float s = effScale;
		lastX = click.x() / s;
		lastY = click.y() / s;
		if (dragOpt != null) {
			dragOpt.opt().drag(lastX, dragOpt.x(), dragOpt.w());
			return true;
		}
		if (dragCol != null) {
			int[] r = rects.get(dragCol);
			int w = r != null ? r[2] : 100;
			int vw = (int) (width / s);
			int vh = (int) (height / s);
			int nx = Math.max(0, Math.min(vw - w, (int) lastX - grabX));
			int ny = Math.max(0, Math.min(vh - 60, (int) lastY - grabY));
			N55Config.I.panelPos.put(dragCol, new int[] {nx, ny});
			return true;
		}
		return super.mouseDragged(click, offsetX, offsetY);
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (dragOpt != null || dragCol != null) {
			dragOpt = null;
			dragCol = null;
			N55Config.save();
			return true;
		}
		return super.mouseReleased(click);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		float s = effScale;
		double mx = mouseX / s;
		double my = mouseY / s;
		for (Map.Entry<String, int[]> e : rects.entrySet()) {
			int[] r = e.getValue();
			if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + r[3]) {
				int max = maxScrolls.getOrDefault(e.getKey(), 0);
				int cur = scrolls.getOrDefault(e.getKey(), 0);
				scrolls.put(e.getKey(), Math.max(0, Math.min(max, cur - (int) (verticalAmount * ROW))));
				return true;
			}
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
