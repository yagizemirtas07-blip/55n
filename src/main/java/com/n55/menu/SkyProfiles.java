package com.n55.menu;

/** Hazir gokyuzu profilleri: her biri tum efektleri sifirlar, sonra kendi ayarlarini ve acik/kapali durumunu uygular. Aninda gecer. */
final class SkyProfiles {
	private SkyProfiles() {
	}

	static final String[] NAMES = {"DEEP SPACE", "BLACK HOLE", "NEBULA DREAM", "GALAXY", "COSMIC STORM", "AURORA NIGHT"};
	static final String[] DESCS = {
		"Karanlık, yıldızlı uzay",
		"Büyük, hareketli kara delik",
		"Mor ve mavi kozmik bulutlar",
		"Spiral galaksi atmosferi",
		"Meteorlar ve yoğun parçacıklar",
		"Renkli kuzey ışıkları"
	};

	private static void num(SkyMods.SkyMod m, String k, float v) {
		N55Config.I.nums.put(m.id + "." + k, v);
	}

	private static void pick(SkyMods.SkyMod m, String k, int v) {
		N55Config.I.picks.put(m.id + "." + k, v);
	}

	private static SkyMods.SkyMod mod(int kind) {
		return Modules.SKY[kind];
	}

	static void apply(int profile) {
		for (SkyMods.SkyMod m : Modules.SKY) {
			String p = m.id + ".";
			N55Config.I.flags.keySet().removeIf(k -> k.startsWith(p));
			N55Config.I.nums.keySet().removeIf(k -> k.startsWith(p));
			N55Config.I.picks.keySet().removeIf(k -> k.startsWith(p));
			N55Config.I.enabled.put(m.id, false);
		}
		boolean[] on = new boolean[9];
		switch (profile) {
			case 0 -> {
				on[2] = true;
				on[6] = true;
				on[7] = true;
				num(mod(2), "density", 160);
				num(mod(2), "bright", 90);
				num(mod(2), "opacity", 85);
				num(mod(7), "density", 70);
				num(mod(7), "opacity", 50);
			}
			case 1 -> {
				on[0] = true;
				on[2] = true;
				on[7] = true;
				num(mod(0), "size", 130);
				num(mod(0), "opacity", 90);
				num(mod(0), "bright", 90);
				num(mod(2), "density", 90);
				num(mod(7), "density", 60);
				pick(mod(7), "color", 4);
			}
			case 2 -> {
				on[4] = true;
				on[8] = true;
				on[2] = true;
				on[7] = true;
				num(mod(4), "opacity", 90);
				num(mod(4), "bright", 90);
				num(mod(8), "opacity", 35);
				pick(mod(8), "color", 2);
				num(mod(2), "density", 80);
				num(mod(7), "density", 70);
				pick(mod(7), "color", 2);
			}
			case 3 -> {
				on[3] = true;
				on[2] = true;
				on[4] = true;
				num(mod(3), "size", 130);
				num(mod(3), "opacity", 90);
				num(mod(3), "bright", 90);
				num(mod(4), "opacity", 30);
				num(mod(2), "density", 90);
			}
			case 4 -> {
				on[5] = true;
				on[6] = true;
				on[7] = true;
				on[2] = true;
				on[8] = true;
				num(mod(5), "density", 170);
				num(mod(5), "speed", 1.5f);
				num(mod(5), "opacity", 85);
				num(mod(6), "density", 140);
				num(mod(7), "density", 180);
				num(mod(7), "speed", 1.8f);
				num(mod(8), "opacity", 30);
				pick(mod(8), "color", 2);
			}
			default -> {
				on[1] = true;
				on[2] = true;
				on[7] = true;
				num(mod(1), "density", 150);
				num(mod(1), "opacity", 85);
				num(mod(2), "density", 90);
				num(mod(7), "density", 50);
			}
		}
		N55Config.I.picks.put("sky.profile", profile);
		for (int i = 0; i < 9; i++) N55Config.I.enabled.put(mod(i).id, on[i]);
		N55Config.save();
	}

	static int current() {
		return N55Config.I.picks.getOrDefault("sky.profile", -1);
	}
}
