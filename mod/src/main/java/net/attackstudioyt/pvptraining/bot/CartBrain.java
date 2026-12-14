package net.attackstudioyt.pvptraining.bot;

import net.attackstudioyt.pvptraining.world.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Cart PvP. Between carts it sword-fights; when it has an opening it carts the way players do:
 * rail beside the opponent, TNT minecart on the rail, then a burning arrow. A TNT minecart goes
 * off instantly when a burning projectile hits it, and the faster the arrow the bigger the blast.
 * <p>
 * In X-Bow mode the arrow comes from a loaded crossbow instead. Crossbows cannot have Flame, so
 * the bot does what players do: lights a fire in front of the cart and shoots through it.
 */
public class CartBrain extends BotBrain {
	private enum Step { NONE, DRAW, WAIT, RELOAD }

	private final boolean crossbow;
	private Step step = Step.NONE;
	private int stepTicks;
	private int nextCartAt;
	private MinecartTNT cart;
	private BlockPos firePos;
	private int critTicks = -1;

	public CartBrain(BotPlayer bot, Arena arena, Skill skill, LivingEntity target, boolean crossbow) {
		super(bot, arena, skill, target);
		this.crossbow = crossbow;
		this.nextCartAt = 40;
	}

	@Override
	public void reset() {
		super.reset();
		step = Step.NONE;
		cart = null;
		firePos = null;
		critTicks = -1;
		nextCartAt = age + 40;
	}

	@Override
	protected void think() {
		if (target == null || !target.isAlive()) {
			bot.stopMoving();
			return;
		}
		if (step != Step.NONE) {
			tickCart();
			return;
		}
		if (bot.onGround() && distanceToTarget() > 5 && eatIfNeeded()) return;
		if (crossbow && needsReload() && distanceToTarget() > 4.5) {
			beginReload();
			return;
		}
		if (age >= nextCartAt && bot.onGround() && startCart()) return;
		melee();
	}

	/* ------------------------------------------------------------------ melee */

	private void melee() {
		bot.select(Items.DIAMOND_SWORD);
		faceTarget();
		// Stay at the edge of sword range: close enough to threaten, far enough to cart safely.
		approach(3.1, true);
		float charge = bot.getAttackStrengthScale(0.5F);
		if (critTicks < 0 && bot.onGround() && distanceToTarget() < 3.6 && charge > 0.55F && charge < 0.9F && random.nextFloat() < skill.critChance() * 0.2F) {
			bot.inJump = true;
			critTicks = 0;
			return;
		}
		if (critTicks >= 0) {
			critTicks++;
			bot.inJump = false;
			if (bot.getDeltaMovement().y < -0.08 && !bot.onGround() && charge >= 0.95F && inReach(3.0)) {
				bot.setSprinting(false);
				bot.hit(target);
				critTicks = -1;
			} else if (critTicks > 16 || (bot.onGround() && critTicks > 3)) critTicks = -1;
			return;
		}
		if (charge >= 0.95F && inReach(3.0) && canSee(target.getEyePosition())) bot.hit(target);
	}

	/* ------------------------------------------------------------------- carts */

	private boolean startCart() {
		double dist = distanceToTarget();
		if (dist < 3.0 || dist > 7.5 || !canSee(target.getEyePosition())) return false;
		if (find(Items.RAIL) < 0 || find(Items.TNT_MINECART) < 0) return false;
		if (crossbow ? !hasLoadedCrossbow() && find(Items.BOW) < 0 : find(Items.BOW) < 0) return false;
		ServerLevel world = (ServerLevel) bot.level();
		BlockPos spot = bestRailSpot(world);
		if (spot == null) return false;

		// rail, then cart: the same two clicks a player makes
		consume(Items.RAIL);
		world.setBlockAndUpdate(spot, Blocks.RAIL.defaultBlockState());
		world.playSound(null, spot, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1, 1);
		ItemStack cartStack = new ItemStack(Items.TNT_MINECART);
		consume(Items.TNT_MINECART);
		cart = AbstractMinecart.createMinecart(world, spot.getX() + 0.5, spot.getY() + 0.0625, spot.getZ() + 0.5, EntityTypes.TNT_MINECART, EntitySpawnReason.DISPENSER, cartStack, bot);
		if (cart == null) return false;
		world.addFreshEntity(cart);
		bot.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		bot.stopMoving();

		firePos = null;
		boolean useCrossbow = crossbow && hasLoadedCrossbow() && lightFire(world, spot);
		if (useCrossbow) {
			selectLoadedCrossbow();
			stepTicks = -2 - skill.reactionTicks() / 2; // a beat to line the shot up through the fire
		} else {
			bot.select(Items.BOW);
			bot.use(InteractionHand.MAIN_HAND);
			stepTicks = 0;
		}
		step = Step.DRAW;
		return true;
	}

	private void tickCart() {
		stepTicks++;
		bot.inForward = 0;
		bot.inStrafe = 0;
		bot.setSprinting(false);
		switch (step) {
			case DRAW -> {
				if (cart == null || cart.isRemoved()) {
					finishCart();
					return;
				}
				bot.lookAt(cart.position().add(0, 0.35, 0), 180);
				// back-pedal while lining the shot up: every block of distance is blast damage saved
				if (bot.position().distanceTo(cart.position()) < 5.5 && arena.distanceToEdge(bot.position()) > 2) bot.inForward = -1;
				if (bot.holding(Items.CROSSBOW)) {
					if (stepTicks >= 0) {
						bot.use(InteractionHand.MAIN_HAND); // a loaded crossbow fires the moment it is used
						step = Step.WAIT;
						stepTicks = 0;
					}
					return;
				}
				// Bow: better players use a short draw, it is faster and a point-blank cart needs no more.
				int draw = 6 + Math.round((1 - skill.t) * 12);
				if (stepTicks >= draw) {
					bot.releaseUsingItem();
					step = Step.WAIT;
					stepTicks = 0;
				}
			}
			case WAIT -> {
				if (cart == null || cart.isRemoved() || stepTicks > 25) finishCart();
			}
			case RELOAD -> {
				faceTarget();
				bot.inForward = distanceToTarget() < 6 ? -1 : 0;
				stayInArena();
				if (stepTicks >= 28) {
					bot.releaseUsingItem();
					step = Step.NONE;
				}
			}
			default -> finishCart();
		}
	}

	private void finishCart() {
		// A cart that never went off is a gift to the opponent: take it back.
		if (cart != null && !cart.isRemoved() && !cart.isPrimed()) cart.discard();
		if (firePos != null && bot.level().getBlockState(firePos).is(Blocks.FIRE)) bot.level().removeBlock(firePos, false);
		cart = null;
		firePos = null;
		bot.stopUsingItem();
		step = Step.NONE;
		nextCartAt = age + 30 + Math.round((1 - skill.t) * 90) + random.nextInt(20);
	}

	/**
	 * A spot beside the opponent that takes a rail, is far enough from the bot to be safe, and
	 * that the bot can shoot without the opponent standing in the line of fire.
	 */
	private BlockPos bestRailSpot(ServerLevel world) {
		BlockPos feet = target.blockPosition();
		Vec3 eye = bot.getEyePosition();
		BlockPos best = null;
		double bestScore = -99;
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				for (int dy = -1; dy <= 1; dy++) {
					BlockPos pos = feet.offset(dx, dy, dz);
					if (!world.isEmptyBlock(pos) || !world.getBlockState(pos.below()).isRedstoneConductor(world, pos.below())) continue;
					if (arena.distanceToEdge(Vec3.atCenterOf(pos)) < 1) continue;
					if (!world.getEntitiesOfClass(Entity.class, new AABB(pos)).isEmpty()) continue;
					Vec3 centre = new Vec3(pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() + 0.5);
					double toBot = eye.distanceTo(centre);
					if (toBot > 9 || toBot < 3.4) continue;
					if (target.getBoundingBox().inflate(0.35).clip(eye, centre).isPresent()) continue;
					if (!canSee(centre)) continue;
					double toTarget = target.position().distanceTo(centre);
					double score = -toTarget * 2 + toBot * skill.selfDamageWeight();
					if (score > bestScore) {
						bestScore = score;
						best = pos;
					}
				}
			}
		}
		return best;
	}

	/** Lights the block in front of the cart, on the bot's side, so the bolt crosses it. */
	private boolean lightFire(ServerLevel world, BlockPos rail) {
		Vec3 toBot = bot.position().subtract(Vec3.atCenterOf(rail)).multiply(1, 0, 1);
		if (toBot.lengthSqr() < 0.01) return false;
		Vec3 dir = toBot.normalize();
		BlockPos pos = BlockPos.containing(rail.getX() + 0.5 + dir.x * 1.2, rail.getY(), rail.getZ() + 0.5 + dir.z * 1.2);
		if (pos.equals(rail) || !world.isEmptyBlock(pos) || !world.getBlockState(pos.below()).isRedstoneConductor(world, pos.below())) return false;
		if (find(Items.FLINT_AND_STEEL) < 0) return false;
		world.setBlockAndUpdate(pos, Blocks.FIRE.defaultBlockState());
		world.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1, 1);
		firePos = pos;
		return true;
	}

	/* --------------------------------------------------------------- crossbow */

	private boolean hasLoadedCrossbow() {
		for (int i = 0; i < 9; i++) {
			ItemStack s = bot.getInventory().getItem(i);
			if (s.is(Items.CROSSBOW) && CrossbowItem.isCharged(s)) return true;
		}
		return false;
	}

	private void selectLoadedCrossbow() {
		for (int i = 0; i < 9; i++) {
			ItemStack s = bot.getInventory().getItem(i);
			if (s.is(Items.CROSSBOW) && CrossbowItem.isCharged(s)) {
				bot.getInventory().setSelectedSlot(i);
				return;
			}
		}
	}

	private boolean needsReload() {
		return bot.hotbarSlot(Items.CROSSBOW) >= 0 && !hasLoadedCrossbow() && find(Items.ARROW) >= 0;
	}

	private void beginReload() {
		bot.select(Items.CROSSBOW);
		bot.use(InteractionHand.MAIN_HAND);
		step = Step.RELOAD;
		stepTicks = 0;
	}

	/* -------------------------------------------------------------- inventory */

	private int find(Item item) {
		for (int i = 0; i < bot.getInventory().getContainerSize(); i++) if (bot.getInventory().getItem(i).is(item)) return i;
		return -1;
	}

	private void consume(Item item) {
		int slot = find(item);
		if (slot >= 0) bot.getInventory().getItem(slot).shrink(1);
	}
}
