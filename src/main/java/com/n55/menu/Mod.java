package com.n55.menu;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Bir menu modulu: acilip kapanir, ayarlari vardir. */
abstract class Mod {
	final String id;
	final String name;
	final String desc;
	final Cat cat;
	final boolean defaultOn;
	final List<Opt> opts = new ArrayList<>();

	/** Gelismis ayarlar kapaliyken gelismis secenekleri gizler. */
	List<Opt> visibleOpts() {
		boolean adv = N55Config.I.flags.getOrDefault("ui.advanced", false);
		List<Opt> out = new ArrayList<>();
		for (Opt o : opts) if (adv || !o.adv) out.add(o);
		return out;
	}

	private final Map<String, Boolean> boolDef = new HashMap<>();
	private final Map<String, Float> numDef = new HashMap<>();
	private final Map<String, Integer> pickDef = new HashMap<>();

	Mod(String id, String name, Cat cat, String desc, boolean defaultOn) {
		this.id = id;
		this.name = name;
		this.cat = cat;
		this.desc = desc;
		this.defaultOn = defaultOn;
	}

	boolean enabled() {
		return N55Config.I.enabled.getOrDefault(id, defaultOn);
	}

	void setEnabled(boolean v) {
		N55Config.I.enabled.put(id, v);
		N55Config.save();
		onToggle(v);
	}

	void onToggle(boolean on) {
	}

	/** Her tick'te (oyun icinde) cagrilir, modul kapali olsa bile. */
	void tick(MinecraftClient mc) {
	}

	/** HUD'a ek cizim (ekran kenari uyarisi gibi). */
	void overlay(DrawContext ctx, MinecraftClient mc) {
	}

	/** Bu modulun tum ayarlarini varsayilana dondurur (acik/kapali durumu degismez). */
	void resetSettings() {
		String prefix = id + ".";
		N55Config.I.flags.keySet().removeIf(k -> k.startsWith(prefix));
		N55Config.I.nums.keySet().removeIf(k -> k.startsWith(prefix));
		N55Config.I.picks.keySet().removeIf(k -> k.startsWith(prefix));
		N55Config.I.pos.remove(id);
		N55Config.save();
	}

	boolean isHud() {
		return false;
	}

	// ---------- ayar kaydi ----------

	protected void addBool(String key, String label, boolean def) {
		String k = id + "." + key;
		boolDef.put(key, def);
		opts.add(new Opt.Bool(label, () -> N55Config.I.flags.getOrDefault(k, def), v -> {
			N55Config.I.flags.put(k, v);
			N55Config.save();
		}));
	}

	protected void addNum(String key, String label, float min, float max, float step, float def,
		int decimals, String suffix) {
		String k = id + "." + key;
		numDef.put(key, def);
		opts.add(new Opt.Num(label, min, max, step, decimals, suffix,
			() -> N55Config.I.nums.getOrDefault(k, def),
			v -> N55Config.I.nums.put(k, v)));
	}

	protected void addChoice(String key, String label, String[] names, int def) {
		String k = id + "." + key;
		pickDef.put(key, def);
		opts.add(new Opt.Choice(label, names, () -> N55Config.I.picks.getOrDefault(k, def), v -> {
			N55Config.I.picks.put(k, v);
			N55Config.save();
		}));
	}

	// ---------- ayar okuma ----------

	boolean flag(String key) {
		return N55Config.I.flags.getOrDefault(id + "." + key, boolDef.getOrDefault(key, false));
	}

	float num(String key) {
		return N55Config.I.nums.getOrDefault(id + "." + key, numDef.getOrDefault(key, 0f));
	}

	int pick(String key) {
		return N55Config.I.picks.getOrDefault(id + "." + key, pickDef.getOrDefault(key, 0));
	}
}
