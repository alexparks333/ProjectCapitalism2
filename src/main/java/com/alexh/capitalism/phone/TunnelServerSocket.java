package com.alexh.capitalism.phone;

import de.maxhenkel.voicechat.api.RawUdpPacket;
import de.maxhenkel.voicechat.api.VoicechatSocket;

import java.net.SocketAddress;

// Simple Voice Chat's server "socket", carried over the game connection instead of a UDP port (phone/VoiceTunnel).
// Only loaded with Simple Voice Chat installed (PhoneVoice).
final class TunnelServerSocket implements VoicechatSocket {

    private int port;

    @Override
    public void open(int port, String bindAddress) {
        this.port = port;
        VoiceTunnel.SERVER_INBOX.clear();
        VoiceTunnel.serverOpen = true;
    }

    @Override
    public RawUdpPacket read() throws Exception {
        // wait for a packet, looking every quarter second whether we were closed (then: closed(), which voice chat
        // takes as a normal stop)
        VoiceTunnel.Incoming in;
        do {
            if (!VoiceTunnel.serverOpen) throw closed();
            in = VoiceTunnel.SERVER_INBOX.poll(250, java.util.concurrent.TimeUnit.MILLISECONDS);
        } while (in == null);
        if (!VoiceTunnel.serverOpen) throw closed();
        final VoiceTunnel.Incoming got = in;
        return new RawUdpPacket() {
            @Override
            public byte[] getData() {
                return got.data();
            }

            @Override
            public long getTimestamp() {
                return got.time();
            }

            @Override
            public SocketAddress getSocketAddress() {
                return got.from();
            }
        };
    }

    @Override
    public void send(byte[] data, SocketAddress address) {
        VoiceTunnel.toClient(address, data);
    }

    @Override
    public int getLocalPort() {
        return this.port;
    }

    // what a real socket throws when it's closed while waiting: voice chat stops quietly on exactly this
    private static java.net.SocketException closed() {
        return new java.net.SocketException("closed", new java.nio.channels.AsynchronousCloseException());
    }

    @Override
    public void close() {
        VoiceTunnel.serverOpen = false;
        VoiceTunnel.SERVER_INBOX.clear();
    }

    @Override
    public boolean isClosed() {
        return !VoiceTunnel.serverOpen;
    }
}
