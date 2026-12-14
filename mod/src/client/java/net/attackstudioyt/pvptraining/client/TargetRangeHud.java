package net.attackstudioyt.pvptraining.client;

import net.attackstudioyt.pvptraining.Live;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Read-only range readout for the entity vanilla is actually targeting in the local training world. */
final class TargetRangeHud {
	private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath("pvptraining", "target_range");

	private TargetRangeHud() {}

	static void initialize() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, HUD_ID, TargetRangeHud::render);
	}

	private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft client = Minecraft.getInstance();
		if (!ClientPreferences.rangeHudEnabled || client.player == null
			|| !client.hasSingleplayerServer() || !Live.practiceWorld) return;

		Entity target = client.crosshairPickEntity;
		String targetName = target == null ? "No entity targeted" : target.getName().getString();
		String range = target == null ? "Aim at a bot to measure range"
			: formatDistance(distanceToBounds(client.player.getEyePosition(), target.getBoundingBox()), ClientPreferences.rangePrecision) + " blocks";
		String health = target instanceof LivingEntity living
			? "Health " + oneDecimal(living.getHealth()) + " / " + oneDecimal(living.getMaxHealth())
			: "Local practice · vanilla target ray";

		int x = 8;
		int y = 86;
		int width = Math.min(client.getWindow().getGuiScaledWidth() - 16,
			Math.max(client.font.width(targetName), client.font.width(range + "  ·  " + health)) + 18);
		graphics.fill(x, y, x + width, y + 43, 0xA0101218);
		graphics.fill(x, y, x + 2, y + 43, ClientPreferences.accent());
		graphics.text(client.font, "TARGET RANGE", x + 8, y + 4, ClientPreferences.accent(), true);
		graphics.text(client.font, targetName, x + 8, y + 15, 0xFFFFFFFF, true);
		graphics.text(client.font, range + "  ·  " + health, x + 8, y + 27, 0xFFB9C3D0, true);
	}

	private static String formatDistance(double distance, int precision) {
		long factor = precision == 1 ? 10 : precision == 3 ? 1000 : 100;
		long scaled = Math.round(distance * factor);
		String fraction = Long.toString(scaled % factor);
		while (fraction.length() < precision) fraction = "0" + fraction;
		return (scaled / factor) + "." + fraction;
	}

	private static String oneDecimal(float value) {
		long tenths = Math.round(Math.abs(value) * 10.0);
		return (value < 0 ? "-" : "") + (tenths / 10) + "." + (tenths % 10);
	}

	/** Distance from the eyes to the nearest point of the actual target hitbox. */
	private static double distanceToBounds(Vec3 eye, AABB bounds) {
		double x = Math.max(bounds.minX, Math.min(eye.x, bounds.maxX));
		double y = Math.max(bounds.minY, Math.min(eye.y, bounds.maxY));
		double z = Math.max(bounds.minZ, Math.min(eye.z, bounds.maxZ));
		return eye.distanceTo(new Vec3(x, y, z));
	}
}
