package net.attackstudioyt.pvptraining;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.Set;
import net.attackstudioyt.pvptraining.bot.BotPlayer;
import net.attackstudioyt.pvptraining.session.DrillSession;
import net.attackstudioyt.pvptraining.session.Session;
import net.attackstudioyt.pvptraining.session.SessionManager;
import net.attackstudioyt.pvptraining.world.Arena;
import net.attackstudioyt.pvptraining.world.ArenaBuilder;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PVPTraining implements ModInitializer {
	public static final String MOD_ID = "pvptraining";
	public static final String WORLD_NAME = "PVPTraining";
	public static final String MC_VERSION = "1.21.11";
	public static final Logger LOG = LoggerFactory.getLogger("PVPTraining");
	/** Start the game with -Dpvptraining.debug=true to log every hit in the practice world. */
	public static final boolean DEBUG = Boolean.getBoolean("pvptraining.debug");

	@Override
	public void onInitialize() {
		Catalog.get();

		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			Live.practiceWorld = isPractice(server);
			if (Live.practiceWorld) prepareWorld(server);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			SessionManager.stop();
			Live.practiceWorld = false;
			Live.session = null;
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!Live.practiceWorld) return;
			SessionManager.tick();
			if (signsDueAt >= 0 && server.getTickCount() >= signsDueAt) {
				signsDueAt = -1;
				placeHubSigns(server);
			}
		});

		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (!Live.practiceWorld || handler.player instanceof BotPlayer) return;
			ServerPlayer player = handler.player;
			player.setGameMode(GameType.SURVIVAL);
			player.getInventory().clearContent();
			Vec3 hub = Arena.HUB.center();
			player.teleportTo(server.overworld(), hub.x, hub.y, hub.z, Set.of(), 0, 0, true);
			signsDueAt = server.getTickCount() + 40; // once the hub chunk and its entities are loaded
			player.displayClientMessage(Component.literal("PVPTraining: ").withStyle(ChatFormatting.GOLD).append(Component.literal("pick a drill or a duel in the app, or use /pvpt.").withStyle(ChatFormatting.GRAY)), false);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			if (!(handler.player instanceof BotPlayer)) SessionManager.stop();
		});

		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			Session s = SessionManager.current();
			if (DEBUG && Live.practiceWorld) {
				LOG.info("[dmg] {} took {} ({} raw) from {} by {}{}", entity.getName().getString(), taken, base, source.getMsgId(),
					source.getEntity() == null ? "-" : source.getEntity().getName().getString(), blocked ? " [blocked]" : "");
			}
			if (s == null || entity == sessionPlayer(s)) return;
			boolean byTrainee = source.getEntity() == sessionPlayer(s);
			// In a drill only the trainee sets anything off, and a minecart blast does not always
			// carry their name, so any explosion that reaches the dummy is theirs.
			boolean drillBlast = s instanceof DrillSession && entity instanceof BotPlayer && source.is(DamageTypeTags.IS_EXPLOSION);
			if (byTrainee || drillBlast) s.onPlayerHit(entity, source, taken);
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register(PVPTraining::allowDeath);

		CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> KitCommands.register(dispatcher));
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> dispatcher.register(
			Commands.literal("pvpt")
				.then(Commands.literal("start")
					.then(Commands.argument("mode", StringArgumentType.word())
						.suggests((ctx, b) -> SharedSuggestionProvider.suggest(Catalog.get().modes.stream().map(m -> m.id), b))
						.then(Commands.argument("activity", StringArgumentType.word())
							.suggests((ctx, b) -> SharedSuggestionProvider.suggest(java.util.List.of("drill", "duel"), b))
							.then(Commands.argument("id", StringArgumentType.word())
								.suggests((ctx, b) -> {
									// drills of the chosen mode, or the bot tiers for a duel
									Catalog.Mode mode = Catalog.get().mode(StringArgumentType.getString(ctx, "mode"));
									boolean duel = "duel".equals(StringArgumentType.getString(ctx, "activity"));
									if (duel) return SharedSuggestionProvider.suggest(Catalog.get().tiers.stream().map(t -> t.id), b);
									return SharedSuggestionProvider.suggest(mode == null ? java.util.stream.Stream.<String>empty() : mode.drills.stream().map(d -> d.id), b);
								})
								.executes(ctx -> {
								ServerPlayer p = ctx.getSource().getPlayerOrException();
								if (!Live.practiceWorld) {
									ctx.getSource().sendFailure(Component.literal("Open the PVPTraining world first (press Connect in the app)."));
									return 0;
								}
								String err = SessionManager.start(p, StringArgumentType.getString(ctx, "mode"), StringArgumentType.getString(ctx, "activity"), StringArgumentType.getString(ctx, "id"));
								if (err != null) ctx.getSource().sendFailure(Component.literal(err));
								return err == null ? 1 : 0;
							})))))
				.then(Commands.literal("stop").executes(ctx -> {
					SessionManager.stop();
					return 1;
				}))));
	}

	private static int signsDueAt = -1;

	/**
	 * Floating text in the hub, so someone who has just arrived knows what to do next. Replaced on
	 * every join (old ones are removed first), which also keeps the wording current across updates.
	 */
	private static void placeHubSigns(MinecraftServer server) {
		var source = server.createCommandSourceStack().withSuppressedOutput();
		var commands = server.getCommands();
		commands.performPrefixedCommand(source, "kill @e[type=minecraft:text_display,tag=pvpt_sign]");
		String[][] lines = {
			{ "105.2", "4", "{text:\"PVPTraining\",color:\"gold\",bold:true}" },
			{ "103.9", "1.7", "{text:\"Pick a drill or a duel in the app\",color:\"white\"}" },
			{ "103.2", "1.1", "{text:\"No app? /pvpt start mace drill mace_smash\",color:\"gray\"}" },
			{ "102.7", "1.1", "{text:\"Your own hotbar: /kit edit mace, arrange it, /kit save main mace\",color:\"gray\"}" },
		};
		for (String[] l : lines) {
			commands.performPrefixedCommand(source, "summon minecraft:text_display 0.5 " + l[0] + " 8.5 {Tags:[\"pvpt_sign\"],billboard:\"center\",background:0,shadow:1b,text:" + l[2]
				+ ",transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],scale:[" + l[1] + "f," + l[1] + "f," + l[1] + "f],right_rotation:[0f,0f,0f,1f]}}");
		}
	}

	private static ServerPlayer sessionPlayer(Session s) {
		return s.trainee();
	}

	public static boolean isPractice(MinecraftServer server) {
		return WORLD_NAME.equals(server.getWorldData().getLevelName());
	}

	private static void prepareWorld(MinecraftServer server) {
		GameRules rules = server.overworld().getGameRules();
		rules.set(GameRules.ADVANCE_TIME, false, server);
		rules.set(GameRules.ADVANCE_WEATHER, false, server);
		rules.set(GameRules.SPAWN_MOBS, false, server);
		rules.set(GameRules.KEEP_INVENTORY, true, server);
		rules.set(GameRules.IMMEDIATE_RESPAWN, true, server);
		rules.set(GameRules.SHOW_ADVANCEMENT_MESSAGES, false, server);
		rules.set(GameRules.SHOW_DEATH_MESSAGES, false, server);
		rules.set(GameRules.BLOCK_DROPS, false, server);
		rules.set(GameRules.SPAWN_PHANTOMS, false, server);
		server.overworld().setDayTime(6000);
		ArenaBuilder.ensureBuilt(server);
	}

	/** Nobody really dies in the practice world: a fatal blow ends the round instead. */
	private static boolean allowDeath(LivingEntity entity, DamageSource source, float amount) {
		if (!Live.practiceWorld || !(entity instanceof ServerPlayer player)) return true;
		// This event fires before vanilla checks for a totem, so let a held totem do its job.
		if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && holdsTotem(player)) return true;

		player.setHealth(player.getMaxHealth());
		player.setRemainingFireTicks(0);
		player.fallDistance = 0;
		Session s = SessionManager.current();
		if (s != null && s.owns(player)) {
			if (player instanceof BotPlayer bot) s.onBotDown(bot, source);
			else s.onPlayerDown(source);
		} else if (!(player instanceof BotPlayer)) {
			Vec3 hub = Arena.HUB.center();
			player.teleportTo(player.level().getServer().overworld(), hub.x, hub.y, hub.z, Set.of(), 0, 0, true);
		}
		return false;
	}

	private static boolean holdsTotem(ServerPlayer player) {
		return player.getMainHandItem().is(Items.TOTEM_OF_UNDYING) || player.getOffhandItem().is(Items.TOTEM_OF_UNDYING);
	}

	/** Called from the stab mixin whenever any player jabs with a spear. */
	public static void onStab(ServerPlayer player, ItemStack spear) {
		Session s = SessionManager.current();
		if (s == null || s.trainee() != player) return;
		var lunge = player.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT).get(Enchantments.LUNGE);
		if (lunge.isEmpty() || EnchantmentHelper.getItemEnchantmentLevel(lunge.get(), spear) <= 0) return;
		// Same conditions vanilla applies before the Lunge impulse fires.
		if (player.isFallFlying() || player.isInWater() || player.isPassenger()) return;
		s.onLunge();
	}
}
