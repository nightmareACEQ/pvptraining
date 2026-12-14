package net.attackstudioyt.pvptraining.session;

import com.google.gson.JsonArray;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.attackstudioyt.pvptraining.Kits;
import net.attackstudioyt.pvptraining.Live;
import net.attackstudioyt.pvptraining.bot.BotPlayer;
import net.attackstudioyt.pvptraining.world.Arena;
import net.attackstudioyt.pvptraining.world.ArenaBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** One drill or duel, from countdown to result. Runs entirely on the server thread. */
public abstract class Session {
	private static final Gson REPORT_GSON = new GsonBuilder().setPrettyPrinting().create();
	private final CombatTelemetry telemetry = new CombatTelemetry();
	private final long startedAt = System.currentTimeMillis();
	private boolean reportSaved;

	protected final ServerPlayer player;
	protected final ServerLevel world;
	protected final String modeId;
	protected final Arena arena;
	protected final ServerBossEvent bar;
	protected final List<BotPlayer> bots = new ArrayList<>();
	protected int ticks;
	/** Ticks left in the 3-2-1 before play starts; 0 once live. */
	protected int countdown;
	private boolean finished;

	protected Session(ServerPlayer player, String modeId) {
		this.player = player;
		this.world = (ServerLevel) player.level();
		this.modeId = modeId;
		this.arena = arenaFor(modeId);
		this.bar = new ServerBossEvent(UUID.randomUUID(), Component.literal(""), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.PROGRESS);
		this.bar.addPlayer(player);
	}

	public static Arena arenaFor(String modeId) {
		return switch (modeId) {
			case "crystal" -> Arena.CRYSTAL;
			case "sword" -> Arena.SWORD;
			case "cart", "xbow" -> Arena.CART;
			case "spear" -> Arena.SPEAR;
			case "elytra_mace" -> Arena.ELYTRA;
			default -> Arena.MACE;
		};
	}

	public ServerPlayer trainee() {
		return player;
	}

	public abstract String name();

	public abstract void start();

	/** Called every tick once the countdown is over. */
	protected abstract void live();

	/** Label to value, in display order, for the app's live panel. */
	protected abstract Map<String, String> stats();

	/** Records a completed damage event; callers invoke this for damage attributed to the active session. */
	public void onPlayerHit(LivingEntity victim, DamageSource source, float taken) {
		if (countdown == 0 && victim != player) telemetry.record(player, victim, taken, ticks);
	}

	/** The trainee took fatal damage with no totem left. They have already been healed. */
	public void onPlayerDown(DamageSource source) {}

	public void onBotDown(BotPlayer bot, DamageSource source) {}

	public void onLunge() {}

	public final void tick() {
		if (finished) return;
		ticks++;
		Kits.feed(player);
		if (player.getY() < arena.y - 24) toSpawn();
		if (countdown > 0) {
			if (countdown % 20 == 0) {
				int n = countdown / 20;
				title(Component.literal(String.valueOf(n)).withStyle(ChatFormatting.GOLD), null, 12);
				sound(n);
			}
			countdown--;
			if (countdown == 0) {
				title(Component.literal("GO").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), null, 14);
				world.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.PLAYERS, 1, 2);
				for (BotPlayer bot : bots) if (bot.brain != null) bot.brain.frozen = false;
			}
		} else live();
		// live() may have just ended the session: never publish a finished one, or the app
		// would believe it is still running and refuse to start the next drill.
		if (!finished && ticks % 5 == 0) publish();
	}

	private void sound(int n) {
		world.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 1, 1.0F + (3 - n) * 0.15F);
	}

	/* ---------------------------------------------------------------- helpers */

	protected void beginCountdown() {
		countdown = 60;
		for (BotPlayer bot : bots) if (bot.brain != null) bot.brain.frozen = true;
	}

	protected void toSpawn() {
		Vec3 p = arena.playerSpawn();
		player.teleportTo(world, p.x, p.y, p.z, Set.of(), -90, 0, true);
		player.setDeltaMovement(Vec3.ZERO);
		player.fallDistance = 0;
		if (player.isFallFlying()) player.stopFallFlying();
	}

	protected BotPlayer spawnBot(String botName) {
		BotPlayer bot = BotPlayer.spawn(world.getServer(), world, botName, arena.botSpawn(), 90);
		Kits.give(bot, modeId);
		bots.add(bot);
		return bot;
	}

	protected void placeBot(BotPlayer bot) {
		Vec3 p = arena.botSpawn();
		bot.teleportTo(world, p.x, p.y, p.z, Set.of(), 90, 0, true);
		bot.setDeltaMovement(Vec3.ZERO);
		bot.fallDistance = 0;
		if (bot.isFallFlying()) bot.stopFallFlying();
	}

	protected void title(Component title, Component subtitle, int stay) {
		player.connection.send(new ClientboundSetTitlesAnimationPacket(2, stay, 6));
		if (subtitle != null) player.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
		player.connection.send(new ClientboundSetTitleTextPacket(title));
	}

	protected void say(String text, String tone) {
		ChatFormatting colour = "good".equals(tone) ? ChatFormatting.GREEN : "bad".equals(tone) ? ChatFormatting.RED : ChatFormatting.GRAY;
		player.sendOverlayMessage(Component.literal(text).withStyle(colour));
		if ("bad".equals(tone)) cue(SoundEvents.NOTE_BLOCK_BASS.value(), 0.8F, 0.6F);
		Live.event(text, tone);
	}

	/** Plays a sound only the trainee hears, at their position. */
	protected void cue(net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
		world.playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	protected void setBar(String text, float progress, BossEvent.BossBarColor color) {
		bar.setName(Component.literal(text));
		bar.setProgress(Math.max(0, Math.min(1, progress)));
		bar.setColor(color);
	}

	public boolean owns(LivingEntity entity) {
		return entity == player || (entity instanceof BotPlayer b && bots.contains(b));
	}

	protected static String fmt(double v) {
		return v == Math.rint(v) ? String.valueOf((long) v) : String.format("%.1f", v);
	}

	protected static Map<String, String> map(String... pairs) {
		Map<String, String> m = new LinkedHashMap<>();
		for (int i = 0; i + 1 < pairs.length; i += 2) m.put(pairs[i], pairs[i + 1]);
		return m;
	}

	/** Pushes the current numbers to the app. Also called once at start so the app reacts before the first tick. */
	void publish() {
		if (finished) return;
		JsonObject s = new JsonObject();
		s.addProperty("mode", modeId);
		s.addProperty("name", name());
		JsonArray arr = new JsonArray();
		stats().forEach((label, value) -> {
			JsonObject st = new JsonObject();
			st.addProperty("label", label);
			st.addProperty("value", value);
			arr.add(st);
		});
		s.add("stats", arr);
		s.add("analysis", telemetry.toJson());
		Live.session = s;
	}

	/** Writes a local, privacy-conscious JSON session report; no account identifiers are included. */
	public final void saveCombatReport(String result) {
		if (reportSaved) return;
		reportSaved = true;
		JsonObject report = new JsonObject();
		report.addProperty("schema", 1);
		report.addProperty("minecraft", net.attackstudioyt.pvptraining.PVPTraining.MC_VERSION);
		report.addProperty("startedAt", Instant.ofEpochMilli(startedAt).toString());
		report.addProperty("endedAt", Instant.now().toString());
		report.addProperty("durationTicks", ticks);
		report.addProperty("mode", modeId);
		report.addProperty("session", name());
		report.addProperty("result", result);
		report.add("analysis", telemetry.toJson());

		Path directory = net.attackstudioyt.pvptraining.Progress.home().resolve("reports");
		Path temporary = null;
		try {
			Files.createDirectories(directory);
			String safeMode = modeId.replaceAll("[^a-zA-Z0-9_-]", "_");
			String fileName = "combat-" + startedAt + "-" + UUID.randomUUID() + "-" + safeMode + ".json";
			temporary = Files.createTempFile(directory, ".combat-report-", ".tmp");
			Files.writeString(temporary, REPORT_GSON.toJson(report));
			try {
				Files.move(temporary, directory.resolve(fileName), StandardCopyOption.ATOMIC_MOVE);
			} catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
				Files.move(temporary, directory.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (Exception e) {
			if (temporary != null) {
				try { Files.deleteIfExists(temporary); } catch (Exception cleanupError) { e.addSuppressed(cleanupError); }
			}
			net.attackstudioyt.pvptraining.PVPTraining.LOG.warn("Could not write combat report", e);
		}
	}

	/* ------------------------------------------------------------------ ending */

	public boolean isFinished() {
		return finished;
	}

	/** Tears the session down. Subclasses report their result before calling this. */
	public void end() {
		if (finished) return;
		if (!reportSaved) saveCombatReport("Stopped or interrupted");
		finished = true;
		bar.removeAllPlayers();
		for (BotPlayer bot : bots) bot.remove();
		bots.clear();
		ArenaBuilder.reset(world, arena);
		Live.session = null;
		if (!player.hasDisconnected()) {
			player.getInventory().clearContent();
			player.removeAllEffects();
			player.setHealth(player.getMaxHealth());
			if (player.isFallFlying()) player.stopFallFlying();
			Vec3 hub = Arena.HUB.center();
			player.teleportTo(world, hub.x, hub.y, hub.z, Set.of(), 0, 0, true);
		}
	}
}
