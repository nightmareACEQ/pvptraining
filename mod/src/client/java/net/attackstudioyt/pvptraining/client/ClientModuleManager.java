package net.attackstudioyt.pvptraining.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.attackstudioyt.pvptraining.PVPTraining;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Central registry and isolated toggle/keybind dispatch for client-side HUD modules. */
final class ClientModuleManager {
	private static final List<ClientModule> MODULES = new ArrayList<>();
	private static boolean initialized;

	private ClientModuleManager() {}

	static void initialize() {
		if (initialized) return;
		initialized = true;
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("pvptraining", "modules"));

		register("combat_analysis", "Combat Analysis", "Session-attributed damage and event timing; local practice only.",
			ClientModuleCategory.COMBAT, InputConstants.KEY_H, () -> ClientPreferences.combatHudEnabled,
			value -> CombatHud.setEnabled(value, true), category);
		register("target_range", "Target Range", "Eye-to-hitbox distance for the vanilla targeted entity in the practice world.",
			ClientModuleCategory.RENDER, InputConstants.KEY_G, () -> ClientPreferences.rangeHudEnabled, value -> {
				ClientPreferences.rangeHudEnabled = value;
				ClientPreferences.save();
			}, category);
		register("movement_readout", "Movement Readout", "Your measured velocity, sprint state and grounded state.",
			ClientModuleCategory.MOVEMENT, InputConstants.KEY_M, () -> ClientPreferences.movementHudEnabled, value -> {
				ClientPreferences.movementHudEnabled = value;
				ClientPreferences.save();
			}, category);
		register("weapon_timing", "Weapon Timing", "Held-item information and vanilla attack-cooldown progress.",
			ClientModuleCategory.COMBAT, InputConstants.KEY_N, () -> ClientPreferences.weaponHudEnabled, value -> {
				ClientPreferences.weaponHudEnabled = value;
				ClientPreferences.save();
			}, category);
		register("potion_tracker", "Potion Tracker", "Your active effects with a configurable low-time warning.",
			ClientModuleCategory.PLAYER, InputConstants.KEY_P, () -> ClientPreferences.potionHudEnabled, value -> {
				ClientPreferences.potionHudEnabled = value;
				ClientPreferences.save();
			}, category);
		register("player_status", "Player Status", "Your actual health, absorption, armor and selected item.",
			ClientModuleCategory.PLAYER, InputConstants.KEY_I, () -> ClientPreferences.playerHudEnabled, value -> {
				ClientPreferences.playerHudEnabled = value;
				ClientPreferences.save();
			}, category);
	}

	private static void register(String id, String name, String description, ClientModuleCategory moduleCategory,
		int defaultKey, BooleanSupplier isEnabled, Consumer<Boolean> onToggle, KeyMapping.Category keyCategory) {
		try {
			String translationKey = "key.pvptraining.module." + id;
			KeyMapping mapping = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				translationKey, InputConstants.Type.KEYBOARD, defaultKey, keyCategory));
			MODULES.add(new ClientModule(id, name, description, moduleCategory, isEnabled, onToggle, mapping));
		} catch (RuntimeException error) {
			PVPTraining.LOG.error("Could not register client module {}", id, error);
		}
	}

	static void tick(Minecraft client) {
		// Do not consume module shortcuts while chat, search fields, or another GUI is handling keys.
		if (client.gui.screen() != null) return;
		for (ClientModule module : MODULES) {
			try {
				while (module.keyMapping().consumeClick()) {
					module.toggle();
					if (client.player != null) {
						client.player.sendOverlayMessage(Component.literal(module.name() + (module.isEnabled() ? " enabled" : " disabled")));
					}
				}
			} catch (RuntimeException error) {
				PVPTraining.LOG.error("Client module '{}' failed while processing its toggle", module.id(), error);
			}
		}
	}

	static List<ClientModule> all() {
		return Collections.unmodifiableList(MODULES);
	}

	static List<ClientModule> inCategory(ClientModuleCategory category) {
		return MODULES.stream().filter(module -> module.category() == category).toList();
	}

	static ClientModule find(String id) {
		return MODULES.stream().filter(module -> module.id().equals(id)).findFirst().orElse(null);
	}
}
