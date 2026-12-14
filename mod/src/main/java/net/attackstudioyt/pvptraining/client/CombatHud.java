package net.attackstudioyt.pvptraining.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.attackstudioyt.pvptraining.Live;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/** Low-cost, read-only combat telemetry overlay for locally hosted training sessions. */
final class CombatHud {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("pvptraining-client.json");
	private static final Identifier HUD_ID = Identifier.of("pvptraining", "combat_telemetry");
	private static final String[] NO_LINES = new String[0];
	private static boolean enabled = true;
	private static KeyBinding toggle;
	private static JsonObject cachedSnapshot;
	private static String[] cachedLines = NO_LINES;
	private static int cachedWidth = 184;

	private CombatHud() {}

	static void initialize() {
		load();
		KeyBinding.Category category = new KeyBinding.Category(Identifier.of("pvptraining", "combat"));
		toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
			"key.pvptraining.toggle_combat_hud", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_H, category));
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, HUD_ID, CombatHud::render);
	}

	static void tick(MinecraftClient client) {
		while (toggle != null && toggle.wasPressed()) {
			enabled = !enabled;
			save();
			if (client.player != null) {
				client.player.sendMessage(Text.translatable(enabled
					? "text.pvptraining.combat_hud.enabled"
					: "text.pvptraining.combat_hud.disabled"), true);
			}
		}
	}

	private static void render(DrawContext context, RenderTickCounter tickCounter) {
		if (!enabled) return;
		JsonObject session = Live.session;
		if (session == null) {
			cachedSnapshot = null;
			cachedLines = NO_LINES;
			return;
		}
		if (session != cachedSnapshot) refresh(session);
		if (cachedLines.length == 0) return;
		MinecraftClient client = MinecraftClient.getInstance();
		if (client.player == null) return;

		int x = 8;
		int y = 8;
		int lineHeight = 11;
		int height = 8 + cachedLines.length * lineHeight;
		context.fill(x, y, x + cachedWidth, y + height, 0xA0101218);
		context.fill(x, y, x + 2, y + height, 0xFFFFB23E);
		for (int i = 0; i < cachedLines.length; i++) {
			int color = i == 0 ? 0xFFFFC76A : i == 1 ? 0xFFFFFFFF : i == cachedLines.length - 1
				? 0xFF858D9D : 0xFFE0E4EC;
			context.drawTextWithShadow(client.textRenderer, cachedLines[i], x + 8, y + 4 + i * lineHeight, color);
		}
	}

	/** Called only when the server publishes a replacement snapshot (normally every five ticks). */
	private static void refresh(JsonObject session) {
		cachedSnapshot = session;
		if (!session.has("analysis") || !session.get("analysis").isJsonObject()) {
			cachedLines = NO_LINES;
			return;
		}
		JsonObject analysis = session.getAsJsonObject("analysis");
		List<String> lines = new ArrayList<>(6);
		lines.add("COMBAT ANALYSIS  ·  TRAINING");
		lines.add(value(session, "name", "Practice"));
		lines.add("Damage events " + integer(analysis, "damageEvents") + "   Damage " + decimal(analysis, "damageDealt"));
		if (analysis.has("meanTicksBetweenDamageEvents")) {
			lines.add("Mean interval " + decimal(analysis, "meanTicksBetweenDamageEvents") + " ticks");
		}
		if (analysis.has("eventsByWeapon") && analysis.get("eventsByWeapon").isJsonObject()) {
			JsonObject byWeapon = analysis.getAsJsonObject("eventsByWeapon");
			if (!byWeapon.isEmpty()) {
				String weapon = null;
				for (String key : byWeapon.keySet()) {
					if (weapon == null || byWeapon.get(key).getAsInt() > byWeapon.get(weapon).getAsInt()) weapon = key;
				}
				lines.add("Most used: " + shortId(weapon) + "  ×" + byWeapon.get(weapon).getAsInt());
			}
		}
		lines.add("H toggles · reports saved locally after a run");
		cachedLines = lines.toArray(String[]::new);

		MinecraftClient client = MinecraftClient.getInstance();
		int width = 184;
		for (String line : cachedLines) width = Math.max(width, client.textRenderer.getWidth(line) + 16);
		cachedWidth = Math.min(360, width);
	}

	private static String value(JsonObject object, String key, String fallback) {
		return object.has(key) ? object.get(key).getAsString() : fallback;
	}

	private static String integer(JsonObject object, String key) {
		return object.has(key) ? object.get(key).getAsString() : "0";
	}

	private static String decimal(JsonObject object, String key) {
		if (!object.has(key)) return "0";
		double value = object.get(key).getAsDouble();
		long tenths = Math.round(value * 10.0);
		long whole = tenths / 10;
		long fraction = Math.abs(tenths % 10);
		return fraction == 0 ? Long.toString(whole) : whole + "." + fraction;
	}

	private static String shortId(String id) {
		int separator = id.indexOf(':');
		return separator >= 0 ? id.substring(separator + 1) : id;
	}

	private static void load() {
		try {
			if (Files.exists(CONFIG)) {
				JsonObject config = GSON.fromJson(Files.readString(CONFIG), JsonObject.class);
				if (config != null && config.has("combatHudEnabled")) enabled = config.get("combatHudEnabled").getAsBoolean();
			}
		} catch (Exception e) {
			net.attackstudioyt.pvptraining.PVPTraining.LOG.warn("Invalid client HUD config; using defaults", e);
		}
	}

	private static void save() {
		Path temporary = null;
		try {
			Files.createDirectories(CONFIG.getParent());
			JsonObject config = new JsonObject();
			config.addProperty("schema", 1);
			config.addProperty("combatHudEnabled", enabled);
			temporary = Files.createTempFile(CONFIG.getParent(), ".pvptraining-client-", ".tmp");
			Files.writeString(temporary, GSON.toJson(config));
			try {
				Files.move(temporary, CONFIG, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
					java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			} catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
				Files.move(temporary, CONFIG, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (Exception e) {
			if (temporary != null) {
				try { Files.deleteIfExists(temporary); } catch (Exception cleanupError) { e.addSuppressed(cleanupError); }
			}
			net.attackstudioyt.pvptraining.PVPTraining.LOG.warn("Could not save client HUD config", e);
		}
	}
}
