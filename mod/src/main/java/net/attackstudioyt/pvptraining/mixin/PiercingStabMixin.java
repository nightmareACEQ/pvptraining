package net.attackstudioyt.pvptraining.mixin;

import net.attackstudioyt.pvptraining.PVPTraining;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.PiercingWeapon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Spear jabs are how Lunge fires, and the lunge drills need to count them. */
@Mixin(PiercingWeapon.class)
public class PiercingStabMixin {
	@Inject(method = "attack", at = @At("HEAD"))
	private void pvptraining$countStab(LivingEntity attacker, EquipmentSlot slot, CallbackInfo ci) {
		if (attacker instanceof ServerPlayer player) PVPTraining.onStab(player, player.getItemBySlot(slot));
	}
}
