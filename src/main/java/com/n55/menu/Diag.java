package com.n55.menu;

import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * Tanilama: hata kaydi ve mixin kanca sayaclari. Bir modul hata verirse oyun cokmez; hata kaydedilir,
 * modul 5 hatadan sonra kapatilir ve oyuncuya bildirilir. Diger moduller etkilenmez.
 */
public final class Diag {
	private Diag() {
	}

	static final int MAX_ERRORS = 5;
	private static final Map<String, Integer> hits = new HashMap<>();
	private static final Map<String, Integer> errs = new HashMap<>();
	private static final Deque<String> recent = new ArrayDeque<>();

	public static synchronized void hit(String key) {
		hits.merge(key, 1, Integer::sum);
	}

	static synchronized int hits(String key) {
		return hits.getOrDefault(key, 0);
	}

	public static synchronized void error(String src, Throwable t) {
		int n = errs.merge(src, 1, Integer::sum);
		String msg = src + ": " + t.getClass().getSimpleName() + (t.getMessage() == null ? "" : " - " + t.getMessage());
		if (n <= 3) System.err.println("[55N Menu] " + msg);
		recent.addFirst(msg + " (x" + n + ")");
		while (recent.size() > 12) recent.removeLast();
	}

	/** Modul hatasi: kaydeder, sinira ulasinca modulu kapatir. Doner: modul kapatildi mi. */
	static boolean modFail(Mod m, String where, Throwable t) {
		error(m.name + " [" + where + "]", t);
		int n;
		synchronized (Diag.class) {
			n = errs.getOrDefault(m.name + " [" + where + "]", 0);
		}
		if (n >= MAX_ERRORS && m.enabled()) {
			m.setEnabled(false);
			Notify.push(Text.literal(m.name + " hata verdi ve kapatıldı (Ayarlar > Tanılama)").formatted(Formatting.RED));
			return true;
		}
		return false;
	}

	static synchronized String[] recentErrors() {
		return recent.toArray(new String[0]);
	}

	static synchronized int totalErrors() {
		int s = 0;
		for (int v : errs.values()) s += v;
		return s;
	}

	static String report() {
		StringBuilder b = new StringBuilder("55N tanilama raporu\n");
		b.append("Java: ").append(System.getProperty("java.version")).append('\n');
		b.append("Minecraft: ").append(net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("minecraft")
			.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("bilinmiyor")).append('\n');
		b.append("Fabric Loader: ").append(net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("fabricloader")
			.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("bilinmiyor")).append('\n');
		b.append("55N kod sürümü: Build-28\n");
		b.append("Camera kancasi: ").append(hits("camera")).append('\n');
		b.append("Bakis kancasi (freelook): ").append(hits("look")).append('\n');
		b.append("Isim etiketi kancasi: ").append(hits("nametag")).append('\n');
		b.append("Gokyuzu dokulari: ").append(SkyTex.status()).append('\n');
		b.append("Canli gokyuzu dokulari: ").append(SkyLiveTex.status()).append('\n');
		b.append("Toplam hata: ").append(totalErrors()).append('\n');
		for (String e : recentErrors()) b.append(" - ").append(e).append('\n');
		return b.toString();
	}
}
