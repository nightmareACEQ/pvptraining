package net.attackstudioyt.pvptraining.bot;

import net.attackstudioyt.pvptraining.world.Arena;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** A target for drills. It never fights back: it stands, or wanders like a player dodging. */
public class DummyBrain extends BotBrain {
	public enum Style { STILL, WANDER }

	private final Style style;
	private final boolean holdsTotem;
	private Vec3 waypoint;
	private int waypointTicks;
	private int retotemIn = -1;
	/** Totems popped since the brain was created. */
	public int pops;

	public DummyBrain(BotPlayer bot, Arena arena, LivingEntity target, Style style, boolean holdsTotem) {
		super(bot, arena, new Skill(5), target);
		this.style = style;
		this.holdsTotem = holdsTotem;
		if (holdsTotem) bot.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
	}

	@Override
	protected void think() {
		// Drill dummies are punching bags: keep them topped up so every hit is measured the same way.
		// The totem dummy is the exception: it has to be able to drop low enough to pop.
		if (holdsTotem) tickTotem();
		else if (bot.getHealth() < bot.getMaxHealth() && bot.hurtTime == 0) bot.setHealth(bot.getMaxHealth());

		if (style == Style.STILL) {
			bot.stopMoving();
			if (target != null) bot.lookAt(target.getEyePosition(), 12);
			// drift back to the spot if knocked away
			Vec3 home = arena.botSpawn();
			if (horizontalDistance(home) > 1.5 && bot.onGround()) walkTo(home, false);
			return;
		}

		if (waypoint == null || --waypointTicks <= 0 || horizontalDistance(waypoint) < 1.2) {
			waypoint = arena.randomPoint(random, 6);
			waypointTicks = 40 + random.nextInt(60);
		}
		walkTo(waypoint, true);
		bot.inJump = bot.onGround() && random.nextInt(34) == 0;
	}

	private void walkTo(Vec3 point, boolean sprint) {
		float yaw = (float) (Mth.atan2(point.z - bot.getZ(), point.x - bot.getX()) * 180.0 / Math.PI) - 90.0F;
		float diff = Mth.wrapDegrees(yaw - bot.getYRot());
		bot.look(bot.getYRot() + Mth.clamp(diff, -18, 18), 0);
		bot.inForward = 1;
		bot.inStrafe = 0;
		bot.setSprinting(sprint);
	}

	private void tickTotem() {
		boolean has = bot.getOffhandItem().is(Items.TOTEM_OF_UNDYING);
		if (!has && retotemIn < 0) {
			pops++;
			retotemIn = 6;
		}
		if (retotemIn >= 0 && --retotemIn < 0) bot.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
	}
}
