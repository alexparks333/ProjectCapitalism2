package com.alexh.capitalism.phone;

import de.maxhenkel.voicechat.api.ForgeVoicechatPlugin;
import de.maxhenkel.voicechat.api.Position;
import de.maxhenkel.voicechat.api.VoicechatConnection;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.VoicechatServerApi;
import de.maxhenkel.voicechat.api.events.ClientVoicechatInitializationEvent;
import de.maxhenkel.voicechat.api.events.EventRegistration;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartingEvent;
import de.maxhenkel.voicechat.api.events.MicrophonePacketEvent;
import de.maxhenkel.voicechat.api.events.PlayerStateChangedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStartedEvent;
import de.maxhenkel.voicechat.api.events.VoicechatServerStoppedEvent;

import java.util.UUID;

// Phone calls over Simple Voice Chat (Phone.md). Only loaded when that mod is installed: it finds this class by its
// annotation; nothing else in our mod touches the voice chat API, so the phone works (calls as text) without it.
// Proximity voice itself (louder up close, quieter far away) is Simple Voice Chat's own; its distance is in the
// server's config/voicechat/voicechat-server.properties (max_voice_distance).
// On an answered call, every bit of a player's microphone audio is also sent straight to everyone else on it, at full
// volume wherever they are, on its own "Phone calls" volume slider. Nearby players still hear the speaker as normal.
@ForgeVoicechatPlugin
public class PhoneVoice implements VoicechatPlugin {

    private static final String CATEGORY = "phone_calls";
    // closer than this, they already hear each other's voice the normal way
    private static final double TOO_CLOSE = 6.0;

    @Override
    public String getPluginId() {
        return "capitalism";
    }

    @Override
    public void registerEvents(EventRegistration registration) {
        // voice rides the game connection, not its own UDP port: nothing to open on the host (VoiceTunnel)
        registration.registerEvent(VoicechatServerStartingEvent.class, event -> event.setSocketImplementation(new TunnelServerSocket()));
        registration.registerEvent(ClientVoicechatInitializationEvent.class, event -> {
            event.setSocketImplementation(com.alexh.capitalism.client.TunnelClientSocket.create());
            // the phone's Settings app reads the voice chat's status and settings through this
            com.alexh.capitalism.client.VoiceSettings.setApi(event.getVoicechat());
        });
        registration.registerEvent(VoicechatServerStartedEvent.class, this::started);
        registration.registerEvent(VoicechatServerStoppedEvent.class, event -> Phone.voiceReady = null);
        registration.registerEvent(MicrophonePacketEvent.class, this::microphone);
        // voice chat connects a little after logging in (or is switched off): update their phone's "Voice" sign
        registration.registerEvent(PlayerStateChangedEvent.class, event -> Phone.voiceChanged(event.getPlayerUuid()));
    }

    private void started(VoicechatServerStartedEvent event) {
        VoicechatServerApi api = event.getVoicechat();
        api.registerVolumeCategory(api.volumeCategoryBuilder()
            .setId(CATEGORY)
            .setName("Phone calls")
            .setDescription("The person on the other end of a phone call")
            .build());
        Phone.voiceReady = id -> {
            VoicechatConnection c = api.getConnectionOf(id);
            return c != null && c.isInstalled() && c.isConnected() && !c.isDisabled();
        };
    }

    private void microphone(MicrophonePacketEvent event) {
        VoicechatConnection sender = event.getSenderConnection();
        if (sender == null) return;
        UUID from = sender.getPlayer().getUuid();
        java.util.List<UUID> to = Phone.partners(from);
        if (to.isEmpty()) return;
        VoicechatServerApi api = event.getVoicechat();
        for (UUID id : to) {
            VoicechatConnection receiver = api.getConnectionOf(id);
            if (receiver == null || !receiver.isConnected()) continue;
            if (sameLevel(sender, receiver) && distance(sender.getPlayer().getPosition(), receiver.getPlayer().getPosition()) < TOO_CLOSE) continue;
            api.sendStaticSoundPacketTo(receiver, event.getPacket().staticSoundPacketBuilder().category(CATEGORY).build());
        }
    }

    private static boolean sameLevel(VoicechatConnection a, VoicechatConnection b) {
        return a.getPlayer().getServerLevel().getServerLevel() == b.getPlayer().getServerLevel().getServerLevel();
    }

    private static double distance(Position a, Position b) {
        double dx = a.getX() - b.getX();
        double dy = a.getY() - b.getY();
        double dz = a.getZ() - b.getZ();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
