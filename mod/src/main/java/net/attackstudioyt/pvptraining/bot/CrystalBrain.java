package net.attackstudioyt.pvptraining.bot;

import java.util.List;
import net.attackstudioyt.pvptraining.world.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Crystal PvP on real, breakable ground. The bot plays the kit the way a player does:
 * obsidian then crystal then hit, respawn anchors for burst, a totem always in the off
 * hand, pearls to chase or to get out, and it punishes a popped totem immediately.
 * Speed and judgement scale with {@link Skill}.
 */
public class CrystalBrain extends BotBrain {
	private enum Anchor { NONE, PLACED, CHARGED }

	private int nextActionAt;
	private EndCrystal pending;
	private int breakAt;
	private BlockPos obsidianReady;

	private Anchor anchor = Anchor.NONE;
	private BlockPos anchorPos;
	private int anchorStepAt;
	private int anchorHolds;

	private int retotemAt = -1;
	private boolean hadTotem = true;
	private boolean targetHadTotem = true;
	private int targetPoppedAt = -9999;
	private int nextPearlAt;
	private int nextHitCrystalAt;
	private int comboUntil;
	private int pearlAimTicks;
	private Vec3 pearlAim;

	/** Totems this bot has popped since the round began. */
	public int pops;

	public CrystalBrain(BotPlayer bot, Arena arena, Skill skill, LivingEntity target) {
		super(bot, arena, skill, target);
	}

	@Override
	public void reset() {
		super.reset();
		pending = null;
		obsidianReady = null;
		anchor = Anchor.NONE;
		retotemAt = -1;
		hadTotem = true;
		targetHadTotem = true;
		targetPoppedAt = -9999;
		pearlAimTicks = 0;
		nextActionAt = age + 20;
		nextPearlAt = age + 60;
		nextHitCrystalAt = age + 40;
		comboUntil = 0;
	}

	@Override
	protected void think() {
		if (target == null || !target.isAlive()) {
			bot.stopMoving();
			return;
		}
		ServerLevel world = (ServerLevel) bot.level();
		tickTotem();
		watchTarget();
		if (tickPearl()) return;

		boolean noTotemsLeft = !bot.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && !hasSpare(Items.TOTEM_OF_UNDYING);
		boolean hurt = bot.getHealth() + bot.getAbsorptionAmount() <= skill.eatBelow();

		// Out of totems and low: get out first, heal second.
		if (noTotemsLeft && hurt && distanceToTarget() < 9 && throwPearl(escapePoint())) return;
		if (bot.onGround() && (distanceToTarget() > 5 || noTotemsLeft) && eatIfNeeded()) return;
		// The trainee pearled or ran: close the gap the same way.
		if (distanceToTarget() > 13 && bot.onGround() && throwPearl(target.position())) return;

		faceTarget();
		// Normally it fights from crystal range; when a hit-crystal is due it steps in to sword range.
		boolean wantsHit = age >= nextHitCrystalAt && skill.difficulty >= 3;
		approach(wantsHit ? 2.4 : 4.0, distanceToTarget() > 7 || wantsHit);
		dodgeBlasts(world);

		if (pending != null && (pending.isRemoved() || !pending.isAlive())) pending = null;
		if (tickAnchor(world)) return;

		if (pending != null && age >= breakAt) {
			pop(pending);
			pending = null;
			return;
		}
		if (pending == null && age % 2 == 0) {
			EndCrystal best = bestExistingCrystal(world);
			if (best != null) {
				pop(best);
				return;
			}
		}
		if (pending == null && wantsHit && tryHitCrystal()) return;
		if (pending != null || age < nextActionAt) return;

		// The moment a totem pops is the moment to hit again: skip the usual pacing.
		boolean punish = age - targetPoppedAt < 16 || age < comboUntil;

		if (obsidianReady != null) {
			BlockPos base = obsidianReady;
			obsidianReady = null;
			if (canHoldCrystal(world, base) && score(crystalPos(base), 6) > 4) {
				placeCrystal(world, base, punish);
				return;
			}
		}
		BlockPos direct = bestCrystalBase(world, false);
		if (direct != null) {
			placeCrystal(world, direct, punish);
			return;
		}
		boolean wantAnchor = punish || random.nextFloat() < 0.3F + skill.t * 0.25F;
		if (wantAnchor && startAnchor(world)) return;
		BlockPos needsObsidian = bestCrystalBase(world, true);
		if (needsObsidian != null && placeBlock(world, needsObsidian, Items.OBSIDIAN, Blocks.OBSIDIAN.defaultBlockState())) {
			obsidianReady = needsObsidian;
			nextActionAt = age + (punish ? 1 : Math.max(1, skill.crystalPlaceDelay() / 2));
			return;
		}
		if (startAnchor(world)) return;

		if (distanceToTarget() < 3.2 && bot.getAttackStrengthScale(0.5F) > 0.95F && inReach(3.0)) {
			bot.select(Items.NETHERITE_SWORD);
			bot.hit(target);
		}
	}

	/**
	 * Hit-crystal: a sprint hit pops the trainee off the ground, then obsidian and a crystal go
	 * in underneath while they are still in the air. An airborne player has nothing between the
	 * blast and their legs, so the same crystal hurts far more than it would on the ground.
	 */
	private boolean tryHitCrystal() {
		if (!target.onGround() || distanceToTarget() > 3.1 || !inReach(3.0)) return false;
		if (bot.getAttackStrengthScale(0.5F) < 0.95F || !canSee(target.getEyePosition())) return false;
		bot.select(Items.NETHERITE_SWORD);
		bot.setSprinting(true);
		bot.hit(target);
		comboUntil = age + 12;
		nextActionAt = age + 1 + skill.reactionTicks() / 3;
		nextHitCrystalAt = age + 30 + Math.round((1 - skill.t) * 90) + random.nextInt(20);
		return true;
	}

	/* ------------------------------------------------------------ awareness */

	private void tickTotem() {
		boolean has = bot.getOffhandItem().is(Items.TOTEM_OF_UNDYING);
		if (hadTotem && !has) {
			pops++;
			retotemAt = age + skill.retotemDelay();
		}
		hadTotem = has;
		if (!has && retotemAt >= 0 && age >= retotemAt) {
			int slot = find(Items.TOTEM_OF_UNDYING);
			if (slot >= 0) {
				bot.setItemSlot(EquipmentSlot.OFFHAND, bot.getInventory().getItem(slot).copy());
				bot.getInventory().setItem(slot, ItemStack.EMPTY);
				hadTotem = true;
			}
			retotemAt = -1;
		}
	}

	private void watchTarget() {
		boolean has = target.getOffhandItem().is(Items.TOTEM_OF_UNDYING) || target.getMainHandItem().is(Items.TOTEM_OF_UNDYING);
		if (targetHadTotem && !has) targetPoppedAt = age + Math.min(skill.reactionTicks(), 6);
		targetHadTotem = has;
	}

	/** Steps away from a blast that is about to hurt the bot more than the trainee. */
	private void dodgeBlasts(ServerLevel world) {
		if (skill.difficulty < 3) return;
		Vec3 threat = null;
		for (EndCrystal c : world.getEntitiesOfClass(EndCrystal.class, bot.getBoundingBox().inflate(3.4), e -> e.isAlive() && e != pending)) {
			if (blastDamage(c.position(), bot, 6) > blastDamage(c.position(), target, 6)) threat = c.position();
		}
		if (threat == null) {
			BlockPos feet = bot.blockPosition();
			for (BlockPos p : BlockPos.betweenClosed(feet.offset(-2, -1, -2), feet.offset(2, 1, 2))) {
				BlockState s = world.getBlockState(p);
				if (s.is(Blocks.RESPAWN_ANCHOR) && s.getValue(RespawnAnchorBlock.CHARGE) > 0 && !p.equals(anchorPos)) threat = Vec3.atCenterOf(p);
			}
		}
		if (threat == null) return;
		float yawAway = (float) (Mth.atan2(bot.getZ() - threat.z, bot.getX() - threat.x) * 180.0 / Math.PI) - 90.0F;
		double rad = Math.toRadians(Mth.wrapDegrees(yawAway - bot.getYRot()));
		bot.inForward = (float) Math.cos(rad);
		bot.inStrafe = (float) -Math.sin(rad);
		bot.setSprinting(true);
		stayInArena();
	}

	/* ---------------------------------------------------------------- pearls */

	private Vec3 escapePoint() {
		Vec3 away = bot.position().subtract(target.position()).multiply(1, 0, 1);
		if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
		Vec3 point = bot.position().add(away.normalize().scale(16));
		// stay inside the walls: pull the landing spot toward the middle if needed
		for (int i = 0; i < 6 && arena.distanceToEdge(point) < 3; i++) point = point.lerp(arena.center(), 0.3);
		return point;
	}

	private boolean throwPearl(Vec3 to) {
		if (age < nextPearlAt || bot.hotbarSlot(Items.ENDER_PEARL) < 0) return false;
		if (bot.getCooldowns().isOnCooldown(bot.getInventory().getItem(bot.hotbarSlot(Items.ENDER_PEARL)))) return false;
		pearlAim = to;
		pearlAimTicks = 1;
		nextPearlAt = age + 60 + Math.round((1 - skill.t) * 160);
		return true;
	}

	/** Holds the throw angle for a couple of ticks so the pearl leaves on the intended arc. */
	private boolean tickPearl() {
		if (pearlAimTicks == 0) return false;
		bot.stopMoving();
		bot.select(Items.ENDER_PEARL);
		Vec3 eye = bot.getEyePosition();
		double dx = pearlAim.x - eye.x;
		double dz = pearlAim.z - eye.z;
		double flat = Math.sqrt(dx * dx + dz * dz);
		double dy = pearlAim.y - eye.y;
		// pearl: 1.5 blocks/tick, 0.03 gravity. Small-angle ballistic solution plus the height difference.
		double lift = Math.toDegrees(0.5 * Math.asin(Mth.clamp(0.03 * flat / 2.25, -1, 1)));
		float yaw = (float) (Mth.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
		float pitch = (float) -(Math.toDegrees(Math.atan2(dy, Math.max(flat, 0.1))) + lift + 2);
		bot.look(yaw, pitch);
		if (++pearlAimTicks >= 3) {
			bot.use(InteractionHand.MAIN_HAND);
			pearlAimTicks = 0;
		}
		return true;
	}

	/* --------------------------------------------------------------- crystals */

	private static Vec3 crystalPos(BlockPos base) {
		return new Vec3(base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5);
	}

	private void placeCrystal(ServerLevel world, BlockPos base, boolean rushed) {
		if (!bot.select(Items.END_CRYSTAL) && !(refill(Items.END_CRYSTAL, 3) && bot.select(Items.END_CRYSTAL))) return;
		bot.lookAt(Vec3.atCenterOf(base).add(0, 0.5, 0), 180);
		bot.getMainHandItem().shrink(1);
		EndCrystal crystal = new EndCrystal(world, base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5);
		crystal.setShowBottom(false);
		world.addFreshEntity(crystal);
		bot.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		pending = crystal;
		breakAt = age + (rushed ? 1 : skill.crystalBreakDelay());
		nextActionAt = age + (rushed ? 2 : skill.crystalPlaceDelay() + random.nextInt(3));
	}

	private void pop(EndCrystal crystal) {
		bot.lookAt(crystal.position().add(0, 0.8, 0), 180);
		bot.hit(crystal);
	}

	/**
	 * Best block to stand a crystal on. With {@code needsObsidian} it looks for open ground
	 * beside the trainee where an obsidian block could go first.
	 */
	private BlockPos bestCrystalBase(ServerLevel world, boolean needsObsidian) {
		BlockPos around = target.blockPosition();
		BlockPos best = null;
		double bestScore = 8;
		for (int dx = -3; dx <= 3; dx++) {
			for (int dz = -3; dz <= 3; dz++) {
				for (int dy = -2; dy <= 1; dy++) {
					BlockPos base = around.offset(dx, dy, dz);
					if (needsObsidian ? !canTakeBlock(world, base, true) : !canHoldCrystal(world, base)) continue;
					Vec3 pos = crystalPos(base);
					if (bot.getEyePosition().distanceTo(pos) > 4.4) continue;
					double s = score(pos, 6);
					if (s > bestScore) {
						bestScore = s;
						best = base;
					}
				}
			}
		}
		return best;
	}

	private boolean canHoldCrystal(ServerLevel world, BlockPos base) {
		BlockState state = world.getBlockState(base);
		if (!state.is(Blocks.OBSIDIAN) && !state.is(Blocks.BEDROCK)) return false;
		if (!world.isEmptyBlock(base.above())) return false;
		AABB box = new AABB(base.getX(), base.getY() + 1, base.getZ(), base.getX() + 1, base.getY() + 3, base.getZ() + 1);
		return world.getEntitiesOfClass(Entity.class, box).isEmpty();
	}

	/** An empty block with something solid under it and nobody standing in it. */
	private boolean canTakeBlock(ServerLevel world, BlockPos pos, boolean needsRoomAbove) {
		if (!world.isEmptyBlock(pos) || world.isEmptyBlock(pos.below())) return false;
		if (needsRoomAbove && !world.isEmptyBlock(pos.above())) return false;
		if (arena.distanceToEdge(Vec3.atCenterOf(pos)) < 0.5) return false;
		return world.getEntitiesOfClass(Entity.class, new AABB(pos).inflate(0, needsRoomAbove ? 1 : 0, 0)).isEmpty();
	}

	private boolean placeBlock(ServerLevel world, BlockPos pos, Item item, BlockState state) {
		if (bot.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) > 4.5) return false;
		if (!bot.select(item) && !(refill(item, 4) && bot.select(item))) return false;
		bot.lookAt(Vec3.atCenterOf(pos), 180);
		bot.getMainHandItem().shrink(1);
		world.setBlockAndUpdate(pos, state);
		world.playSound(null, pos, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1, 0.8F);
		bot.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		return true;
	}

	private EndCrystal bestExistingCrystal(ServerLevel world) {
		List<EndCrystal> near = world.getEntitiesOfClass(EndCrystal.class, bot.getBoundingBox().inflate(4.5), e -> e.isAlive());
		EndCrystal best = null;
		double bestScore = 6;
		for (EndCrystal c : near) {
			// a crystal the trainee just placed is not "seen" until the bot's reaction time has passed
			if (c.tickCount < skill.crystalBreakDelay() + skill.reactionTicks()) continue;
			if (bot.getEyePosition().distanceTo(c.position().add(0, 0.8, 0)) > 4.2) continue;
			double s = score(c.position(), 6);
			if (s > bestScore) {
				bestScore = s;
				best = c;
			}
		}
		return best;
	}

	/* ---------------------------------------------------------------- anchors */

	private boolean startAnchor(ServerLevel world) {
		if (find(Items.RESPAWN_ANCHOR) < 0 || find(Items.GLOWSTONE) < 0) return false;
		BlockPos around = target.blockPosition();
		BlockPos best = null;
		double bestScore = 10;
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				for (int dy = -1; dy <= 1; dy++) {
					BlockPos pos = around.offset(dx, dy, dz);
					if (!canTakeBlock(world, pos, false)) continue;
					double s = score(Vec3.atCenterOf(pos), 5);
					if (s > bestScore) {
						bestScore = s;
						best = pos;
					}
				}
			}
		}
		if (best == null || !placeBlock(world, best, Items.RESPAWN_ANCHOR, Blocks.RESPAWN_ANCHOR.defaultBlockState())) return false;
		anchor = Anchor.PLACED;
		anchorHolds = 0;
		anchorPos = best;
		anchorStepAt = age + Math.max(1, skill.crystalBreakDelay());
		return true;
	}

	/** Place, charge with glowstone, detonate: the same three clicks a player makes. */
	private boolean tickAnchor(ServerLevel world) {
		if (anchor == Anchor.NONE) return false;
		if (!world.getBlockState(anchorPos).is(Blocks.RESPAWN_ANCHOR)) {
			anchor = Anchor.NONE;
			anchorPos = null;
			return false;
		}
		if (age < anchorStepAt) return true;
		bot.lookAt(Vec3.atCenterOf(anchorPos), 180);
		if (anchor == Anchor.PLACED) {
			if (!bot.select(Items.GLOWSTONE) && !(refill(Items.GLOWSTONE, 2) && bot.select(Items.GLOWSTONE))) {
				anchor = Anchor.NONE;
				return false;
			}
			bot.getMainHandItem().shrink(1);
			world.setBlockAndUpdate(anchorPos, world.getBlockState(anchorPos).setValue(RespawnAnchorBlock.CHARGE, 1));
			world.playSound(null, anchorPos, SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.BLOCKS, 1, 1);
			bot.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
			anchor = Anchor.CHARGED;
			anchorStepAt = age + Math.max(1, skill.crystalBreakDelay());
			return true;
		}
		// Back out if the trainee moved and this would now cost the bot more than it deals.
		// It waits a moment for a better angle, then gives the anchor up rather than eat its own blast.
		if (score(Vec3.atCenterOf(anchorPos), 5) < 0 && skill.difficulty >= 5) {
			if (++anchorHolds > 8) {
				anchor = Anchor.NONE;
				anchorPos = null;
			} else anchorStepAt = age + 4;
			return false;
		}
		bot.select(Items.NETHERITE_SWORD);
		bot.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		BlockPos at = anchorPos;
		world.removeBlock(at, false);
		world.explode(bot, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 5.0F, true, Level.ExplosionInteraction.BLOCK);
		anchor = Anchor.NONE;
		anchorPos = null;
		nextActionAt = age + skill.crystalPlaceDelay();
		return true;
	}

	/* --------------------------------------------------------------- scoring */

	private double score(Vec3 blast, float power) {
		double toTarget = blastDamage(blast, target, power);
		double toSelf = blastDamage(blast, bot, power);
		boolean safe = bot.getOffhandItem().is(Items.TOTEM_OF_UNDYING) || toSelf * 0.3 < bot.getHealth() + bot.getAbsorptionAmount() - 3;
		if (!safe) return -1;
		// Only a Rookie takes a trade that hurts it more than the trainee.
		if (skill.difficulty >= 4 && toSelf > toTarget) return -1;
		// Better players care more about what a blast costs them, so they favour the far side of the target.
		return toTarget - toSelf * skill.selfDamageWeight();
	}

	/**
	 * Vanilla explosion curve before armour, including real line-of-sight exposure. Without
	 * exposure the bot happily bombs a trainee who is safe in a crater while it stands in the open.
	 */
	private static double blastDamage(Vec3 at, LivingEntity who, float power) {
		double reach = power * 2.0;
		double dist = Math.sqrt(who.distanceToSqr(at)) / reach;
		if (dist > 1) return 0;
		double impact = (1.0 - dist) * ServerExplosion.getSeenPercent(at, who);
		return (impact * impact + impact) / 2.0 * 7.0 * reach + 1.0;
	}

	/* -------------------------------------------------------------- inventory */

	private int find(Item item) {
		for (int i = 0; i < bot.getInventory().getContainerSize(); i++) if (bot.getInventory().getItem(i).is(item)) return i;
		return -1;
	}

	private boolean hasSpare(Item item) {
		return find(item) >= 0;
	}

	/** Moves a spare stack from the backpack into the given hotbar slot. */
	private boolean refill(Item item, int hotbarSlot) {
		for (int i = 9; i < bot.getInventory().getContainerSize(); i++) {
			ItemStack stack = bot.getInventory().getItem(i);
			if (!stack.is(item)) continue;
			bot.getInventory().setItem(hotbarSlot, stack.copy());
			bot.getInventory().setItem(i, ItemStack.EMPTY);
			return true;
		}
		return false;
	}
}
