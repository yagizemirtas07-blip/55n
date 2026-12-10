package com.n55.menu;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Ana 55N menusu. Varsayilan tus: Right Shift (Kontroller > 55N Menu). */
public class MenuScreen extends Screen {
	private static final int W = 290;
	private static final int H = 236;

	private int px;
	private int py;
	private TextFieldWidget nameField;
	private ButtonWidget invBtn;
	private ButtonWidget hotbarBtn;
	private ButtonWidget staffBtn;

	public MenuScreen() {
		super(Text.literal("55N Menü"));
	}

	private static Text toggleLabel(String name, boolean on) {
		return Text.literal(name + ": ").append(
			Text.literal(on ? "AÇIK" : "KAPALI").formatted(on ? Formatting.GREEN : Formatting.RED));
	}

	@Override
	protected void init() {
		px = (width - W) / 2;
		py = Math.max(2, (height - H) / 2);
		int x = px + 10;
		int w = W - 20;

		// Kapat
		addDrawableChild(ButtonWidget.builder(Text.literal("X"), b -> close())
			.dimensions(px + W - 24, py + 8, 16, 16).build());

		int y = py + 46;
		invBtn = addDrawableChild(ButtonWidget.builder(toggleLabel("Envanter paneli", N55Config.I.inventoryEnabled), b -> {
			N55Config.I.inventoryEnabled = !N55Config.I.inventoryEnabled;
			b.setMessage(toggleLabel("Envanter paneli", N55Config.I.inventoryEnabled));
			N55Config.save();
		}).dimensions(x, y, w, 20).build());

		y += 24;
		hotbarBtn = addDrawableChild(ButtonWidget.builder(toggleLabel("Hotbar satırı", N55Config.I.showHotbarRow), b -> {
			N55Config.I.showHotbarRow = !N55Config.I.showHotbarRow;
			b.setMessage(toggleLabel("Hotbar satırı", N55Config.I.showHotbarRow));
			N55Config.save();
		}).dimensions(x, y, w, 20).build());

		y += 24;
		staffBtn = addDrawableChild(ButtonWidget.builder(toggleLabel("Yetkili listesi", N55Config.I.staffEnabled), b -> {
			N55Config.I.staffEnabled = !N55Config.I.staffEnabled;
			b.setMessage(toggleLabel("Yetkili listesi", N55Config.I.staffEnabled));
			N55Config.save();
			StaffTracker.refreshNow(client);
		}).dimensions(x, y, w, 20).build());

		// Boyut ayarlari: [-] deger [+]
		y += 24;
		addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> {
			N55Config.I.invScale = N55Config.clampScale(N55Config.I.invScale - 0.1f);
			N55Config.save();
		}).dimensions(x + w - 110, y, 20, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> {
			N55Config.I.invScale = N55Config.clampScale(N55Config.I.invScale + 0.1f);
			N55Config.save();
		}).dimensions(x + w - 20, y, 20, 20).build());

		y += 24;
		addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> {
			N55Config.I.staffScale = N55Config.clampScale(N55Config.I.staffScale - 0.1f);
			N55Config.save();
		}).dimensions(x + w - 110, y, 20, 20).build());
		addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> {
			N55Config.I.staffScale = N55Config.clampScale(N55Config.I.staffScale + 0.1f);
			N55Config.save();
		}).dimensions(x + w - 20, y, 20, 20).build());

		// Konum duzenleme
		y += 24;
		addDrawableChild(ButtonWidget.builder(Text.literal("Konumları düzenle (sürükle-bırak)"),
			b -> client.setScreen(new HudEditScreen())).dimensions(x, y, w, 20).build());

		// Elle yetkili ekle / sil
		int fieldY = py + H - 32;
		nameField = new TextFieldWidget(textRenderer, x, fieldY, 160, 20, Text.literal("Oyuncu adı"));
		nameField.setMaxLength(32);
		nameField.setPlaceholder(Text.literal("Yetkili oyuncu adı"));
		addDrawableChild(nameField);

		addDrawableChild(ButtonWidget.builder(Text.literal("Ekle"), b -> {
			String n = nameField.getText().trim();
			if (!n.isEmpty() && N55Config.I.staffNames.stream().noneMatch(s -> s.equalsIgnoreCase(n))) {
				N55Config.I.staffNames.add(n);
				N55Config.save();
				StaffTracker.refreshNow(client);
			}
			nameField.setText("");
		}).dimensions(x + 164, fieldY, 52, 20).build());

		addDrawableChild(ButtonWidget.builder(Text.literal("Sil"), b -> {
			String n = nameField.getText().trim();
			if (!n.isEmpty() && N55Config.I.staffNames.removeIf(s -> s.equalsIgnoreCase(n))) {
				N55Config.save();
				StaffTracker.refreshNow(client);
			}
			nameField.setText("");
		}).dimensions(x + 218, fieldY, 52, 20).build());
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		ctx.fill(0, 0, width, height, 0x99000000);

		Theme.rect(ctx, px, py, W, H, Theme.BG);
		Theme.rect(ctx, px, py, W, 36, Theme.BLUE_DARK);
		Theme.rect(ctx, px, py + 36, W, 2, Theme.BLUE);
		Theme.outline(ctx, px, py, W, H, Theme.BLUE);
		Theme.logo(ctx, textRenderer, px + 8, py + 6, 24);

		ctx.drawText(textRenderer, Text.literal("55N Menü").formatted(Formatting.BOLD), px + 40, py + 9, Theme.WHITE, false);
		ctx.drawText(textRenderer, "Envanter paneli | Yetkili listesi", px + 40, py + 21, Theme.GRAY, false);

		int x = px + 10;
		int w = W - 20;
		int y = py + 46 + 24 * 3;
		String inv = String.format("%.1fx", N55Config.I.invScale);
		String st = String.format("%.1fx", N55Config.I.staffScale);
		ctx.drawText(textRenderer, "Envanter boyutu", x + 2, y + 6, Theme.WHITE, false);
		ctx.drawText(textRenderer, inv, x + w - 55 - textRenderer.getWidth(inv) / 2, y + 6, Theme.BLUE_LIGHT, false);
		y += 24;
		ctx.drawText(textRenderer, "Liste boyutu", x + 2, y + 6, Theme.WHITE, false);
		ctx.drawText(textRenderer, st, x + w - 55 - textRenderer.getWidth(st) / 2, y + 6, Theme.BLUE_LIGHT, false);

		ctx.drawText(textRenderer, "Elle eklenen yetkili: " + N55Config.I.staffNames.size()
			+ "  (tab listesinde görünenler otomatik bulunur)", x, py + H - 44, Theme.GRAY, false);

		super.render(ctx, mouseX, mouseY, delta);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void removed() {
		N55Config.save();
	}
}
