package com.alexh.capitalism.phone;

import com.alexh.capitalism.network.VoiceDownPacket;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jspecify.annotations.Nullable;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.UnknownHostException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

// Voice chat through the game's own connection (Phone.md > Voice): no extra port to open. Simple Voice Chat normally
// sends its audio over its own UDP port; we hand it our own "sockets" instead (PhoneVoice: TunnelServerSocket on the
// server, client/TunnelClientSocket on each player's game), and the bytes ride inside ordinary mod packets
// (network/VoiceUpPacket, VoiceDownPacket) on the connection everyone already has.
// Simple Voice Chat tells its players apart by network address, so each player gets a made-up one (10.x.x.x:port).
// This class never touches the voice chat API (safe to load without the mod): it holds the queues and the addresses.
public final class VoiceTunnel {

    // queued packets past this are dropped (nobody reading: voice off), so memory can't grow
    private static final int MAX_QUEUED = 2000;

    record Incoming(byte[] data, InetSocketAddress from, long time) {
    }

    // ---- server side ----
    static final LinkedBlockingQueue<Incoming> SERVER_INBOX = new LinkedBlockingQueue<>();
    static volatile boolean serverOpen;
    private static final Map<UUID, InetSocketAddress> ADDRESS = new ConcurrentHashMap<>();
    private static final Map<InetSocketAddress, ServerPlayer> PLAYER = new ConcurrentHashMap<>();
    private static final AtomicInteger NEXT = new AtomicInteger(1);

    // ---- client side ----
    public static final LinkedBlockingQueue<byte[]> CLIENT_INBOX = new LinkedBlockingQueue<>();
    public static volatile boolean clientOpen;


    private VoiceTunnel() {
    }

    // A player's voice bytes arrived (network thread).
    public static void fromClient(ServerPlayer player, byte[] data) {
        if (!serverOpen || SERVER_INBOX.size() > MAX_QUEUED) return;
        InetSocketAddress address = ADDRESS.computeIfAbsent(player.getUUID(), id -> fakeAddress());
        PLAYER.put(address, player);
        SERVER_INBOX.offer(new Incoming(data, address, System.currentTimeMillis()));
    }

    // Voice chat sends bytes to one player (its own thread).
    static void toClient(SocketAddress address, byte[] data) {
        ServerPlayer player = PLAYER.get(address);
        if (player == null || player.hasDisconnected()) return;
        PacketDistributor.sendToPlayer(player, new VoiceDownPacket(data));
    }

    // Bytes from the server for this player's voice chat (network thread).
    public static void fromServer(byte[] data) {
        if (clientOpen && CLIENT_INBOX.size() <= MAX_QUEUED) CLIENT_INBOX.offer(data);
    }

    public static void forget(UUID player) {
        InetSocketAddress address = ADDRESS.remove(player);
        if (address != null) PLAYER.remove(address);
    }

    static @Nullable InetSocketAddress addressOf(UUID player) {
        return ADDRESS.get(player);
    }

    // 10.a.b.c : port, a different one per player
    private static InetSocketAddress fakeAddress() {
        int n = NEXT.getAndIncrement();
        try {
            return new InetSocketAddress(InetAddress.getByAddress(new byte[]{10, (byte) (n >> 16), (byte) (n >> 8), (byte) n}), 20000 + (n % 40000));
        } catch (UnknownHostException e) {
            throw new IllegalStateException(e);
        }
    }
}
