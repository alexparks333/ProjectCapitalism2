package com.alexh.capitalism.client;

import com.alexh.capitalism.network.PhoneSyncPacket;
import com.alexh.capitalism.network.PhoneThreadPacket;
import com.alexh.capitalism.phone.Phone;

import java.util.List;
import java.util.UUID;

// What the server last told this player's phone (network/PhoneSyncPacket, PhoneThreadPacket). Phone.md.
public final class ClientPhoneData {

    public static List<PhoneSyncPacket.Entry> contacts = List.of();
    public static boolean voice;
    public static UUID callWith = Phone.NOBODY;
    public static String callName = "";
    public static int callState = Phone.NONE;
    // everyone else on the call or being rung in
    public static List<UUID> callPeople = List.of();
    // when the call was answered, by this computer's clock (for the call timer)
    public static long callStartLocal;

    // the conversation last sent (only one at a time: the one open on the phone)
    public static UUID threadWith = Phone.NOBODY;
    public static List<PhoneThreadPacket.Line> thread = List.of();

    // goes up on every update, so the open phone screen knows to look again
    public static int version;

    private ClientPhoneData() {
    }

    public static void receive(PhoneSyncPacket packet) {
        // (the timer starts when the call connects, not again when someone joins or leaves a group call)
        boolean newlyActive = packet.callState() == Phone.ACTIVE && callState != Phone.ACTIVE;
        if (newlyActive) callStartLocal = System.currentTimeMillis();
        contacts = List.copyOf(packet.contacts());
        voice = packet.voice();
        callWith = packet.callWith();
        callName = packet.callName();
        callState = packet.callState();
        callPeople = List.copyOf(packet.callPeople());
        version++;
    }

    // the E-Wallet app (DataCenters.md): balance, gold carried, each core with gold in it; -1 until the first sync
    public static long ewalletTotal = -1;
    // market cash waiting for room in their data centers (DataCenters.settle)
    public static long ewalletWaiting;
    public static long ewalletCarried;
    public static long ewalletAvailable;
    public static List<com.alexh.capitalism.network.EWalletSyncPacket.Entry> ewalletCores = List.of();

    public static void receive(com.alexh.capitalism.network.EWalletSyncPacket packet) {
        ewalletTotal = packet.total();
        ewalletCarried = packet.carried();
        ewalletAvailable = packet.available();
        ewalletWaiting = packet.waiting();
        ewalletCores = List.copyOf(packet.cores());
        version++;
    }

    // the market tabs (DataCenters.md > Markets): null until the first sync
    public static com.alexh.capitalism.network.@org.jspecify.annotations.Nullable MarketSyncPacket market;

    public static void receive(com.alexh.capitalism.network.MarketSyncPacket packet) {
        market = packet;
        version++;
    }

    public static void receive(PhoneThreadPacket packet) {
        threadWith = packet.other();
        thread = List.copyOf(packet.lines());
        version++;
    }

    public static int unreadTotal() {
        int n = 0;
        for (PhoneSyncPacket.Entry e : contacts) n += e.unread();
        return n;
    }

    public static PhoneSyncPacket.Entry contact(UUID id) {
        for (PhoneSyncPacket.Entry e : contacts) if (e.id().equals(id)) return e;
        return null;
    }

    // a fresh world / server: forget the last one's phone
    public static void clear() {
        contacts = List.of();
        voice = false;
        callWith = Phone.NOBODY;
        callName = "";
        callState = Phone.NONE;
        callPeople = List.of();
        threadWith = Phone.NOBODY;
        thread = List.of();
        version++;
    }
}
