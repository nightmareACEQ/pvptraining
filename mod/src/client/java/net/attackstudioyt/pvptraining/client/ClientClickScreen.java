package net.attackstudioyt.pvptraining.client;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Screenshot-inspired five-column ClickGUI for real, read-only client modules. */
final class ClientClickScreen extends Screen {
	private static final int MAX_WIDTH = 900;
	private static final int MAX_HEIGHT = 410;
	private static final int GAP = 10;
	private static final int PANEL_RADIUS = 8;
	private static final int MODULE_ROW = 29;
	private final Screen parent;
	private final Map<String, Button> moduleButtons = new LinkedHashMap<>();
	private String query = "";
	private int selectedProfile;
	private int areaLeft;
	private int areaTop;
	private int areaWidth;
	private int areaHeight;
	private int columnWidth;
	private EditBox search;
	private int visibleModules;
	private String notice = "";

	ClientClickScreen(Screen parent) {
		super(Component.literal("PVPTraining Modules"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		clearWidgets();
		moduleButtons.clear();
		areaWidth = Math.max(5, Math.min(MAX_WIDTH, width - 24));
		areaHeight = Math.max(100, Math.min(MAX_HEIGHT, height - 32));
		areaLeft = (width - areaWidth) / 2;
		areaTop = (height - areaHeight) / 2;
		columnWidth = (areaWidth - GAP * 4) / 5;

		for (ClientModuleCategory category : ClientModuleCategory.values()) {
			int column = category.ordinal();
			int x = areaLeft + column * (columnWidth + GAP);
			if (category == ClientModuleCategory.MISC) {
				search = new EditBox(font, x + 8, areaTop + 39, columnWidth - 16, 20, Component.literal("Search modules"));
				search.setValue(query);
				search.setResponder(value -> {
					query = value;
					filterModules();
				});
				addRenderableWidget(search);
				addMiscControls(x);
			}

			List<ClientModule> modules = ClientModuleManager.inCategory(category);
			for (int i = 0; i < modules.size(); i++) {
				ClientModule module = modules.get(i);
				int y = moduleTop() + i * MODULE_ROW;
				Button toggle = Button.builder(Component.literal(module.name()), button -> {
					try {
						module.toggle();
						button.setMessage(Component.literal(module.name()));
					} catch (RuntimeException error) {
						net.attackstudioyt.pvptraining.PVPTraining.LOG.error("Failed to toggle module {}", module.id(), error);
					}
				}).bounds(x + 7, y, columnWidth - 14, 23).build();
				addRenderableWidget(toggle);
				moduleButtons.put(module.id(), toggle);
			}
		}
		filterModules();
	}

	private int moduleTop() {
		return areaTop + 68;
	}

	private void addMiscControls(int x) {
		int buttonX = x + 8;
		int buttonWidth = columnWidth - 16;
		int y = areaTop + 65;
		addRenderableWidget(Button.builder(Component.literal("Practice Lab"), button ->
			Minecraft.getInstance().gui.setScreen(new PracticeScreen(this)))
			.bounds(buttonX, y, buttonWidth, 23).build());
		y += 29;
		addRenderableWidget(Button.builder(Component.literal("Theme · " + ClientPreferences.themeName()), button -> {
			ClientPreferences.theme = (ClientPreferences.theme + 1) % 3;
			ClientPreferences.save();
			init();
		}).bounds(buttonX, y, buttonWidth, 23).build());
		y += 31;
		addRenderableWidget(Button.builder(Component.literal("Potion warning · " + (ClientPreferences.potionWarningTicks / 20) + "s"), button -> {
			int[] seconds = { 3, 5, 10, 15, 30, 60 };
			int current = ClientPreferences.potionWarningTicks / 20;
			int next = seconds[0];
			for (int i = 0; i < seconds.length; i++) {
				if (seconds[i] > current) { next = seconds[i]; break; }
			}
			ClientPreferences.potionWarningTicks = ClientPreferences.clampWarningTicks(next * 20);
			ClientPreferences.save();
			init();
		}).bounds(buttonX, y, buttonWidth, 23).build());
		y += 31;

		for (int i = 0; i < 3; i++) {
			int slot = i;
			String text = (selectedProfile == i ? "● " : "") + "Profile " + (i + 1)
				+ (ClientPreferences.hasProfile(i) ? " · saved" : " · empty");
			addRenderableWidget(Button.builder(Component.literal(text), button -> {
				selectedProfile = slot;
				init();
			}).bounds(buttonX, y + i * 27, buttonWidth, 22).build());
		}
		y += 85;
		addRenderableWidget(Button.builder(Component.literal("Save profile"), button -> {
			ClientPreferences.saveProfile(selectedProfile);
			notice = "Saved profile " + (selectedProfile + 1);
			init();
		}).bounds(buttonX, y, buttonWidth, 22).build());
		y += 26;
		addRenderableWidget(Button.builder(Component.literal("Load profile"), button -> {
			if (ClientPreferences.loadProfile(selectedProfile)) notice = "Loaded profile " + (selectedProfile + 1);
			else notice = "That profile slot is empty";
			init();
		}).bounds(buttonX, y, buttonWidth, 22).build());
	}

	private void filterModules() {
		String needle = query.strip().toLowerCase(Locale.ROOT);
		visibleModules = 0;
		for (ClientModule module : ClientModuleManager.all()) {
			boolean matches = needle.isEmpty() || module.name().toLowerCase(Locale.ROOT).contains(needle)
				|| module.description().toLowerCase(Locale.ROOT).contains(needle)
				|| module.category().title.toLowerCase(Locale.ROOT).contains(needle);
			Button button = moduleButtons.get(module.id());
			if (button != null) {
				button.visible = matches;
				button.active = matches;
			}
			if (matches) visibleModules++;
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractBackground(graphics, mouseX, mouseY, delta);
		graphics.fill(0, 0, width, height, 0x1F07050C);
		for (ClientModuleCategory category : ClientModuleCategory.values()) {
			int x = areaLeft + category.ordinal() * (columnWidth + GAP);
			fillRounded(graphics, x + 2, areaTop + 3, columnWidth, areaHeight, PANEL_RADIUS + 1, 0x65000000);
			fillRounded(graphics, x, areaTop, columnWidth, areaHeight, PANEL_RADIUS, 0xE00D0913);
			fillRounded(graphics, x, areaTop, columnWidth, 31, PANEL_RADIUS, 0xEF160D20);
			graphics.fill(x + 4, areaTop + 29, x + columnWidth - 4, areaTop + 31, ClientPreferences.accent());
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		for (ClientModuleCategory category : ClientModuleCategory.values()) {
			int x = areaLeft + category.ordinal() * (columnWidth + GAP);
			graphics.text(font, category.title.toUpperCase(Locale.ROOT), x + 8, areaTop + 11, 0xFFE5D9EB, true);
			if (category == ClientModuleCategory.MISC) {
				graphics.text(font, "SEARCH", x + 8, areaTop + 31, 0xFFB7A9C0, true);
				if (query.isBlank()) graphics.text(font, "Find a module", x + 12, areaTop + 45, 0xFF807487, false);
			}
		}

		for (ClientModule module : ClientModuleManager.all()) {
			if (!isVisible(module)) continue;
			Button button = moduleButtons.get(module.id());
			if (button == null || !button.visible) continue;
			int textColor = module.isEnabled() ? ClientPreferences.accent() : 0xFFA39AA9;
			graphics.text(font, module.isEnabled() ? "ON" : "OFF", button.getX() + button.getWidth() - 32,
				button.getY() + 7, textColor, true);
			int panelX = areaLeft + module.category().ordinal() * (columnWidth + GAP);
			int dot = module.isEnabled() ? 0xFF9BEA8A : 0xFFEE687D;
			graphics.fill(panelX + columnWidth - 13, button.getY() + 10, panelX + columnWidth - 9, button.getY() + 14, dot);
		}
		if (visibleModules == 0 && !query.isBlank()) {
			int x = areaLeft + 4 * (columnWidth + GAP) + 8;
			graphics.text(font, "No matches", x, moduleTop() + 7, 0xFFB7A9C0, true);
		}
		if (!notice.isEmpty()) {
			int x = areaLeft + 4 * (columnWidth + GAP) + 8;
			graphics.text(font, notice, x, areaTop + areaHeight - 17, ClientPreferences.accent(), true);
		}
	}

	private boolean isVisible(ClientModule module) {
		String needle = query.strip().toLowerCase(Locale.ROOT);
		return needle.isEmpty() || module.name().toLowerCase(Locale.ROOT).contains(needle)
			|| module.description().toLowerCase(Locale.ROOT).contains(needle)
			|| module.category().title.toLowerCase(Locale.ROOT).contains(needle);
	}

	private static void fillRounded(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int radius, int color) {
		int r = Math.min(radius, Math.min(width / 2, height / 2));
		for (int row = 0; row < r; row++) {
			int offset = r - 1 - row;
			int inset = r - (int) Math.sqrt((double) r * r - (double) offset * offset);
			graphics.fill(x + inset, y + row, x + width - inset, y + row + 1, color);
			graphics.fill(x + inset, y + height - row - 1, x + width - inset, y + height - row, color);
		}
		graphics.fill(x, y + r, x + width, y + height - r, color);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			double mouseX = event.x();
			double mouseY = event.y();
			for (ClientModule module : ClientModuleManager.all()) {
				Button button = moduleButtons.get(module.id());
				if (button != null && button.visible && mouseX >= button.getX() && mouseX < button.getX() + button.getWidth()
					&& mouseY >= button.getY() && mouseY < button.getY() + button.getHeight()) {
					Minecraft.getInstance().gui.setScreen(new ModuleSettingsScreen(this, module));
					return true;
				}
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().gui.setScreen(parent);
	}
}
