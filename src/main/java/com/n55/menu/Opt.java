package com.n55.menu;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** Menudeki bir ayar satiri (anahtar, kaydirici, secim, dugme). */
abstract class Opt {
	final String label;
	/** Gelismis ayar: yalniz "Gelismis ayarlar" acikken gorunur. */
	boolean adv;

	Opt(String label) {
		this.label = label;
	}

	abstract int height();

	abstract void draw(DrawContext c, TextRenderer tr, int x, int y, int w, boolean hover);

	abstract void click(double mx, int x, int w, int btn);

	void drag(double mx, int x, int w) {
	}

	boolean draggable() {
		return false;
	}

	static final class Bool extends Opt {
		private final BooleanSupplier get;
		private final Consumer<Boolean> set;

		Bool(String label, BooleanSupplier get, Consumer<Boolean> set) {
			super(label);
			this.get = get;
			this.set = set;
		}

		@Override
		int height() {
			return 16;
		}

		@Override
		void draw(DrawContext c, TextRenderer tr, int x, int y, int w, boolean hover) {
			c.drawText(tr, label, x, y + 4, hover ? Theme.WHITE : Theme.GRAY, false);
			Theme.pill(c, x + w - 22, y + 3, get.getAsBoolean());
		}

		@Override
		void click(double mx, int x, int w, int btn) {
			if (btn == 0) set.accept(!get.getAsBoolean());
		}
	}

	static final class Num extends Opt {
		private final float min;
		private final float max;
		private final float step;
		private final int decimals;
		private final String suffix;
		private final Supplier<Float> get;
		private final Consumer<Float> set;

		Num(String label, float min, float max, float step, int decimals, String suffix,
			Supplier<Float> get, Consumer<Float> set) {
			super(label);
			this.min = min;
			this.max = max;
			this.step = step;
			this.decimals = decimals;
			this.suffix = suffix;
			this.get = get;
			this.set = set;
		}

		@Override
		int height() {
			return 24;
		}

		@Override
		void draw(DrawContext c, TextRenderer tr, int x, int y, int w, boolean hover) {
			float v = get.get();
			float t = Fx.clamp01((v - min) / (max - min));
			c.drawText(tr, label, x, y + 1, hover ? Theme.WHITE : Theme.GRAY, false);
			String val = String.format(Locale.ROOT, "%." + decimals + "f", v) + suffix;
			c.drawText(tr, val, x + w - tr.getWidth(val), y + 1, Theme.secondary(), false);
			int bw = (int) (w * t);
			Theme.round(c, x, y + 13, w, 5, 0xFF1D222D);
			if (bw > 1) Theme.round(c, x, y + 13, bw, 5, Theme.accent());
			Theme.rect(c, Math.max(x, Math.min(x + w - 3, x + bw - 1)), y + 11, 3, 9, Theme.accentLight());
		}

		@Override
		void click(double mx, int x, int w, int btn) {
			if (btn == 0) apply(mx, x, w);
		}

		@Override
		void drag(double mx, int x, int w) {
			apply(mx, x, w);
		}

		@Override
		boolean draggable() {
			return true;
		}

		private void apply(double mx, int x, int w) {
			float t = Fx.clamp01((float) ((mx - x) / w));
			float v = min + t * (max - min);
			v = Math.round(v / step) * step;
			set.accept(Math.max(min, Math.min(max, v)));
		}
	}

	static final class Choice extends Opt {
		private final String[] names;
		private final IntSupplier get;
		private final IntConsumer set;

		Choice(String label, String[] names, IntSupplier get, IntConsumer set) {
			super(label);
			this.names = names;
			this.get = get;
			this.set = set;
		}

		@Override
		int height() {
			return 16;
		}

		@Override
		void draw(DrawContext c, TextRenderer tr, int x, int y, int w, boolean hover) {
			c.drawText(tr, label, x, y + 4, hover ? Theme.WHITE : Theme.GRAY, false);
			int i = Math.floorMod(get.getAsInt(), names.length);
			String v = names[i];
			int rx = x + w - 84;
			c.drawText(tr, "<", rx, y + 4, Theme.accentLight(), false);
			c.drawText(tr, v, rx + 42 - tr.getWidth(v) / 2, y + 4, Theme.WHITE, false);
			c.drawText(tr, ">", x + w - 6, y + 4, Theme.accentLight(), false);
		}

		@Override
		void click(double mx, int x, int w, int btn) {
			int i = Math.floorMod(get.getAsInt(), names.length);
			boolean prev = btn == 1 || mx < x + w - 42;
			set.accept(Math.floorMod(i + (prev ? -1 : 1), names.length));
		}
	}

	static final class Action extends Opt {
		private final Runnable run;

		Action(String label, Runnable run) {
			super(label);
			this.run = run;
		}

		@Override
		int height() {
			return 20;
		}

		@Override
		void draw(DrawContext c, TextRenderer tr, int x, int y, int w, boolean hover) {
			Theme.round(c, x, y + 2, w, 15, hover ? Theme.alpha(Theme.accent(), 0x90) : 0xFF1D222D);
			Theme.roundOutline(c, x, y + 2, w, 15, Theme.alpha(Theme.accent(), 0x90));
			c.drawText(tr, label, x + (w - tr.getWidth(label)) / 2, y + 6, Theme.WHITE, false);
		}

		@Override
		void click(double mx, int x, int w, int btn) {
			if (btn == 0) run.run();
		}
	}

	/** Sadece yazi gosteren satir (olcum sonucu gibi). */
	static final class Info extends Opt {
		private final Supplier<String> text;

		Info(Supplier<String> text) {
			super("");
			this.text = text;
		}

		@Override
		int height() {
			return 12;
		}

		@Override
		void draw(DrawContext c, TextRenderer tr, int x, int y, int w, boolean hover) {
			c.drawText(tr, tr.trimToWidth(text.get(), w), x, y + 2, Theme.GRAY, false);
		}

		@Override
		void click(double mx, int x, int w, int btn) {
		}
	}

	/** Renk onizleme satiri. */
	static final class Swatch extends Opt {
		private final IntSupplier color;

		Swatch(String label, IntSupplier color) {
			super(label);
			this.color = color;
		}

		@Override
		int height() {
			return 16;
		}

		@Override
		void draw(DrawContext c, TextRenderer tr, int x, int y, int w, boolean hover) {
			c.drawText(tr, label, x, y + 4, Theme.GRAY, false);
			Theme.round(c, x + w - 34, y + 2, 34, 11, 0xFF000000 | color.getAsInt());
			Theme.roundOutline(c, x + w - 34, y + 2, 34, 11, 0x80FFFFFF);
		}

		@Override
		void click(double mx, int x, int w, int btn) {
		}
	}
}
