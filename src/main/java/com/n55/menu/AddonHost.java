package com.n55.menu;

import com.n55.menu.api.AddonContext;
import com.n55.menu.api.AddonModule;
import com.n55.menu.api.N55Addon;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Eklenti ana bilgisayari: Fabric entrypoint'leri uzerinden eklentileri bulur, surum uyumunu denetler,
 * her cagriyi hata yakalamayla sarar. Bir eklentinin hatasi 55N'i veya oyunu cokertmez.
 */
final class AddonHost {
	private AddonHost() {
	}

	enum State {OK, DISABLED, INCOMPATIBLE, ERROR}

	static final class Info {
		final N55Addon addon;
		final String modId;
		State state = State.OK;
		String error = "";
		int errors;
		final List<AddonMod> modules = new ArrayList<>();

		Info(N55Addon addon, String modId) {
			this.addon = addon;
			this.modId = modId;
		}

		boolean wantsEnabled() {
			return !N55Config.I.flags.getOrDefault("addon." + addon.id() + ".off", false);
		}
	}

	static final List<Info> ADDONS = new ArrayList<>();

	private static void log(String s) {
		System.out.println("[55N Menu] " + s);
	}

	/** Dahili ornek eklenti: ayni API yolunu kullanir, boylece Addon sistemi eklenti olmadan da denenebilir. */
	private static void loadBuiltin(N55Addon addon) {
		Info info = new Info(addon, "n55menu (dahili)");
		ADDONS.add(info);
		try {
			if (!info.wantsEnabled()) info.state = State.DISABLED;
			addon.onLoad(new Ctx(info));
		} catch (Throwable t) {
			fail(info, "onLoad hatasi: " + t);
		}
	}

	static void loadAll() {
		loadBuiltin(new SampleAddon());
		try {
			var containers = FabricLoader.getInstance().getEntrypointContainers("n55menu-addon", N55Addon.class);
			for (var c : containers) {
				String modId = c.getProvider().getMetadata().getId();
				N55Addon addon;
				try {
					addon = c.getEntrypoint();
				} catch (Throwable t) {
					Info bad = new Info(new Broken(modId), modId);
					bad.state = State.ERROR;
					bad.error = "Yuklenemedi: " + t;
					ADDONS.add(bad);
					continue;
				}
				Info info = new Info(addon, modId);
				ADDONS.add(info);
				try {
					if (addon.apiVersion() > N55Addon.API_VERSION) {
						info.state = State.INCOMPATIBLE;
						info.error = "Eklenti API " + addon.apiVersion() + " istiyor, 55N API " + N55Addon.API_VERSION + " sunuyor.";
						continue;
					}
					if (!info.wantsEnabled()) {
						info.state = State.DISABLED;
					}
					addon.onLoad(new Ctx(info));
					log("Eklenti yuklendi: " + addon.name() + " " + addon.version());
				} catch (Throwable t) {
					fail(info, "onLoad hatasi: " + t);
				}
			}
		} catch (Throwable t) {
			System.err.println("[55N Menu] Eklenti taramasi basarisiz: " + t);
		}
	}

	static void fail(Info info, String msg) {
		info.state = State.ERROR;
		info.error = msg;
		System.err.println("[55N Menu] Eklenti " + info.addon.id() + ": " + msg);
	}

	static void setEnabled(Info info, boolean on) {
		N55Config.I.flags.put("addon." + info.addon.id() + ".off", !on);
		N55Config.save();
		if (info.state == State.INCOMPATIBLE) return;
		if (on) {
			info.state = State.OK;
			info.error = "";
			info.errors = 0;
		} else {
			info.state = State.DISABLED;
			for (AddonMod m : info.modules) {
				if (m.enabledRaw()) m.module.onDisable();
			}
			try {
				info.addon.onUnload();
			} catch (Throwable t) {
				System.err.println("[55N Menu] onUnload hatasi: " + t);
			}
		}
	}

	private record Ctx(Info info) implements AddonContext {
		@Override
		public void log(String message) {
			System.out.println("[55N Addon:" + info.addon.id() + "] " + message);
		}

		@Override
		public void registerModule(AddonModule module) {
			try {
				AddonMod m = new AddonMod(info, module);
				info.modules.add(m);
				Modules.registerExternal(m);
			} catch (Throwable t) {
				fail(info, "Modul kaydi hatasi: " + t);
			}
		}
	}

	/** Eklenti modulunu 55N Mod altyapisina baglar. Tum cagrilar korunur. */
	static final class AddonMod extends Mod {
		final Info info;
		final AddonModule module;

		AddonMod(Info info, AddonModule module) {
			super("addon_" + info.addon.id() + "_" + module.id, module.name, cat(module.category), module.description, false);
			this.info = info;
			this.module = module;
			for (AddonModule.Setting s : module.settings()) {
				switch (s.type()) {
					case "bool" -> addBool(s.key(), s.label(), s.def() > 0.5f);
					case "num" -> addNum(s.key(), s.label(), s.min(), s.max(), s.step(), s.def(), s.step() < 1f ? 2 : 0, "");
					default -> addChoice(s.key(), s.label(), s.names(), (int) s.def());
				}
			}
			module.bind(new AddonModule.ValueSource() {
				@Override
				public boolean flag(String key) {
					return AddonMod.this.flag(key);
				}

				@Override
				public float num(String key) {
					return AddonMod.this.num(key);
				}

				@Override
				public int pick(String key) {
					return AddonMod.this.pick(key);
				}
			});
		}

		private static Cat cat(String c) {
			return switch (c == null ? "" : c.toUpperCase(java.util.Locale.ROOT)) {
				case "HUD" -> Cat.HUD;
				case "YARDIMCI" -> Cat.YARDIMCI;
				default -> Cat.GORSEL;
			};
		}

		boolean enabledRaw() {
			return super.enabled();
		}

		@Override
		boolean enabled() {
			return info.state == State.OK && super.enabled();
		}

		@Override
		void onToggle(boolean on) {
			if (info.state != State.OK) return;
			try {
				if (on) module.onEnable();
				else module.onDisable();
			} catch (Throwable t) {
				strike("onToggle: " + t);
			}
		}

		@Override
		void tick(MinecraftClient mc) {
			if (!enabled()) return;
			try {
				module.onTick(mc);
			} catch (Throwable t) {
				strike("onTick: " + t);
			}
		}

		@Override
		void overlay(DrawContext ctx, MinecraftClient mc) {
			if (mc.currentScreen != null) return;
			try {
				module.onRender(ctx, mc);
			} catch (Throwable t) {
				strike("onRender: " + t);
			}
		}

		private void strike(String msg) {
			info.errors++;
			System.err.println("[55N Menu] Eklenti " + info.addon.id() + " hata (" + info.errors + "): " + msg);
			if (info.errors >= 3) fail(info, "3 hata sonrasi devre disi birakildi. Son: " + msg);
		}
	}

	private record Broken(String id) implements N55Addon {
		@Override
		public String name() {
			return id;
		}

		@Override
		public String version() {
			return "?";
		}

		@Override
		public String author() {
			return "?";
		}

		@Override
		public String description() {
			return "Yuklenemeyen eklenti";
		}

		@Override
		public void onLoad(AddonContext ctx) {
		}
	}
}
