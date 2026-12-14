package net.attackstudioyt.pvptraining.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import net.fabricmc.loader.api.FabricLoader;

/** Persisted, local-only visual preferences and three editable client profiles. */
final class ClientPreferences {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pvptraining-client.json");
	private static final int[] ACCENTS = { 0xFFFFB23E, 0xFF53D6CF, 0xFFB794F6 };
	private static final String[] THEME_NAMES = { "Amber", "Tide", "Violet" };
	static boolean combatHudEnabled = true;
	static boolean rangeHudEnabled = true;
	static boolean movementHudEnabled = true;
	static boolean weaponHudEnabled;
	static int theme;
	private static Profile[] profiles = new Profile[3];

	private ClientPreferences() {}

	static void load() {
		Arrays.fill(profiles, null);
		try {
			if (!Files.exists(FILE)) return;
			JsonObject json = GSON.fromJson(Files.readString(FILE), JsonObject.class);
			if (json == null) return;
			if (json.has("combatHudEnabled")) combatHudEnabled = json.get("combatHudEnabled").getAsBoolean();
			if (json.has("rangeHudEnabled")) rangeHudEnabled = json.get("rangeHudEnabled").getAsBoolean();
			if (json.has("movementHudEnabled")) movementHudEnabled = json.get("movementHudEnabled").getAsBoolean();
			if (json.has("weaponHudEnabled")) weaponHudEnabled = json.get("weaponHudEnabled").getAsBoolean();
			if (json.has("theme")) theme = Math.floorMod(json.get("theme").getAsInt(), ACCENTS.length);
			if (json.has("profiles") && json.get("profiles").isJsonArray()) {
				JsonArray saved = json.getAsJsonArray("profiles");
				for (int i = 0; i < Math.min(saved.size(), profiles.length); i++) {
					if (!saved.get(i).isJsonObject()) continue;
					JsonObject item = saved.get(i).getAsJsonObject();
					profiles[i] = new Profile(
						item.has("combatHudEnabled") && item.get("combatHudEnabled").getAsBoolean(),
						item.has("rangeHudEnabled") && item.get("rangeHudEnabled").getAsBoolean(),
						!item.has("movementHudEnabled") || item.get("movementHudEnabled").getAsBoolean(),
						item.has("weaponHudEnabled") && item.get("weaponHudEnabled").getAsBoolean(),
						item.has("theme") ? Math.floorMod(item.get("theme").getAsInt(), ACCENTS.length) : 0);
				}
			}
		} catch (Exception e) {
			net.attackstudioyt.pvptraining.PVPTraining.LOG.warn("Could not load PVPTraining client preferences", e);
		}
	}

	static int accent() {
		return ACCENTS[Math.floorMod(theme, ACCENTS.length)];
	}

	static String themeName() {
		return THEME_NAMES[Math.floorMod(theme, THEME_NAMES.length)];
	}

	static boolean hasProfile(int slot) {
		return profiles[slot] != null;
	}

	static void saveProfile(int slot) {
		profiles[slot] = new Profile(combatHudEnabled, rangeHudEnabled, movementHudEnabled, weaponHudEnabled, theme);
		save();
	}

	static boolean loadProfile(int slot) {
		Profile profile = profiles[slot];
		if (profile == null) return false;
		combatHudEnabled = profile.combatHudEnabled;
		rangeHudEnabled = profile.rangeHudEnabled;
		movementHudEnabled = profile.movementHudEnabled;
		weaponHudEnabled = profile.weaponHudEnabled;
		theme = profile.theme;
		CombatHud.setEnabled(combatHudEnabled, false);
		save();
		return true;
	}

	static void save() {
		Path temporary = null;
		try {
			Files.createDirectories(FILE.getParent());
			JsonObject json = new JsonObject();
			json.addProperty("schema", 3);
			json.addProperty("combatHudEnabled", combatHudEnabled);
			json.addProperty("rangeHudEnabled", rangeHudEnabled);
			json.addProperty("movementHudEnabled", movementHudEnabled);
			json.addProperty("weaponHudEnabled", weaponHudEnabled);
			json.addProperty("theme", theme);
			JsonArray saved = new JsonArray();
			for (Profile profile : profiles) {
				if (profile == null) {
					saved.add(com.google.gson.JsonNull.INSTANCE);
				} else {
					JsonObject item = new JsonObject();
					item.addProperty("combatHudEnabled", profile.combatHudEnabled);
					item.addProperty("rangeHudEnabled", profile.rangeHudEnabled);
					item.addProperty("movementHudEnabled", profile.movementHudEnabled);
					item.addProperty("weaponHudEnabled", profile.weaponHudEnabled);
					item.addProperty("theme", profile.theme);
					saved.add(item);
				}
			}
			json.add("profiles", saved);
			temporary = Files.createTempFile(FILE.getParent(), ".pvptraining-client-", ".tmp");
			Files.writeString(temporary, GSON.toJson(json));
			try {
				Files.move(temporary, FILE, java.nio.file.StandardCopyOption.ATOMIC_MOVE,
					java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			} catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
				Files.move(temporary, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (Exception e) {
			if (temporary != null) {
				try { Files.deleteIfExists(temporary); } catch (Exception cleanupError) { e.addSuppressed(cleanupError); }
			}
			net.attackstudioyt.pvptraining.PVPTraining.LOG.warn("Could not save PVPTraining client preferences", e);
		}
	}

	private record Profile(boolean combatHudEnabled, boolean rangeHudEnabled, boolean movementHudEnabled, boolean weaponHudEnabled, int theme) {}
}
