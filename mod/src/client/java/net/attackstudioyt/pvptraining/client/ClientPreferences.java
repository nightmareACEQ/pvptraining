package net.attackstudioyt.pvptraining.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import net.fabricmc.loader.api.FabricLoader;

/** Versioned, local-only module settings and three editable client profiles. */
final class ClientPreferences {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("pvptraining-client.json");
	private static final int[] ACCENTS = { 0xFFE56CCF, 0xFFB86BE8, 0xFF62C9D4 };
	private static final String[] THEME_NAMES = { "Pink", "Purple", "Aqua" };

	static boolean combatHudEnabled = true;
	static boolean combatShowWeapon = true;
	static boolean rangeHudEnabled = true;
	static int rangePrecision = 2;
	static boolean movementHudEnabled = true;
	static boolean movementPerSecond = true;
	static boolean weaponHudEnabled;
	static boolean weaponShowItem = true;
	static boolean potionHudEnabled = true;
	static int potionWarningTicks = 200;
	static boolean playerHudEnabled = true;
	static boolean playerShowArmor = true;
	static boolean playerShowHeldItem = true;
	static int theme;
	private static final Profile[] profiles = new Profile[3];

	private ClientPreferences() {}

	static void load() {
		Arrays.fill(profiles, null);
		try {
			if (!Files.exists(FILE)) return;
			JsonObject json = GSON.fromJson(Files.readString(FILE), JsonObject.class);
			if (json == null) return;
			combatHudEnabled = bool(json, "combatHudEnabled", combatHudEnabled);
			combatShowWeapon = bool(json, "combatShowWeapon", combatShowWeapon);
			rangeHudEnabled = bool(json, "rangeHudEnabled", rangeHudEnabled);
			rangePrecision = Math.max(1, Math.min(3, integer(json, "rangePrecision", rangePrecision)));
			movementHudEnabled = bool(json, "movementHudEnabled", movementHudEnabled);
			movementPerSecond = bool(json, "movementPerSecond", movementPerSecond);
			weaponHudEnabled = bool(json, "weaponHudEnabled", weaponHudEnabled);
			weaponShowItem = bool(json, "weaponShowItem", weaponShowItem);
			potionHudEnabled = bool(json, "potionHudEnabled", potionHudEnabled);
			potionWarningTicks = clampWarningTicks(integer(json, "potionWarningTicks", potionWarningTicks));
			playerHudEnabled = bool(json, "playerHudEnabled", playerHudEnabled);
			playerShowArmor = bool(json, "playerShowArmor", playerShowArmor);
			playerShowHeldItem = bool(json, "playerShowHeldItem", playerShowHeldItem);
			theme = Math.floorMod(integer(json, "theme", theme), ACCENTS.length);
			if (json.has("profiles") && json.get("profiles").isJsonArray()) {
				JsonArray saved = json.getAsJsonArray("profiles");
				for (int i = 0; i < Math.min(saved.size(), profiles.length); i++) {
					if (!saved.get(i).isJsonObject()) continue;
					JsonObject item = saved.get(i).getAsJsonObject();
					profiles[i] = new Profile(
						bool(item, "combatHudEnabled", true), bool(item, "combatShowWeapon", true),
						bool(item, "rangeHudEnabled", true), Math.max(1, Math.min(3, integer(item, "rangePrecision", 2))),
						bool(item, "movementHudEnabled", true), bool(item, "movementPerSecond", true),
						bool(item, "weaponHudEnabled", false), bool(item, "weaponShowItem", true),
						bool(item, "potionHudEnabled", true), clampWarningTicks(integer(item, "potionWarningTicks", 200)),
						bool(item, "playerHudEnabled", true), bool(item, "playerShowArmor", true),
						bool(item, "playerShowHeldItem", true), Math.floorMod(integer(item, "theme", 0), ACCENTS.length));
				}
			}
		} catch (Exception e) {
			net.attackstudioyt.pvptraining.PVPTraining.LOG.warn("Could not load PVPTraining client preferences", e);
		}
	}

	static int accent() { return ACCENTS[Math.floorMod(theme, ACCENTS.length)]; }
	static String themeName() { return THEME_NAMES[Math.floorMod(theme, THEME_NAMES.length)]; }
	static boolean hasProfile(int slot) { return slot >= 0 && slot < profiles.length && profiles[slot] != null; }

	static void saveProfile(int slot) {
		if (slot < 0 || slot >= profiles.length) return;
		profiles[slot] = snapshot();
		save();
	}

	static boolean loadProfile(int slot) {
		if (!hasProfile(slot)) return false;
		apply(profiles[slot]);
		save();
		return true;
	}

	private static Profile snapshot() {
		return new Profile(combatHudEnabled, combatShowWeapon, rangeHudEnabled, rangePrecision,
			movementHudEnabled, movementPerSecond, weaponHudEnabled, weaponShowItem,
			potionHudEnabled, potionWarningTicks, playerHudEnabled, playerShowArmor, playerShowHeldItem, theme);
	}

	private static void apply(Profile p) {
		combatHudEnabled = p.combatHudEnabled;
		combatShowWeapon = p.combatShowWeapon;
		rangeHudEnabled = p.rangeHudEnabled;
		rangePrecision = p.rangePrecision;
		movementHudEnabled = p.movementHudEnabled;
		movementPerSecond = p.movementPerSecond;
		weaponHudEnabled = p.weaponHudEnabled;
		weaponShowItem = p.weaponShowItem;
		potionHudEnabled = p.potionHudEnabled;
		potionWarningTicks = p.potionWarningTicks;
		playerHudEnabled = p.playerHudEnabled;
		playerShowArmor = p.playerShowArmor;
		playerShowHeldItem = p.playerShowHeldItem;
		theme = p.theme;
		CombatHud.setEnabled(combatHudEnabled, false);
		CombatHud.invalidateSnapshot();
	}

	static void save() {
		Path temporary = null;
		try {
			Files.createDirectories(FILE.getParent());
			JsonObject json = new JsonObject();
			json.addProperty("schema", 5);
			writeProfile(json, snapshot());
			JsonArray saved = new JsonArray();
			for (Profile profile : profiles) {
				if (profile == null) saved.add(com.google.gson.JsonNull.INSTANCE);
				else {
					JsonObject item = new JsonObject();
					writeProfile(item, profile);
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

	private static void writeProfile(JsonObject json, Profile p) {
		json.addProperty("combatHudEnabled", p.combatHudEnabled);
		json.addProperty("combatShowWeapon", p.combatShowWeapon);
		json.addProperty("rangeHudEnabled", p.rangeHudEnabled);
		json.addProperty("rangePrecision", p.rangePrecision);
		json.addProperty("movementHudEnabled", p.movementHudEnabled);
		json.addProperty("movementPerSecond", p.movementPerSecond);
		json.addProperty("weaponHudEnabled", p.weaponHudEnabled);
		json.addProperty("weaponShowItem", p.weaponShowItem);
		json.addProperty("potionHudEnabled", p.potionHudEnabled);
		json.addProperty("potionWarningTicks", p.potionWarningTicks);
		json.addProperty("playerHudEnabled", p.playerHudEnabled);
		json.addProperty("playerShowArmor", p.playerShowArmor);
		json.addProperty("playerShowHeldItem", p.playerShowHeldItem);
		json.addProperty("theme", p.theme);
	}

	private static boolean bool(JsonObject json, String key, boolean fallback) {
		return json.has(key) ? json.get(key).getAsBoolean() : fallback;
	}

	private static int integer(JsonObject json, String key, int fallback) {
		return json.has(key) ? json.get(key).getAsInt() : fallback;
	}

	static int clampWarningTicks(int ticks) { return Math.max(40, Math.min(1200, ticks)); }

	private record Profile(boolean combatHudEnabled, boolean combatShowWeapon, boolean rangeHudEnabled, int rangePrecision,
		boolean movementHudEnabled, boolean movementPerSecond, boolean weaponHudEnabled, boolean weaponShowItem,
		boolean potionHudEnabled, int potionWarningTicks, boolean playerHudEnabled, boolean playerShowArmor,
		boolean playerShowHeldItem, int theme) {}
}
