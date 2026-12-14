package net.attackstudioyt.pvptraining.bot;

import com.mojang.authlib.GameProfile;
import java.util.Set;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket;
import net.minecraft.network.protocol.game.ClientboundRotateHeadPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * A server-side player with no client behind it. Vanilla only moves players in
 * response to their own packets, so the bot drives itself: inputs are written by
 * a {@link BotBrain} and applied here every tick.
 */
public class BotPlayer extends ServerPlayer {
	public float inForward;
	public float inStrafe;
	public boolean inJump;
	public boolean inSneak;
	public BotBrain brain;

	private final MinecraftServer srv;
	private boolean removedByUs;
	private Vec3 knockback;

	private BotPlayer(MinecraftServer server, ServerLevel world, GameProfile profile) {
		super(server, world, profile, ClientInformation.createDefault());
		this.srv = server;
	}

	/** Server thread only. */
	public static BotPlayer spawn(MinecraftServer server, ServerLevel world, String name, Vec3 pos, float yaw) {
		GameProfile profile = new GameProfile(UUIDUtil.createOfflinePlayerUUID("pvpt:" + name), name);
		ServerPlayer stale = server.getPlayerList().getPlayer(profile.id());
		if (stale instanceof BotPlayer old) old.remove();

		BotPlayer bot = new BotPlayer(server, world, profile);
		bot.snapTo(pos.x, pos.y, pos.z, yaw, 0);
		FakeClientConnection connection = new FakeClientConnection();
		CommonListenerCookie data = new CommonListenerCookie(profile, 0, bot.clientInformation(), false);
		server.getPlayerList().placeNewPlayer(connection, bot, data);
		new FakeNetHandler(server, connection, bot, data);
		// Without this the bot sits in a 60 tick "still loading" window where it cannot be hurt.
		bot.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		bot.teleportTo(world, pos.x, pos.y, pos.z, Set.of(), yaw, 0, true);
		bot.setHealth(20.0F);
		bot.getAttribute(Attributes.STEP_HEIGHT).setBaseValue(0.6);
		bot.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
		bot.entityData.set(DATA_PLAYER_MODE_CUSTOMISATION, (byte) 0x7f);
		server.getPlayerList().broadcastAll(new ClientboundRotateHeadPacket(bot, (byte) (bot.yHeadRot * 256 / 360)), world.dimension());
		server.getPlayerList().broadcastAll(ClientboundEntityPositionSyncPacket.of(bot), world.dimension());
		return bot;
	}

	public void remove() {
		if (removedByUs) return;
		removedByUs = true;
		brain = null;
		getInventory().clearContent();
		connection.onDisconnect(new DisconnectionDetails(Component.literal("Training finished")));
	}

	public boolean isGone() {
		return removedByUs || isRemoved();
	}

	@Override
	public void tick() {
		if (removedByUs) return;
		if (srv.getTickCount() % 10 == 0) {
			connection.resetPosition();
			level().getChunkSource().move(this);
		}
		if (knockback != null) {
			setDeltaMovement(knockback);
			knockback = null;
		}
		if (brain != null) brain.tick();
		setShiftKeyDown(inSneak);
		float scale = inSneak ? 0.3F : 1.0F;
		zza = inForward * scale;
		xxa = inStrafe * scale;
		setJumping(inJump);
		Vec3 before = position();
		super.tick();
		doTick();
		// Entity.move only tracks falls for the side that owns the movement, which is never
		// the server for a player. Without this the bot could not crit, smash or take fall damage.
		Vec3 moved = position().subtract(before);
		doCheckFallDamage(moved.x, moved.y, moved.z, onGround());
	}

	/* ---------------------------------------------------------------- controls */

	public void stopMoving() {
		inForward = 0;
		inStrafe = 0;
		inJump = false;
		inSneak = false;
		setSprinting(false);
	}

	public void look(float yaw, float pitch) {
		setYRot(Mth.wrapDegrees(yaw));
		setXRot(Mth.clamp(pitch, -90, 90));
		setYHeadRot(getYRot());
	}

	/** Turns toward a point, limited to maxTurn degrees this tick. Returns the remaining yaw error. */
	public float lookAt(Vec3 target, float maxTurn) {
		Vec3 eye = getEyePosition();
		double dx = target.x - eye.x;
		double dy = target.y - eye.y;
		double dz = target.z - eye.z;
		double horizontal = Math.sqrt(dx * dx + dz * dz);
		float wantYaw = (float) (Mth.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
		float wantPitch = (float) -(Mth.atan2(dy, horizontal) * 180.0 / Math.PI);
		float dYaw = Mth.wrapDegrees(wantYaw - getYRot());
		float dPitch = wantPitch - getXRot();
		look(getYRot() + Mth.clamp(dYaw, -maxTurn, maxTurn), getXRot() + Mth.clamp(dPitch, -maxTurn, maxTurn));
		return Math.abs(Mth.wrapDegrees(wantYaw - getYRot()));
	}

	public void hit(Entity target) {
		attack(target);
		swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, true);
		resetAttackStrengthTicker();
		resetLastActionTime();
	}

	public boolean use(InteractionHand hand) {
		resetLastActionTime();
		return gameMode.useItem(this, level(), getItemInHand(hand), hand).consumesAction();
	}

	/** Jab with a spear, exactly what vanilla does for the STAB player action. */
	public boolean stab() {
		ItemStack stack = getMainHandItem();
		PiercingWeapon piercing = stack.get(DataComponents.PIERCING_WEAPON);
		if (piercing == null) return false;
		piercing.attack(this, EquipmentSlot.MAINHAND);
		resetAttackStrengthTicker();
		resetLastActionTime();
		return true;
	}

	/** Hotbar slot holding the item, or -1. */
	public int hotbarSlot(Item item) {
		for (int i = 0; i < 9; i++) if (getInventory().getItem(i).is(item)) return i;
		return -1;
	}

	public boolean select(Item item) {
		int slot = hotbarSlot(item);
		if (slot < 0) return false;
		getInventory().setSelectedSlot(slot);
		return true;
	}

	public boolean holding(Item item) {
		return getMainHandItem().is(item);
	}

	/** Swaps whatever is in the chest slot with the first inventory stack of the given item. */
	public boolean wearFromInventory(Item item) {
		if (getItemBySlot(EquipmentSlot.CHEST).is(item)) return true;
		for (int i = 0; i < getInventory().getContainerSize(); i++) {
			ItemStack stack = getInventory().getItem(i);
			if (!stack.is(item)) continue;
			ItemStack worn = getItemBySlot(EquipmentSlot.CHEST).copy();
			setItemSlot(EquipmentSlot.CHEST, stack.copy());
			getInventory().setItem(i, worn);
			return true;
		}
		return false;
	}

	/* --------------------------------------------------------------- knockback */

	/**
	 * When a player hits another player, vanilla ships the knockback to the victim's client and
	 * then puts the victim's server-side velocity back, because a real client moves itself. A bot
	 * has no client, so every hit would be swallowed. Remember the knockback here and re-apply it
	 * at the start of the next tick, after that rollback. Deliberately not a mixin: other bot mods
	 * (HeroBot, Carpet) already redirect that spot in PlayerEntity and two redirects cannot coexist.
	 */
	@Override
	public void knockback(double strength, double x, double z, DamageSource source, float damage, boolean comesFromEffect) {
		super.knockback(strength, x, z, source, damage, comesFromEffect);
		knockback = getDeltaMovement();
	}

	/* ------------------------------------------------------------------- death */

	// Sessions end rounds before a bot can really die; this is the safety net so a
	// stray death never drops a kit on the floor or kicks the fake connection.
	@Override
	public void die(DamageSource source) {
		setHealth(getMaxHealth());
		if (brain != null) brain.onKilled(source);
	}

	@Override public String getIpAddress() { return "127.0.0.1"; }
	@Override public boolean allowsListing() { return false; }
}
