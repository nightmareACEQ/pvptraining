package net.attackstudioyt.pvptraining.session;

import java.util.Map;
import net.attackstudioyt.pvptraining.Catalog;
import net.attackstudioyt.pvptraining.Kits;
import net.attackstudioyt.pvptraining.bot.BotBrain;
import net.attackstudioyt.pvptraining.bot.BotPlayer;
import net.attackstudioyt.pvptraining.bot.CartBrain;
import net.attackstudioyt.pvptraining.bot.CrystalBrain;
import net.attackstudioyt.pvptraining.bot.MaceBrain;
import net.attackstudioyt.pvptraining.bot.Skill;
import net.attackstudioyt.pvptraining.bot.SwordBrain;
import net.attackstudioyt.pvptraining.world.ArenaBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** First to three rounds against a bot of the chosen tier, same kit on both sides. */
public class DuelSession extends Session {
	private static final int ROUNDS_TO_WIN = 3;

	private final Catalog.Tier tier;
	private BotPlayer bot;
	private int playerRounds;
	private int botRounds;
	private int pause;
	private float damageDealt;

	public DuelSession(ServerPlayer player, String modeId, Catalog.Tier tier) {
		super(player, modeId);
		this.tier = tier;
	}

	@Override
	public String name() {
		return "Duel: " + tier.name + " bot";
	}

	@Override
	public void start() {
		bot = spawnBot(tier.name);
		Skill skill = new Skill(tier.difficulty);
		BotBrain brain = switch (modeId) {
			case "crystal" -> new CrystalBrain(bot, arena, skill, player);
			case "sword" -> new SwordBrain(bot, arena, skill, player);
			case "cart" -> new CartBrain(bot, arena, skill, player, false);
			case "xbow" -> new CartBrain(bot, arena, skill, player, true);
			case "spear" -> new MaceBrain(bot, arena, skill, player, MaceBrain.Variant.SPEAR);
			case "elytra_mace" -> new MaceBrain(bot, arena, skill, player, MaceBrain.Variant.ELYTRA);
			default -> new MaceBrain(bot, arena, skill, player, MaceBrain.Variant.MACE);
		};
		bot.brain = brain;
		title(Component.literal(tier.name + " bot").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), Component.literal("First to " + ROUNDS_TO_WIN), 50);
		newRound();
	}

	private void newRound() {
		ArenaBuilder.reset(world, arena);
		Kits.give(player, modeId);
		Kits.give(bot, modeId);
		toSpawn();
		placeBot(bot);
		bot.brain.reset();
		beginCountdown();
	}

	@Override
	protected void live() {
		setBar("You " + playerRounds + "  ·  " + botRounds + " " + tier.name, bot.getHealth() / bot.getMaxHealth(), BossEvent.BossBarColor.RED);
		if (pause > 0 && --pause == 0) {
			if (playerRounds >= ROUNDS_TO_WIN || botRounds >= ROUNDS_TO_WIN) finish();
			else newRound();
		}
	}

	@Override
	public void onPlayerHit(LivingEntity victim, DamageSource source, float taken) {
		super.onPlayerHit(victim, source, taken);
		if (victim == bot) damageDealt += taken;
	}

	@Override
	public void onPlayerDown(DamageSource source) {
		if (pause > 0 || countdown > 0) return;
		botRounds++;
		say("Round to the " + tier.name + " bot. " + playerRounds + " - " + botRounds, "bad");
		cue(SoundEvents.WITHER_HURT, 0.5F, 0.7F);
		roundOver();
	}

	@Override
	public void onBotDown(BotPlayer down, DamageSource source) {
		down.setHealth(down.getMaxHealth());
		if (pause > 0 || countdown > 0) return;
		playerRounds++;
		say("Round to you. " + playerRounds + " - " + botRounds, "good");
		cue(SoundEvents.PLAYER_LEVELUP, 0.9F, 1.2F);
		roundOver();
	}

	private void roundOver() {
		pause = 50;
		bot.brain.frozen = true;
		bot.brain.reset();
		player.setHealth(player.getMaxHealth());
	}

	@Override
	protected Map<String, String> stats() {
		return map("You", String.valueOf(playerRounds), tier.name, String.valueOf(botRounds),
			"Bot health", fmt(Math.round(bot.getHealth())), "Damage dealt", fmt(Math.round(damageDealt)));
	}

	private void finish() {
		SessionManager.reportDuel(this, modeId, tier, playerRounds > botRounds, playerRounds, botRounds);
		end();
	}
}
