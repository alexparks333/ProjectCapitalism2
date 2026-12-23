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

    private enum Page { HOME, MESSAGES, CONTACTS, DIRECTORY, THREAD, SETTINGS, ADD_CONTACT, EWALLET }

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

    // the market tabs ask for fresh prices every 2 seconds while they're showing
    private int marketPoll;

    @Override
    public void tick() {
        super.tick();
        if (this.page == Page.EWALLET && this.walletTab != WalletTab.WALLET && ++this.marketPoll >= 40) {
            this.marketPoll = 0;
            send(Phone.MARKET, Phone.NOBODY, "");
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
            case "ewallet" -> { this.openEWallet(); this.walletTab = WalletTab.WALLET; }
            case "bitcoin" -> { this.openEWallet(); this.walletTab = WalletTab.BITCOIN; }
            case "ai" -> { this.openEWallet(); this.walletTab = WalletTab.AI; }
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
        } else if (this.page == Page.EWALLET) {
            // Enter in the Wallet tab withdraws (like its button); the Bitcoin tab only buys or sells by its buttons
            if (this.walletTab != WalletTab.WALLET) return;
            long want = this.typedNuggets(Long.MAX_VALUE);
            if (want <= 0) return;
            send(Phone.EWALLET_WITHDRAW, Phone.NOBODY, text.equalsIgnoreCase("all") ? "all" : String.valueOf(want));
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
                case EWALLET -> this.drawEWallet(g, x0, top, x1, y1);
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
        // two by two (the names are too long for three in a row), the E-Wallet under them; Settings gets a "!" while voice
        // chat needs setting up
        int iy = y0 + 38;
        this.app(g, cx - 50, iy, "Messages", 0xFF3FBF5C, "✉", ClientPhoneData.unreadTotal(), () -> this.go(Page.MESSAGES));
        this.app(g, cx + 18, iy, "Contacts", 0xFFE89A3C, "☺", 0, () -> this.go(Page.CONTACTS));
        this.app(g, cx - 50, iy + 46, "Yellow Pages", 0xFFE8C21E, "⚒", 0, () -> this.go(Page.DIRECTORY));
        this.app(g, cx + 18, iy + 46, "Settings", 0xFF7C8594, "⚙",
            VoiceSettings.status() == VoiceSettings.Status.NEEDS_SETUP ? -1 : 0, () -> this.go(Page.SETTINGS));
        // the E-Wallet (DataCenters.md): gold kept in Data Center Cores, taken out anywhere
        this.app(g, cx - 50, iy + 92, "E-Wallet", 0xFF1FB8C8, "$", 0, this::openEWallet);
        int ty = iy + 142;
        VoiceSettings.Status voice = VoiceSettings.status();
        String hint = ClientPhoneData.voice ? "Calls carry your voice. People near you hear you anyway."
            : voice == VoiceSettings.Status.NEEDS_SETUP ? "Set up voice chat in Settings to talk on calls."
            : voice == VoiceSettings.Status.NOT_INSTALLED ? "Calls are typed (no voice chat). Texts and calls are free."
            : "Voice chat isn't on: see Settings. Calls are typed till then.";
        List<FormattedCharSequence> lines = this.font.split(Component.literal(hint), x1 - x0 - 16);
        for (FormattedCharSequence line : lines) {
            if (ty > y1 - 10) break;   // (a short window: no room for all of it under three rows of apps)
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

    // ---- the E-Wallet (DataCenters.md): gold kept in Data Center Cores, taken out anywhere; and the markets ----

    // the E-Wallet's tabs: the wallet itself, and the two markets (DataCenters.md > Markets)
    private enum WalletTab { WALLET, BITCOIN, AI }

    private WalletTab walletTab = WalletTab.WALLET;
    // how many nights the next AI startup runs (Markets.RUN_NIGHTS)
    private int aiNights = 3;

    // what there is to invest: E-Wallet gold only (gold carried has to go in a data center first)
    private static String eWalletLine(long nuggets) {
        return nuggets > 0 ? "E-Wallet to invest: " + com.alexh.capitalism.datacenter.Markets.nuggetsText(nuggets)
            : "E-Wallet empty: put gold in a data center";
    }

    // what this pitch pays for this many nights (each pitch rolls its own: Markets.newPitches)
    private static double aiMult(com.alexh.capitalism.network.MarketSyncPacket.PitchEntry p, int nights) {
        int i = com.alexh.capitalism.datacenter.Markets.index(nights);
        return i < 0 || i >= p.mults().size() ? 1.1 : p.mults().get(i);
    }

    private static final int GOLD_TEXT = 0xFFF2C94C;
    private static final int BTC = 0xFFF7931A;
    private static final int AI_PINK = 0xFFC86CF0;

    private void openEWallet() {
        this.go(Page.EWALLET);
        send(Phone.EWALLET, Phone.NOBODY, "");
        send(Phone.MARKET, Phone.NOBODY, "");
    }

    // the amounts one tap takes out (gold; 0 = all)
    private static final int[] TAKE = {1, 5, 10, 25, 64, 0};

    private void drawEWallet(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1) {
        this.header(g, x0, y0, x1, "E-Wallet", true);
        // the tabs
        int ty = y0 + 18;
        WalletTab[] tabs = WalletTab.values();
        String[] names = {"Wallet", "Bitcoin", "AI"};
        int[] colors = {0xFF1F8A9A, BTC, AI_PINK};
        int tw = (x1 - x0 - 4) / tabs.length;
        for (int i = 0; i < tabs.length; i++) {
            int tx = x0 + 2 + i * tw;
            boolean on = this.walletTab == tabs[i];
            round(g, tx + 1, ty, tx + tw - 1, ty + 13, on ? colors[i] : 0xFF2A3340, 3);
            g.centeredText(this.font, names[i], tx + tw / 2, ty + 3, on ? TEXT : DIM);
            WalletTab tab = tabs[i];
            this.spots.add(new Spot(tx, ty, tx + tw, ty + 13, () -> {
                this.walletTab = tab;
                this.scroll = 0;
                this.input.setValue("");
                this.marketPoll = 0;
                send(tab == WalletTab.WALLET ? Phone.EWALLET : Phone.MARKET, Phone.NOBODY, "");
            }));
        }
        int top = ty + 17;
        switch (this.walletTab) {
            case WALLET -> this.drawWalletTab(g, x0, top, x1, y1);
            case BITCOIN -> this.drawBitcoinTab(g, x0, top, x1, y1);
            case AI -> this.drawAiTab(g, x0, top, x1, y1);
        }
    }

    // The whole E-Wallet: every data center you have gold in, added up (each one's share tracked on its own: a destroyed
    // core loses only its share, a hot one locks only its share). The balance (big), what's frozen, what you carry; tap
    // an amount (it goes in the box) or type one, then Withdraw; then each data center, two lines each: where, and how
    // much (FROZEN in red when its racks are too hot, GONE if the core's gone)
    private void drawWalletTab(GuiGraphicsExtractor g, int x0, int y, int x1, int y1) {
        int cx = (x0 + x1) / 2;
        long total = ClientPhoneData.ewalletTotal;
        long waiting = ClientPhoneData.ewalletWaiting;
        long frozen = Math.max(0, total - ClientPhoneData.ewalletAvailable - waiting);
        g.centeredText(this.font, "Balance", cx, y, DIM);
        String balance = total < 0 ? "..." : com.alexh.capitalism.datacenter.Markets.nuggetsText(total);
        g.pose().pushMatrix();
        g.pose().translate(cx, y + 11);
        g.pose().scale(1.5F, 1.5F);
        g.centeredText(this.font, balance, 0, 0, GOLD_TEXT);
        g.pose().popMatrix();
        y += 26;
        if (frozen > 0) {
            g.centeredText(this.font, com.alexh.capitalism.datacenter.Markets.nuggetsText(frozen) + " frozen (too hot)", cx, y, RED);
            y += 10;
        }
        // market cash that doesn't fit in their data centers yet (DataCenters.settle): in as they take gold out
        if (waiting > 0) {
            g.centeredText(this.font, com.alexh.capitalism.datacenter.Markets.nuggetsText(waiting) + " waiting for room", cx, y, GOLD_TEXT);
            y += 10;
        }
        g.centeredText(this.font, "Carrying " + com.alexh.capitalism.datacenter.Markets.nuggetsText(ClientPhoneData.ewalletCarried), cx, y, DIM);
        y += 13;
        // the amounts, three to a row: a tap puts it in the box
        int gap = 3;
        int bw = (x1 - x0 - 8 - gap * 2) / 3;
        String typed = this.input.getValue().strip();
        for (int i = 0; i < TAKE.length; i++) {
            int bx = x0 + 4 + (i % 3) * (bw + gap), by = y + (i / 3) * 17;
            String value = TAKE[i] == 0 ? "all" : String.valueOf(TAKE[i]);
            boolean on = typed.equalsIgnoreCase(value);
            round(g, bx, by, bx + bw, by + 14, on ? 0xFF1F8A9A : 0xFF2A3340, 3);
            g.centeredText(this.font, TAKE[i] == 0 ? "All" : TAKE[i] + " g", bx + bw / 2, by + 3, on ? TEXT : DIM);
            this.spots.add(new Spot(bx, by, bx + bw, by + 14, () -> this.input.setValue(value)));
        }
        y += 36;
        this.showInput(x0, y, x1, "Gold to take out");
        y += 19;
        long want = this.typedNuggets(ClientPhoneData.ewalletAvailable);
        String label = want <= 0 ? "Withdraw" : "Withdraw " + (typed.equalsIgnoreCase("all") ? "all" : typed + " g");
        this.button(g, x0 + 4, y, x1 - 4, label, 0xFF1F8A9A, want > 0 && ClientPhoneData.ewalletAvailable > 0
            ? () -> {
                send(Phone.EWALLET_WITHDRAW, Phone.NOBODY, typed.equalsIgnoreCase("all") ? "all" : String.valueOf(want));
                this.input.setValue("");
            } : null);
        y += 19;
        // where it is
        List<com.alexh.capitalism.network.EWalletSyncPacket.Entry> cores = ClientPhoneData.ewalletCores;
        if (cores.isEmpty() || waiting > 0 && ClientPhoneData.ewalletAvailable <= 0) {
            for (FormattedCharSequence line : this.font.split(Component.literal(waiting > 0
                ? "Winnings wait till they fit in your data centers (8 g a cooled rack). Take gold out or cool more racks and more comes in."
                : "Put gold in at a Data Center Core (Server Racks round it). Take it out here, anywhere."), x1 - x0 - 10)) {
                g.centeredText(this.font, line, cx, y, DIM);
                y += 10;
            }
            return;
        }
        g.text(this.font, "Your data centers:", x0 + 4, y, DIM, false);
        y += 11;
        for (com.alexh.capitalism.network.EWalletSyncPacket.Entry core : cores) {
            if (y > y1 - 19) break;
            g.text(this.font, this.font.plainSubstrByWidth(core.where(), x1 - x0 - 8), x0 + 4, y, TEXT, false);
            String amount = com.alexh.capitalism.datacenter.Markets.nuggetsText(core.nuggets());
            g.text(this.font, amount, x0 + 10, y + 9, GOLD_TEXT, false);
            String state = !core.running() ? "GONE" : core.frozen() ? "FROZEN" : "";
            if (!state.isEmpty()) g.text(this.font, state, x1 - 4 - this.font.width(state), y + 9, RED, false);
            y += 20;
        }
    }

    // the box's whole gold, in nuggets ("all": everything they can take); 0 if it's not a number
    private long typedNuggets(long all) {
        String typed = this.input.getValue().strip();
        if (typed.equalsIgnoreCase("all")) return all;
        if (!typed.matches("\\d{1,7}")) return 0;
        return Long.parseLong(typed) * com.alexh.capitalism.economy.GoldMoney.INGOT;
    }

    private void showInput(int x0, int y, int x1, String hint) {
        this.input.visible = true;
        this.input.setX(x0 + 3);
        this.input.setY(y);
        this.input.setWidth(x1 - x0 - 6);
        this.input.setHint(Component.literal(hint));
    }

    // a small button; `action` null: greyed out
    private void button(GuiGraphicsExtractor g, int x0, int y, int x1, String label, int color, @org.jspecify.annotations.Nullable Runnable action) {
        round(g, x0, y, x1, y + 14, action == null ? 0xFF2A3340 : color, 3);
        g.centeredText(this.font, label, (x0 + x1) / 2, y + 3, action == null ? DIM : TEXT);
        if (action != null) this.spots.add(new Spot(x0, y, x1, y + 14, action));
    }

    // Bitcoin, one thing to a line: the name and OPEN / CLOSED / DEAD; the price (big, gold, with a decimal); today's
    // change; today's chart (green up, red down, the open as a dashed line); what you hold, what it's worth, your gain;
    // 10 / 100 / 500 gold (into the box) or type gold, then Buy / Sell (that much gold's worth) / Sell all;
    // the last headline
    private void drawBitcoinTab(GuiGraphicsExtractor g, int x0, int y, int x1, int y1) {
        com.alexh.capitalism.network.MarketSyncPacket m = ClientPhoneData.market;
        if (m == null) {
            g.centeredText(this.font, "Loading...", (x0 + x1) / 2, y + 20, DIM);
            return;
        }
        boolean dead = m.price() <= 0;
        double change = m.open() > 0 ? m.price() / m.open() - 1 : 0;
        int up = change >= 0 ? GREEN : RED;
        g.text(this.font, "₿ Bitcoin", x0 + 4, y, BTC, false);
        String status = dead ? "DEAD" : m.marketOpen() ? "OPEN" : "CLOSED";
        g.text(this.font, status, x1 - 4 - this.font.width(status), y, !dead && m.marketOpen() ? GREEN : RED, false);
        y += 12;
        g.pose().pushMatrix();
        g.pose().translate(x0 + 4, y);
        g.pose().scale(1.5F, 1.5F);
        g.text(this.font, com.alexh.capitalism.datacenter.Markets.priceText(Math.max(0, m.price())), 0, 0, dead ? RED : GOLD_TEXT, false);
        g.pose().popMatrix();
        y += 15;
        g.text(this.font, dead ? "It's worth nothing now." : com.alexh.capitalism.datacenter.Markets.percentText(change) + " today",
            x0 + 4, y, dead ? RED : up, false);
        y += 12;

        // today's chart
        int cx0 = x0 + 3, cx1 = x1 - 3, cy0 = y, cy1 = y + 38;
        g.fill(cx0, cy0, cx1, cy1, 0x50000000);
        List<Float> pts = m.points();
        double base = Math.max(m.open(), 1e-6);
        double lo = base, hi = base;
        for (float p : pts) {
            lo = Math.min(lo, p);
            hi = Math.max(hi, p);
        }
        double pad = Math.max((hi - lo) * 0.12, base * 0.01);
        lo -= pad;
        hi += pad;
        int w = cx1 - cx0 - 2, h = cy1 - cy0 - 2;
        int openY = cy1 - 1 - (int) Math.round((base - lo) / (hi - lo) * h);
        for (int x = cx0 + 1; x < cx1 - 1; x += 4) g.fill(x, openY, x + 2, openY + 1, 0x80FFFFFF);
        // the day so far fills the chart from the left: 27 steps make a whole trading day
        int n = pts.size();
        double perStep = w / 26.0;
        int lastY = openY;
        for (int i = 0; i < n; i++) {
            int px = cx0 + 1 + (int) Math.round(Math.min(i, 26) * perStep);
            int py = cy1 - 1 - (int) Math.round((pts.get(i) - lo) / (hi - lo) * h);
            if (i > 0) {
                int prevX = cx0 + 1 + (int) Math.round(Math.min(i - 1, 26) * perStep);
                for (int x = prevX; x <= px; x++) {
                    int yy = prevX == px ? py : lastY + (py - lastY) * (x - prevX) / Math.max(1, px - prevX);
                    g.fill(x, yy, x + 1, cy1 - 1, (up & 0x00FFFFFF) | 0x28000000);
                    g.fill(x, yy, x + 1, yy + 1, up);
                }
                g.fill(px, Math.min(lastY, py), px + 1, Math.max(lastY, py) + 1, up);
            }
            lastY = py;
            if (i == n - 1) g.fill(px - 1, py - 1, px + 2, py + 2, 0xFFFFFFFF);
        }
        if (!m.marketOpen() || dead) {
            String closed = dead ? "Dead" : "Closed · opens 6:00 am";
            int cw = this.font.width(closed);
            g.fill((cx0 + cx1) / 2 - cw / 2 - 3, cy0 + 13, (cx0 + cx1) / 2 + cw / 2 + 3, cy0 + 25, 0xD0101520);
            g.centeredText(this.font, closed, (cx0 + cx1) / 2, cy0 + 15, RED);
        }
        y = cy1 + 5;

        // what you hold, a line each
        if (m.coins() > 0) {
            long worth = (long) (m.coins() * Math.max(0, m.price()) * com.alexh.capitalism.economy.GoldMoney.INGOT);
            long gain = worth - m.cost();
            g.text(this.font, String.format(Locale.ROOT, "You hold %.6f ₿", m.coins()), x0 + 4, y, TEXT, false);
            g.text(this.font, "Worth " + com.alexh.capitalism.datacenter.Markets.nuggetsText(worth), x0 + 4, y + 10, GOLD_TEXT, false);
            String gs = (gain >= 0 ? "+" : "-") + com.alexh.capitalism.datacenter.Markets.nuggetsText(Math.abs(gain))
                + (m.cost() > 0 ? " (" + com.alexh.capitalism.datacenter.Markets.percentText(worth / (double) m.cost() - 1) + ")" : "");
            g.text(this.font, gs, x0 + 4, y + 20, gain >= 0 ? GREEN : RED, false);
        } else {
            g.text(this.font, "You don't hold any yet.", x0 + 4, y, DIM, false);
            g.text(this.font, "Buy any amount of gold's worth.", x0 + 4, y + 10, DIM, false);
        }
        // only E-Wallet gold (in data centers) can be invested, never what you carry
        g.text(this.font, eWalletLine(m.spendable()), x0 + 4, y + (m.coins() > 0 ? 30 : 20), m.spendable() > 0 ? DIM : RED, false);
        if (m.coins() > 0) y += 10;
        y += 33;

        // an amount (tap one: it goes in the box, or type one), then Buy / Sell / Sell all
        boolean open = m.marketOpen() && !dead;
        int gap = 3;
        int bw = (x1 - x0 - 8 - gap * 2) / 3;
        String typed = this.input.getValue().strip();
        int[] amounts = {10, 100, 500};
        for (int i = 0; i < 3; i++) {
            int bx = x0 + 4 + i * (bw + gap);
            String value = String.valueOf(amounts[i]);
            boolean on = typed.equals(value);
            round(g, bx, y, bx + bw, y + 14, on ? BTC : 0xFF2A3340, 3);
            g.centeredText(this.font, amounts[i] + " g", bx + bw / 2, y + 3, on ? TEXT : DIM);
            this.spots.add(new Spot(bx, y, bx + bw, y + 14, () -> this.input.setValue(value)));
        }
        y += 17;
        this.showInput(x0, y, x1, dead ? "Bitcoin is dead" : open ? "Gold amount" : "Closed till 6:00 am");
        y += 19;
        long want = typed.matches("\\d{1,7}") ? Long.parseLong(typed) * com.alexh.capitalism.economy.GoldMoney.INGOT : 0;
        int bx0 = x0 + 4, bx1 = bx0 + bw + gap, bx2 = bx1 + bw + gap;
        this.button(g, bx0, y, bx0 + bw, "Buy", 0xFF2E9E50, open && want > 0 && m.spendable() > 0
            ? () -> { send(Phone.BTC_BUY, Phone.NOBODY, String.valueOf(want)); this.input.setValue(""); } : null);
        this.button(g, bx1, y, bx1 + bw, "Sell", 0xFFB0503A, open && want > 0 && m.coins() > 0
            ? () -> { send(Phone.BTC_SELL, Phone.NOBODY, "gold:" + want); this.input.setValue(""); } : null);
        this.button(g, bx2, y, bx2 + bw, "Sell all", 0xFFB0503A, open && m.coins() > 0 ? () -> send(Phone.BTC_SELL, Phone.NOBODY, "all") : null);
        y += 19;
        // the last headline
        for (FormattedCharSequence line : this.font.split(Component.literal(m.btcNews()), x1 - x0 - 8)) {
            if (y > y1 - 9) break;
            g.text(this.font, line, x0 + 4, y, DIM, false);
            y += 9;
        }
    }

    // which of today's AI pitches is picked
    private int aiPitch;

    private static int chanceColor(float chance) {
        return chance >= 0.6F ? GREEN : chance >= 0.4F ? 0xFFE8C21E : RED;
    }

    // AI: today's three pitches (a name and its % of success; tap one), its line; how long (1, 3, 7 nights) and what
    // it pays if it makes it; one Fund button at that length's price (25 / 75 / 150 gold, no other amounts); then your
    // startups (scrolls): name, % of success now,
    // what you put in and what it pays, nights left, last night's news
    private void drawAiTab(GuiGraphicsExtractor g, int x0, int y, int x1, int y1) {
        com.alexh.capitalism.network.MarketSyncPacket m = ClientPhoneData.market;
        if (m == null) {
            g.centeredText(this.font, "Loading...", (x0 + x1) / 2, y + 20, DIM);
            return;
        }
        g.text(this.font, "Pitches today", x0 + 4, y, AI_PINK, false);
        g.text(this.font, "% success", x1 - 4 - this.font.width("% success"), y, DIM, false);
        y += 11;
        List<com.alexh.capitalism.network.MarketSyncPacket.PitchEntry> pitches = m.pitches();
        this.aiPitch = Math.max(0, Math.min(this.aiPitch, pitches.size() - 1));
        for (int i = 0; i < pitches.size(); i++) {
            var p = pitches.get(i);
            boolean on = i == this.aiPitch;
            round(g, x0 + 3, y, x1 - 3, y + 13, on ? 0xFF5E2F80 : 0xFF2A3340, 3);
            if (on) g.fill(x0 + 3, y + 2, x0 + 5, y + 11, AI_PINK);
            String pct = Math.round(p.chance() * 100) + "%";
            int pw = this.font.width(pct);
            g.text(this.font, this.font.plainSubstrByWidth(p.name(), x1 - x0 - 18 - pw), x0 + 8, y + 3, on ? TEXT : DIM, false);
            g.text(this.font, pct, x1 - 7 - pw, y + 3, chanceColor(p.chance()), false);
            int index = i;
            this.spots.add(new Spot(x0 + 3, y, x1 - 3, y + 13, () -> this.aiPitch = index));
            y += 15;
        }
        var picked = pitches.isEmpty() ? null : pitches.get(this.aiPitch);
        if (picked != null) g.text(this.font, this.font.plainSubstrByWidth("\"" + picked.tagline() + "\"", x1 - x0 - 8), x0 + 4, y, 0xFF9C86B0, false);
        y += 12;

        // how long (nights), then how much
        int gap = 3;
        int[] nights = com.alexh.capitalism.datacenter.Markets.RUN_NIGHTS;
        int lw = this.font.width("Nights") + 4;
        g.text(this.font, "Nights", x0 + 4, y + 3, DIM, false);
        int bw = (x1 - x0 - 8 - lw - gap * (nights.length - 1)) / nights.length;
        for (int i = 0; i < nights.length; i++) {
            int bx = x0 + 4 + lw + i * (bw + gap);
            int nn = nights[i];
            boolean on = this.aiNights == nn;
            round(g, bx, y, bx + bw, y + 14, on ? AI_PINK : 0xFF2A3340, 3);
            g.centeredText(this.font, String.valueOf(nn), bx + bw / 2, y + 3, on ? TEXT : DIM);
            this.spots.add(new Spot(bx, y, bx + bw, y + 14, () -> this.aiNights = nn));
        }
        y += 17;
        if (picked != null) {
            double mult = aiMult(picked, this.aiNights);
            g.centeredText(this.font, this.aiNights + (this.aiNights == 1 ? " night" : " nights") + ": pays x" + com.alexh.capitalism.datacenter.Markets.multText(mult) + " if it makes it", (x0 + x1) / 2, y, GOLD_TEXT);
        }
        y += 11;
        // one price for each length: the Fund button says what it costs and what it pays
        boolean full = m.runs().size() >= com.alexh.capitalism.datacenter.Markets.MAX_RUNS;
        long stake = com.alexh.capitalism.datacenter.Markets.stakeGold(this.aiNights);
        long nuggets = stake * com.alexh.capitalism.economy.GoldMoney.INGOT;
        String label = full ? com.alexh.capitalism.datacenter.Markets.MAX_RUNS + " startups is the most"
            : picked == null ? "No pitches today"
            : "Fund " + stake + " g, win " + Math.round(Math.floor(stake * aiMult(picked, this.aiNights))) + " g";
        String name = picked == null ? "" : picked.name();
        int length = this.aiNights;
        this.button(g, x0 + 4, y, x1 - 4, label, 0xFF7A3EA8, picked != null && !full && m.spendable() >= nuggets
            ? () -> send(Phone.AI_FUND, Phone.NOBODY, name + "|" + length) : null);
        y += 18;
        g.centeredText(this.font, eWalletLine(m.spendable()), (x0 + x1) / 2, y, m.spendable() > 0 ? DIM : RED);
        y += 12;

        // your startups
        g.fill(x0 + 3, y - 2, x1 - 3, y - 1, 0xFF2A3340);
        String count = m.runs().size() + "/" + com.alexh.capitalism.datacenter.Markets.MAX_RUNS;
        g.text(this.font, "Your startups", x0 + 4, y + 1, TEXT, false);
        g.text(this.font, count, x1 - 4 - this.font.width(count), y + 1, DIM, false);
        y += 12;
        if (m.runs().isEmpty()) {
            for (FormattedCharSequence line : this.font.split(Component.literal(
                "Its % of success moves every night. When its nights are up it makes it and pays out, or goes bust and you lose it all."), x1 - x0 - 8)) {
                if (y > y1 - 9) break;
                g.text(this.font, line, x0 + 4, y, DIM, false);
                y += 9;
            }
            return;
        }
        int row = 31;
        this.scroll = Math.min(this.scroll, Math.max(0, m.runs().size() * row - (y1 - y)));
        g.enableScissor(x0, y, x1, y1);
        int ry = y - this.scroll;
        for (com.alexh.capitalism.network.MarketSyncPacket.RunEntry r : m.runs()) {
            if (ry > y1) break;
            if (ry + row >= y) {
                String pct = Math.round(r.chance() * 100) + "%";
                int moved = Math.round(r.moved() * 100);
                String move = moved == 0 ? "" : (moved > 0 ? " +" : " ") + moved;
                int pw = this.font.width(pct + move);
                g.text(this.font, this.font.plainSubstrByWidth(r.name(), x1 - x0 - 14 - pw), x0 + 4, ry, TEXT, false);
                g.text(this.font, pct, x1 - 4 - pw, ry, chanceColor(r.chance()), false);
                if (!move.isEmpty()) g.text(this.font, move, x1 - 4 - this.font.width(move), ry, moved > 0 ? GREEN : RED, false);
                String money = com.alexh.capitalism.datacenter.Markets.nuggetsText(r.stake()) + " pays x"
                    + com.alexh.capitalism.datacenter.Markets.multText(r.mult());
                String left = r.left() + (r.left() == 1 ? " night" : " nights");
                g.text(this.font, money, x0 + 4, ry + 10, GOLD_TEXT, false);
                g.text(this.font, left, x1 - 4 - this.font.width(left), ry + 10, AI_PINK, false);
                g.text(this.font, this.font.plainSubstrByWidth(r.news(), x1 - x0 - 10), x0 + 4, ry + 20, 0xFF6A7488, false);
            }
            ry += row;
        }
        g.disableScissor();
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
