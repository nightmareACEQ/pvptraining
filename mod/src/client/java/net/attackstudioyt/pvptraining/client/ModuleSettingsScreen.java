package net.attackstudioyt.pvptraining.client;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Real per-module options, opened with a right-click on a module row. */
final class ModuleSettingsScreen extends Screen {
	private final Screen parent;
	private final ClientModule module;
	private int left;
	private int top;
	private int panelWidth;
	private int panelHeight;

	ModuleSettingsScreen(Screen parent, ClientModule module) {
		super(Component.literal(module.name() + " Settings"));
		this.parent = parent;
		this.module = module;
	}

	@Override
	protected void init() {
		clearWidgets();
		panelWidth = Math.min(440, width - 20);
		panelHeight = Math.min(330, height - 20);
		left = (width - panelWidth) / 2;
		top = (height - panelHeight) / 2;
		int x = left + 24;
		int buttonWidth = panelWidth - 48;
		int y = top + 112;

		switch (module.id()) {
			case "combat_analysis" -> {
				addToggle(x, y, buttonWidth, "Show weapon breakdown", () -> ClientPreferences.combatShowWeapon,
					value -> ClientPreferences.combatShowWeapon = value);
			}
			case "target_range" -> addOption(x, y, buttonWidth, "Range precision · " + ClientPreferences.rangePrecision + " decimals", () -> {
				ClientPreferences.rangePrecision = ClientPreferences.rangePrecision % 3 + 1;
				ClientPreferences.save();
				init();
			});
			case "movement_readout" -> addToggle(x, y, buttonWidth, "Display blocks per second", () -> ClientPreferences.movementPerSecond,
				value -> ClientPreferences.movementPerSecond = value);
			case "weapon_timing" -> addToggle(x, y, buttonWidth, "Show held item name", () -> ClientPreferences.weaponShowItem,
				value -> ClientPreferences.weaponShowItem = value);
			case "potion_tracker" -> addOption(x, y, buttonWidth, "Expiry warning · " + (ClientPreferences.potionWarningTicks / 20) + " seconds", () -> {
				int[] values = { 3, 5, 10, 15, 30, 60 };
				int current = ClientPreferences.potionWarningTicks / 20;
				int next = values[0];
				for (int value : values) if (value > current) { next = value; break; }
				ClientPreferences.potionWarningTicks = ClientPreferences.clampWarningTicks(next * 20);
				ClientPreferences.save();
				init();
			});
			case "player_status" -> {
				addToggle(x, y, buttonWidth, "Show armor value", () -> ClientPreferences.playerShowArmor,
					value -> ClientPreferences.playerShowArmor = value);
				addToggle(x, y + 34, buttonWidth, "Show held item", () -> ClientPreferences.playerShowHeldItem,
					value -> ClientPreferences.playerShowHeldItem = value);
			}
			default -> addOption(x, y, buttonWidth, "No module-specific options", () -> {});
		}

		int resetY = top + panelHeight - 62;
		if (hasSettings()) {
			addRenderableWidget(Button.builder(Component.literal("Reset this module"), button -> {
				resetModule();
				CombatHud.invalidateSnapshot();
				init();
			}).bounds(x, resetY, (buttonWidth - 8) / 2, 26).build());
			addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
				.bounds(x + (buttonWidth + 8) / 2, resetY, (buttonWidth - 8) / 2, 26).build());
		} else {
			addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
				.bounds(x, resetY, buttonWidth, 26).build());
		}
	}

	private void addToggle(int x, int y, int width, String label, java.util.function.BooleanSupplier getter,
		java.util.function.Consumer<Boolean> setter) {
		addRenderableWidget(Button.builder(Component.literal(label + " · " + (getter.getAsBoolean() ? "ON" : "OFF")), button -> {
			setter.accept(!getter.getAsBoolean());
			CombatHud.invalidateSnapshot();
			ClientPreferences.save();
			init();
		}).bounds(x, y, width, 28).build());
	}

	private void addOption(int x, int y, int width, String label, Runnable action) {
		addRenderableWidget(Button.builder(Component.literal(label), button -> action.run()).bounds(x, y, width, 28).build());
	}

	private boolean hasSettings() {
		return switch (module.id()) {
			case "combat_analysis", "target_range", "movement_readout", "weapon_timing", "potion_tracker", "player_status" -> true;
			default -> false;
		};
	}

	private void resetModule() {
		switch (module.id()) {
			case "combat_analysis" -> ClientPreferences.combatShowWeapon = true;
			case "target_range" -> ClientPreferences.rangePrecision = 2;
			case "movement_readout" -> ClientPreferences.movementPerSecond = true;
			case "weapon_timing" -> ClientPreferences.weaponShowItem = true;
			case "potion_tracker" -> ClientPreferences.potionWarningTicks = 200;
			case "player_status" -> {
				ClientPreferences.playerShowArmor = true;
				ClientPreferences.playerShowHeldItem = true;
			}
			default -> { }
		}
		ClientPreferences.save();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractBackground(graphics, mouseX, mouseY, delta);
		graphics.fill(0, 0, width, height, 0x38000000);
		graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xE00D0913);
		graphics.fill(left, top, left + panelWidth, top + 3, ClientPreferences.accent());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		graphics.text(font, module.name().toUpperCase(Locale.ROOT), left + 24, top + 22, ClientPreferences.accent(), true);
		graphics.text(font, module.description(), left + 24, top + 45, 0xFFB7A9C0, true);
		graphics.text(font, "Shortcut · " + module.keyMapping().getTranslatedKeyMessage().getString(), left + 24, top + 66, 0xFF9B8FA4, true);
		graphics.text(font, "Informational module · no input automation or reach changes", left + 24, top + 84, 0xFF7F7488, true);
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().gui.setScreen(parent);
	}
}
