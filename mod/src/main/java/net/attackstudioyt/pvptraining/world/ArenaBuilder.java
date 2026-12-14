package net.attackstudioyt.pvptraining.world;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.attackstudioyt.pvptraining.PVPTraining;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;

/**
 * Builds the practice grounds the first time the world starts (and again whenever
 * the layout version changes), so the world is ready-made by the time you spawn.
 */
public final class ArenaBuilder {
	private static final int LAYOUT_VERSION = 3;
	/** How deep the crystal pit's breakable ground goes before bedrock. */
	private static final int PIT_DEPTH = 11;
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

	private ArenaBuilder() {}

	public static void ensureBuilt(MinecraftServer server) {
		Path marker = server.getWorldPath(LevelResource.ROOT).resolve("pvptraining-layout.txt");
		try {
			if (Files.exists(marker) && Files.readString(marker).trim().equals(String.valueOf(LAYOUT_VERSION))) return;
		} catch (IOException ignored) {
			// rebuild
		}
		ServerLevel world = server.overworld();
		long start = System.currentTimeMillis();
		buildRound(world, Arena.HUB, Blocks.CONCRETE.orange().defaultBlockState(), 6, false);
		buildRound(world, Arena.MACE, Blocks.CONCRETE.orange().defaultBlockState(), 70, false);
		buildRound(world, Arena.SPEAR, Blocks.CONCRETE.cyan().defaultBlockState(), 40, false);
		buildRound(world, Arena.ELYTRA, Blocks.CONCRETE.lightBlue().defaultBlockState(), 110, true);
		buildCrystalPit(world, Arena.CRYSTAL);
		buildCrystalPit(world, Arena.CART);
		buildRound(world, Arena.SWORD, Blocks.CONCRETE.red().defaultBlockState(), 30, false);
		buildTakeoffPad(world, Arena.ELYTRA);
		try {
			Files.writeString(marker, String.valueOf(LAYOUT_VERSION));
		} catch (IOException e) {
			PVPTraining.LOG.warn("Could not write the arena layout marker", e);
		}
		PVPTraining.LOG.info("Built the practice grounds in {} ms", System.currentTimeMillis() - start);
	}

	private static void set(ServerLevel world, int x, int y, int z, BlockState state) {
		world.setBlock(new BlockPos(x, y, z), state, FLAGS);
	}

	private static void buildRound(ServerLevel world, Arena a, BlockState accent, int wallHeight, boolean ceiling) {
		int r = a.radius;
		BlockState bedrock = Blocks.BEDROCK.defaultBlockState();
		BlockState barrier = Blocks.BARRIER.defaultBlockState();
		for (int dx = -r - 1; dx <= r + 1; dx++) {
			for (int dz = -r - 1; dz <= r + 1; dz++) {
				double d = Math.sqrt(dx * dx + dz * dz);
				if (d > r + 1.5) continue;
				int x = a.x + dx;
				int z = a.z + dz;
				set(world, x, a.y - 2, z, bedrock);
				if (d > r + 0.5) {
					// rim: a low lit wall, then invisible barrier up to the ceiling
					set(world, x, a.y - 1, z, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
					set(world, x, a.y, z, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
					set(world, x, a.y + 1, z, ((dx + dz) & 3) == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : accent);
					for (int h = 2; h <= wallHeight; h++) set(world, x, a.y + h, z, barrier);
					continue;
				}
				set(world, x, a.y - 1, z, floorBlock(d, r, dx, dz, accent));
				if (ceiling) set(world, x, a.y + wallHeight, z, barrier);
			}
		}
	}

	private static BlockState floorBlock(double d, int r, int dx, int dz, BlockState accent) {
		if (d < 1.5) return Blocks.SEA_LANTERN.defaultBlockState();
		if (d < 3.5) return accent;
		if (Math.abs(d - r * 0.5) < 0.6 || d > r - 1.2) return accent;
		if ((dx == 0 || dz == 0) && d > 3.5) return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
		int band = (int) (d / 4);
		return (band & 1) == 0 ? Blocks.DEEPSLATE_TILES.defaultBlockState() : Blocks.DEEPSLATE_BRICKS.defaultBlockState();
	}

	/** Grass over dirt over stone, like the flat terrain crystal fights actually happen on. */
	private static BlockState pitLayer(int depth) {
		if (depth == 1) return Blocks.GRASS_BLOCK.defaultBlockState();
		if (depth <= 4) return Blocks.DIRT.defaultBlockState();
		return Blocks.STONE.defaultBlockState();
	}

	private static void buildCrystalPit(ServerLevel world, Arena a) {
		int r = a.radius;
		BlockState bedrock = Blocks.BEDROCK.defaultBlockState();
		for (int dx = -r - 1; dx <= r + 1; dx++) {
			for (int dz = -r - 1; dz <= r + 1; dz++) {
				int x = a.x + dx;
				int z = a.z + dz;
				boolean wall = Math.abs(dx) == r + 1 || Math.abs(dz) == r + 1;
				set(world, x, a.y - PIT_DEPTH - 1, z, bedrock);
				if (wall) {
					for (int h = -PIT_DEPTH; h <= 3; h++) set(world, x, a.y + h, z, bedrock);
					set(world, x, a.y + 4, z, ((dx + dz) & 3) == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.CRYING_OBSIDIAN.defaultBlockState());
					for (int h = 5; h <= 40; h++) set(world, x, a.y + h, z, Blocks.BARRIER.defaultBlockState());
				} else {
					for (int depth = 1; depth <= PIT_DEPTH; depth++) set(world, x, a.y - depth, z, pitLayer(depth));
					set(world, x, a.y + 40, z, Blocks.BARRIER.defaultBlockState());
				}
			}
		}
	}

	private static void buildTakeoffPad(ServerLevel world, Arena a) {
		BlockPos pad = BlockPos.containing(a.playerSpawn()).below();
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = -1; dz <= 1; dz++)
				set(world, pad.getX() + dx, pad.getY(), pad.getZ() + dz, (dx == 0 && dz == 0) ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.CONCRETE.white().defaultBlockState());
	}

	/** Puts an arena back to its clean state between rounds: player-placed blocks, crystals, drops. */
	public static void reset(ServerLevel world, Arena a) {
		int r = a.radius;
		int top = a.square ? 39 : 12;
		BlockState air = Blocks.AIR.defaultBlockState();
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				if (!a.square && dx * dx + dz * dz > (r + 0.5) * (r + 0.5)) continue;
				for (int h = 0; h <= top; h++) {
					BlockPos pos = new BlockPos(a.x + dx, a.y + h, a.z + dz);
					if (!world.getBlockState(pos).isAir()) world.setBlock(pos, air, FLAGS);
				}
				if (a.square) {
					// fill the craters back in
					for (int depth = 1; depth <= PIT_DEPTH; depth++) {
						BlockPos pos = new BlockPos(a.x + dx, a.y - depth, a.z + dz);
						BlockState want = pitLayer(depth);
						if (world.getBlockState(pos) != want) world.setBlock(pos, want, FLAGS);
					}
				}
			}
		}
		clearLooseEntities(world, a);
	}

	public static void clearLooseEntities(ServerLevel world, Arena a) {
		AABB box = new AABB(a.x - a.radius - 2, a.y - 4, a.z - a.radius - 2, a.x + a.radius + 3, a.y + 130, a.z + a.radius + 3);
		List<Entity> loose = world.getEntitiesOfClass(Entity.class, box, e -> !(e instanceof Player));
		for (Entity e : loose) e.discard();
	}
}
