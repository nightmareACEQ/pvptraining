package net.attackstudioyt.pvptraining.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Settings panel for the real local-only HUD modules and editable preference profiles. */
final class ClientSettingsScreen extends Screen {
	private static final int PANEL_WIDTH = 440;
	private static final int PANEL_HEIGHT = 380;
	private final Screen parent;
	private int selectedProfile;
	private String notice = "";

	ClientSettingsScreen(Screen parent) {
		super(Component.literal("PVPTraining Client Settings"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		clearWidgets();
		int left = left();
		int top = top();
		int contentX = left + 24;
		int contentWidth = panelWidth() - 48;
		boolean compact = panelWidth() < PANEL_WIDTH || panelHeight() < PANEL_HEIGHT;
		int row = top + (compact ? 74 : 88);
		int buttonWidth = contentWidth;
		int buttonHeight = compact ? 24 : 28;
		int gap = compact ? 9 : 12;

		addRenderableWidget(Button.builder(Component.literal("Combat analysis HUD  ·  " + onOff(ClientPreferences.combatHudEnabled)), button -> {
			CombatHud.setEnabled(!ClientPreferences.combatHudEnabled, true);
			init();
		}).bounds(contentX, row, buttonWidth, buttonHeight).build());
		row += buttonHeight + gap;
		addRenderableWidget(Button.builder(Component.literal("Target range HUD  ·  " + onOff(ClientPreferences.rangeHudEnabled)), button -> {
			ClientPreferences.rangeHudEnabled = !ClientPreferences.rangeHudEnabled;
			ClientPreferences.save();
			init();
		}).bounds(contentX, row, buttonWidth, buttonHeight).build());
		row += buttonHeight + gap;
		addRenderableWidget(Button.builder(Component.literal("Theme  ·  " + ClientPreferences.themeName()), button -> {
			ClientPreferences.theme = (ClientPreferences.theme + 1) % 3;
			ClientPreferences.save();
			init();
		}).bounds(contentX, row, buttonWidth, buttonHeight).build());

		int footerY = top + panelHeight() - (compact ? 37 : 42);
		int slotWidth = (contentWidth - 12) / 3;
		int slotY = footerY - (compact ? 60 : 67);
		for (int i = 0; i < 3; i++) {
			int slot = i;
			String label = (selectedProfile == i ? "●  " : "") + "Profile " + (i + 1)
				+ (ClientPreferences.hasProfile(i) ? "  ·  saved" : "  ·  empty");
			addRenderableWidget(Button.builder(Component.literal(label), button -> {
				selectedProfile = slot;
				init();
			}).bounds(contentX + i * (slotWidth + 6), slotY, slotWidth, 24).build());
		}
		addRenderableWidget(Button.builder(Component.literal("Save profile"), button -> {
			ClientPreferences.saveProfile(selectedProfile);
			notice = "Saved Profile " + (selectedProfile + 1) + ".";
			init();
		}).bounds(contentX, footerY - 32, (contentWidth - 8) / 2, 24).build());
		addRenderableWidget(Button.builder(Component.literal("Load profile"), button -> {
			if (!ClientPreferences.loadProfile(selectedProfile)) {
				notice = "That profile slot is empty.";
			} else {
				notice = "Loaded Profile " + (selectedProfile + 1) + ".";
			}
			init();
		}).bounds(contentX + (contentWidth + 8) / 2, footerY - 32, (contentWidth - 8) / 2, 24).build());
		addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
			.bounds(left + panelWidth() - 88, footerY, 64, 24).build());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractBackground(graphics, mouseX, mouseY, delta);
		int left = left();
		int top = top();
		graphics.fill(0, 0, width, height, 0xB8000000);
		graphics.fill(left, top, left + panelWidth(), top + panelHeight(), 0xFF111720);
		graphics.fill(left, top, left + panelWidth(), top + 3, ClientPreferences.accent());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int left = left();
		int top = top();
		int contentX = left + 24;
		int contentWidth = panelWidth() - 48;
		boolean compact = panelWidth() < PANEL_WIDTH || panelHeight() < PANEL_HEIGHT;
		graphics.text(font, "CLIENT SETTINGS", left + 24, top + 20, ClientPreferences.accent(), true);
		graphics.text(font, "LOCAL TRAINING ONLY  ·  NO REACH OR INPUT MODIFICATION", left + 24, top + 40, 0xFF9BA7B7, true);
		if (!compact) {
			int detailY = top + 210;
			graphics.text(font, "Combat analysis records accepted training-session damage.", contentX, detailY, 0xFFB9C3D0, true);
			graphics.text(font, "Range is eye-to-nearest-point distance on the targeted hitbox.", contentX, detailY + 12, 0xFFB9C3D0, true);
			graphics.text(font, "Profiles save both HUD toggles and the selected accent theme.", contentX, detailY + 24, 0xFF9BA7B7, true);
		}
		if (!notice.isEmpty()) graphics.text(font, notice, contentX, top + panelHeight() - (compact ? 13 : 16), ClientPreferences.accent(), true);
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().gui.setScreen(parent);
	}

	private int panelWidth() {
		return Math.max(1, Math.min(PANEL_WIDTH, width - 16));
	}

	private int panelHeight() {
		return Math.max(1, Math.min(PANEL_HEIGHT, height - 16));
	}

	private int left() {
		return (width - panelWidth()) / 2;
	}

	private int top() {
		return (height - panelHeight()) / 2;
	}

	private static String onOff(boolean enabled) {
		return enabled ? "ON" : "OFF";
	}
}
