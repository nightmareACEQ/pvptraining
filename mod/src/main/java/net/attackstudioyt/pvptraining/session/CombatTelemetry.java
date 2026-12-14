package net.attackstudioyt.pvptraining.session;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Bounded, server-thread-only observations of session-attributed damage accepted by vanilla. */
final class CombatTelemetry {
	private static final int EVENT_LIMIT = 40;
	private static final int WEAPON_KEY_LIMIT = 64;

	private final Map<String, Integer> eventsByWeapon = new LinkedHashMap<>();
	private final Deque<DamageEvent> recentEvents = new ArrayDeque<>();
	private int damageEvents;
	private double totalDamage;
	private int previousEventTick = -1;
	private long totalInterEventTicks;
	private int interEventSamples;

	void record(ServerPlayer attacker, LivingEntity target, float damage, int tick) {
		if (!Float.isFinite(damage) || damage <= 0) return;

		String weapon = BuiltInRegistries.ITEM.getKey(attacker.getMainHandItem().getItem()).toString();
		damageEvents++;
		totalDamage += damage;
		String weaponBucket = weapon;
		if (!eventsByWeapon.containsKey(weaponBucket) && eventsByWeapon.size() >= WEAPON_KEY_LIMIT - 1) {
			weaponBucket = "other";
		}
		eventsByWeapon.merge(weaponBucket, 1, Integer::sum);
		if (previousEventTick >= 0 && tick >= previousEventTick) {
			totalInterEventTicks += tick - previousEventTick;
			interEventSamples++;
		}
		previousEventTick = tick;
		recentEvents.addLast(new DamageEvent(tick, target.getType().toString(), weapon, damage));
		while (recentEvents.size() > EVENT_LIMIT) recentEvents.removeFirst();
	}

	JsonObject toJson() {
		JsonObject result = new JsonObject();
		result.addProperty("damageEvents", damageEvents);
		result.addProperty("damageDealt", roundOne(totalDamage));
		if (interEventSamples > 0) {
			result.addProperty("meanTicksBetweenDamageEvents", roundOne(totalInterEventTicks / (double) interEventSamples));
		}
		JsonObject byWeapon = new JsonObject();
		eventsByWeapon.forEach((weapon, count) -> byWeapon.addProperty(weapon, count.intValue()));
		result.add("eventsByWeapon", byWeapon);
		JsonArray events = new JsonArray();
		for (DamageEvent event : recentEvents) {
			JsonObject item = new JsonObject();
			item.addProperty("tick", event.tick());
			item.addProperty("targetType", event.targetType());
			item.addProperty("weapon", event.weapon());
			item.addProperty("damage", roundOne(event.damage()));
			events.add(item);
		}
		result.add("recentEvents", events);
		return result;
	}

	private static double roundOne(double value) {
		return Math.round(value * 10.0) / 10.0;
	}

	private record DamageEvent(int tick, String targetType, String weapon, float damage) {}
}
