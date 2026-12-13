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
	private static final int TOP = 32;
	private static final int BOT = 20;
	private static final int HEAD = 28;
	private static final int ROW = 24;
	private static final int GAP = 8;
	private static final int SETTINGS_W = 190;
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
	/** Klavye ile secili modul (ok tuslari). */
	private Mod kb;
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
		super(Text.literal("55N"));
	}

	private float scale() {
		return Math.max(0.8f, Math.min(2f, N55Config.I.uiScale));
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
			l.add(new Opt.Action("Tuş ata (Tuşlar ekranı)", () -> client.setScreen(new KeybindScreen())));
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
		int pw = (int) Math.max(120f, Math.min(200f, N55Config.I.colW));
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
			open = anim && N55Config.I.animOpen ? Fx.smooth((now - t0) * sp / 300f) : 1f;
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
		s = Math.min(s, Math.max(0.5f, width / 560f));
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
			int dy = y + (int) ((1f - open) * 10f * N55Config.I.animIntensity);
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
			Theme.round(ctx, x + 1, dy + 1, c.w() - 2, HEAD - 1, Ui.a(c.color(), 0x1C));
			ctx.fill(x + 1, dy, x + c.w() - 1, dy + 3, c.color());
			Theme.round(ctx, x + 6, dy + 7, 16, 16, Ui.a(c.color(), 0x30));
			Ui.icon(ctx, c.icon(), x + 10, dy + 11, c.color());
			Ui.text(ctx, textRenderer, Text.literal(c.title()).styled(st -> st.withBold(true)), x + 28, dy + 9, Ui.TEXT, 1.1f);
			int rightEdge = x + c.w() - 8;
			ctx.drawText(textRenderer, collapsed ? "+" : "-", rightEdge - 4, dy + 10, Ui.MUTED, false);
			rightEdge -= 14;
			if (c.mods() != null) {
				int on = 0;
				for (Mod md : c.mods()) if (md.enabled()) on++;
				Ui.badge(ctx, textRenderer, rightEdge, dy + 8, on + "/" + c.mods().size(), c.color());
			}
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
							int rh = ROW - 2;
							if (md == kb) Theme.roundOutline(ctx, rx - 1, ry - 1, rw + 2, rh + 2, Ui.TEXT);
							int ccol = c.color();
							if (isOn) {
								Theme.round(ctx, rx, ry, rw, rh, Ui.a(accent, 0x2C));
								Theme.round(ctx, rx, ry, rw, rh / 2, Ui.a(0xFFFFFF, 0x0A));
								ctx.fill(rx, ry + 3, rx + 3, ry + rh - 3, accent);
							} else if (hov) {
								Theme.round(ctx, rx, ry, rw, rh, Ui.CARD_HI);
							} else {
								Theme.round(ctx, rx, ry, rw, rh, Ui.a(Ui.CARD, 0x80));
							}
							// modul simgesi: kategori renginde monogram karosu
							Theme.round(ctx, rx + 6, ry + 3, 16, rh - 6, Ui.a(ccol, isOn ? 0x50 : 0x22));
							String mono = md.name.isEmpty() ? "?" : md.name.substring(0, 1).toUpperCase(TR);
							ctx.drawText(textRenderer, mono, rx + 14 - textRenderer.getWidth(mono) / 2, ry + (rh - 8) / 2 + 1,
								isOn ? 0xFFFFFFFF : Ui.a(ccol, 0xFF), false);
							String kh = keyHints.getOrDefault(md, "");
							int rxEnd = rx + rw - 6;
							Theme.pill(ctx, rxEnd - 22, ry + (rh - 10) / 2, isOn);
							rxEnd -= 28;
							if (!md.opts.isEmpty()) {
								ctx.drawText(textRenderer, md == expanded ? "v" : ">", rxEnd - 5, ry + (rh - 8) / 2 + 1, hov ? Ui.TEXT : Ui.DIM, false);
								rxEnd -= 11;
							}
							if (N55Config.I.favorites.contains(md.id)) {
								Ui.icon(ctx, 4, rxEnd - 8, ry + (rh - 8) / 2 + 1, 0xFFFFD34D);
								rxEnd -= 12;
							}
							if (!kh.isEmpty()) {
								ctx.drawText(textRenderer, kh, rxEnd - textRenderer.getWidth(kh), ry + (rh - 8) / 2 + 1, Theme.secondary(), false);
								rxEnd -= textRenderer.getWidth(kh) + 5;
							}
							ctx.drawText(textRenderer, textRenderer.trimToWidth(md.name, Math.max(20, rxEnd - (rx + 28))), rx + 28,
								ry + (rh - 8) / 2 + 1, isOn ? Ui.TEXT : (hov ? Ui.TEXT : Ui.MUTED), false);
							final Mod mm = md;
							hits.add(new Hit(rx, ry, rw, rh, b -> {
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
		Ui.mark(ctx, 10, 9);
		Text brand = Ui.brandText();
		Ui.text(ctx, textRenderer, brand, 30, 10, Ui.TEXT, 1.2f);
		int bx0 = 30 + (int) (textRenderer.getWidth(brand) * 1.2f) + 14;
		bx0 = topButton(ctx, bx0, "KLASİK", mx, my, false, b -> client.setScreen(new ClickGuiScreen(false)));
		bx0 = topButton(ctx, bx0, "HUD", mx, my, false, b -> client.setScreen(new HudEditScreen()));
		bx0 = topButton(ctx, bx0, "TUŞLAR", mx, my, false, b -> client.setScreen(new KeybindScreen()));
		bx0 = topButton(ctx, bx0, "TEMA", mx, my, false, b -> client.setScreen(new StudioScreen()));
		bx0 = topButton(ctx, bx0, "STÜDYO", mx, my, false, b -> client.setScreen(new StudioHub(0)));
		int rightX = vw - 8;
		int cw = textRenderer.getWidth("X") + 16;
		rightX -= cw;
		Ui.button(ctx, textRenderer, rightX, 5, cw, 20, "X", in(rightX, 5, cw, 20, mx, my), false);
		hits.add(new Hit(rightX, 5, cw, 20, b -> close(), null));
		String af = "SADECE AÇIK";
		int aw = textRenderer.getWidth(af) + 16;
		rightX -= aw + 4;
		Ui.button(ctx, textRenderer, rightX, 5, aw, 20, af, in(rightX, 5, aw, 20, mx, my), onlyActive);
		hits.add(new Hit(rightX, 5, aw, 20, b -> {
			onlyActive = !onlyActive;
			scrolls.clear();
		}, null));

		// durum cubugu
		int act = 0;
		for (Mod md : Modules.ALL) if (md.enabled()) act++;
		Ui.statusBar(ctx, textRenderer, 0, vh - BOT, vw, BOT, act);

		m.popMatrix();

		// arama kutusu (gercek koordinatlarda, ust cubugun ortasinda)
		int sw = 150;
		int sx = Math.max(bx0 + 8, (vw - sw) / 2);
		m.pushMatrix();
		m.scale(s, s);
		Ui.surface(ctx, sx, 5, sw, 20, Ui.INSET, Ui.LINE);
		Theme.outline(ctx, sx + 6, 11, 7, 7, Ui.MUTED);
		ctx.fill(sx + 12, 17, sx + 14, 19, Ui.MUTED);
		m.popMatrix();
		search.setX((int) ((sx + 20) * s));
		search.setY((int) (11 * s));
		search.setWidth((int) ((sw - 26) * s));
		search.render(ctx, rmx, rmy, delta);
	}

	private int topButton(DrawContext ctx, int x, String label, int mx, int my, boolean active, IntConsumer click) {
		int w = textRenderer.getWidth(label) + 16;
		Ui.button(ctx, textRenderer, x, 5, w, 20, label, in(x, 5, w, 20, mx, my), active);
		hits.add(new Hit(x, 5, w, 20, click, null));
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
		if (!N55Config.I.animations || !N55Config.I.animClose) {
			client.setScreen(null);
			return;
		}
		if (closeT == 0L) closeT = System.currentTimeMillis();
	}

	// ---------------------------------------------------------------- klavye

	/** Modul sutunlari (sirali). Ayarlar sutunu klavye ile secilmez. */
	private List<Col> navCols() {
		List<Col> out = new ArrayList<>();
		for (Col c : columns()) if (c.mods() != null && !c.mods().isEmpty()) out.add(c);
		return out;
	}

	/** kb'nin {sutun, satir} konumu; yoksa null. */
	private int[] locate(List<Col> cs) {
		if (kb == null) return null;
		for (int ci = 0; ci < cs.size(); ci++) {
			int mi = cs.get(ci).mods().indexOf(kb);
			if (mi >= 0) return new int[] {ci, mi};
		}
		return null;
	}

	/** Secili satiri gorunur alana kaydirir (sutun kaydirmasi). */
	private void keepVisible(Col c, int mi) {
		int top = mi * ROW;
		int cur = scrolls.getOrDefault(c.id(), 0);
		int vh = Math.max(ROW * 3, (int) (height / Math.max(0.5f, effScale)) - TOP - 140);
		if (top < cur) cur = top;
		else if (top + ROW > cur + vh) cur = top + ROW - vh;
		scrolls.put(c.id(), Math.max(0, cur));
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
		if (introRunning() || closeT != 0L) return super.keyPressed(input);
		int k = input.key();
		boolean typing = search != null && search.isFocused();
		if (k == 256) { // ESC: once secimi / acik ayari birak, sonra menuyu kapat
			if (kb != null) {
				kb = null;
				return true;
			}
			if (expanded != null) {
				expanded = null;
				return true;
			}
			return super.keyPressed(input);
		}
		if (typing) return super.keyPressed(input);
		List<Col> cs = navCols();
		if (cs.isEmpty()) return super.keyPressed(input);
		int[] at = locate(cs);
		if (k == 264 || k == 265) { // asagi / yukari
			if (at == null) {
				kb = cs.get(0).mods().get(0);
				keepVisible(cs.get(0), 0);
				return true;
			}
			Col c = cs.get(at[0]);
			int mi = Math.max(0, Math.min(c.mods().size() - 1, at[1] + (k == 264 ? 1 : -1)));
			kb = c.mods().get(mi);
			keepVisible(c, mi);
			return true;
		}
		if (k == 263 || k == 262) { // sol / sag: komsu sutun, ayni satir mumkunse
			if (at == null) {
				kb = cs.get(0).mods().get(0);
				keepVisible(cs.get(0), 0);
				return true;
			}
			int nci = Math.floorMod(at[0] + (k == 262 ? 1 : -1), cs.size());
			Col c = cs.get(nci);
			int mi = Math.min(at[1], c.mods().size() - 1);
			kb = c.mods().get(mi);
			keepVisible(c, mi);
			return true;
		}
		if (kb != null && (k == 257 || k == 335 || k == 32)) { // Enter / Space: ac-kapat
			Modules.toggle(kb);
			return true;
		}
		if (kb != null && k == 69) { // E: ayarlarini ac-kapat (tuş "E")
			expanded = expanded == kb ? null : kb;
			return true;
		}
		return super.keyPressed(input);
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
