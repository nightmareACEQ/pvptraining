package net.attackstudioyt.pvptraining.client;

import java.util.List;
import net.attackstudioyt.pvptraining.Catalog;
import net.attackstudioyt.pvptraining.Live;
import net.attackstudioyt.pvptraining.Progress;
import net.attackstudioyt.pvptraining.session.SessionManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** In-game launcher for practice worlds, drills, and bot duels. */
final class PracticeScreen extends Screen {
	private static final int PANEL_WIDTH = 620;
	private static final int PANEL_HEIGHT = 370;
	private static final int NAV_WIDTH = 142;
	private final Screen parent;
	private String modeId = "mace";
	private boolean duelTab;
	private int selectedIndex;
	private String status = "";

	PracticeScreen(Screen parent) {
		super(Component.literal("PVPTraining"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		clearWidgets();
		Catalog catalog = Catalog.get();
		Catalog.Mode mode = catalog.mode(modeId);
		if (mode == null || !Progress.get().isUnlocked(modeId)) {
			modeId = catalog.modes.getFirst().id;
			mode = catalog.mode(modeId);
		}
		selectedIndex = Math.min(selectedIndex, Math.max(0, duelTab ? catalog.tiers.size() - 1 : mode.drills.size() - 1));

		int left = left();
		int top = top();
		int navX = left + 18;
		int mainX = left + navWidth() + 28;
		int mainWidth = panelWidth() - navWidth() - 50;
		boolean compact = compact();

		int modeY = top + (compact ? 64 : 76);
		for (Catalog.Mode candidate : catalog.modes) {
			boolean unlocked = Progress.get().isUnlocked(candidate.id);
			String label = (candidate.id.equals(modeId) ? "●  " : "") + candidate.name + (unlocked ? "" : "  · locked");
			int y = modeY;
			int modeButtonHeight = compact ? 21 : 27;
			addRenderableWidget(Button.builder(Component.literal(label), button -> {
				if (!Progress.get().isUnlocked(candidate.id)) return;
				modeId = candidate.id;
				selectedIndex = 0;
				init();
			}).bounds(navX, y, navWidth(), modeButtonHeight).build());
			modeY += compact ? 23 : 31;
		}

		addRenderableWidget(Button.builder(Component.literal(duelTab ? "Drills" : "●  Drills"), button -> {
			duelTab = false;
			selectedIndex = 0;
			init();
		}).bounds(mainX, top + (compact ? 47 : 64), compact ? 96 : 112, 22).build());
		addRenderableWidget(Button.builder(Component.literal(duelTab ? "●  Bot duels" : "Bot duels"), button -> {
			duelTab = true;
			selectedIndex = 0;
			init();
		}).bounds(mainX + (compact ? 102 : 118), top + (compact ? 47 : 64), compact ? 112 : 126, 22).build());
		addRenderableWidget(Button.builder(Component.literal("Client modules"), button -> Minecraft.getInstance().gui.setScreen(new ClientClickScreen(this)))
			.bounds(left + panelWidth() - (compact ? 84 : 100), top + 13, compact ? 68 : 82, 22).build());

		int rowY = top + (compact ? 108 : 150);
		if (duelTab) {
			List<Catalog.Tier> tiers = catalog.tiers;
			for (int i = 0; i < tiers.size(); i++) {
				Catalog.Tier tier = tiers.get(i);
				int index = i;
				String label = (index == selectedIndex ? "●  " : "") + tier.name + "  ·  " + tier.difficulty + "/10";
				int x = compact ? mainX + (i % 2) * (mainWidth / 2 + 3) : mainX;
				int y = compact ? rowY + (i / 2) * 27 : rowY + i * 32;
				int w = compact ? (mainWidth - 3) / 2 : mainWidth;
				addRenderableWidget(Button.builder(Component.literal(label), button -> {
					selectedIndex = index;
					init();
				}).bounds(x, y, w, compact ? 23 : 28).build());
			}
		} else {
			for (int i = 0; i < mode.drills.size(); i++) {
				Catalog.Drill drill = mode.drills.get(i);
				int index = i;
				String label = (index == selectedIndex ? "●  " : "") + drill.name + "  ·  " + medalLabel(modeId, drill.id);
				int x = compact ? mainX + (i % 2) * (mainWidth / 2 + 3) : mainX;
				int y = compact ? rowY + (i / 2) * 31 : rowY + i * 40;
				int w = compact ? (mainWidth - 3) / 2 : mainWidth;
				addRenderableWidget(Button.builder(Component.literal(label), button -> {
					selectedIndex = index;
					init();
				}).bounds(x, y, w, compact ? 27 : 34).build());
			}
		}

		int bottom = top + panelHeight() - (compact ? 31 : 43);
		boolean inPracticeWorld = Minecraft.getInstance().hasSingleplayerServer() && Live.practiceWorld;
		int doneX = left + panelWidth() - (compact ? 72 : 92);
		int doneWidth = compact ? 58 : 74;
		int actionWidth = Math.max(80, doneX - mainX - 8);
		if (!inPracticeWorld) {
			addRenderableWidget(Button.builder(Component.literal(compact ? "Enter world" : "Enter practice world"), button -> WorldJoiner.enter(Minecraft.getInstance()))
				.bounds(mainX, bottom, Math.min(compact ? 130 : 174, actionWidth), 24).build());
		} else if (Live.session != null) {
			addRenderableWidget(Button.builder(Component.literal("Stop session"), button -> stopSession())
				.bounds(mainX, bottom, Math.min(compact ? 112 : 132, actionWidth), 24).build());
		} else {
			String startLabel = duelTab ? "Start duel" : "Start drill";
			addRenderableWidget(Button.builder(Component.literal(startLabel), button -> startSelected())
				.bounds(mainX, bottom, Math.min(compact ? 112 : 132, actionWidth), 24).build());
		}
		addRenderableWidget(Button.builder(Component.literal("Done"), button -> onClose())
			.bounds(doneX, bottom, doneWidth, 24).build());
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractBackground(graphics, mouseX, mouseY, delta);
		int left = left();
		int top = top();
		graphics.fill(0, 0, width, height, 0xB8000000);
		graphics.fill(left, top, left + panelWidth(), top + panelHeight(), 0xFF111720);
		graphics.fill(left, top, left + panelWidth(), top + 3, ClientPreferences.accent());
		graphics.fill(left + navWidth() + 12, top + 58, left + navWidth() + 13, top + panelHeight() - 12, 0xFF303845);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int left = left();
		int top = top();
		int mainX = left + navWidth() + 28;
		int mainWidth = panelWidth() - navWidth() - 50;
		Minecraft client = Minecraft.getInstance();

		graphics.text(font, "PVPTraining", left + 20, top + 17, 0xFFFFC76A, true);
		graphics.text(font, compact() ? "RIGHT SHIFT: MENU" : "PRACTICE LAB  ·  RIGHT SHIFT OPENS MENU", left + 20, top + 36, 0xFF9BA7B7, true);

		Catalog.Mode mode = Catalog.get().mode(modeId);
		graphics.text(font, mode.name.toUpperCase(), mainX, top + 19, 0xFFFFFFFF, true);
		graphics.text(font, Progress.get().isUnlocked(modeId) ? "UNLOCKED" : "LOCKED", mainX, top + 37,
			Progress.get().isUnlocked(modeId) ? 0xFF7EDDA0 : 0xFFFF7777, true);
		drawWrapped(graphics, mode.summary, mainX, top + (compact() ? 77 : 95), mainWidth, 0xFFB9C3D0, compact() ? 1 : 2);

		if (!compact() && duelTab) {
			Catalog.Tier tier = Catalog.get().tiers.get(selectedIndex);
			graphics.text(font, tier.blurb == null ? "Difficulty " + tier.difficulty + "/10" : tier.blurb, mainX, top + 128, 0xFF9BA7B7, true);
		} else if (!compact()) {
			int descY = top + 150 + 3 * 40 + 4;
			Catalog.Drill drill = mode.drills.get(selectedIndex);
			drawWrapped(graphics, drill.goal, mainX, descY, mainWidth, 0xFF9BA7B7, 2);
		}

		boolean inPracticeWorld = client.hasSingleplayerServer() && Live.practiceWorld;
		String worldState = compact() ? (inPracticeWorld ? "WORLD READY" : "WORLD NOT OPEN")
			: (inPracticeWorld ? "PRACTICE WORLD READY" : "WORLD NOT OPEN  ·  enter the practice world to start");
		int stateY = compact() ? top + 50 : top + panelHeight() - 23;
		graphics.text(font, worldState, left + 20, stateY, inPracticeWorld ? 0xFF7EDDA0 : 0xFFFF7777, true);
		if (!status.isEmpty()) graphics.text(font, status, mainX, top + panelHeight() - (compact() ? 13 : 23), 0xFFFFC76A, true);
		if (Live.session != null) graphics.text(font, "SESSION ACTIVE", mainX + mainWidth - font.width("SESSION ACTIVE"), top + 37, 0xFF7EDDA0, true);
	}

	@Override
	public void onClose() {
		Minecraft.getInstance().gui.setScreen(parent);
	}

	private void startSelected() {
		Minecraft client = Minecraft.getInstance();
		MinecraftServer server = client.getSingleplayerServer();
		if (server == null || client.player == null || !Live.practiceWorld) {
			status = "Enter the practice world first.";
			return;
		}
		Catalog.Mode mode = Catalog.get().mode(modeId);
		String activity = duelTab ? "duel" : "drill";
		String id = duelTab ? Catalog.get().tiers.get(selectedIndex).id : mode.drills.get(selectedIndex).id;
		String name = duelTab ? Catalog.get().tiers.get(selectedIndex).name + " duel" : mode.drills.get(selectedIndex).name;
		java.util.UUID playerId = client.player.getUUID();
		server.execute(() -> {
			ServerPlayer player = server.getPlayerList().getPlayer(playerId);
			String error = player == null ? "Player is not connected to the practice world." : SessionManager.start(player, modeId, activity, id);
			client.execute(() -> {
				if (error != null) {
					status = error;
				} else {
					if (client.player != null) client.player.sendSystemMessage(Component.literal("Starting " + mode.name + " · " + name + "."));
					client.gui.setScreen(null);
				}
			});
		});
	}

	private void stopSession() {
		Minecraft client = Minecraft.getInstance();
		MinecraftServer server = client.getSingleplayerServer();
		if (server == null) return;
		server.execute(() -> {
			SessionManager.stop();
			client.execute(() -> {
				status = "Session stopped.";
				init();
			});
		});
	}

	private int panelWidth() {
		return Math.max(1, Math.min(PANEL_WIDTH, width - 16));
	}

	private int panelHeight() {
		return Math.max(1, Math.min(PANEL_HEIGHT, height - 16));
	}

	private int navWidth() {
		return Math.min(NAV_WIDTH, Math.max(70, panelWidth() / 4));
	}

	private boolean compact() {
		return panelWidth() < 520 || panelHeight() < 330;
	}

	private int left() {
		return (width - panelWidth()) / 2;
	}

	private int top() {
		return (height - panelHeight()) / 2;
	}

	private String medalLabel(String mode, String drillId) {
		Progress.DrillProgress progress = Progress.get().mode(mode).drills.get(drillId);
		if (progress == null || progress.runs == 0) return "not played";
		return new String[] { "no medal", "bronze", "silver", "gold" }[Math.max(0, Math.min(3, progress.medal))];
	}

	private void drawWrapped(GuiGraphicsExtractor graphics, String text, int x, int y, int wrapWidth, int color, int maxLines) {
		List<net.minecraft.util.FormattedCharSequence> lines = font.split(Component.literal(text), wrapWidth);
		for (int i = 0; i < Math.min(maxLines, lines.size()); i++) graphics.text(font, lines.get(i), x, y + i * 10, color, true);
	}
}
