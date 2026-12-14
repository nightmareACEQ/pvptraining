package net.attackstudioyt.pvptraining;

import java.util.List;
import net.attackstudioyt.pvptraining.bot.BotPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * The four kits. Mace follows the common tier-list layout: elytra but no rockets.
 * Spear swaps the elytra for a Lunge III spear. Elytra + Mace adds rockets.
 */
public final class Kits {
	private Kits() {}

	/** Hands out gear for a mode: the trainee's saved kit if they made one, else the standard kit. */
	public static void give(ServerPlayer player, String mode) {
		give(player, mode, true);
	}

	/** @param allowCustom false forces the standard kit (bots, and /kit edit). */
	public static void give(ServerPlayer player, String mode, boolean allowCustom) {
		player.getInventory().clearContent();
		player.removeAllEffects();
		player.setHealth(player.getMaxHealth());
		player.setAbsorptionAmount(0);
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(20);
		player.setRemainingFireTicks(0);
		player.fallDistance = 0;
		player.clearFire();

		// Bots always fight with the standard kit so every tier stays comparable.
		boolean custom = allowCustom && !(player instanceof BotPlayer) && CustomKits.apply(player, mode, CustomKits.active(mode));
		if (!custom) {
			switch (mode) {
				case "crystal" -> crystal(player);
				case "sword" -> sword(player);
				case "cart" -> cart(player, false);
				case "xbow" -> cart(player, true);
				case "spear" -> mace(player, true, false);
				case "elytra_mace" -> mace(player, false, true);
				default -> mace(player, false, false);
			}
		}
		player.containerMenu.broadcastChanges();
		player.inventoryMenu.sendAllDataToRemote();
	}

	/** Keeps hunger from ever deciding a drill (Lunge needs more than 3 drumsticks). */
	public static void feed(ServerPlayer player) {
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(8);
	}

	private static void mace(ServerPlayer p, boolean spear, boolean rockets) {
		armor(p, false);
		var inv = p.getInventory();
		inv.setItem(0, ench(p, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5));
		inv.setItem(1, ench(p, Items.NETHERITE_AXE, Enchantments.SHARPNESS, 5));
		inv.setItem(2, rockets ? rocketStack() : new ItemStack(Items.ENDER_PEARL, 16));
		inv.setItem(3, new ItemStack(Items.GOLDEN_APPLE, 64));
		inv.setItem(4, new ItemStack(Items.WIND_CHARGE, 64));
		inv.setItem(5, spear ? ench(p, Items.NETHERITE_SPEAR, Enchantments.LUNGE, 3) : tough(new ItemStack(Items.ELYTRA)));
		inv.setItem(6, ench(p, Items.MACE, Enchantments.BREACH, 4));
		ItemStack density = ench(p, Items.MACE, Enchantments.DENSITY, 5);
		density.enchant(entry(p, Enchantments.WIND_BURST), 1);
		inv.setItem(7, density);
		inv.setItem(8, tough(new ItemStack(Items.SHIELD)));
		p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
		inv.setItem(9, new ItemStack(Items.WIND_CHARGE, 64));
		inv.setItem(10, new ItemStack(Items.GOLDEN_APPLE, 64));
		inv.setItem(11, new ItemStack(Items.ENDER_PEARL, 16));
		if (rockets) inv.setItem(12, rocketStack());
	}

	private static void crystal(ServerPlayer p) {
		armor(p, true);
		var inv = p.getInventory();
		inv.setItem(0, ench(p, Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5));
		inv.setItem(1, new ItemStack(Items.RESPAWN_ANCHOR, 64));
		inv.setItem(2, new ItemStack(Items.GLOWSTONE, 64));
		inv.setItem(3, new ItemStack(Items.END_CRYSTAL, 64));
		inv.setItem(4, new ItemStack(Items.OBSIDIAN, 64));
		inv.setItem(5, new ItemStack(Items.ENDER_PEARL, 16));
		inv.setItem(6, new ItemStack(Items.GOLDEN_APPLE, 64));
		inv.setItem(7, new ItemStack(Items.TOTEM_OF_UNDYING));
		inv.setItem(8, ench(p, Items.NETHERITE_PICKAXE, Enchantments.EFFICIENCY, 5));
		p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
		int slot = 9;
		for (int i = 0; i < 13; i++) inv.setItem(slot++, new ItemStack(Items.TOTEM_OF_UNDYING));
		for (int i = 0; i < 4; i++) inv.setItem(slot++, new ItemStack(Items.END_CRYSTAL, 64));
		for (int i = 0; i < 3; i++) inv.setItem(slot++, new ItemStack(Items.OBSIDIAN, 64));
		inv.setItem(slot++, new ItemStack(Items.EXPERIENCE_BOTTLE, 64));
		inv.setItem(slot++, new ItemStack(Items.EXPERIENCE_BOTTLE, 64));
		inv.setItem(slot, new ItemStack(Items.ENDER_PEARL, 16));
		p.addEffect(new MobEffectInstance(MobEffects.SATURATION, 40, 0, true, false));
	}

	/** Sword: diamond Protection III and a diamond sword. No healing, no shield: the fundamentals only. */
	private static void sword(ServerPlayer p) {
		p.setItemSlot(EquipmentSlot.HEAD, ench(p, Items.DIAMOND_HELMET, Enchantments.PROTECTION, 3));
		p.setItemSlot(EquipmentSlot.CHEST, ench(p, Items.DIAMOND_CHESTPLATE, Enchantments.PROTECTION, 3));
		p.setItemSlot(EquipmentSlot.LEGS, ench(p, Items.DIAMOND_LEGGINGS, Enchantments.PROTECTION, 3));
		p.setItemSlot(EquipmentSlot.FEET, ench(p, Items.DIAMOND_BOOTS, Enchantments.PROTECTION, 3));
		p.getInventory().setItem(0, tough(new ItemStack(Items.DIAMOND_SWORD)));
	}

	/**
	 * Cart: diamond Protection IV with Blast Protection legs, a Power V Flame bow to set carts off,
	 * rails, and as many TNT minecarts as the inventory holds (they do not stack). No shield, as on
	 * the cart tier list. X-Bow adds what crossbow carting needs: a loaded crossbow and flint and
	 * steel, because the bolt has to pass through fire to light up.
	 */
	private static void cart(ServerPlayer p, boolean xbow) {
		p.setItemSlot(EquipmentSlot.HEAD, ench(p, Items.DIAMOND_HELMET, Enchantments.PROTECTION, 4));
		p.setItemSlot(EquipmentSlot.CHEST, ench(p, Items.DIAMOND_CHESTPLATE, Enchantments.PROTECTION, 4));
		p.setItemSlot(EquipmentSlot.LEGS, ench(p, Items.DIAMOND_LEGGINGS, Enchantments.BLAST_PROTECTION, 4));
		ItemStack boots = ench(p, Items.DIAMOND_BOOTS, Enchantments.PROTECTION, 4);
		boots.enchant(entry(p, Enchantments.FEATHER_FALLING), 4);
		p.setItemSlot(EquipmentSlot.FEET, boots);
		p.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));

		ItemStack bow = ench(p, Items.BOW, Enchantments.POWER, 5);
		bow.enchant(entry(p, Enchantments.FLAME), 1);
		var inv = p.getInventory();
		inv.setItem(0, ench(p, Items.DIAMOND_SWORD, Enchantments.SHARPNESS, 5));
		inv.setItem(1, new ItemStack(Items.ENDER_PEARL, 16));
		inv.setItem(2, new ItemStack(Items.GOLDEN_APPLE, 64));
		inv.setItem(3, new ItemStack(Items.OAK_LOG, 64));
		inv.setItem(4, new ItemStack(Items.RAIL, 64));
		if (xbow) {
			inv.setItem(5, tough(new ItemStack(Items.FLINT_AND_STEEL)));
			inv.setItem(6, loadedCrossbow());
			inv.setItem(7, bow);
			inv.setItem(8, new ItemStack(Items.TNT_MINECART));
		} else {
			inv.setItem(5, bow);
			inv.setItem(6, new ItemStack(Items.TNT_MINECART));
			inv.setItem(7, new ItemStack(Items.TNT_MINECART));
			inv.setItem(8, ench(p, Items.DIAMOND_AXE, Enchantments.SHARPNESS, 5));
		}
		inv.setItem(9, new ItemStack(Items.ARROW, 64));
		inv.setItem(10, new ItemStack(Items.RAIL, 64));
		inv.setItem(11, new ItemStack(Items.ENDER_PEARL, 16));
		for (int slot = 12; slot < 36; slot++) inv.setItem(slot, new ItemStack(Items.TNT_MINECART));
	}

	private static ItemStack loadedCrossbow() {
		ItemStack crossbow = tough(new ItemStack(Items.CROSSBOW));
		crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(List.of(ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.ARROW)))));
		return crossbow;
	}

	private static void armor(ServerPlayer p, boolean blastLegs) {
		p.setItemSlot(EquipmentSlot.HEAD, ench(p, Items.NETHERITE_HELMET, Enchantments.PROTECTION, 4));
		p.setItemSlot(EquipmentSlot.CHEST, ench(p, Items.NETHERITE_CHESTPLATE, Enchantments.PROTECTION, 4));
		p.setItemSlot(EquipmentSlot.LEGS, ench(p, Items.NETHERITE_LEGGINGS, blastLegs ? Enchantments.BLAST_PROTECTION : Enchantments.PROTECTION, 4));
		ItemStack boots = ench(p, Items.NETHERITE_BOOTS, Enchantments.PROTECTION, 4);
		boots.enchant(entry(p, Enchantments.FEATHER_FALLING), 4);
		p.setItemSlot(EquipmentSlot.FEET, boots);
	}

	private static ItemStack rocketStack() {
		ItemStack rockets = new ItemStack(Items.FIREWORK_ROCKET, 64);
		rockets.set(DataComponents.FIREWORKS, new Fireworks(1, List.of()));
		return rockets;
	}

	private static ItemStack ench(ServerPlayer p, Item item, ResourceKey<Enchantment> key, int level) {
		ItemStack stack = tough(new ItemStack(item));
		stack.enchant(entry(p, key), level);
		return stack;
	}

	private static ItemStack tough(ItemStack stack) {
		stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
		return stack;
	}

	private static Holder<Enchantment> entry(ServerPlayer p, ResourceKey<Enchantment> key) {
		return p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
	}
}
