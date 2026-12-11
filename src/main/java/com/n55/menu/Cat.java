package com.n55.menu;

/** Modul kategorileri. */
enum Cat {
	HUD("HUD"),
	GORSEL("GÖRSEL"),
	YETKILI("YETKİLİ"),
	YARDIMCI("YARDIMCI");

	final String label;

	Cat(String label) {
		this.label = label;
	}
}
