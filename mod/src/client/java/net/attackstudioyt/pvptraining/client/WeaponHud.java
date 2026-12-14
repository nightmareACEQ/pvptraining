package net.attackstudioyt.pvptraining.client;

import net.attackstudioyt.pvptraining.Live;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** Training-only held-item and vanilla attack-cooldown readout; it performs no attacks or swaps. */
final class WeaponHud {
	private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath("pvptraining", "weapon_timing");

	private WeaponHud() {}

	static void initialize() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, HUD_ID, WeaponHud::render);
	}

	private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft client = Minecraft.getInstance();
		if (!ClientPreferences.weaponHudEnabled || client.player == null
			|| !client.hasSingleplayerServer() || !Live.practiceWorld) return;

		String held = client.player.getMainHandItem().getHoverName().getString();
		int percent = Math.round(client.player.getAttackStrengthScale(1.0F) * 100.0F);
		int x = 8;
		int y = 201;
		int height = ClientPreferences.weaponShowItem ? 38 : 29;
		int width = Math.max(170, ClientPreferences.weaponShowItem ? client.font.width(held) + 20 : 170);
		graphics.fill(x, y, x + width, y + height, 0xA0101218);
		graphics.fill(x, y, x + 2, y + height, ClientPreferences.accent());
		graphics.text(client.font, "WEAPON TIMING  ·  TRAINING", x + 8, y + 5, ClientPreferences.accent(), true);
		if (ClientPreferences.weaponShowItem) graphics.text(client.font, held, x + 8, y + 18, 0xFFFFFFFF, true);
		graphics.text(client.font, "Vanilla attack cooldown  " + percent + "%", x + 8, y + (ClientPreferences.weaponShowItem ? 28 : 18), 0xFFB9C3D0, true);
	}
}
