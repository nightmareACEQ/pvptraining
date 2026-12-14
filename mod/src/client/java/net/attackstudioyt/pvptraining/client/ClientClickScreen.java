package net.attackstudioyt.pvptraining.client;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Dark, searchable client module screen. All listed modules are observational and client-side. */
final class ClientClickScreen extends Screen {
	private static final int PANEL_WIDTH = 760;
	private static final int PANEL_HEIGHT = 430;
	private final Screen parent;
	private final Map<String, Button> moduleToggles = new LinkedHashMap<>();
	private ClientModuleCategory selected = ClientModuleCategory.COMBAT;
	private int selectedProfile;
	private String query = "";
	private EditBox search;
	private int panelLeft;
	private int panelTop;
	private int panelWidth;
	private int panelHeight;
	private int moduleLeft;
	private int moduleWidth;
	private int moduleTop;
	private int rowHeight;
	private int visibleModules;

	ClientClickScreen(Screen parent) {
		super(Component.literal("PVPTraining Modules"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		clearWidgets();
		moduleToggles.clear();
		panelWidth = Math.max(1, Math.min(PANEL_WIDTH, width - 16));
		panelHeight = Math.max(1, Math.min(PANEL_HEIGHT, height - 16));
		panelLeft = (width - panelWidth) / 2;
		panelTop = (height - panelHeight) / 2;
		boolean compact = panelWidth < PANEL_WIDTH || panelHeight < PANEL_HEIGHT;
		int sidebarWidth = compact ? 118 : 148;
		moduleLeft = panelLeft + sidebarWidth + 20;
		moduleWidth = panelWidth - sidebarWidth - 36;
		moduleTop = panelTop + (compact ? 104 : 112);
		rowHeight = compact ? 58 : 66;

		search = new EditBox(font, moduleLeft, panelTop + 64, Math.max(80, moduleWidth - (compact ? 86 : 154)), 22,
			Component.literal("Search modules"));
		search.setValue(query);
		search.setResponder(value -> {
			query = value;
			filterModules();
		});
		addRenderableWidget(search);

		int navX = panelLeft + 14;
		int navY = panelTop + 82;
		int navButtonWidth = sidebarWidth - 22;
		int navButtonHeight = compact ? 23 : 26;
		for (ClientModuleCategory category : ClientModuleCategory.values()) {
			int y = navY + category.ordinal() * (compact ? 25 : 29);
			String text = (selected == category ? "●  " : "") + category.title;
			addRenderableWidget(Button.builder(Component.literal(text), button -> {
				selected = category;
				init();
			}).bounds(navX, y, navButtonWidth, navButtonHeight).build());
		}

		addRenderableWidget(Button.builder(Component.literal("Practice Lab"), button ->
			Minecraft.getInstance().gui.setScreen(new PracticeScreen(this)))
			.bounds(panelLeft + panelWidth - (compact ? 112 : 132), panelTop + 24, compact ? 96 : 116, 24).build());

		if (selected == ClientModuleCategory.SETTINGS) addProfileControls();

		List<ClientModule> modules = ClientModuleManager.inCategory(selected);
		for (int i = 0; i < modules.size(); i++) {
			ClientModule module = modules.get(i);
			int cardY = moduleTop + i * rowHeight;
			int buttonWidth = compact ? 54 : 68;
			Button toggle = Button.builder(Component.literal(module.isEnabled() ? "ON" : "OFF"), button -> {
				module.setEnabled(!module.isEnabled());
				button.setMessage(Component.literal(module.isEnabled() ? "ON" : "OFF"));
			}).bounds(moduleLeft + moduleWidth - buttonWidth, cardY + 7, buttonWidth, 22).build();
			addRenderableWidget(toggle);
			moduleToggles.put(module.id(), toggle);
		}
		filterModules();
	}

	private void addProfileControls() {
		int width = Math.max(1, moduleWidth - 24);
		int x = moduleLeft + 12;
		int y = moduleTop + 20;
		addRenderableWidget(Button.builder(Component.literal("Accent theme  ·  " + ClientPreferences.themeName()), button -> {
			ClientPreferences.theme = (ClientPreferences.theme + 1) % 3;
			ClientPreferences.save();
			init();
		}).bounds(x, y, width, 28).build());

		int slotWidth = Math.max(1, (width - 12) / 3);
		for (int i = 0; i < 3; i++) {
			int slot = i;
			String label = (selectedProfile == i ? "●  " : "") + "Profile " + (i + 1)
				+ (ClientPreferences.hasProfile(i) ? " · saved" : " · empty");
			addRenderableWidget(Button.builder(Component.literal(label), button -> {
				selectedProfile = slot;
				init();
			}).bounds(x + i * (slotWidth + 6), y + 40, slotWidth, 26).build());
		}

		addRenderableWidget(Button.builder(Component.literal("Save profile"), button -> {
			ClientPreferences.saveProfile(selectedProfile);
			init();
		}).bounds(x, y + 78, (width - 8) / 2, 26).build());
		addRenderableWidget(Button.builder(Component.literal("Load profile"), button -> {
			ClientPreferences.loadProfile(selectedProfile);
			init();
		}).bounds(x + (width + 8) / 2, y + 78, (width - 8) / 2, 26).build());
	}

	private void filterModules() {
		String needle = query.strip().toLowerCase(Locale.ROOT);
		visibleModules = 0;
		for (ClientModule module : ClientModuleManager.inCategory(selected)) {
			boolean match = needle.isEmpty() || module.name().toLowerCase(Locale.ROOT).contains(needle)
				|| module.description().toLowerCase(Locale.ROOT).contains(needle)
				|| module.category().title.toLowerCase(Locale.ROOT).contains(needle);
			Button button = moduleToggles.get(module.id());
			if (button != null) {
				button.visible = match;
				button.active = match;
			}
			if (match) visibleModules++;
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractBackground(graphics, mouseX, mouseY, delta);
		graphics.fill(0, 0, width, height, 0xC9000000);
		graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + panelHeight, 0xFF111720);
		graphics.fill(panelLeft, panelTop, panelLeft + panelWidth, panelTop + 3, ClientPreferences.accent());
		int separatorX = panelLeft + (panelWidth < PANEL_WIDTH ? 118 : 148);
		graphics.fill(separatorX, panelTop + 70, separatorX + 1, panelTop + panelHeight - 16, 0xFF303845);
		for (ClientModule module : ClientModuleManager.inCategory(selected)) {
			if (isVisible(module)) {
				int y = moduleTop + rowIndex(module) * rowHeight;
				graphics.fill(moduleLeft, y, moduleLeft + moduleWidth, y + rowHeight - 5, 0xFF181F29);
			}
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		boolean compact = panelWidth < PANEL_WIDTH || panelHeight < PANEL_HEIGHT;
		int sidebarWidth = compact ? 118 : 148;
		int textX = panelLeft + sidebarWidth + 20;
		graphics.text(font, "PVPTRAINING  /  CLIENT MODULES", panelLeft + 18, panelTop + 20, ClientPreferences.accent(), true);
		graphics.text(font, "26.3 FABRIC  ·  READ-ONLY TRAINING TOOLS", panelLeft + 18, panelTop + 40, 0xFF9BA7B7, true);
		graphics.text(font, "MODULES", panelLeft + 18, panelTop + 66, 0xFF7D8998, true);
		graphics.text(font, "SEARCH", textX, panelTop + 51, 0xFF9BA7B7, true);
		graphics.text(font, "Controls → Key Binds changes module shortcuts.", textX, panelTop + 91, 0xFF7D8998, true);

		List<ClientModule> modules = ClientModuleManager.inCategory(selected);
		for (ClientModule module : modules) {
			if (!isVisible(module)) continue;
			int y = moduleTop + rowIndex(module) * rowHeight;
			graphics.text(font, module.name(), moduleLeft + 10, y + 9, 0xFFFFFFFF, true);
			graphics.text(font, module.description(), moduleLeft + 10, y + 26, 0xFFADB8C7, true);
			String key = "Key: " + module.keyMapping().getTranslatedKeyMessage().getString();
			graphics.text(font, key, moduleLeft + 10, y + 42, 0xFF778394, true);
		}
		if (visibleModules == 0 && selected != ClientModuleCategory.SETTINGS) {
			String message = query.isBlank() ? "No modules in this category. Use Practice Lab for repeatable sessions."
				: "No matching modules. Try another search or category.";
			graphics.text(font, message, textX, moduleTop + 14, 0xFFADB8C7, true);
		}
		if (selected == ClientModuleCategory.SETTINGS) {
			graphics.text(font, "UI PREFERENCES", moduleLeft + 12, moduleTop - 4, 0xFFADB8C7, true);
			graphics.text(font, "Profiles save module toggles and theme locally.", moduleLeft + 12, moduleTop + 126, 0xFF7D8998, true);
		}

		int footerY = panelTop + panelHeight - 30;
		graphics.text(font, "Profiles and accent theme", panelLeft + 18, footerY, 0xFF7D8998, true);
		graphics.text(font, "Right Shift opens this menu  ·  Escape closes", panelLeft + panelWidth - 282, footerY, 0xFF7D8998, true);
	}

	private boolean isVisible(ClientModule module) {
		String needle = query.strip().toLowerCase(Locale.ROOT);
		return needle.isEmpty() || module.name().toLowerCase(Locale.ROOT).contains(needle)
			|| module.description().toLowerCase(Locale.ROOT).contains(needle)
			|| module.category().title.toLowerCase(Locale.ROOT).contains(needle);
	}

	private int rowIndex(ClientModule module) {
		return ClientModuleManager.inCategory(selected).indexOf(module);
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().gui.setScreen(parent);
	}
}
