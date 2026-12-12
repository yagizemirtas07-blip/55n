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
 * Ortak pencere iskeleti (55N tasarim sistemi): olceklenen sanal koordinat, ust cubuk, alt cubuk,
 * tiklama bolgeleri ve ayar (Opt) etkilesimi. Quick Settings, Help Center ve Kurulum bunu kullanir.
 */
abstract class Win extends Screen {
	protected record Hit(int x, int y, int w, int h, IntConsumer click, Opt opt) {
	}

	protected final List<Hit> hits = new ArrayList<>();
	protected float eff = 1f;
	protected int wx;
	protected int wy;
	protected int ww;
	protected int wh;
	protected int vw;
	protected int vh;
	private Hit dragOpt;
	/** Istege bagli metin kutusu: sanal koordinat; fieldW 0 ise gorunmez. */
	protected TextFieldWidget field;
	protected int fieldX;
	protected int fieldY;
	protected int fieldW;

	Win(String title) {
		super(Text.literal(title));
	}

	abstract String heading();

	abstract int prefW();

	abstract int prefH();

	abstract void content(DrawContext ctx, int x, int y, int w, int h, int mx, int my);

	void backdrop(DrawContext ctx) {
		Fx.nebula(ctx, width, height, System.currentTimeMillis(), N55Config.I.nebula);
	}

	int veil() {
		return 0xAA;
	}

	String footer() {
		return "ESC: geri";
	}

	void scrolled(double amount) {
	}

	protected static boolean in(int x, int y, int w, int h, double mx, double my) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	protected void hit(int x, int y, int w, int h, IntConsumer c) {
		hits.add(new Hit(x, y, w, h, c, null));
	}

	protected int btn(DrawContext ctx, int x, int y, String label, int mx, int my, boolean active, IntConsumer click) {
		int w = textRenderer.getWidth(label) + 16;
		Ui.button(ctx, textRenderer, x, y, w, 20, label, in(x, y, w, 20, mx, my), active);
		hits.add(new Hit(x, y, w, 20, b -> {
			if (b == 0) click.accept(b);
		}, null));
		return x + w + 4;
	}

	protected void drawOpt(DrawContext ctx, Opt o, int x, int y, int w, int mx, int my) {
		boolean hov = in(x, y, w, o.height(), mx, my);
		o.draw(ctx, textRenderer, x, y, w, hov);
		hits.add(new Hit(x, y, w, o.height(), null, o));
	}

	protected List<String> wrap(String s, int w) {
		List<String> out = new ArrayList<>();
		for (String para : s.split("\n")) {
			StringBuilder line = new StringBuilder();
			for (String word : para.split(" ")) {
				String test = line.length() == 0 ? word : line + " " + word;
				if (textRenderer.getWidth(test) > w && line.length() > 0) {
					out.add(line.toString());
					line = new StringBuilder(word);
				} else {
					line = new StringBuilder(test);
				}
			}
			out.add(line.toString());
		}
		return out;
	}

	@Override
	public void render(DrawContext ctx, int rmx, int rmy, float delta) {
		super.render(ctx, rmx, rmy, delta);
		hits.clear();
		fieldW = 0;
		backdrop(ctx);
		if (veil() > 0) ctx.fill(0, 0, width, height, (veil() << 24) | 0x070910);
		float s = Math.max(0.8f, Math.min(2f, N55Config.I.uiScale));
		s = Math.max(0.5f, Math.min(s, Math.min(width / (float) (prefW() + 16), height / (float) (prefH() + 16))));
		eff = s;
		vw = (int) (width / s);
		vh = (int) (height / s);
		int mx = (int) (rmx / s);
		int my = (int) (rmy / s);
		ww = Math.min(vw - 12, prefW());
		wh = Math.min(vh - 12, prefH());
		wx = (vw - ww) / 2;
		wy = (vh - wh) / 2;

		var m = ctx.getMatrices();
		m.pushMatrix();
		m.scale(s, s);
		Ui.window(ctx, wx, wy, ww, wh, Ui.PANEL, Ui.LINE);
		ctx.fill(wx + 1, wy + 1, wx + ww - 1, wy + 31, Ui.SURFACE);
		ctx.fill(wx + 1, wy + 31, wx + ww - 1, wy + 32, Ui.LINE);
		ctx.fill(wx + 1, wy + 30, wx + ww - 1, wy + 31, Ui.a(Theme.accent(), 0x60));
		Ui.mark(ctx, wx + 10, wy + 10);
		Ui.text(ctx, textRenderer, Ui.brandText(), wx + 30, wy + 11, Ui.TEXT, 1.2f);
		ctx.drawText(textRenderer, heading(), wx + 30 + (int) (textRenderer.getWidth(Ui.brandText()) * 1.2f) + 12, wy + 12, Ui.MUTED, false);
		String back = "GERİ";
		int bw = textRenderer.getWidth(back) + 16;
		int bxx = wx + ww - bw - 8;
		Ui.button(ctx, textRenderer, bxx, wy + 5, bw, 20, back, in(bxx, wy + 5, bw, 20, mx, my), false);
		hits.add(new Hit(bxx, wy + 5, bw, 20, b -> close(), null));

		content(ctx, wx + 14, wy + 42, ww - 28, wh - 42 - 26, mx, my);

		ctx.fill(wx + 1, wy + wh - 22, wx + ww - 1, wy + wh - 1, Ui.SURFACE);
		ctx.fill(wx + 1, wy + wh - 22, wx + ww - 1, wy + wh - 21, Ui.LINE);
		ctx.drawText(textRenderer, footer(), wx + 10, wy + wh - 15, Ui.DIM, false);
		m.popMatrix();

		if (field != null) {
			field.visible = fieldW > 0;
			if (fieldW > 0) {
				field.setX((int) (fieldX * s));
				field.setY((int) (fieldY * s));
				field.setWidth((int) (fieldW * s));
				field.render(ctx, rmx, rmy, delta);
			}
		}
	}

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		double mx = click.x() / eff;
		double my = click.y() / eff;
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (mx < h.x() || mx >= h.x() + h.w() || my < h.y() || my >= h.y() + h.h()) continue;
			if (h.opt() != null) {
				h.opt().click(mx, h.x(), h.w(), click.button());
				if (click.button() == 0 && h.opt().draggable()) dragOpt = h;
				N55Config.save();
			} else {
				h.click().accept(click.button());
			}
			return true;
		}
		return super.mouseClicked(click, doubled);
	}

	@Override
	public boolean mouseDragged(Click click, double ox, double oy) {
		if (dragOpt != null) {
			dragOpt.opt().drag(click.x() / eff, dragOpt.x(), dragOpt.w());
			return true;
		}
		return super.mouseDragged(click, ox, oy);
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
	public boolean mouseScrolled(double mx, double my, double h, double v) {
		scrolled(v);
		return true;
	}

	protected TextFieldWidget makeField(String hint, int max) {
		TextFieldWidget f = new TextFieldWidget(textRenderer, 0, 0, 100, 12, Text.literal(hint));
		f.setDrawsBackground(false);
		f.setMaxLength(max);
		f.setPlaceholder(Text.literal(hint));
		addSelectableChild(f);
		return f;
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
