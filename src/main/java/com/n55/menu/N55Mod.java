package com.n55.menu;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class N55Mod implements ClientModInitializer {
	public static final String ID = "n55menu";

	static KeyBinding openKey;
	static final java.util.Map<Mod, KeyBinding> MOD_KEYS = new java.util.LinkedHashMap<>();
	static KeyBinding zoomKey;
	static KeyBinding freelookKey;

	@Override
	public void onInitializeClient() {
		N55Config.load();
		Modules.init();
		AddonHost.loadAll();

		KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(ID, "main"));
		openKey = KeyBindingHelper.registerKeyBinding(
			new KeyBinding("key." + ID + ".open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));
		zoomKey = KeyBindingHelper.registerKeyBinding(
			new KeyBinding("key." + ID + ".zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, category));

		freelookKey = KeyBindingHelper.registerKeyBinding(
			new KeyBinding("key." + ID + ".freelook", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, category));

		// Her modul icin Kontroller menusunden atanabilen (varsayilan bos) ac/kapat tusu
		java.util.Map<Mod, KeyBinding> modKeys = MOD_KEYS;
		for (Mod m : Modules.ALL) {
			modKeys.put(m, KeyBindingHelper.registerKeyBinding(new KeyBinding(
				"key." + ID + ".mod." + m.id, InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, category)));
		}

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			for (var e : modKeys.entrySet()) {
				while (e.getValue().wasPressed()) {
					if (client.currentScreen == null) Modules.toggle(e.getKey());
				}
			}
			while (openKey.wasPressed()) {
				if (client.currentScreen == null) {
					if (!N55Config.I.setupDone) client.setScreen(new SetupScreen());
					else if (N55Config.I.defaultGui == 1) client.setScreen(new PanelScreen());
					else client.setScreen(new ClickGuiScreen(true));
				}
			}
			Modules.tick(client);
			StaffTracker.tick(client);
		});

		HudElementRegistry.attachElementBefore(VanillaHudElements.MISC_OVERLAYS, Identifier.of(ID, "sky"),
			(context, tickCounter) -> Modules.renderSky(context));

		HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT, Identifier.of(ID, "panels"),
			(context, tickCounter) -> {
				Perf.frame();
				Modules.renderHud(context);
			});

		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, original -> (context, tickCounter) -> {
			MinecraftClient mc = MinecraftClient.getInstance();
			if (Modules.CROSSHAIR.enabled()) {
				if (mc.options.getPerspective().isFirstPerson() && !mc.options.hudHidden) {
					Modules.CROSSHAIR.draw(context, mc);
				}
			} else {
				original.render(context, tickCounter);
			}
		});

		ClientReceiveMessageEvents.MODIFY_GAME.register((message, overlay) ->
			overlay || !Modules.CHATTIME.enabled() ? message : Modules.CHATTIME.stamp(message));
	}
}
