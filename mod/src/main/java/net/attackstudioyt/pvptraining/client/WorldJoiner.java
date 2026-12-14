package net.attackstudioyt.pvptraining.client;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.attackstudioyt.pvptraining.Live;
import net.attackstudioyt.pvptraining.PVPTraining;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * Takes the player from wherever they are (title screen, another world, a server)
 * into the practice world. The first time, the world is created as an empty void
 * and the mod builds the arenas into it as the server starts.
 */
final class WorldJoiner {
	private WorldJoiner() {}

	private static boolean busy;

	static void enter(Minecraft client) {
		if (client.hasSingleplayerServer() && Live.practiceWorld) return;
		if (busy) return;
		busy = true;
		try {
			if (client.level != null) {
				boolean local = client.hasSingleplayerServer();
				client.level.disconnect(ClientLevel.DEFAULT_QUIT_MESSAGE);
				if (local) client.disconnectWithSavingScreen();
				else client.disconnectWithProgressScreen();
			}
			WorldOpenFlows loader = client.createWorldOpenFlows();
			if (client.getLevelSource().levelExists(PVPTraining.WORLD_NAME)) {
				loader.openWorld(PVPTraining.WORLD_NAME, () -> client.setScreen(new TitleScreen()));
			} else {
				LevelSettings info = new LevelSettings(PVPTraining.WORLD_NAME, GameType.SURVIVAL, false, Difficulty.NORMAL, true,
					new GameRules(FeatureFlags.DEFAULT_FLAGS), WorldDataConfiguration.DEFAULT);
				loader.createFreshLevel(PVPTraining.WORLD_NAME, info, new WorldOptions(0L, false, false), voidDimensions(), client.screen);
			}
		} catch (Exception e) {
			PVPTraining.LOG.error("Could not open the practice world", e);
			Live.error("Minecraft could not open the practice world: " + e.getMessage());
		} finally {
			busy = false;
		}
	}

	private static Function<HolderLookup.Provider, WorldDimensions> voidDimensions() {
		return lookup -> {
			WorldDimensions flat = lookup.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions();
			FlatLevelGeneratorSettings config = new FlatLevelGeneratorSettings(Optional.empty(), lookup.lookupOrThrow(Registries.BIOME).getOrThrow(Biomes.THE_VOID), List.of());
			return flat.replaceOverworldGenerator(lookup, new FlatLevelSource(config));
		};
	}
}
