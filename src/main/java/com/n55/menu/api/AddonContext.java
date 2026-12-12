package com.n55.menu.api;

/** Eklentiye verilen guvenli arayuz: gunluk ve modul kaydi. */
public interface AddonContext {
	void log(String message);

	void registerModule(AddonModule module);
}
