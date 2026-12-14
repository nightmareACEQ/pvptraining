package net.attackstudioyt.pvptraining.client;

import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Read-only movement measurements for the local player; never changes movement input or velocity. */
final class MovementHud {
	private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath("pvptraining", "movement_readout");

	private MovementHud() {}

	static void initialize() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, HUD_ID, MovementHud::render);
	}

	private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft client = Minecraft.getInstance();
		if (!ClientPreferences.movementHudEnabled || client.player == null) return;

		Vec3 velocity = client.player.getDeltaMovement();
		double unitScale = ClientPreferences.movementPerSecond ? 20.0 : 1.0;
		double horizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z) * unitScale;
		String unit = ClientPreferences.movementPerSecond ? "blocks/s" : "blocks/tick";
		int x = 8;
		int y = 142;
		int width = 174;
		graphics.fill(x, y, x + width, y + 52, 0xA0101218);
		graphics.fill(x, y, x + 2, y + 52, ClientPreferences.accent());
		graphics.text(client.font, "MOVEMENT  ·  LOCAL PLAYER", x + 8, y + 5, ClientPreferences.accent(), true);
		graphics.text(client.font, "Horizontal  " + oneDecimal(horizontal) + " " + unit, x + 8, y + 18, 0xFFFFFFFF, true);
		graphics.text(client.font, "Vertical  " + signedOneDecimal(velocity.y * unitScale) + " " + unit, x + 8, y + 30, 0xFFE0E4EC, true);
		String state = client.player.onGround() ? "Grounded" : "Airborne";
		if (client.player.isSprinting()) state += "  ·  Sprinting";
		graphics.text(client.font, state, x + 8, y + 41, 0xFF9BA7B7, true);
	}

	private static String oneDecimal(double value) {
		long tenths = Math.round(Math.abs(value) * 10.0);
		return (value < 0 ? "-" : "") + (tenths / 10) + "." + (tenths % 10);
	}

	private static String signedOneDecimal(double value) {
		return (value > 0 ? "+" : "") + oneDecimal(value);
	}
}
