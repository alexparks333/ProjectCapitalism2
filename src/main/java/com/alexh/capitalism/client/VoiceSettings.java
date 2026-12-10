package com.alexh.capitalism.client;

import de.maxhenkel.voicechat.api.VoicechatClientApi;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import org.jspecify.annotations.Nullable;

// The phone's Settings app talks to Simple Voice Chat on this computer (Phone.md > Settings): is it installed, set up,
// connected, muted; which mic and speakers; push to talk or voice activation. Changing them happens in the voice mod's
// own screens, which the phone opens (and which come back to the phone when closed).
// The voice chat API can only READ settings, so the screens are opened by class name: if a future version renames
// them, the button just says to press V instead of crashing. Without the mod nothing here touches its classes
// (`Api` only loads when it's installed).
public final class VoiceSettings {

    // Simple Voice Chat's screens (de.maxhenkel.voicechat.gui...), each takes the screen to go back to
    public static final String SETUP = "de.maxhenkel.voicechat.gui.onboarding.IntroductionOnboardingScreen";
    public static final String MICROPHONE = "de.maxhenkel.voicechat.gui.audiodevice.SelectMicrophoneScreen";
    public static final String SPEAKERS = "de.maxhenkel.voicechat.gui.audiodevice.SelectSpeakerScreen";
    public static final String ALL_SETTINGS = "de.maxhenkel.voicechat.gui.VoiceChatSettingsScreen";
    // (takes no screen to go back to: VoiceSettings.tick brings the phone back)
    public static final String PLAYER_VOLUMES = "de.maxhenkel.voicechat.gui.volume.AdjustVolumesScreen";

    // what the voice chat's client API is, once it has started on this computer (phone/PhoneVoice sets it)
    private static volatile @Nullable Object api;

    public enum Status { NOT_INSTALLED, STARTING, NEEDS_SETUP, OFF, MUTED, NOT_CONNECTED, ON }

    private VoiceSettings() {
    }

    public static boolean installed() {
        return ModList.get() != null && ModList.get().isLoaded("voicechat");
    }

    public static void setApi(Object clientApi) {
        api = clientApi;
    }

    public static Status status() {
        if (!installed()) return Status.NOT_INSTALLED;
        Object a = api;
        if (a == null) return Status.STARTING;
        return Api.status(a);
    }

    // a setting from the voice chat's own client config (null: unknown)
    public static @Nullable String config(String key) {
        Object a = api;
        if (!installed() || a == null) return null;
        try {
            return Api.config(a, key);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static String microphone() {
        return device(config("microphone"));
    }

    public static String speakers() {
        return device(config("speaker"));
    }

    // "" in the config = the computer's default device; long names lose their driver prefix
    private static String device(@Nullable String name) {
        if (name == null || name.isBlank()) return "Default";
        int at = name.indexOf(" on ");
        return at > 0 ? name.substring(0, at) : name;
    }

    // push to talk ("Talk key: Caps Lock", or "none set!") or voice activation ("Talks when you speak")
    public static String howYouTalk() {
        String type = config("microphone_activation_type");
        if (type == null) return "?";
        if (type.equalsIgnoreCase("VOICE")) return "Talks when you speak";
        KeyMapping key = KeyMapping.get("key.push_to_talk");
        if (key == null) return "Talk key";
        return key.isUnbound() ? "Talk key: none set!" : "Talk key: " + key.getTranslatedKeyMessage().getString();
    }

    // where to come back to once the player is done in the voice chat's screens (see tick)
    private static @Nullable Screen returnTo;

    // opens one of the voice chat's screens, coming back to `back` (the phone) after; false (and a hint in chat) if
    // it can't
    public static boolean open(String className, Screen back) {
        Minecraft mc = Minecraft.getInstance();
        if (!installed()) return false;
        try {
            Class<?> type = Class.forName(className);
            Screen screen;
            try {
                screen = (Screen) type.getConstructor(Screen.class).newInstance(back);
            } catch (NoSuchMethodException none) {
                // (one with no screen to go back to: tick brings the phone back)
                screen = (Screen) type.getConstructor().newInstance();
            }
            mc.gui.setScreen(screen);
            returnTo = back;
            return true;
        } catch (ReflectiveOperationException | ClassCastException | LinkageError e) {
            if (mc.player != null) {
                mc.player.sendSystemMessage(Component.literal("☎ Couldn't open that voice chat screen here: press V for the voice chat settings."));
            }
            return false;
        }
    }

    // ---- the voice chat panel's switches (what V used to open; it opens the phone's Settings now) ----
    // Simple Voice Chat's API can't change these, so they're its own methods, looked up by name (de.maxhenkel.voicechat
    // ...ClientManager etc.). Each one answers null / does nothing if it can't be found, and the phone hides it.

    private static final String CLIENT_MANAGER = "de.maxhenkel.voicechat.voice.client.ClientManager";

    // methods already looked up (by class, name and how many arguments; empty: there's none): the phone's Settings page asks
    // for these every frame, and looking them up by name each time was a few dozen reflection calls a frame
    private static final java.util.Map<String, java.util.Optional<java.lang.reflect.Method>> METHODS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final java.util.Map<String, java.util.Optional<Class<?>>> CLASSES = new java.util.concurrent.ConcurrentHashMap<>();

    private static @Nullable Object call(@Nullable Object target, String method, Object... args) {
        if (target == null) return null;
        try {
            Class<?> type = target.getClass();
            java.lang.reflect.Method m = METHODS.computeIfAbsent(type.getName() + "#" + method + "/" + args.length, k -> {
                for (java.lang.reflect.Method each : type.getMethods()) {
                    if (each.getName().equals(method) && each.getParameterCount() == args.length) return java.util.Optional.of(each);
                }
                return java.util.Optional.empty();
            }).orElse(null);
            if (m != null) return m.invoke(target, args);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
        return null;
    }

    private static @Nullable Object staticCall(String className, String method) {
        if (!installed()) return null;
        try {
            Class<?> type = CLASSES.computeIfAbsent(className, k -> {
                try {
                    return java.util.Optional.of(Class.forName(k));
                } catch (ClassNotFoundException | LinkageError e) {
                    return java.util.Optional.empty();
                }
            }).orElse(null);
            if (type == null) return null;
            java.lang.reflect.Method m = METHODS.computeIfAbsent(className + "#" + method + "/static", k -> {
                try {
                    return java.util.Optional.of(type.getMethod(method));
                } catch (NoSuchMethodException | RuntimeException | LinkageError e) {
                    return java.util.Optional.empty();
                }
            }).orElse(null);
            return m == null ? null : m.invoke(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static @Nullable Object states() {
        return staticCall(CLIENT_MANAGER, "getPlayerStateManager");
    }

    private static @Nullable Object client() {
        return staticCall(CLIENT_MANAGER, "getClient");
    }

    // true / false, or null if unknown (then the switch isn't shown)
    public static @Nullable Boolean muted() {
        return call(states(), "isMuted") instanceof Boolean b ? b : null;
    }

    public static void setMuted(boolean muted) {
        call(states(), "setMuted", muted);
    }

    // voice chat switched off (you hear nobody, nobody hears you)
    public static @Nullable Boolean voiceOff() {
        return call(states(), "isDisabled") instanceof Boolean b ? b : null;
    }

    public static void setVoiceOff(boolean off) {
        Object states = states();
        // (it can't be switched on while not connected)
        if (!off && call(states, "canEnable") instanceof Boolean can && !can) return;
        call(states, "setDisabled", off);
    }

    // the voice chat icons over people's heads and in the corner
    public static @Nullable Boolean iconsHidden() {
        return config("hide_icons") instanceof String s ? Boolean.parseBoolean(s) : null;
    }

    public static void setIconsHidden(boolean hidden) {
        try {
            Object config = Class.forName("de.maxhenkel.voicechat.VoicechatClient").getField("CLIENT_CONFIG").get(null);
            Object entry = config.getClass().getField("hideIcons").get(config);
            call(entry, "set", hidden);
            call(entry, "save");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
        }
    }

    // recording voice chat to a file: null when the server doesn't allow it (or it's unknown)
    public static @Nullable Boolean recording() {
        Object client = client();
        Object data = call(call(client, "getConnection"), "getData");
        if (!(call(data, "allowRecording") instanceof Boolean allowed) || !allowed) return null;
        return call(client, "getRecorder") != null;
    }

    public static void toggleRecording() {
        call(client(), "toggleRecording");
    }

    // the voice group you're in ("" = none), or null when the server has groups switched off
    public static @Nullable String group() {
        Object data = call(call(client(), "getConnection"), "getData");
        if (!(call(data, "groupsEnabled") instanceof Boolean on) || !on) return null;
        Object group = call(states(), "getGroup");
        return group == null ? "" : String.valueOf(call(group, "getName"));
    }

    // the group's own screen if you're in one, else the list of groups to join or make
    public static boolean openGroups(Screen back) {
        Object group = call(states(), "getGroup");
        Minecraft mc = Minecraft.getInstance();
        try {
            Screen screen = group != null
                ? (Screen) Class.forName("de.maxhenkel.voicechat.gui.group.GroupScreen").getConstructors()[0].newInstance(group)
                : (Screen) Class.forName("de.maxhenkel.voicechat.gui.group.JoinGroupScreen").getConstructor().newInstance();
            mc.gui.setScreen(screen);
            returnTo = back;
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            if (mc.player != null) mc.player.sendSystemMessage(Component.literal("☎ Couldn't open the voice groups here."));
            return false;
        }
    }

    // Simple Voice Chat's own little "Voice Chat" panel (what its V key opens): the phone's Settings take its place
    public static boolean isVoicePanel(@Nullable Screen screen) {
        return screen != null && screen.getClass().getName().equals("de.maxhenkel.voicechat.gui.VoiceChatScreen");
    }

    // Every client tick (PhoneClient): their Back buttons come back to the phone, but Esc closes them to the game, so
    // while the player is in the voice chat's screens, landing in the game means the phone comes back.
    static void tick(Minecraft mc) {
        Screen back = returnTo;
        if (back == null) return;
        Screen now = mc.gui.screen();
        if (now == null) {
            returnTo = null;
            if (mc.player != null) mc.gui.setScreen(back);
        } else if (!now.getClass().getName().startsWith("de.maxhenkel.voicechat.gui")) {
            // back on the phone (or somewhere else): done
            returnTo = null;
        }
    }

    // only loaded when Simple Voice Chat is installed
    private static final class Api {
        static Status status(Object a) {
            VoicechatClientApi v = (VoicechatClientApi) a;
            String done = v.getClientConfig().getValue("onboarding_finished");
            if (done != null && !Boolean.parseBoolean(done)) return Status.NEEDS_SETUP;
            if (v.isDisabled()) return Status.OFF;
            if (v.isDisconnected()) return Status.NOT_CONNECTED;
            if (v.isMuted()) return Status.MUTED;
            return Status.ON;
        }

        static @Nullable String config(Object a, String key) {
            return ((VoicechatClientApi) a).getClientConfig().getValue(key);
        }
    }
}
