package com.alexh.capitalism.client;

import com.alexh.capitalism.network.VoiceUpPacket;
import com.alexh.capitalism.phone.VoiceTunnel;
import de.maxhenkel.voicechat.api.ClientVoicechatSocket;
import de.maxhenkel.voicechat.api.RawUdpPacket;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.net.SocketAddress;

// Simple Voice Chat's client "socket": voice goes to the server inside the game connection, not to a UDP port
// (phone/VoiceTunnel, Phone.md > Voice). Only loaded with Simple Voice Chat installed (phone/PhoneVoice).
public final class TunnelClientSocket implements ClientVoicechatSocket {

    // where the packets "came from" (the server; nothing reads it)
    private static final SocketAddress SERVER = new java.net.InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), 0);

    private TunnelClientSocket() {
    }

    // (an interface type, so loading PhoneVoice on a server never needs this client class)
    public static ClientVoicechatSocket create() {
        return new TunnelClientSocket();
    }

    @Override
    public void open() {
        VoiceTunnel.CLIENT_INBOX.clear();
        VoiceTunnel.clientOpen = true;
    }

    @Override
    public RawUdpPacket read() throws Exception {
        // wait for a packet, looking every quarter second whether we were closed (then: closed(), which voice chat
        // takes as a normal stop)
        byte[] data;
        do {
            if (!VoiceTunnel.clientOpen) throw closed();
            data = VoiceTunnel.CLIENT_INBOX.poll(250, java.util.concurrent.TimeUnit.MILLISECONDS);
        } while (data == null);
        if (!VoiceTunnel.clientOpen) throw closed();
        final byte[] packet = data;
        long time = System.currentTimeMillis();
        return new RawUdpPacket() {
            @Override
            public byte[] getData() {
                return packet;
            }

            @Override
            public long getTimestamp() {
                return time;
            }

            @Override
            public SocketAddress getSocketAddress() {
                return SERVER;
            }
        };
    }

    @Override
    public void send(byte[] data, SocketAddress address) {
        if (Minecraft.getInstance().getConnection() == null) return;
        ClientPacketDistributor.sendToServer(new VoiceUpPacket(data));
    }

    // what a real socket throws when it's closed while waiting: voice chat stops quietly on exactly this
    private static java.net.SocketException closed() {
        return new java.net.SocketException("closed", new java.nio.channels.AsynchronousCloseException());
    }

    @Override
    public void close() {
        VoiceTunnel.clientOpen = false;
        VoiceTunnel.CLIENT_INBOX.clear();
    }

    @Override
    public boolean isClosed() {
        return !VoiceTunnel.clientOpen;
    }
}
