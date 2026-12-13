package com.n55.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/** Tanilama ekrani: mixin kancalari calisiyor mu, dokular kuruldu mu, hangi modul hata verdi. */
public class DiagScreen extends Win {
	public DiagScreen() {
		super("55N Tanılama");
	}

	@Override
	String heading() {
		return "TANILAMA";
	}

	@Override
	int prefW() {
		return 520;
	}

	@Override
	int prefH() {
		return 320;
	}

	@Override
	String footer() {
		return "Bir şey çalışmıyorsa RAPORU KOPYALA'ya bas ve bana yapıştır.";
	}

	private int row(DrawContext ctx, int x, int y, String label, String value, boolean ok) {
		ctx.drawText(textRenderer, label, x, y, Ui.MUTED, false);
		ctx.drawText(textRenderer, value, x + 190, y, ok ? 0xFF4CE0A0 : 0xFFFF5566, false);
		return y + 13;
	}

	@Override
	void content(DrawContext ctx, int x, int y, int w, int h, int mx, int my) {
		Ui.section(ctx, textRenderer, x, y, w, "KANCALAR (mixin) VE DOKULAR");
		int cy = y + 18;
		int cam = Diag.hits("camera");
		cy = row(ctx, x, cy, "Kamera kancası", cam > 0 ? "çalışıyor (" + cam + ")" : "hiç çağrılmadı", cam > 0);
		int look = Diag.hits("look");
		cy = row(ctx, x, cy, "Bakış kancası", look > 0 ? "çalışıyor (" + look + ")" : "fareyi oynat, hâlâ 0 ise bağlanmamış", look > 0);
		int nt = Diag.hits("nametag");
		cy = row(ctx, x, cy, "İsim etiketi kancası", nt > 0 ? "çalışıyor (" + nt + ")" : "bir oyuncuya bak, hâlâ 0 ise bağlanmamış", nt > 0);
		String st = SkyTex.status();
		cy = row(ctx, x, cy, "Gökyüzü dokuları", st, !st.startsWith("HATA"));
		String sl = SkyLiveTex.status();
		cy = row(ctx, x, cy, "Canlı gökyüzü dokuları", sl, !sl.startsWith("HATA"));
		cy = row(ctx, x, cy, "Toplam hata sayısı", String.valueOf(Diag.totalErrors()), Diag.totalErrors() == 0);
		cy += 6;
		Ui.section(ctx, textRenderer, x, cy, w, "SON HATALAR (bir modül 5 hatada kapatılır, oyun çökmez)");
		cy += 18;
		String[] errs = Diag.recentErrors();
		if (errs.length == 0) {
			ctx.drawText(textRenderer, "Hata yok.", x, cy, Ui.DIM, false);
			cy += 13;
		}
		for (int i = 0; i < Math.min(errs.length, 6); i++) {
			String e = errs[i];
			if (textRenderer.getWidth(e) > w) e = textRenderer.trimToWidth(e, w - 10) + "...";
			ctx.drawText(textRenderer, e, x, cy, 0xFFFFA23D, false);
			cy += 12;
		}
		int bx = x;
		int by = y + h - 22;
		bx = btn(ctx, bx, by, "RAPORU KOPYALA", mx, my, false, b -> {
			client.keyboard.setClipboard(Diag.report());
			Notify.push(Text.literal("Tanılama raporu panoya kopyalandı"));
		});
	}

	@Override
	public void close() {
		client.setScreen(new PanelScreen());
	}
}
