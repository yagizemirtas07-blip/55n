package com.n55.menu;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class N55Mod implements ClientModInitializer {
	public static final String ID = "n55menu";

	private static KeyBinding openKey;

	@Override
	public void onInitializeClient() {
		N55Config.load();

		KeyBinding.Category category = KeyBinding.Category.create(Identifier.of(ID, "main"));
		openKey = KeyBindingHelper.registerKeyBinding(
			new KeyBinding("key." + ID + ".open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openKey.wasPressed()) {
				if (client.currentScreen == null) {
					client.setScreen(new ClickGuiScreen(true));
				}
			}
			StaffTracker.tick(client);
		});

		HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT, Identifier.of(ID, "panels"),
			(context, tickCounter) -> Panels.renderHud(context));
	}
}
