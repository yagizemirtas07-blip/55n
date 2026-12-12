package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * Meteor tarzi panel gorunumu: her kategori ayri, surukleyilebilir bir sutun.
 * Sol tik: ac/kapat. Sag tik: ayarlari modulun altinda ac.
 */
public class PanelScreen extends Screen {
	private static final int PW = 112;
	private static final int HEAD = 18;
	private static final int ROW = 15;
	private static final int GAP = 10;
	private static final Map<Cat, int[]> POS = new EnumMap<>(Cat.class);

	private record Hit(int x, int y, int w, int h, IntConsumer click, Opt opt) {
	}

	private final List<Hit> hits = new ArrayList<>();
	private Mod expanded;
	private Hit dragOpt;
	private Cat dragCat;
	private int grabX;
	private int grabY;
	private long t0 = System.currentTimeMillis();

	public PanelScreen() {
		super(Text.literal("55N Panel"));
	}

	private int[] pos(Cat c) {
		int[] p = POS.get(c);
		if (p == null) {
			Cat[] all = Cat.values();
			int total = all.length * PW + (all.length - 1) * GAP;
			p = new int[] {(width - total) / 2 + c.ordinal() * (PW + GAP), 34};
			POS.put(c, p);
		}
		return p;
	}

	@Override
	public void render(DrawContext ctx, int mx, int my, float delta) {
		super.render(ctx, mx, my, delta);
		hits.clear();
		Fx.nebula(ctx, width, height, System.currentTimeMillis(), N55Config.I.nebula);
		float open = Fx.smooth((System.currentTimeMillis() - t0) / 350f);
		int accent = Theme.accent();

		for (Cat c : Cat.values()) {
			int[] p = pos(c);
			int x = p[0];
			int y = p[1] + (int) ((1f - open) * 12f);
			List<Mod> mods = Modules.byCat(c);

			int h = HEAD + 3;
			for (Mod m : mods) {
				h += ROW;
				if (m == expanded) for (Opt o : m.opts) h += o.height() + 2;
			}
			h += 3;

			Theme.round(ctx, x - 1, y - 1, PW + 2, h + 2, 0x55000000);
			Theme.round(ctx, x, y, PW, h, 0xF0111726);
			Theme.roundOutline(ctx, x, y, PW, h, Theme.alpha(accent, 0x80));
			ctx.fill(x + 6, y + HEAD, x + PW - 6, y + HEAD + 1, Theme.alpha(accent, 0x90));
			ctx.drawText(textRenderer, Text.literal(c.label).styled(s -> s.withBold(true)), x + 8, y + 5,
				Theme.accentLight(), false);
			int on = 0;
			for (Mod m : mods) if (m.enabled()) on++;
			String cnt = on + "/" + mods.size();
			ctx.drawText(textRenderer, cnt, x + PW - 8 - textRenderer.getWidth(cnt), y + 5, Theme.GRAY, false);
			final Cat cc = c;
			hits.add(new Hit(x, y, PW, HEAD, b -> {
				if (b == 0) {
					dragCat = cc;
					grabX = (int) lastX - p[0];
					grabY = (int) lastY - p[1];
				}
			}, null));

			int ry = y + HEAD + 3;
			for (Mod m : mods) {
				boolean isOn = m.enabled();
				boolean hov = in(x + 3, ry, PW - 6, ROW - 1, mx, my);
				if (isOn) Theme.round(ctx, x + 3, ry, PW - 6, ROW - 1, Theme.alpha(accent, 0x50));
				else if (hov) Theme.round(ctx, x + 3, ry, PW - 6, ROW - 1, 0x33FFFFFF);
				if (isOn) ctx.fill(x + 3, ry + 2, x + 5, ry + ROW - 3, accent);
				ctx.drawText(textRenderer, textRenderer.trimToWidth(m.name, PW - 26), x + 9, ry + 3,
					isOn ? Theme.WHITE : 0xFFB4B8CC, false);
				if (!m.opts.isEmpty()) {
					ctx.drawText(textRenderer, m == expanded ? "-" : "+", x + PW - 13, ry + 3, Theme.GRAY, false);
				}
				final Mod mm = m;
				hits.add(new Hit(x + 3, ry, PW - 6, ROW - 1, b -> {
					if (b == 0) Modules.toggle(mm);
					else if (b == 1 && !mm.opts.isEmpty()) expanded = expanded == mm ? null : mm;
				}, null));
				ry += ROW;
				if (m == expanded) {
					for (Opt o : m.opts) {
						int oh = o.height();
						boolean oh2 = in(x + 8, ry, PW - 16, oh, mx, my);
						o.draw(ctx, textRenderer, x + 8, ry, PW - 16, oh2);
						hits.add(new Hit(x + 8, ry, PW - 16, oh, null, o));
						ry += oh + 2;
					}
				}
			}
		}

		// alt cubuk
		int act = 0;
		for (Mod m : Modules.ALL) if (m.enabled()) act++;
		String bar = "55N MENÜ  |  " + act + "/" + Modules.ALL.size() + " modül aktif  |  FPS "
			+ MinecraftClient.getInstance().getCurrentFps()
			+ "  |  Sol tık: aç/kapat   Sağ tık: ayarlar   Başlık: sürükle";
		int bw = textRenderer.getWidth(bar) + 16;
		int bx = (width - bw) / 2;
		Theme.round(ctx, bx, height - 22, bw, 16, 0xDD0B0F1A);
		Theme.roundOutline(ctx, bx, height - 22, bw, 16, Theme.alpha(accent, 0x60));
		ctx.drawText(textRenderer, bar, bx + 8, height - 18, Theme.GRAY, false);

		// klasik gorunume don
		String back = "< KLASİK MENÜ";
		int kw = textRenderer.getWidth(back) + 14;
		Theme.round(ctx, 8, 8, kw, 16, 0xDD0B0F1A);
		Theme.roundOutline(ctx, 8, 8, kw, 16, Theme.alpha(accent, 0x80));
		ctx.drawText(textRenderer, back, 15, 12, Theme.WHITE, false);
		hits.add(new Hit(8, 8, kw, 16, b -> client.setScreen(new ClickGuiScreen(false)), null));
	}

	private double lastX;
	private double lastY;

	private static boolean in(int x, int y, int w, int h, int mx, int my) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		double mx = click.x();
		double my = click.y();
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
		lastX = click.x();
		lastY = click.y();
		if (dragOpt != null) {
			dragOpt.opt().drag(click.x(), dragOpt.x(), dragOpt.w());
			return true;
		}
		if (dragCat != null) {
			int[] p = pos(dragCat);
			p[0] = Math.max(0, Math.min(width - PW, (int) click.x() - grabX));
			p[1] = Math.max(0, Math.min(height - 40, (int) click.y() - grabY));
			return true;
		}
		return super.mouseDragged(click, offsetX, offsetY);
	}

	@Override
	public boolean mouseReleased(Click click) {
		if (dragOpt != null || dragCat != null) {
			dragOpt = null;
			dragCat = null;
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
