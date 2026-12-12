package com.n55.menu.api;

/**
 * 55N eklenti arayuzu. Eklenti, kendi Fabric modunun fabric.mod.json dosyasinda
 * "n55menu-addon" entrypoint'i olarak bu arayuzu uygulayan sinifi tanimlar.
 * 55N rastgele JAR yuklemez; yalnizca Fabric'in zaten yukledigi modlari kullanir.
 */
public interface N55Addon {
	/** Bu API surumu. Eklenti ile 55N arasindaki uyumluluk bununla denetlenir. */
	int API_VERSION = 1;

	String id();

	String name();

	String version();

	String author();

	String description();

	/** Eklentinin yazildigi API surumu. API_VERSION'dan buyukse eklenti yuklenmez. */
	default int apiVersion() {
		return API_VERSION;
	}

	/** Yuklenirken bir kez cagrilir. Modulleri burada kaydet. */
	void onLoad(AddonContext ctx);

	/** Eklenti devre disi birakilinca cagrilir (istege bagli). */
	default void onUnload() {
	}
}
