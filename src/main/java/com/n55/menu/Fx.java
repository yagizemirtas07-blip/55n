package com.n55.menu;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

import java.util.Random;

/** Gorsel efektler: nebula arka plan, dondurulen 3D 55N logosu, yildiz tuneli ve sok dalgasi. */
final class Fx {
	private static final int N = 90;
	private static final float[] ANGLE = new float[N];
	private static final float[] SPEED = new float[N];
	private static final float[] PHASE = new float[N];

	private static final int S = 70;
	private static final float[] SX = new float[S];
	private static final float[] SY = new float[S];
	private static final float[] SP = new float[S];

	static {
		Random r = new Random(55);
		for (int i = 0; i < N; i++) {
			ANGLE[i] = (float) (r.nextDouble() * Math.PI * 2.0);
			SPEED[i] = 0.25f + r.nextFloat() * 0.55f;
			PHASE[i] = r.nextFloat();
		}
		for (int i = 0; i < S; i++) {
			SX[i] = r.nextFloat();
			SY[i] = r.nextFloat();
			SP[i] = r.nextFloat();
		}
	}

	private Fx() {
	}

	static float clamp01(float v) {
		return Math.max(0f, Math.min(1f, v));
	}

	static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	static float easeOutCubic(float t) {
		float u = 1f - t;
		return 1f - u * u * u;
	}

	static float easeInOut(float t) {
		return t < 0.5f ? 2f * t * t : 1f - (float) Math.pow(-2f * t + 2f, 2) / 2f;
	}

	static float smooth(float t) {
		t = clamp01(t);
		return t * t * t * (t * (t * 6f - 15f) + 10f);
	}

	static float easeOutQuint(float t) {
		float u = 1f - clamp01(t);
		return 1f - u * u * u * u * u;
	}

	static float easeOutBack(float t) {
		float c1 = 1.70158f;
		float c3 = c1 + 1f;
		float u = t - 1f;
		return 1f + c3 * u * u * u + c1 * u * u;
	}

	/** Nebula: koyu uzay, yavasca suzulen renkli bulutlar ve yanip sonen yildizlar. */
	static void nebula(DrawContext c, int w, int h, long now, boolean animated) {
		double t = animated ? now / 1000.0 : 0.0;
		c.fill(0, 0, w, h, 0xB4050310);

		int[] cols = {Theme.accent(), Theme.secondary(), Theme.accentLight(), Theme.secondary(), Theme.accent()};
		float base = Math.min(w, h);
		for (int i = 0; i < 5; i++) {
			int bx = (int) (w * (0.5 + 0.40 * Math.sin(t * 0.13 + i * 1.7)));
			int by = (int) (h * (0.5 + 0.38 * Math.cos(t * 0.11 + i * 2.3)));
			float r = base * (0.34f + 0.07f * (float) Math.sin(t * 0.21 + i));
			for (int k = 0; k < 6; k++) {
				int rr = (int) (r * (1f - k / 6f));
				Theme.discStep(c, bx, by, rr, Theme.alpha(cols[i], 9), Math.max(2, rr / 36));
			}
		}

		for (int i = 0; i < S; i++) {
			float tw = (float) (0.5 + 0.5 * Math.sin(t * 1.6 + SP[i] * 6.28));
			int a = (int) (30 + 110 * tw);
			int x = (int) (SX[i] * w);
			int y = (int) (SY[i] * h);
			int sz = i % 9 == 0 ? 2 : 1;
			c.fill(x, y, x + sz, y + sz, Theme.alpha(0xFFFFFFFF, a));
		}
	}

	/** Merkezden disari akan yildizlar (hiperuzay efekti). */
	static void stars(DrawContext c, int w, int h, float cx, float cy, float t, float alpha) {
		float maxR = (float) Math.hypot(w, h) * 0.55f;
		int base = Theme.accentLight();
		for (int i = 0; i < N; i++) {
			float p = (t * SPEED[i] + PHASE[i]) % 1f;
			int a = (int) (255 * p * alpha);
			if (a < 6) continue;
			float r = 8f + p * p * maxR;
			float cs = (float) Math.cos(ANGLE[i]);
			float sn = (float) Math.sin(ANGLE[i]);
			int sz = 1 + (int) (p * 3);
			int color = i % 5 == 0 ? Theme.WHITE : base;
			int x = (int) (cx + cs * r);
			int y = (int) (cy + sn * r);
			c.fill(x, y, x + sz, y + sz, Theme.alpha(color, a));
			int x2 = (int) (cx + cs * r * 0.93f);
			int y2 = (int) (cy + sn * r * 0.93f);
			c.fill(x2, y2, x2 + sz, y2 + sz, Theme.alpha(base, a / 2));
		}
	}

	/** Logo yerine oturdugunda yayilan sok dalgasi. */
	static void shock(DrawContext c, float cx, float cy, float e, int w, int h) {
		float t = (e - 800f) / 1100f;
		if (t <= 0f || t >= 1f) return;
		float r = t * (float) Math.hypot(w, h) * 0.6f;
		int a = (int) (200 * (1f - t));
		Theme.ring(c, cx, cy, r, Theme.alpha(Theme.accentLight(), a));
		Theme.ring(c, cx, cy, r * 0.82f, Theme.alpha(Theme.accent(), a / 2));
	}

	/**
	 * Katmanli (extrude) 3D "55N" logosu. Y ekseni etrafinda angle kadar doner.
	 * Her katman biraz kaydirilip x ekseninde cos(angle) ile olceklenir, boylece kalinlik hissi olusur.
	 */
	static void logo(DrawContext c, TextRenderer tr, float cx, float cy, float scale, float angle, float alpha) {
		if (scale < 0.05f) return;

		int gr = (int) (scale * 12f);
		float pulse = 0.85f + 0.15f * (float) Math.sin(System.currentTimeMillis() / 350.0);
		Theme.disc(c, (int) cx, (int) cy, gr, Theme.alpha(Theme.accent(), (int) (16 * alpha * pulse)));
		Theme.disc(c, (int) cx, (int) cy, (int) (gr * 0.7f), Theme.alpha(Theme.accent(), (int) (22 * alpha * pulse)));
		Theme.disc(c, (int) cx, (int) cy, (int) (gr * 0.4f), Theme.alpha(Theme.accentLight(), (int) (26 * alpha * pulse)));

		boolean tengo = N55Config.I.brand == 0;
		String[] names = tengo ? new String[] {"TENGO", "\u00d7 ATSQ"} : new String[] {"55N"};
		float norm = tengo ? 0.62f : 1f;
		scale *= norm;
		// kucukken az katman: ayni gorunum, daha az cizim
		final int layers = scale > 3f ? 18 : 6;

		// Yorunge halkalari
		long ms = System.currentTimeMillis();
		if (scale > 2.5f) {
			for (int ri = 0; ri < 2; ri++) {
				double ph = ms / (ri == 0 ? 900.0 : 1300.0) + ri * 2.0;
				float rx = scale * (tengo ? 17f : 11f);
				float ry = rx * (0.18f + 0.06f * ri);
				int rc = Theme.alpha(ri == 0 ? Theme.accentLight() : Theme.secondary(), (int) (150 * alpha));
				for (int k = 0; k < 64; k++) {
					double a2 = k * (Math.PI * 2.0 / 64) + ph;
					if (Math.sin(a2) > 0) continue; // on yarisi logonun arkasinda kalsin
					float px = cx + (float) Math.cos(a2) * rx;
					float py = cy + (float) Math.sin(a2) * ry * (ri == 0 ? 1f : -1f);
					c.fill((int) px, (int) py, (int) px + 1, (int) py + 1, rc);
				}
			}
		}
		float cos = (float) Math.cos(angle);
		float sin = (float) Math.sin(angle);
		float cs = Math.abs(cos) < 0.03f ? (cos < 0f ? -0.03f : 0.03f) : cos;
		boolean front = cos >= 0f;
		float depth = 0.45f * (18f / layers);
		int a255 = Math.max(8, Math.min(255, (int) (255 * alpha)));

		var m = c.getMatrices();
		for (int li = 0; li < names.length; li++) {
			Text t = Text.literal(names[li]).styled(s -> s.withBold(true));
			int tw = tr.getWidth(t);
			float ls = li == 0 ? 1f : 0.82f;
			float dy = names.length == 1 ? 0f : (li == 0 ? -5.5f : 6f);
			for (int n = 0; n <= layers; n++) {
				int i = front ? n : layers - n; // 0 = arka, layers = on
				float z = (i - layers / 2f) * depth;
				float k = i / (float) layers;
				boolean top = front ? i == layers : i == 0;
				int color;
				if (top) {
					color = li == 0 ? Theme.lerp(Theme.accentLight(), 0xFFFFFFFF, 0.6f)
						: Theme.lerp(Theme.secondary(), 0xFFFFFFFF, 0.55f);
				} else {
					int hi = li == 0 ? Theme.accent() : Theme.secondary();
					color = Theme.lerp(Theme.accentDark(), hi, front ? k : 1f - k);
				}
				color = Theme.alpha(color, a255);

				m.pushMatrix();
				m.translate(cx + z * sin * scale, cy - z * 0.15f * scale + dy * scale);
				m.scale(scale * cs * ls, scale * ls);
				c.drawText(tr, t, -tw / 2, -4, color, false);
				m.popMatrix();
			}
		}
	}
}
