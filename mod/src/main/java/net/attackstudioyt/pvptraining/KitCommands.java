package net.attackstudioyt.pvptraining;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import java.util.ArrayList;
import java.util.List;
import net.attackstudioyt.pvptraining.session.SessionManager;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * /kit save &lt;name&gt; &lt;mace|cpvp|spear|elytra&gt; and friends. Build the layout you like in the
 * hub (start from /kit edit), save it, and every drill and duel in that mode uses it.
 */
public final class KitCommands {
	private KitCommands() {}

	private static final SuggestionProvider<CommandSourceStack> MODES = (ctx, builder) -> SharedSuggestionProvider.suggest(CustomKits.modeWords(), builder);
	private static final SuggestionProvider<CommandSourceStack> NAMES = (ctx, builder) -> {
		List<String> all = new ArrayList<>();
		for (String word : CustomKits.modeWords()) all.addAll(CustomKits.names(CustomKits.modeId(word)));
		return SharedSuggestionProvider.suggest(all, builder);
	};

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("kit")
			.then(Commands.literal("save")
				.then(Commands.argument("name", StringArgumentType.word())
					.then(Commands.argument("mode", StringArgumentType.word()).suggests(MODES).executes(KitCommands::save))))
			.then(Commands.literal("edit")
				.then(Commands.argument("mode", StringArgumentType.word()).suggests(MODES).executes(KitCommands::edit)))
			.then(Commands.literal("load")
				.then(Commands.argument("name", StringArgumentType.word()).suggests(NAMES).executes(KitCommands::load)))
			.then(Commands.literal("use")
				.then(Commands.argument("name", StringArgumentType.word()).suggests(NAMES).executes(KitCommands::use)))
			.then(Commands.literal("default")
				.then(Commands.argument("mode", StringArgumentType.word()).suggests(MODES).executes(KitCommands::useDefault)))
			.then(Commands.literal("delete")
				.then(Commands.argument("name", StringArgumentType.word()).suggests(NAMES).executes(KitCommands::delete)))
			.then(Commands.literal("list").executes(KitCommands::list)));
	}

	/* ---------------------------------------------------------------- helpers */

	private static ServerPlayer trainee(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		if (!Live.practiceWorld) throw fail("Kits only work in the PVPTraining world. Press Connect in the app first.");
		return player;
	}

	private static CommandSyntaxException fail(String message) {
		return new SimpleCommandExceptionType(Component.literal(message)).create();
	}

	private static String mode(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		String typed = StringArgumentType.getString(ctx, "mode");
		String mode = CustomKits.modeId(typed);
		if (mode == null) throw fail("Unknown gamemode \"" + typed + "\". Use mace, cpvp, spear or elytra.");
		return mode;
	}

	private static String modeName(String mode) {
		Catalog.Mode m = Catalog.get().mode(mode);
		return m == null ? mode : m.name;
	}

	private static void ok(CommandContext<CommandSourceStack> ctx, String text) {
		ctx.getSource().sendSuccess(() -> Component.literal("Kits: ").withStyle(ChatFormatting.GOLD).append(Component.literal(text).withStyle(ChatFormatting.GRAY)), false);
	}

	private static void noSession() throws CommandSyntaxException {
		if (SessionManager.current() != null) throw fail("Finish or stop the running session first (/pvpt stop).");
	}

	/* --------------------------------------------------------------- commands */

	private static int save(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = trainee(ctx);
		String mode = mode(ctx);
		String name = StringArgumentType.getString(ctx, "name");
		int items = CustomKits.saveKit(player, name, mode);
		if (items == 0) {
			CustomKits.delete(mode, name);
			throw fail("Your inventory is empty. Use /kit edit " + StringArgumentType.getString(ctx, "mode") + " to start from the standard kit.");
		}
		ok(ctx, "saved \"" + name + "\" (" + items + " stacks). It is now your " + modeName(mode) + " kit for every drill and duel.");
		return 1;
	}

	private static int edit(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = trainee(ctx);
		noSession();
		String mode = mode(ctx);
		Kits.give(player, mode, false);
		ok(ctx, "here is the standard " + modeName(mode) + " kit. Rearrange it, then /kit save <name> " + StringArgumentType.getString(ctx, "mode") + ".");
		return 1;
	}

	private static int load(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = trainee(ctx);
		noSession();
		String name = StringArgumentType.getString(ctx, "name");
		String mode = CustomKits.modeOf(name);
		if (mode == null || !CustomKits.apply(player, mode, name)) throw fail("No kit called \"" + name + "\". See /kit list.");
		player.inventoryMenu.sendAllDataToRemote();
		ok(ctx, "loaded \"" + name + "\" (" + modeName(mode) + ").");
		return 1;
	}

	private static int use(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		trainee(ctx);
		String name = StringArgumentType.getString(ctx, "name");
		String mode = CustomKits.modeOf(name);
		if (mode == null || !CustomKits.setActive(mode, name)) throw fail("No kit called \"" + name + "\". See /kit list.");
		ok(ctx, "\"" + name + "\" is now your " + modeName(mode) + " kit.");
		return 1;
	}

	private static int useDefault(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		trainee(ctx);
		String mode = mode(ctx);
		CustomKits.setActive(mode, null);
		ok(ctx, modeName(mode) + " is back on the standard kit. Your saved kits are still there.");
		return 1;
	}

	private static int delete(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		trainee(ctx);
		String name = StringArgumentType.getString(ctx, "name");
		String mode = CustomKits.modeOf(name);
		if (mode == null || !CustomKits.delete(mode, name)) throw fail("No kit called \"" + name + "\".");
		ok(ctx, "deleted \"" + name + "\".");
		return 1;
	}

	private static int list(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		trainee(ctx);
		boolean any = false;
		for (String word : CustomKits.modeWords()) {
			String mode = CustomKits.modeId(word);
			List<String> names = CustomKits.names(mode);
			if (names.isEmpty()) continue;
			any = true;
			String active = CustomKits.active(mode);
			StringBuilder line = new StringBuilder(modeName(mode)).append(": ");
			for (int i = 0; i < names.size(); i++) {
				if (i > 0) line.append(", ");
				line.append(names.get(i));
				if (names.get(i).equals(active)) line.append(" (in use)");
			}
			ok(ctx, line.toString());
		}
		if (!any) ok(ctx, "no saved kits yet. Try /kit edit mace, rearrange, then /kit save main mace.");
		return 1;
	}
}
