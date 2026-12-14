package net.attackstudioyt.pvptraining.client;

import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;

/** Compact local-player potion timer. It reports vanilla effect state and never modifies effects. */
final class PotionHud {
	private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath("pvptraining", "potion_timers");
	private static final int ROW_HEIGHT = 11;
	private static final int ROW_LIMIT = 7;

	private PotionHud() {}

	static void initialize() {
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, HUD_ID, PotionHud::render);
	}

	private static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft client = Minecraft.getInstance();
		if (!ClientPreferences.potionHudEnabled || client.player == null) return;
		List<MobEffectInstance> effects = client.player.getActiveEffects().stream()
			.sorted(Comparator.comparingInt(MobEffectInstance::getDuration)).limit(ROW_LIMIT).toList();
		if (effects.isEmpty()) return;

		int x = client.getWindow().getGuiScaledWidth() - 164;
		int y = 8;
		int height = 17 + effects.size() * ROW_HEIGHT;
		graphics.fill(x, y, x + 156, y + height, 0xB90E0A14);
		graphics.fill(x, y, x + 2, y + height, ClientPreferences.accent());
		graphics.text(client.font, "EFFECT TIMERS", x + 8, y + 4, ClientPreferences.accent(), true);
		for (int i = 0; i < effects.size(); i++) {
			MobEffectInstance effect = effects.get(i);
			int duration = effect.getDuration();
			boolean warning = duration >= 0 && duration <= ClientPreferences.potionWarningTicks;
			String name = effect.getEffect().value().getDisplayName().getString();
			int level = effect.getAmplifier() + 1;
			if (level > 1) name += " " + level;
			String time = duration < 0 ? "∞" : formatDuration(duration);
			int color = warning ? 0xFFFFB86B : 0xFFE9E4EF;
			graphics.text(client.font, name, x + 8, y + 17 + i * ROW_HEIGHT, color, true);
			int timeX = x + 148 - client.font.width(time);
			graphics.text(client.font, time, timeX, y + 17 + i * ROW_HEIGHT, color, true);
		}
	}

	private static String formatDuration(int ticks) {
		int totalSeconds = Math.max(0, ticks) / 20;
		return String.format(java.util.Locale.ROOT, "%d:%02d", totalSeconds / 60, totalSeconds % 60);
	}
}
