package com.n55.menu;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * PANEL gorunumu. Her kategori kendi renginde, surukleyilebilir ve daraltilabilir bir sutun.
 * Sol tik: ac/kapat. Sag tik: ayarlar (animasyonla acilir). Orta tik: favori. Baslik: surukle / tikla = daralt.
 * Tum cizim Ui tasarim sistemi uzerinden yapilir.
 */
public class PanelScreen extends Screen {
	private static final int TOP = 22;
	private static final int BOT = 16;
	private static final int HEAD = 20;
	private static final int ROW = 17;
	private static final int GAP = 8;
	private static final int SETTINGS_W = 160;
	private static final Locale TR = Locale.forLanguageTag("tr");

	private record Hit(int x, int y, int w, int h, IntConsumer click, Opt opt) {
	}

	private record Col(String id, String title, int color, int icon, List<Mod> mods, List<Opt> opts, int w) {
	}

	private final List<Hit> hits = new ArrayList<>();
	private final List<Opt> settings = Settings.build();
	private final Map<String, Integer> scrolls = new HashMap<>();
	private final Map<String, Integer> maxScrolls = new HashMap<>();
	private final Map<String, int[]> rects = new HashMap<>();
	private final Map<Mod, List<Opt>> optCache = new HashMap<>();
	private final Map<Mod, Float> animT = new HashMap<>();
	private final Map<Mod, String> keyHints = new HashMap<>();
	private long lastKeyRefresh;
	private long lastFrame;
	private float effScale = 1f;
	private Mod expanded;
	private Hit dragOpt;
	private String dragCol;
	private boolean dragMoved;
	private int pressX;
	private int pressY;
	private int grabX;
	private int grabY;
	private double lastX;
	private double lastY;
	private TextFieldWidget search;
	private String query = "";
	private boolean onlyActive;
	private long closeT;
	private final long t0 = System.currentTimeMillis();

	public PanelScreen() {
		super(Text.literal("TENGO x ATSQ"));
	}

	private float scale() {
		return Math.max(0.7f, Math.min(1.5f, N55Config.I.menuScale));
	}

	private static float speed() {
		return Math.max(0.5f, Math.min(2f, N55Config.I.animSpeed));
	}

	@Override
	protected void init() {
		search = new TextFieldWidget(textRenderer, 0, 0, 100, 12, Text.literal("Ara"));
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

	// ---------------------------------------------------------------- veri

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

	private boolean passes(Mod m) {
		if (onlyActive && !m.enabled()) return false;
		return query.isEmpty() || m.name.toLowerCase(TR).contains(query) || m.desc.toLowerCase(TR).contains(query);
	}

	private List<Col> columns() {
		int pw = (int) Math.max(104f, Math.min(170f, N55Config.I.panelWidth));
		List<Col> cols = new ArrayList<>();
		boolean plain = query.isEmpty() && !onlyActive;
		if (plain) {
			List<Mod> fav = lookup(N55Config.I.favorites);
			if (!fav.isEmpty()) cols.add(new Col("FAV", "FAVORİLER", 0xFFFFD34D, 4, fav, null, pw));
			List<Mod> rec = lookup(N55Config.I.recent);
			if (!rec.isEmpty()) cols.add(new Col("RECENT", "SON KULLANILAN", Ui.MUTED, 5, rec, null, pw));
		}
		for (Cat c : Cat.values()) {
			List<Mod> ms = new ArrayList<>();
			for (Mod m : Modules.byCat(c)) if (passes(m)) ms.add(m);
			if (!ms.isEmpty()) cols.add(new Col(c.name(), c.label, Ui.catColor(c), Ui.catIcon(c), ms, null, pw));
		}
		if (plain) cols.add(new Col("SETTINGS", "AYARLAR", Ui.MUTED, 6, null, settings, SETTINGS_W));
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

	private void refreshKeys(long now) {
		if (now - lastKeyRefresh < 500L) return;
		lastKeyRefresh = now;
		for (Map.Entry<Mod, KeyBinding> e : N55Mod.MOD_KEYS.entrySet()) {
			KeyBinding kb = e.getValue();
			keyHints.put(e.getKey(), kb.isUnbound() ? "" : textRenderer.trimToWidth(kb.getBoundKeyLocalizedText().getString(), 30));
		}
	}

	/** Ayar alaninin tam yuksekligi (animasyonsuz). */
	private int openHeight(Mod m, int w) {
		int h = 6 + wrap(m.desc, w - 22).size() * 10 + 4;
		for (Opt o : optsOf(m)) h += o.height() + 3;
		return h + 4;
	}

	// ---------------------------------------------------------------- cizim

	@Override
	public void render(DrawContext ctx, int rmx, int rmy, float delta) {
		super.render(ctx, rmx, rmy, delta);
		hits.clear();
		rects.clear();
		long now = System.currentTimeMillis();
		float sp = speed();
		boolean anim = N55Config.I.animations;
		float dt = Math.min(0.05f, lastFrame == 0 ? 0.016f : (now - lastFrame) / 1000f);
		lastFrame = now;

		float open;
		if (closeT != 0L) {
			open = 1f - Fx.smooth((now - closeT) * sp / 180f);
			if (open <= 0f) {
				client.setScreen(null);
				return;
			}
		} else {
			open = anim ? Fx.smooth((now - t0) * sp / 300f) : 1f;
		}

		// ayar alani animasyonu
		if (expanded != null) animT.putIfAbsent(expanded, anim ? 0f : 1f);
		var it = animT.entrySet().iterator();
		while (it.hasNext()) {
			var e = it.next();
			float target = e.getKey() == expanded ? 1f : 0f;
			float v = e.getValue();
			v = anim ? (v < target ? Math.min(target, v + dt * 8f * sp) : Math.max(target, v - dt * 8f * sp)) : target;
			if (v <= 0f && target == 0f) {
				it.remove();
			} else {
				e.setValue(v);
			}
		}
		refreshKeys(now);

		Fx.nebula(ctx, width, height, now, N55Config.I.nebula);
		ctx.fill(0, 0, width, height, 0x88070910);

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
		int accent = Theme.accent();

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
		int veil = (int) (0xDD * (1f - open));

		for (Col c : cols) {
			int[] saved = N55Config.I.panelPos.get(c.id());
			int x = saved != null ? saved[0] : defX;
			int y = saved != null ? saved[1] : TOP + 10;
			x = Math.max(0, Math.min(x, vw - c.w()));
			y = Math.max(TOP + 2, Math.min(y, vh - BOT - 40));
			defX += c.w() + GAP;
			int dy = y + (int) ((1f - open) * 10f);
			boolean collapsed = N55Config.I.collapsed.contains(c.id());

			// icerik yuksekligi
			int content = 0;
			if (c.mods() != null) {
				for (Mod md : c.mods()) {
					content += ROW;
					Float t = animT.get(md);
					if (t != null && t > 0f) content += (int) (openHeight(md, c.w()) * t);
				}
			} else {
				for (Opt o : c.opts()) content += o.height() + 4;
			}
			int maxBody = Math.max(ROW * 3, vh - dy - HEAD - BOT - 14);
			int body = collapsed ? 0 : Math.min(content, maxBody);
			int maxScroll = Math.max(0, content - body);
			int scroll = Math.max(0, Math.min(scrolls.getOrDefault(c.id(), 0), maxScroll));
			scrolls.put(c.id(), scroll);
			maxScrolls.put(c.id(), maxScroll);
			int h = HEAD + (collapsed ? 0 : 3 + body + 3);
			rects.put(c.id(), new int[] {x, dy, c.w(), h});

			Ui.window(ctx, x, dy, c.w(), h, Ui.PANEL, Ui.LINE);
			// baslik
			Theme.round(ctx, x + 1, dy + 1, c.w() - 2, HEAD - 1, Ui.CARD);
			ctx.fill(x + 1, dy, x + c.w() - 1, dy + 2, c.color());
			Ui.icon(ctx, c.icon(), x + 7, dy + 6, c.color());
			ctx.drawText(textRenderer, Text.literal(c.title()).styled(st -> st.withBold(true)), x + 19, dy + 7, Ui.TEXT, false);
			String right;
			if (c.mods() != null) {
				int on = 0;
				for (Mod md : c.mods()) if (md.enabled()) on++;
				right = on + "/" + c.mods().size();
			} else {
				right = "";
			}
			ctx.drawText(textRenderer, right, x + c.w() - 18 - textRenderer.getWidth(right), dy + 7, Ui.DIM, false);
			ctx.drawText(textRenderer, collapsed ? "+" : "-", x + c.w() - 12, dy + 7, Ui.MUTED, false);
			final String id = c.id();
			final int hx = x;
			final int hy = dy;
			hits.add(new Hit(x, dy, c.w(), HEAD, b -> {
				if (b == 0) {
					dragCol = id;
					dragMoved = false;
					pressX = (int) lastX;
					pressY = (int) lastY;
					grabX = (int) lastX - hx;
					grabY = (int) lastY - hy;
				}
			}, null));

			if (!collapsed) {
				int bt = dy + HEAD + 3;
				int bb = bt + body;
				int ry = bt - scroll;
				if (c.mods() != null) {
					for (Mod md : c.mods()) {
						boolean isOn = md.enabled();
						if (ry >= bt && ry + ROW <= bb) {
							boolean hov = dragCol == null && in(x + 3, ry, c.w() - 6, ROW - 1, mx, my);
							int rx = x + 3;
							int rw = c.w() - 6;
							if (isOn) {
								Theme.round(ctx, rx, ry, rw, ROW - 1, Ui.a(accent, 0x26));
								ctx.fill(rx, ry + 2, rx + 2, ry + ROW - 3, accent);
							} else if (hov) {
								Theme.round(ctx, rx, ry, rw, ROW - 1, Ui.CARD_HI);
							}
							ctx.drawText(textRenderer, textRenderer.trimToWidth(md.name, rw - 44), rx + 8, ry + 4,
								isOn ? Ui.TEXT : (hov ? Ui.TEXT : Ui.MUTED), false);
							String kh = keyHints.getOrDefault(md, "");
							int rxEnd = rx + rw - 5;
							if (md == expanded) {
								ctx.drawText(textRenderer, "v", rxEnd - 5, ry + 4, Ui.MUTED, false);
							} else if (hov || !md.opts.isEmpty()) {
								ctx.drawText(textRenderer, ">", rxEnd - 5, ry + 4, hov ? Ui.MUTED : Ui.DIM, false);
							}
							rxEnd -= 12;
							if (N55Config.I.favorites.contains(md.id)) {
								Ui.icon(ctx, 4, rxEnd - 8, ry + 4, 0xFFFFD34D);
								rxEnd -= 11;
							}
							if (!kh.isEmpty()) {
								ctx.drawText(textRenderer, kh, rxEnd - textRenderer.getWidth(kh), ry + 4, Ui.DIM, false);
							}
							final Mod mm = md;
							hits.add(new Hit(rx, ry, rw, ROW - 1, b -> {
								if (b == 0) Modules.toggle(mm);
								else if (b == 1) expanded = expanded == mm ? null : mm;
								else if (b == 2) toggleFav(mm);
							}, null));
							if (hov) {
								tipTitle = md.name;
								tipDesc = md.desc + (kh.isEmpty() ? "" : "  [Tuş: " + kh + "]");
								tipX = mx;
								tipY = my;
							}
						}
						ry += ROW;

						Float t = animT.get(md);
						if (t != null && t > 0f) {
							int full = openHeight(md, c.w());
							int shown = (int) (full * t);
							int regionTop = ry;
							if (regionTop >= bt && regionTop + shown <= bb && shown > 6) {
								Theme.round(ctx, x + 3, regionTop, c.w() - 6, shown, Ui.INSET);
								ctx.fill(x + 3, regionTop, x + 5, regionTop + shown, Ui.a(accent, 0x90));
							}
							int oy = regionTop + 6;
							for (String ln : wrap(md.desc, c.w() - 22)) {
								if (oy + 8 <= regionTop + shown && oy >= bt && oy + 8 <= bb) {
									ctx.drawText(textRenderer, ln, x + 11, oy, Ui.DIM, false);
								}
								oy += 10;
							}
							oy += 4;
							for (Opt o : optsOf(md)) {
								int oh = o.height();
								if (oy + oh <= regionTop + shown && oy >= bt && oy + oh <= bb) {
									boolean oh2 = in(x + 11, oy, c.w() - 22, oh, mx, my);
									o.draw(ctx, textRenderer, x + 11, oy, c.w() - 22, oh2);
									hits.add(new Hit(x + 11, oy, c.w() - 22, oh, null, o));
								}
								oy += oh + 3;
							}
							ry += shown;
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
					ctx.fill(x + c.w() - 3, bt, x + c.w() - 2, bb, 0x22FFFFFF);
					ctx.fill(x + c.w() - 3, ty, x + c.w() - 2, ty + th, Ui.a(accent, 0xC0));
				}
			}
			if (veil > 4) Theme.round(ctx, x, dy, c.w(), h, Ui.a(0x0B0D12, veil));
		}

		if (cols.isEmpty()) {
			ctx.drawText(textRenderer, "Eşleşen modül yok.", vw / 2 - 40, TOP + 30, Ui.MUTED, false);
		}

		// ipucu
		if (tipTitle != null && dragCol == null && closeT == 0L) {
			List<String> lines = wrap(tipDesc, 150);
			int tw = textRenderer.getWidth(tipTitle);
			for (String ln : lines) tw = Math.max(tw, textRenderer.getWidth(ln));
			int bw = tw + 14;
			int bh = 16 + lines.size() * 10;
			int bx = Math.min(tipX + 10, vw - bw - 4);
			int by = Math.min(tipY + 12, vh - bh - BOT - 4);
			Ui.window(ctx, bx, by, bw, bh, Ui.SURFACE, Ui.a(accent, 0xA0));
			ctx.drawText(textRenderer, Text.literal(tipTitle).styled(st -> st.withBold(true)), bx + 7, by + 5, Ui.TEXT, false);
			for (int i = 0; i < lines.size(); i++) {
				ctx.drawText(textRenderer, lines.get(i), bx + 7, by + 17 + i * 10, Ui.MUTED, false);
			}
		}

		// ust cubuk
		ctx.fill(0, 0, vw, TOP, Ui.SURFACE);
		ctx.fill(0, TOP, vw, TOP + 1, Ui.LINE);
		ctx.fill(0, TOP - 1, vw, TOP, Ui.a(accent, 0x60));
		Text brand = Text.literal("TENGO").styled(st -> st.withBold(true).withColor(0xE9ECF3))
			.append(Text.literal(" × ").styled(st -> st.withColor(Theme.accent() & 0xFFFFFF)))
			.append(Text.literal("ATSQ").styled(st -> st.withBold(true).withColor(Theme.accentLight() & 0xFFFFFF)));
		ctx.drawText(textRenderer, brand, 8, 7, Ui.TEXT, false);
		int bx0 = 12 + textRenderer.getWidth(brand) + 10;
		bx0 = topButton(ctx, bx0, "KLASİK", mx, my, false, b -> client.setScreen(new ClickGuiScreen(false)));
		bx0 = topButton(ctx, bx0, "HUD", mx, my, false, b -> client.setScreen(new HudEditScreen()));
		bx0 = topButton(ctx, bx0, "TUŞLAR", mx, my, false, b -> client.setScreen(new KeybindScreen()));
		int rightX = vw - 8;
		int cw = textRenderer.getWidth("X") + 14;
		rightX -= cw;
		Ui.button(ctx, textRenderer, rightX, 3, cw, 16, "X", in(rightX, 3, cw, 16, mx, my), false);
		hits.add(new Hit(rightX, 3, cw, 16, b -> close(), null));
		String af = "SADECE AÇIK";
		int aw = textRenderer.getWidth(af) + 14;
		rightX -= aw + 4;
		Ui.button(ctx, textRenderer, rightX, 3, aw, 16, af, in(rightX, 3, aw, 16, mx, my), onlyActive);
		hits.add(new Hit(rightX, 3, aw, 16, b -> {
			onlyActive = !onlyActive;
			scrolls.clear();
		}, null));

		// durum cubugu
		int act = 0;
		for (Mod md : Modules.ALL) if (md.enabled()) act++;
		Ui.statusBar(ctx, textRenderer, 0, vh - BOT, vw, BOT, act);

		m.popMatrix();

		// arama kutusu (gercek koordinatlarda, ust cubugun ortasinda)
		int sw = 130;
		int sx = (vw - sw) / 2;
		m.pushMatrix();
		m.scale(s, s);
		Ui.surface(ctx, sx, 3, sw, 16, Ui.CARD, Ui.LINE);
		Theme.outline(ctx, sx + 5, 7, 6, 6, Ui.MUTED);
		ctx.fill(sx + 10, 12, sx + 12, 14, Ui.MUTED);
		m.popMatrix();
		search.setX((int) ((sx + 17) * s));
		search.setY((int) (7 * s));
		search.setWidth((int) ((sw - 22) * s));
		search.render(ctx, rmx, rmy, delta);
	}

	private int topButton(DrawContext ctx, int x, String label, int mx, int my, boolean active, IntConsumer click) {
		int w = textRenderer.getWidth(label) + 14;
		Ui.button(ctx, textRenderer, x, 3, w, 16, label, in(x, 3, w, 16, mx, my), active);
		hits.add(new Hit(x, 3, w, 16, click, null));
		return x + w + 4;
	}

	// ---------------------------------------------------------------- girdi

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (closeT != 0L) return true;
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
			int ny = Math.max(TOP + 2, Math.min(vh - BOT - 40, (int) lastY - grabY));
			if (Math.abs(lastX - pressX) + Math.abs(lastY - pressY) > 3) dragMoved = true;
			if (dragMoved) N55Config.I.panelPos.put(dragCol, new int[] {nx, ny});
			return true;
		}
		return super.mouseDragged(click, offsetX, offsetY);
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (dragOpt != null || dragCol != null) {
			if (dragCol != null && !dragMoved) {
				var cl = N55Config.I.collapsed;
				if (!cl.remove(dragCol)) cl.add(dragCol);
			}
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

	/** Kapanis animasyonu: ekran aniden kaybolmaz, once sonuyor. */
	@Override
	public void close() {
		if (!N55Config.I.animations) {
			client.setScreen(null);
			return;
		}
		if (closeT == 0L) closeT = System.currentTimeMillis();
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
