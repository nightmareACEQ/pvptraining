package net.attackstudioyt.pvptraining.bot;

import io.netty.channel.ChannelFutureListener;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.PacketListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.jspecify.annotations.Nullable;

/** A connection with nothing on the other end: every packet sent to a bot is dropped. */
public class FakeClientConnection extends Connection {
	public FakeClientConnection() {
		super(PacketFlow.SERVERBOUND);
	}

	@Override public boolean isConnected() { return true; }
	@Override public void setReadOnly() {}
	@Override public void send(Packet<?> packet, @Nullable ChannelFutureListener listener, boolean flush) {}
	@Override public void flushChannel() {}
	@Override public void handleDisconnection() {}
	// Vanilla would touch the (null) netty channel here because isOpen() says true.
	@Override public void disconnect(DisconnectionDetails info) {}
	@Override public void setListenerForServerboundHandshake(PacketListener listener) {}
	@Override public <T extends PacketListener> void setupInboundProtocol(ProtocolInfo<T> state, T listener) {}
	@Override public void setupOutboundProtocol(ProtocolInfo<?> state) {}
}
