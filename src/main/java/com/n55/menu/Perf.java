package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Gercek kare suresi olcumu: ortalama FPS, en dusuk FPS ve %1 low. Menu acikken ve kapaliyken karsilastirmak icin. */
final class Perf {
	static String openResult = "henüz ölçülmedi";
	static String closedResult = "henüz ölçülmedi";

	private static final long WARM_NS = 1_000_000_000L;
	private static final long RUN_NS = 8_000_000_000L;

	private static boolean running;
	private static boolean menuOpen;
	private static long last;
	private static long warmEnd;
	private static long end;
	private static final List<Float> MS = new ArrayList<>();

	private Perf() {
	}

	static boolean running() {
		return running;
	}

	static void start(boolean withMenu) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null) {
			Notify.push(Text.literal("FPS testi için bir dünyaya gir"));
			return;
		}
		if (!withMenu) mc.setScreen(null);
		MS.clear();
		menuOpen = withMenu;
		running = true;
		last = 0L;
		long now = System.nanoTime();
		warmEnd = now + WARM_NS;
		end = now + WARM_NS + RUN_NS;
		Notify.push(Text.literal("FPS testi başladı (8 sn)"));
	}

	/** Her kare cizildiginde cagrilir. */
	static void frame() {
		if (!running) return;
		long now = System.nanoTime();
		if (last != 0L && now >= warmEnd) MS.add((now - last) / 1_000_000f);
		last = now;
		if (now >= end) finish();
	}

	private static void finish() {
		running = false;
		if (MS.size() < 10) {
			set("yeterli kare yok");
			return;
		}
		float sum = 0f;
		float max = 0f;
		for (float v : MS) {
			sum += v;
			max = Math.max(max, v);
		}
		List<Float> sorted = new ArrayList<>(MS);
		Collections.sort(sorted, Collections.reverseOrder());
		int n = Math.max(1, sorted.size() / 100);
		float worst = 0f;
		for (int i = 0; i < n; i++) worst += sorted.get(i);
		worst /= n;
		String r = String.format(Locale.ROOT, "ort %.0f | min %.0f | %%1 low %.0f FPS",
			1000f / (sum / MS.size()), 1000f / max, 1000f / worst);
		set(r);
	}

	private static void set(String r) {
		if (menuOpen) openResult = r;
		else closedResult = r;
		Notify.push(Text.literal("FPS (" + (menuOpen ? "menü açık" : "menü kapalı") + "): " + r));
	}
}
