package net.attackstudioyt.pvptraining.bot;

import java.util.Set;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;

public class FakeNetHandler extends ServerGamePacketListenerImpl {
	public FakeNetHandler(MinecraftServer server, Connection connection, BotPlayer player, CommonListenerCookie data) {
		super(server, connection, player, data);
	}

	// Bots are only ever removed by the session that owns them.
	@Override public void disconnect(Component reason) {}

	@Override
	public void teleport(PositionMoveRotation pos, Set<Relative> flags) {
		super.teleport(pos, flags);
		if (player.level().getPlayerByUUID(player.getUUID()) != null) {
			resetPosition();
			player.level().getChunkSource().move(player);
		}
	}
}
