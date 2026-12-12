package com.alexh.capitalism.client;

import com.alexh.capitalism.network.PhoneActionPacket;
import com.alexh.capitalism.network.PhoneSyncPacket;
import com.alexh.capitalism.network.PhoneThreadPacket;
import com.alexh.capitalism.occupation.Job;
import com.alexh.capitalism.phone.Phone;
import com.alexh.capitalism.phone.PhoneData;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

// The phone (Phone.md), from the inventory's Phone tab or the Phone key. A phone-shaped screen with:
//  Home:       three apps (Messages, with the unread count; Contacts; Directory) and whether voice chat is on.
//  Messages:   conversations, newest first.  Contacts: everyone, online first.  Directory: people by job.
//  A chat:     the conversation, a text box (Enter sends) and a call button at the top.
//  A call:     covers everything while there is one: who, Calling / Incoming / the timer, Answer + Decline or Hang Up,
//              and a text box for the call when voice chat isn't on.
// Everything the server knows comes in through ClientPhoneData; every button sends a PhoneActionPacket.
public class PhoneScreen extends Screen {

    private enum Page { HOME, MESSAGES, CONTACTS, DIRECTORY, THREAD, SETTINGS, ADD_CONTACT }

    // how the people list behaves on this page: Contacts rows get a remove ✕; the Add Contact list adds on a tap
    private boolean rowsRemovable, rowsAdd;
    // on a call: picking someone to ring into it (the Add button)
    private boolean addingToCall;

    private static final int W = 150;
    private static final int MAX_H = 250;
    private static final int ROW = 24;

    private static final int BODY = 0xFF15171C;
    private static final int BODY_EDGE = 0xFF3A3E47;
    private static final int SCREEN_TOP = 0xFF1E3A5F;
    private static final int SCREEN_BOTTOM = 0xFF0E1726;
    private static final int BAR = 0xD0101520;
    private static final int TEXT = 0xFFF2F5FA;
    private static final int DIM = 0xFF8C97AA;
    private static final int ACCENT = 0xFF4FB8F0;
    private static final int GREEN = 0xFF46C46A;
    private static final int RED = 0xFFE0453E;
    private static final int MINE = 0xFF2F7FE0;
    private static final int THEIRS = 0xFF3A4252;

    // which page each app is, and its colour and letter
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMM d", Locale.ROOT);

    // where this was opened from: Esc on the home page goes back to the inventory if it was the tab
    private final boolean fromInventory;
    private Page page = Page.HOME;
    private UUID with = Phone.NOBODY;
    private int jobIndex;
    private int scroll;
    private int seenVersion = -1;
    private EditBox input;

    private int l;
    private int t;
    private int h;

    // the clickable spots drawn this frame
    private record Spot(int x0, int y0, int x1, int y1, Runnable action) {
    }

    private final List<Spot> spots = new ArrayList<>();

    private PhoneScreen(boolean fromInventory) {
        super(Component.literal("Phone"));
        this.fromInventory = fromInventory;
    }

    public static void open(boolean fromInventory) {
        Minecraft.getInstance().gui.setScreen(new PhoneScreen(fromInventory));
        send(Phone.SYNC, Phone.NOBODY, "");
    }

    // the phone open at Settings (PhotoShoot)
    public static PhoneScreen settings() {
        PhoneScreen screen = new PhoneScreen(false);
        screen.page = Page.SETTINGS;
        send(Phone.SYNC, Phone.NOBODY, "");
        return screen;
    }

    private static void send(int action, UUID target, String text) {
        ClientPacketDistributor.sendToServer(new PhoneActionPacket(action, target, text));
    }

    @Override
    protected void init() {
        this.h = Math.min(MAX_H, this.height - 8);
        this.l = (this.width - W) / 2;
        this.t = (this.height - this.h) / 2;
        String typed = this.input == null ? "" : this.input.getValue();
        this.input = new EditBox(this.font, 0, 0, 100, 14, Component.literal("Message"));
        this.input.setMaxLength(Phone.MAX_TEXT);
        this.input.setValue(typed);
        this.input.setBordered(true);
        this.input.visible = false;
        this.addRenderableWidget(this.input);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        if (this.page != Page.HOME && ClientPhoneData.callState == Phone.NONE) {
            this.go(this.page == Page.THREAD ? Page.MESSAGES : Page.HOME);
            return;
        }
        if (this.fromInventory && this.minecraft.player != null) {
            this.minecraft.gui.setScreen(new InventoryScreen(this.minecraft.player));
        } else {
            super.onClose();
        }
    }

    private void go(Page page) {
        this.page = page;
        this.scroll = 0;
        this.input.setValue("");
        this.setFocused(null);
    }

    private void openChat(UUID id) {
        this.with = id;
        this.go(Page.THREAD);
        ClientPhoneData.thread = List.of();
        ClientPhoneData.threadWith = id;
        send(Phone.OPEN_THREAD, id, "");
    }

    private static void click() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    // (PhotoShoot) show a page: "messages", "contacts", "jobs" (the first job), "chat" (with this player), else home
    void photo(String page, UUID with) {
        switch (page) {
            case "messages" -> this.go(Page.MESSAGES);
            case "contacts" -> this.go(Page.CONTACTS);
            case "jobs" -> { this.go(Page.DIRECTORY); this.jobIndex = 0; }
            case "settings" -> this.go(Page.SETTINGS);
            case "chat" -> this.openChat(with);
            default -> this.go(Page.HOME);
        }
    }

    // ---- input ----

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            for (Spot s : List.copyOf(this.spots)) {
                if (event.x() >= s.x0 && event.x() < s.x1 && event.y() >= s.y0 && event.y() < s.y1) {
                    click();
                    s.action.run();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            // in a chat, scrolling up shows older lines; in a list, scrolling down shows more
            this.scroll = Math.max(0, this.scroll + (int) Math.signum(this.page == Page.THREAD ? scrollY : -scrollY) * 12);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isConfirmation() && this.input.visible) {
            this.submit();
            return true;
        }
        return super.keyPressed(event);
    }

    private void submit() {
        String text = this.input.getValue().strip();
        if (text.isEmpty()) return;
        if (ClientPhoneData.callState == Phone.ACTIVE) {
            send(Phone.CALL_LINE, ClientPhoneData.callWith, text);
        } else if (this.page == Page.THREAD) {
            send(Phone.TEXT, this.with, text);
            this.scroll = 0;
        }
        this.input.setValue("");
    }

    // ---- drawing ----

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        this.spots.clear();
        int l = this.l;
        int t = this.t;
        int r = l + W;
        int b = t + this.h;
        // the phone: a dark rounded body with a thin light edge
        round(g, l - 1, t - 1, r + 1, b + 1, BODY_EDGE, 6);
        round(g, l, t, r, b, BODY, 6);
        g.fill(l + W / 2 - 14, t + 6, l + W / 2 + 14, t + 8, 0xFF2A2D34);
        // screen
        int x0 = l + 6;
        int y0 = t + 14;
        int x1 = r - 6;
        int y1 = b - 20;
        g.fillGradient(x0, y0, x1, y1, SCREEN_TOP, SCREEN_BOTTOM);
        // home button
        int hx = l + W / 2;
        int hy = b - 10;
        round(g, hx - 7, hy - 6, hx + 7, hy + 6, 0xFF2A2D34, 4);
        round(g, hx - 5, hy - 4, hx + 5, hy + 4, BODY, 3);
        if (ClientPhoneData.callState == Phone.NONE) this.spots.add(new Spot(hx - 8, hy - 7, hx + 8, hy + 7, () -> this.go(Page.HOME)));

        // status bar: the time, and voice chat on or off
        g.fill(x0, y0, x1, y0 + 11, BAR);
        g.text(this.font, clockNow(), x0 + 3, y0 + 2, TEXT, false);
        String v = ClientPhoneData.voice ? "♪ Voice" : "Text only";
        g.text(this.font, v, x1 - 3 - this.font.width(v), y0 + 2, ClientPhoneData.voice ? GREEN : DIM, false);

        int top = y0 + 11;
        this.input.visible = false;
        if (ClientPhoneData.callState != Phone.NONE) {
            this.drawCall(g, x0, top, x1, y1);
        } else {
            this.refreshChat();
            switch (this.page) {
                case HOME -> this.drawHome(g, x0, top, x1, y1);
                case MESSAGES -> this.drawList(g, x0, top, x1, y1, "Messages", this.conversations(), true);
                case CONTACTS -> this.drawContacts(g, x0, top, x1, y1);
                case ADD_CONTACT -> this.drawAddContact(g, x0, top, x1, y1);
                case DIRECTORY -> this.drawDirectory(g, x0, top, x1, y1);
                case SETTINGS -> this.drawSettings(g, x0, top, x1, y1);
                case THREAD -> this.drawThread(g, x0, top, x1, y1, mouseX, mouseY);
            }
        }
        super.extractRenderState(g, mouseX, mouseY, a);
    }

    // the game's time (the calendar's clock, like the clock top right: "9:40 pm"), not the real world's
    private static String clockNow() {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        return level == null ? "" : com.alexh.capitalism.calendar.Calendar.timeText(com.alexh.capitalism.calendar.Calendar.clock(level));
    }

    // the game's date: "Winter 25, Year 1"
    private static String dateNow() {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (level == null) return "";
        var date = com.alexh.capitalism.calendar.Calendar.date(level);
        return date.season().title + " " + date.day() + ", Year " + date.year();
    }

    // the last new text asked for (whose chat, its time)
    private java.util.UUID askedWith;
    private long askedAt = Long.MIN_VALUE;
    // the open chat's lines laid out, kept until the chat, its lines or the width change (not wrapped again every frame)
    private List<PhoneThreadPacket.Line> laidLines;
    private int laidWidth = -1;
    private String laidName;
    private List<List<FormattedCharSequence>> laidOut;
    private int laidTotal;

    // a new text came into the open chat: ask for it (which also marks it read)
    private void refreshChat() {
        if (this.page != Page.THREAD || this.seenVersion == ClientPhoneData.version) return;
        this.seenVersion = ClientPhoneData.version;
        PhoneSyncPacket.Entry e = ClientPhoneData.contact(this.with);
        // (asked once per new text: the thread coming back bumps the version too, while the contact still shows it unread
        // until the next sync, which asked for the whole thread a second time)
        if (e != null && e.unread() > 0 && !(this.with.equals(this.askedWith) && e.lastTime() <= this.askedAt)) {
            this.askedWith = this.with;
            this.askedAt = e.lastTime();
            send(Phone.OPEN_THREAD, this.with, "");
        }
    }

    private void header(GuiGraphicsExtractor g, int x0, int y, int x1, String title, boolean back) {
        g.fill(x0, y, x1, y + 16, 0x60000000);
        if (back) {
            g.text(this.font, "‹", x0 + 4, y + 4, ACCENT, false);
            this.spots.add(new Spot(x0, y, x0 + 16, y + 16, () -> this.go(this.page == Page.THREAD ? Page.MESSAGES
                : this.page == Page.ADD_CONTACT ? Page.CONTACTS : Page.HOME)));
        }
        g.centeredText(this.font, title, (x0 + x1) / 2, y + 4, TEXT);
    }

    private void drawHome(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        int cx = (x0 + x1) / 2;
        g.centeredText(this.font, clockNow(), cx, y0 + 10, TEXT);
        String date = dateNow();
        g.centeredText(this.font, date, cx, y0 + 22, DIM);
        // two by two (the names are too long for three in a row); Settings gets a "!" while voice chat needs setting up
        int iy = y0 + 38;
        this.app(g, cx - 50, iy, "Messages", 0xFF3FBF5C, "✉", ClientPhoneData.unreadTotal(), () -> this.go(Page.MESSAGES));
        this.app(g, cx + 18, iy, "Contacts", 0xFFE89A3C, "☺", 0, () -> this.go(Page.CONTACTS));
        this.app(g, cx - 50, iy + 50, "Yellow Pages", 0xFFE8C21E, "⚒", 0, () -> this.go(Page.DIRECTORY));
        this.app(g, cx + 18, iy + 50, "Settings", 0xFF7C8594, "⚙",
            VoiceSettings.status() == VoiceSettings.Status.NEEDS_SETUP ? -1 : 0, () -> this.go(Page.SETTINGS));
        int ty = iy + 104;
        VoiceSettings.Status voice = VoiceSettings.status();
        String hint = ClientPhoneData.voice ? "Calls carry your voice. People near you hear you anyway."
            : voice == VoiceSettings.Status.NEEDS_SETUP ? "Set up voice chat in Settings to talk on calls."
            : voice == VoiceSettings.Status.NOT_INSTALLED ? "Calls are typed (no voice chat). Texts and calls are free."
            : "Voice chat isn't on: see Settings. Calls are typed till then.";
        List<FormattedCharSequence> lines = this.font.split(Component.literal(hint), x1 - x0 - 16);
        for (FormattedCharSequence line : lines) {
            g.centeredText(this.font, line, cx, ty, DIM);
            ty += 10;
        }
    }

    private void app(GuiGraphicsExtractor g, int x, int y, String name, int color, String glyph, int badge, Runnable action) {
        round(g, x, y, x + 32, y + 32, color, 6);
        g.fill(x + 2, y + 2, x + 30, y + 8, 0x30FFFFFF);
        int gw = this.font.width(glyph);
        g.text(this.font, glyph, x + 16 - gw / 2, y + 12, 0xFFFFFFFF, true);
        g.centeredText(this.font, name, x + 16, y + 35, TEXT);
        // (badge -1: a "!")
        if (badge != 0) {
            String n = badge < 0 ? "!" : badge > 9 ? "9+" : String.valueOf(badge);
            int w = Math.max(9, this.font.width(n) + 3);
            round(g, x + 32 - w + 3, y - 3, x + 35, y + 7, RED, 3);
            g.text(this.font, n, x + 35 - w + (w - this.font.width(n)) / 2, y - 2, 0xFFFFFFFF, false);
        }
        this.spots.add(new Spot(x, y, x + 32, y + 44, action));
    }

    // how tall the Settings page was last frame (for scrolling)
    private int settingsHeight;

    // Settings (Phone.md > Settings), the voice chat's whole menu (its V key opens this now): its status; switches (mic,
    // voice chat on/off, recording, the icons over heads); one tap into each of its own screens (set up, mic,
    // speakers, all its settings, people's volumes, groups); the phone key. Closing those screens comes back here.
    private void drawSettings(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        this.header(g, x0, y0, x1, "Settings", true);
        int top = y0 + 16;
        VoiceSettings.Status status = VoiceSettings.status();
        boolean installed = status != VoiceSettings.Status.NOT_INSTALLED;
        this.scroll = Math.min(this.scroll, Math.max(0, this.settingsHeight - (y1 - top)));
        g.enableScissor(x0, top, x1, y1);
        int start = top + 4 - this.scroll;
        int y = start;

        g.text(this.font, "VOICE CHAT", x0 + 5, y, DIM, false);
        y += 12;
        // status: a dot, a word, a line about it
        String word;
        int color;
        String about;
        switch (status) {
            case ON -> { word = "On"; color = GREEN; about = "People near you hear you. Calls carry your voice."; }
            case MUTED -> { word = "Muted"; color = 0xFFFFD86A; about = "Nobody hears you. Switch your mic on below."; }
            case OFF -> { word = "Off"; color = 0xFFFFD86A; about = "You hear nobody and nobody hears you. Switch it on below."; }
            case NEEDS_SETUP -> { word = "Set up needed"; color = 0xFFFFD86A; about = "Tap Set up voice chat below. It takes a minute."; }
            case NOT_CONNECTED -> { word = "Not connected"; color = RED; about = "Can't reach the server's voice chat. Try rejoining."; }
            case STARTING -> { word = "Starting..."; color = DIM; about = "Voice chat is connecting."; }
            default -> { word = "Not installed"; color = RED; about = "Install Simple Voice Chat to talk out loud."; }
        }
        round(g, x0 + 4, y, x1 - 4, y + 28, 0x40000000, 3);
        g.fill(x0 + 8, y + 4, x0 + 12, y + 8, color);
        g.text(this.font, word, x0 + 15, y + 3, color, false);
        List<FormattedCharSequence> lines = this.font.split(Component.literal(about), x1 - x0 - 16);
        int ly = y + 13;
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            g.text(this.font, lines.get(i), x0 + 8, ly, DIM, false);
            ly += 9;
        }
        y += Math.max(30, ly - y + 3);

        if (installed) {
            // the switches (each only when the voice chat answers for it)
            Boolean voiceOff = VoiceSettings.voiceOff();
            if (voiceOff != null) {
                y = this.switchRow(g, x0, y, x1, top, y1, "Voice chat", voiceOff ? "Off" : "On", !voiceOff,
                    () -> VoiceSettings.setVoiceOff(!voiceOff));
            }
            Boolean muted = VoiceSettings.muted();
            if (muted != null) {
                y = this.switchRow(g, x0, y, x1, top, y1, "Your mic", muted ? "Muted" : "On", !muted,
                    () -> VoiceSettings.setMuted(!muted));
            }
            Boolean hidden = VoiceSettings.iconsHidden();
            if (hidden != null) {
                y = this.switchRow(g, x0, y, x1, top, y1, "Voice icons", hidden ? "Hidden" : "Shown", !hidden,
                    () -> VoiceSettings.setIconsHidden(!hidden));
            }
            // (no "Record voice chat" row: recording calls isn't offered on the phone, Phone.md)
            y += 4;
            boolean setUp = status != VoiceSettings.Status.NEEDS_SETUP;
            y = this.settingRow(g, x0, y, x1, top, y1, setUp ? "Run the setup again" : "Set up voice chat",
                "Mic, speakers, talking", setUp ? TEXT : 0xFFFFD86A, () -> VoiceSettings.open(VoiceSettings.SETUP, this));
            y = this.settingRow(g, x0, y, x1, top, y1, "Microphone", VoiceSettings.microphone(), TEXT,
                () -> VoiceSettings.open(VoiceSettings.MICROPHONE, this));
            y = this.settingRow(g, x0, y, x1, top, y1, "Speakers", VoiceSettings.speakers(), TEXT,
                () -> VoiceSettings.open(VoiceSettings.SPEAKERS, this));
            y = this.settingRow(g, x0, y, x1, top, y1, "More voice settings", VoiceSettings.howYouTalk(), TEXT,
                () -> VoiceSettings.open(VoiceSettings.ALL_SETTINGS, this));
            y = this.settingRow(g, x0, y, x1, top, y1, "People's volumes", "Volume per person", TEXT,
                () -> VoiceSettings.open(VoiceSettings.PLAYER_VOLUMES, this));
            String group = VoiceSettings.group();
            if (group != null) {
                y = this.settingRow(g, x0, y, x1, top, y1, "Voice group", group.isEmpty() ? "Talk to a group, anywhere" : "In: " + group, TEXT,
                    () -> VoiceSettings.openGroups(this));
            }
        }

        y += 4;
        g.text(this.font, "PHONE", x0 + 5, y, DIM, false);
        y += 12;
        // tapping it opens Minecraft's Controls (Key Binds) to change it; back from there returns to the phone
        y = this.settingRow(g, x0, y, x1, top, y1, "Phone key: " + PhoneClient.KEY.getTranslatedKeyMessage().getString(),
            "Tap to change it", TEXT, () -> this.minecraft.gui.setScreen(
                new net.minecraft.client.gui.screens.options.controls.KeyBindsScreen(this, this.minecraft.options)));
        g.disableScissor();
        this.settingsHeight = y - start + 4;
    }

    // a switch row: title, what it's set to, an on/off switch on the right; tapping flips it
    private int switchRow(GuiGraphicsExtractor g, int x0, int y, int x1, int top, int bottom, String title, String value,
                          boolean on, Runnable flip) {
        g.fill(x0 + 2, y + ROW - 1, x1 - 2, y + ROW, 0x30FFFFFF);
        g.text(this.font, title, x0 + 8, y + 3, TEXT, false);
        g.text(this.font, this.font.plainSubstrByWidth(value, x1 - x0 - 36), x0 + 8, y + 13, on ? DIM : 0xFFFFD86A, false);
        // the switch: a pill, the knob right and green when on
        int sx = x1 - 26;
        int sy = y + 7;
        round(g, sx, sy, sx + 20, sy + 10, on ? GREEN : 0xFF4A505B, 5);
        int kx = on ? sx + 11 : sx + 1;
        round(g, kx, sy + 1, kx + 8, sy + 9, 0xFFFFFFFF, 4);
        int a = Math.max(y, top);
        int b = Math.min(y + ROW, bottom);
        if (b > a) this.spots.add(new Spot(x0, a, x1, b, flip));
        return y + ROW;
    }

    // a tappable settings row: title, the current value under it, an arrow
    private int settingRow(GuiGraphicsExtractor g, int x0, int y, int x1, int top, int bottom, String title, String value,
                           int titleColor, Runnable action) {
        g.fill(x0 + 2, y + ROW - 1, x1 - 2, y + ROW, 0x30FFFFFF);
        g.text(this.font, title, x0 + 8, y + 3, titleColor, false);
        g.text(this.font, this.font.plainSubstrByWidth(value, x1 - x0 - 22), x0 + 8, y + 13, DIM, false);
        g.text(this.font, "›", x1 - 10, y + 7, ACCENT, false);
        int a = Math.max(y, top);
        int b = Math.min(y + ROW, bottom);
        if (b > a) this.spots.add(new Spot(x0, a, x1, b, action));
        return y + ROW;
    }

    private List<PhoneSyncPacket.Entry> conversations() {
        List<PhoneSyncPacket.Entry> out = new ArrayList<>();
        for (PhoneSyncPacket.Entry e : ClientPhoneData.contacts) if (e.lastTime() > 0) out.add(e);
        out.sort(Comparator.comparingLong(PhoneSyncPacket.Entry::lastTime).reversed());
        return out;
    }

    private List<PhoneSyncPacket.Entry> everyone() {
        List<PhoneSyncPacket.Entry> out = new ArrayList<>(ClientPhoneData.contacts);
        out.sort(Comparator.comparing((PhoneSyncPacket.Entry e) -> !e.online()).thenComparing(e -> e.name().toLowerCase(Locale.ROOT)));
        return out;
    }

    // a list of people: name, online dot, and either their last line (Messages) or their jobs
    private void drawList(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, String title, List<PhoneSyncPacket.Entry> people, boolean messages) {
        this.header(g, x0, y0, x1, title, true);
        this.people(g, x0, y0 + 16, x1, y1, people, messages,
            messages ? "No messages yet. Pick someone in Contacts to text them." : "Nobody else has joined yet.");
    }

    // Contacts: only the people you added (online first), each with a ✕ to take them off; "+ Add" picks someone online
    private void drawContacts(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        this.header(g, x0, y0, x1, "Contacts", true);
        g.text(this.font, "+ Add", x1 - 4 - this.font.width("+ Add"), y0 + 4, GREEN, false);
        this.spots.add(new Spot(x1 - 36, y0, x1, y0 + 16, () -> this.go(Page.ADD_CONTACT)));
        List<PhoneSyncPacket.Entry> mine = new ArrayList<>();
        for (PhoneSyncPacket.Entry e : this.everyone()) if (e.added()) mine.add(e);
        this.rowsRemovable = true;
        this.people(g, x0, y0 + 16, x1, y1, mine, false, "No contacts yet. Tap + Add to add someone who's on right now.");
        this.rowsRemovable = false;
    }

    // Add Contact: the players on right now who aren't in your Contacts yet; tap one to add them
    private void drawAddContact(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        this.header(g, x0, y0, x1, "Add Contact", true);
        List<PhoneSyncPacket.Entry> online = new ArrayList<>();
        for (PhoneSyncPacket.Entry e : this.everyone()) if (e.online() && !e.added()) online.add(e);
        this.rowsAdd = true;
        this.people(g, x0, y0 + 16, x1, y1, online, false, "Nobody else is on right now (or you've added everyone who is).");
        this.rowsAdd = false;
    }

    private void people(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, List<PhoneSyncPacket.Entry> people, boolean messages, String empty) {
        if (people.isEmpty()) {
            int y = y0 + 14;
            for (FormattedCharSequence line : this.font.split(Component.literal(empty), x1 - x0 - 12)) {
                g.centeredText(this.font, line, (x0 + x1) / 2, y, DIM);
                y += 10;
            }
            return;
        }
        int maxScroll = Math.max(0, people.size() * ROW - (y1 - y0));
        this.scroll = Math.min(this.scroll, maxScroll);
        g.enableScissor(x0, y0, x1, y1);
        int y = y0 - this.scroll;
        for (PhoneSyncPacket.Entry e : people) {
            if (y + ROW > y0 && y < y1) {
                g.fill(x0 + 2, y + ROW - 1, x1 - 2, y + ROW, 0x30FFFFFF);
                g.fill(x0 + 4, y + 5, x0 + 8, y + 9, e.online() ? GREEN : 0xFF555B66);
                boolean unread = e.unread() > 0;
                String name = this.font.plainSubstrByWidth(e.name(), x1 - x0 - 40);
                g.text(this.font, name, x0 + 11, y + 3, unread ? 0xFFFFFFFF : TEXT, unread);
                String sub = messages ? e.last() : jobs(e.jobs());
                // (shorter when the unread badge sits at the end of the line)
                g.text(this.font, this.font.plainSubstrByWidth(sub, x1 - x0 - (unread ? 34 : 16)), x0 + 11, y + 13, DIM, false);
                if (messages && e.lastTime() > 0) {
                    String when = when(e.lastTime());
                    g.text(this.font, when, x1 - 4 - this.font.width(when), y + 3, DIM, false);
                }
                if (unread) {
                    String n = String.valueOf(Math.min(99, e.unread()));
                    int w = Math.max(9, this.font.width(n) + 3);
                    round(g, x1 - 4 - w, y + 12, x1 - 4, y + 21, RED, 3);
                    g.text(this.font, n, x1 - 4 - w + (w - this.font.width(n)) / 2 + 1, y + 13, 0xFFFFFFFF, false);
                }
                int top = Math.max(y, y0);
                int bottom = Math.min(y + ROW, y1);
                UUID id = e.id();
                if (this.rowsRemovable) {
                    // the ✕ at the end of the name line takes them off your Contacts (checked before the row itself)
                    g.text(this.font, "✕", x1 - 11, y + 3, 0xFFB0B6C0, false);
                    if (y + 13 > y0) this.spots.add(new Spot(x1 - 15, Math.max(y, y0), x1, Math.min(y + 13, y1), () -> send(Phone.REMOVE_CONTACT, id, "")));
                }
                if (this.rowsAdd) {
                    g.text(this.font, "+", x1 - 10, y + 7, GREEN, false);
                    this.spots.add(new Spot(x0, top, x1, bottom, () -> { send(Phone.ADD_CONTACT, id, ""); this.go(Page.CONTACTS); }));
                } else {
                    this.spots.add(new Spot(x0, top, x1, bottom, () -> this.openChat(id)));
                }
            }
            y += ROW;
        }
        g.disableScissor();
    }

    private static String jobs(int mask) {
        List<String> names = new ArrayList<>();
        for (Job job : Job.values()) if ((mask & job.bit()) != 0) names.add(job.title);
        return names.isEmpty() ? "No job yet" : String.join(", ", names);
    }

    private static String when(long millis) {
        var at = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault());
        return at.toLocalDate().equals(LocalDate.now()) ? CLOCK.format(at) : DAY.format(at);
    }

    // the job directory: pick a job with the arrows, see who has it
    private void drawDirectory(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        this.header(g, x0, y0, x1, "Yellow Pages", true);
        Job[] jobs = Job.values();
        this.jobIndex = Math.floorMod(this.jobIndex, jobs.length);
        Job job = jobs[this.jobIndex];
        int y = y0 + 18;
        g.fill(x0 + 2, y, x1 - 2, y + 14, 0x40000000);
        g.text(this.font, "◀", x0 + 5, y + 3, ACCENT, false);
        g.text(this.font, "▶", x1 - 11, y + 3, ACCENT, false);
        g.centeredText(this.font, job.title, (x0 + x1) / 2, y + 3, TEXT);
        this.spots.add(new Spot(x0, y, x0 + 20, y + 14, () -> { this.jobIndex--; this.scroll = 0; }));
        this.spots.add(new Spot(x1 - 20, y, x1, y + 14, () -> { this.jobIndex++; this.scroll = 0; }));
        List<PhoneSyncPacket.Entry> people = new ArrayList<>();
        for (PhoneSyncPacket.Entry e : this.everyone()) if ((e.jobs() & job.bit()) != 0) people.add(e);
        this.people(g, x0, y + 16, x1, y1, people, false, "Nobody is a " + job.title + " yet.");
    }

    private void drawThread(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int mouseX, int mouseY) {
        PhoneSyncPacket.Entry e = ClientPhoneData.contact(this.with);
        String name = e == null ? "?" : e.name();
        this.header(g, x0, y0, x1, this.font.plainSubstrByWidth(name, x1 - x0 - 72), true);
        // block / unblock (left of the call button): someone blocked can't text you, call you or ring you into a call
        boolean blocked = e != null && e.blocked();
        int kx = x1 - 36;
        round(g, kx, y0 + 2, kx + 14, y0 + 14, blocked ? RED : 0xFF4A505B, 3);
        g.text(this.font, "✕", kx + 4, y0 + 4, 0xFFFFFFFF, false);
        if (e != null) this.spots.add(new Spot(kx, y0, kx + 15, y0 + 16, () -> send(blocked ? Phone.UNBLOCK : Phone.BLOCK, this.with, "")));
        if (mouseX >= kx && mouseX < kx + 15 && mouseY >= y0 && mouseY < y0 + 16) {
            g.setTooltipForNextFrame(Component.literal(blocked ? "Unblock " + name : "Block " + name + " (no texts, calls or call invites from them)"), mouseX, mouseY);
        }
        // call button (only someone online, and not blocked, can pick up)
        boolean online = e != null && e.online() && !blocked;
        int bx = x1 - 18;
        round(g, bx, y0 + 2, bx + 14, y0 + 14, online ? GREEN : 0xFF4A505B, 3);
        handset(g, bx + 7, y0 + 8, 0xFFFFFFFF);
        if (online) this.spots.add(new Spot(bx, y0, x1, y0 + 16, () -> send(Phone.CALL, this.with, "")));

        // the text box at the bottom (blocked: a note instead)
        int iy = y1 - 17;
        if (blocked) {
            g.fill(x0, iy - 2, x1, y1, 0x60000000);
            g.centeredText(this.font, this.font.plainSubstrByWidth("Blocked · tap ✕ to unblock", x1 - x0 - 6), (x0 + x1) / 2, iy + 3, 0xFFFF9A8A);
        }
        this.input.visible = !blocked;
        this.input.setX(x0 + 3);
        this.input.setY(iy);
        this.input.setWidth(x1 - x0 - 6);
        this.input.setHint(Component.literal("Text " + name));

        // the lines, newest at the bottom
        int top = y0 + 17;
        int bottom = iy - 3;
        int maxW = (x1 - x0) * 3 / 4 - 8;
        List<PhoneThreadPacket.Line> lines = this.with.equals(ClientPhoneData.threadWith) ? ClientPhoneData.thread : List.of();
        if (lines != this.laidLines || maxW != this.laidWidth || !name.equals(this.laidName)) {
            List<List<FormattedCharSequence>> out = new ArrayList<>();
            int sum = 0;
            for (PhoneThreadPacket.Line line : lines) {
                List<FormattedCharSequence> w = line.kind() == PhoneData.TEXT
                    ? this.font.split(Component.literal(line.text()), maxW)
                    : List.of(Component.literal(note(line, name)).getVisualOrderText());
                out.add(w);
                sum += w.size() * 9 + 9;
            }
            this.laidLines = lines;
            this.laidWidth = maxW;
            this.laidName = name;
            this.laidOut = out;
            this.laidTotal = sum;
        }
        List<List<FormattedCharSequence>> wrapped = this.laidOut;
        int total = this.laidTotal;
        this.scroll = Math.min(this.scroll, Math.max(0, total - (bottom - top)));
        if (lines.isEmpty()) {
            g.centeredText(this.font, "Say hi!", (x0 + x1) / 2, top + 10, DIM);
            return;
        }
        g.enableScissor(x0, top, x1, bottom);
        int y = bottom + this.scroll;
        for (int i = lines.size() - 1; i >= 0 && y > top; i--) {
            PhoneThreadPacket.Line line = lines.get(i);
            List<FormattedCharSequence> w = wrapped.get(i);
            int hgt = w.size() * 9 + 5;
            y -= hgt + 4;
            if (line.kind() != PhoneData.TEXT) {
                g.centeredText(this.font, w.getFirst(), (x0 + x1) / 2, y + 2, line.kind() == PhoneData.MISSED ? 0xFFFF9A8A : DIM);
                continue;
            }
            int bw = 0;
            for (FormattedCharSequence s : w) bw = Math.max(bw, this.font.width(s));
            bw += 8;
            int bxx = line.mine() ? x1 - 4 - bw : x0 + 4;
            round(g, bxx, y, bxx + bw, y + hgt, line.mine() ? MINE : THEIRS, 3);
            int ly = y + 3;
            for (FormattedCharSequence s : w) {
                g.text(this.font, s, bxx + 4, ly, 0xFFFFFFFF, false);
                ly += 9;
            }
            if (mouseX >= bxx && mouseX < bxx + bw && mouseY >= y && mouseY < y + hgt && mouseY >= top && mouseY < bottom) {
                g.setTooltipForNextFrame(Component.literal(when(line.time())), mouseX, mouseY);
            }
        }
        g.disableScissor();
    }

    private static String note(PhoneThreadPacket.Line line, String name) {
        return switch (line.kind()) {
            case PhoneData.MISSED -> line.mine() ? "☎ No answer · " + when(line.time()) : "☎ Missed call · " + when(line.time());
            case PhoneData.ENDED -> "☎ Call, " + line.text() + " · " + when(line.time());
            default -> "☎ Declined · " + when(line.time());
        };
    }

    // the call: covers the whole phone screen
    private void drawCall(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        g.fillGradient(x0, y0, x1, y1, 0xFF1B4D35, 0xFF0B1A14);
        int cx = (x0 + x1) / 2;
        int state = ClientPhoneData.callState;
        if (state != Phone.ACTIVE) this.addingToCall = false;
        if (this.addingToCall) {
            this.drawAddToCall(g, x0, y0, x1, y1);
            return;
        }
        String name = ClientPhoneData.callName;
        int people = ClientPhoneData.callPeople.size();
        // a round picture with their first letter
        int ay = y0 + 22;
        round(g, cx - 18, ay, cx + 18, ay + 36, 0xFF2E7A53, 12);
        // (a group call: how many are on it besides you)
        String initial = people > 1 ? "+" + people : name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
        g.centeredText(this.font, initial, cx, ay + 14, 0xFFFFFFFF);
        // the names: two lines at most (a group call's list runs long)
        List<FormattedCharSequence> nameLines = this.font.split(Component.literal(name), x1 - x0 - 8);
        if (nameLines.size() > 1) ay -= 5;
        for (int i = 0; i < Math.min(2, nameLines.size()); i++) g.centeredText(this.font, nameLines.get(i), cx, ay + 44 + i * 10, TEXT);
        if (nameLines.size() > 1) ay += 10;
        String status = switch (state) {
            case Phone.CALLING -> "Calling" + ".".repeat((int) (System.currentTimeMillis() / 400 % 4));
            case Phone.RINGING -> "Incoming call";
            default -> Phone.duration(System.currentTimeMillis() - ClientPhoneData.callStartLocal);
        };
        g.centeredText(this.font, status, cx, ay + 56, state == Phone.RINGING ? 0xFF9CF0B4 : DIM);
        if (state == Phone.ACTIVE) {
            String how = ClientPhoneData.voice ? "Just talk" : "No voice chat: type below";
            g.centeredText(this.font, how, cx, ay + 68, ClientPhoneData.voice ? GREEN : 0xFFFFD86A);
            if (ClientPhoneData.voice) g.centeredText(this.font, "Close the phone:", cx, ay + 84, DIM);
            if (ClientPhoneData.voice) g.centeredText(this.font, "the call stays on", cx, ay + 94, DIM);
        }

        int by = y1 - (state == Phone.ACTIVE && !ClientPhoneData.voice ? 56 : 36);
        if (state == Phone.RINGING) {
            this.callButton(g, cx - 30, by, GREEN, "Answer", () -> send(Phone.ANSWER, Phone.NOBODY, ""));
            this.callButton(g, cx + 30, by, RED, "Decline", () -> send(Phone.DECLINE, Phone.NOBODY, ""));
        } else if (state == Phone.ACTIVE && people < Phone.MAX_ON_CALL - 1) {
            // ring someone else into the call
            this.addButton(g, cx - 30, by, () -> { this.addingToCall = true; this.scroll = 0; });
            this.callButton(g, cx + 30, by, RED, "Hang up", () -> send(Phone.HANG_UP, Phone.NOBODY, ""));
        } else {
            this.callButton(g, cx, by, RED, "Hang up", () -> send(Phone.HANG_UP, Phone.NOBODY, ""));
        }
        if (state == Phone.ACTIVE && !ClientPhoneData.voice) {
            this.input.visible = true;
            this.input.setX(x0 + 3);
            this.input.setY(y1 - 17);
            this.input.setWidth(x1 - x0 - 6);
            this.input.setHint(Component.literal("Say something"));
        }
    }

    // the call's Add button: a green circle with a plus
    private void addButton(GuiGraphicsExtractor g, int cx, int y, Runnable action) {
        round(g, cx - 11, y, cx + 11, y + 22, GREEN, 8);
        g.fill(cx - 5, y + 10, cx + 5, y + 12, 0xFFFFFFFF);
        g.fill(cx - 1, y + 6, cx + 1, y + 16, 0xFFFFFFFF);
        g.centeredText(this.font, "Add", cx, y + 25, TEXT);
        this.spots.add(new Spot(cx - 14, y, cx + 14, y + 34, action));
    }

    // Picking someone to ring into the call: everyone online who isn't on it already (or blocked)
    private void drawAddToCall(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        g.fill(x0, y0, x1, y0 + 16, 0x60000000);
        g.text(this.font, "‹", x0 + 4, y0 + 4, ACCENT, false);
        this.spots.add(new Spot(x0, y0, x0 + 16, y0 + 16, () -> this.addingToCall = false));
        g.centeredText(this.font, "Add to call", (x0 + x1) / 2, y0 + 4, TEXT);
        List<PhoneSyncPacket.Entry> free = new ArrayList<>();
        for (PhoneSyncPacket.Entry e : this.everyone()) {
            if (e.online() && !e.blocked() && !ClientPhoneData.callPeople.contains(e.id())) free.add(e);
        }
        int top = y0 + 17;
        if (free.isEmpty()) {
            int y = top + 14;
            for (FormattedCharSequence line : this.font.split(Component.literal("Nobody else is online to add."), x1 - x0 - 12)) {
                g.centeredText(this.font, line, (x0 + x1) / 2, y, DIM);
                y += 10;
            }
            return;
        }
        this.scroll = Math.min(this.scroll, Math.max(0, free.size() * ROW - (y1 - top)));
        g.enableScissor(x0, top, x1, y1);
        int y = top - this.scroll;
        for (PhoneSyncPacket.Entry e : free) {
            if (y + ROW > top && y < y1) {
                g.fill(x0 + 2, y + ROW - 1, x1 - 2, y + ROW, 0x30FFFFFF);
                g.fill(x0 + 4, y + 5, x0 + 8, y + 9, GREEN);
                g.text(this.font, this.font.plainSubstrByWidth(e.name(), x1 - x0 - 30), x0 + 11, y + 3, TEXT, false);
                g.text(this.font, this.font.plainSubstrByWidth(jobs(e.jobs()), x1 - x0 - 30), x0 + 11, y + 13, DIM, false);
                g.text(this.font, "+", x1 - 10, y + 7, GREEN, false);
                UUID id = e.id();
                this.spots.add(new Spot(x0, Math.max(y, top), x1, Math.min(y + ROW, y1), () -> {
                    send(Phone.CALL, id, "");
                    this.addingToCall = false;
                }));
            }
            y += ROW;
        }
        g.disableScissor();
    }

    private void callButton(GuiGraphicsExtractor g, int cx, int y, int color, String label, Runnable action) {
        round(g, cx - 11, y, cx + 11, y + 22, color, 8);
        handset(g, cx, y + 11, 0xFFFFFFFF);
        g.centeredText(this.font, label, cx, y + 25, TEXT);
        this.spots.add(new Spot(cx - 14, y, cx + 14, y + 34, action));
    }

    // a filled box with its corners cut off (r: how much)
    static void round(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int color, int r) {
        r = Math.min(r, Math.min((x1 - x0) / 2, (y1 - y0) / 2));
        for (int i = 0; i < r; i++) {
            // a quarter circle, row by row
            int inset = r - (int) Math.round(Math.sqrt(r * r - (r - i - 0.5) * (r - i - 0.5)));
            g.fill(x0 + inset, y0 + i, x1 - inset, y0 + i + 1, color);
            g.fill(x0 + inset, y1 - i - 1, x1 - inset, y1 - i, color);
        }
        g.fill(x0, y0 + r, x1, y1 - r, color);
    }

    // an old phone handset, 9x5, centred on (cx, cy): the font's ☎ is too small to read
    static void handset(GuiGraphicsExtractor g, int cx, int cy, int color) {
        int x = cx - 4;
        int y = cy - 2;
        g.fill(x + 1, y, x + 8, y + 1, color);
        g.fill(x, y + 1, x + 9, y + 2, color);
        g.fill(x, y + 2, x + 3, y + 3, color);
        g.fill(x + 6, y + 2, x + 9, y + 3, color);
        g.fill(x, y + 3, x + 2, y + 5, color);
        g.fill(x + 7, y + 3, x + 9, y + 5, color);
    }
}
