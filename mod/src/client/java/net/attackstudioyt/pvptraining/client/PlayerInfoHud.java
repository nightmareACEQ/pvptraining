package net.attackstudioyt.pvptraining.client;

import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** Compact self-status panel using the local player entity's actual values. */
final class PlayerInfoHud {
	private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath("pvptraining", "player_status");

	private PlayerInfoHud() {}

	static void initialize() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, HUD_ID, PlayerInfoHud::render);
	}

	private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft client = Minecraft.getInstance();
		if (!ClientPreferences.playerHudEnabled || client.player == null) return;
		float health = client.player.getHealth();
		float maxHealth = Math.max(1, client.player.getMaxHealth());
		float absorption = client.player.getAbsorptionAmount();
		String item = client.player.getMainHandItem().getHoverName().getString();
		String details = "";
		if (ClientPreferences.playerShowArmor) details = "Armor " + client.player.getArmorValue();
		if (ClientPreferences.playerShowHeldItem) details += (details.isEmpty() ? "" : "  ·  ") + item;
		if (details.isEmpty()) details = "Vitals only";
		int x = 8;
		int y = 250;
		int width = 188;
		int height = 53;
		graphics.fill(x, y, x + width, y + height, 0xB90E0A14);
		graphics.fill(x, y, x + 2, y + height, ClientPreferences.accent());
		graphics.text(client.font, "PLAYER STATUS", x + 8, y + 5, ClientPreferences.accent(), true);
		String healthLine = String.format(Locale.ROOT, "Health %.1f / %.1f", health, maxHealth);
		if (absorption > 0) healthLine += String.format(Locale.ROOT, "  +%.1f", absorption);
		graphics.text(client.font, healthLine, x + 8, y + 18, 0xFFE9E4EF, true);
		int barX = x + 8;
		int barY = y + 30;
		int barWidth = width - 16;
		graphics.fill(barX, barY, barX + barWidth, barY + 4, 0xFF342A39);
		graphics.fill(barX, barY, barX + Math.round(barWidth * Math.max(0, Math.min(1, health / maxHealth))), barY + 4, 0xFFE56CCF);
		graphics.text(client.font, details, x + 8, y + 39, 0xFFAFA6B8, true);
	}
}
