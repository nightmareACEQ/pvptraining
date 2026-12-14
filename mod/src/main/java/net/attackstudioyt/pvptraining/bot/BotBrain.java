package net.attackstudioyt.pvptraining.bot;

import java.util.ArrayDeque;
import net.attackstudioyt.pvptraining.world.Arena;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Shared senses and motor skills. Subclasses decide what to do with them. */
public abstract class BotBrain {
	protected final BotPlayer bot;
	protected final Arena arena;
	protected final Skill skill;
	protected final RandomSource random = RandomSource.create();
	protected LivingEntity target;
	protected int age;
	/** While true the brain keeps the bot still (round countdowns). */
	public boolean frozen;

	private final ArrayDeque<Vec3> targetHistory = new ArrayDeque<>();
	private Vec3 aimNoise = Vec3.ZERO;
	private int strafeDir = 1;
	private int strafeTicks;
	private int eatTicks;

	protected BotBrain(BotPlayer bot, Arena arena, Skill skill, LivingEntity target) {
		this.bot = bot;
		this.arena = arena;
		this.skill = skill;
		this.target = target;
	}

	public final void tick() {
		age++;
		if (target != null) {
			targetHistory.addLast(target.position());
			while (targetHistory.size() > 14) targetHistory.removeFirst();
		}
		if (age % 7 == 0) {
			double spread = skill.aimErrorDegrees() / 22.0;
			aimNoise = new Vec3(random.nextGaussian() * spread, random.nextGaussian() * spread * 0.6, random.nextGaussian() * spread);
		}
		if (frozen) {
			bot.stopMoving();
			if (target != null) bot.lookAt(target.getEyePosition(), 20);
			return;
		}
		think();
	}

	protected abstract void think();

	public void onKilled(DamageSource source) {}

	/** Called by the session at the start of every round. */
	public void reset() {
		targetHistory.clear();
		eatTicks = 0;
		bot.stopMoving();
		bot.stopUsingItem();
	}

	/* ------------------------------------------------------------------ senses */

	/** Where the bot believes the target is: delayed by its reaction time, with aim error. */
	protected Vec3 perceivedTarget() {
		if (target == null) return bot.position();
		int delay = Math.min(skill.reactionTicks(), targetHistory.size() - 1);
		Vec3 seen = target.position();
		int i = targetHistory.size() - 1 - Math.max(delay, 0);
		int n = 0;
		for (Vec3 p : targetHistory) {
			if (n++ == i) {
				seen = p;
				break;
			}
		}
		return seen;
	}

	protected Vec3 aimPoint() {
		double dist = distanceToTarget();
		return perceivedTarget().add(0, target.getEyeHeight() * 0.85, 0).add(aimNoise.scale(Math.max(1.0, dist)));
	}

	protected double distanceToTarget() {
		return target == null ? 99 : bot.position().distanceTo(target.position());
	}

	protected double horizontalDistance(Vec3 to) {
		double dx = to.x - bot.getX();
		double dz = to.z - bot.getZ();
		return Math.sqrt(dx * dx + dz * dz);
	}

	protected boolean canSee(Vec3 point) {
		HitResult hit = bot.level().clip(new ClipContext(bot.getEyePosition(), point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, bot));
		return hit.getType() == HitResult.Type.MISS;
	}

	/** True when the target is inside melee reach and roughly under the crosshair. */
	protected boolean inReach(double reach) {
		if (target == null) return false;
		Vec3 eye = bot.getEyePosition();
		Vec3 closest = new Vec3(
			Mth.clamp(eye.x, target.getBoundingBox().minX, target.getBoundingBox().maxX),
			Mth.clamp(eye.y, target.getBoundingBox().minY, target.getBoundingBox().maxY),
			Mth.clamp(eye.z, target.getBoundingBox().minZ, target.getBoundingBox().maxZ));
		if (eye.distanceTo(closest) > reach) return false;
		Vec3 toTarget = closest.subtract(eye).normalize();
		return bot.getViewVector(1.0F).dot(toTarget) > 0.93 || eye.distanceTo(closest) < 1.0;
	}

	/* ------------------------------------------------------------------- motor */

	protected float faceTarget() {
		return bot.lookAt(aimPoint(), skill.turnSpeed());
	}

	/** Walks where the bot is looking, circling the target once close. */
	protected void approach(double holdDistance, boolean sprint) {
		double dist = distanceToTarget();
		if (--strafeTicks <= 0) {
			strafeDir = random.nextBoolean() ? 1 : -1;
			strafeTicks = 12 + random.nextInt(28);
		}
		if (dist > holdDistance + 0.6) {
			bot.inForward = 1;
			bot.inStrafe = dist < 7 ? strafeDir * skill.strafeAmount() * 0.6F : 0;
			bot.setSprinting(sprint);
		} else if (dist < holdDistance - 0.9) {
			bot.inForward = -0.8F;
			bot.inStrafe = strafeDir * skill.strafeAmount();
			bot.setSprinting(false);
		} else {
			bot.inForward = 0.25F;
			bot.inStrafe = strafeDir * skill.strafeAmount();
			bot.setSprinting(false);
		}
		// Blasts leave craters and ledges: hop out of them instead of walking into the wall.
		bot.inJump = bot.horizontalCollision && bot.onGround();
		stayInArena();
	}

	/** Overrides the inputs with a push back toward the middle when the bot drifts to the wall. */
	protected void stayInArena() {
		if (arena.distanceToEdge(bot.position()) > 3.5) return;
		Vec3 home = arena.center();
		float yawToHome = (float) (Mth.atan2(home.z - bot.getZ(), home.x - bot.getX()) * 180.0 / Math.PI) - 90.0F;
		float diff = Mth.wrapDegrees(yawToHome - bot.getYRot());
		// Translate "toward home" into forward/strafe relative to where the bot is facing.
		double rad = Math.toRadians(diff);
		bot.inForward = (float) Math.cos(rad);
		bot.inStrafe = (float) -Math.sin(rad);
	}

	/** Backs off and eats a golden apple. Returns true while it owns the tick. */
	protected boolean eatIfNeeded() {
		boolean hungry = bot.getHealth() + bot.getAbsorptionAmount() <= skill.eatBelow();
		if (eatTicks == 0 && (!hungry || bot.hotbarSlot(Items.GOLDEN_APPLE) < 0)) return false;
		if (eatTicks == 0) {
			bot.select(Items.GOLDEN_APPLE);
			bot.use(InteractionHand.MAIN_HAND);
			eatTicks = 1;
		}
		eatTicks++;
		faceTarget();
		bot.inForward = distanceToTarget() < 6 ? -1 : 0;
		bot.inStrafe = strafeDir;
		bot.setSprinting(false);
		stayInArena();
		if (!bot.isUsingItem() || eatTicks > 40) {
			eatTicks = 0;
			bot.stopUsingItem();
		}
		return eatTicks != 0;
	}
}
