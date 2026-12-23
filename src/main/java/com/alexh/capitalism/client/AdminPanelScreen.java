package com.alexh.capitalism.client;

import com.alexh.capitalism.core.AdminPanel;
import com.alexh.capitalism.network.AdminPanelPacket;
import com.alexh.capitalism.network.AdminSetPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// /admin panel (core/AdminPanel): the server's live admin panel, operators only. Three tabs:
//  - Settings: every setting in capitalism-server.toml by section. Click a value to change it (Enter saves, Esc
//    cancels); on/off settings flip with a click. Hover a row for what it does.
//  - Banker: every item the Banker buys with its price ("54" = 54 nuggets each, "1/2" = a nugget for 2, "0" = not
//    bought). What it really pays shows under the name (NPC shop prices and crafting caps can make it less).
//    "+ Held item" adds what's in your hand.
//  - Commands: every operator command and what it does. Click one and it's typed into chat for you to finish.
// The search box filters the tab. Changes wait (a gold bar) until Save sends them all (network/AdminSetPacket); Undo drops
// them; Reset puts a setting or price back to the mod default. The server saves them, says so in chat
// and sends the new figures back.
public class AdminPanelScreen extends Screen {

    private static final int PANEL = 0xF0181820;
    private static final int EDGE = 0xFF8A2A2A;
    private static final int EDGE_LIGHT = 0xFFE0A040;
    private static final int ROW = 0x30FFFFFF;
    private static final int ROW_HOVER = 0x50FFE0A0;
    private static final int TEXT = 0xFFF0F0F0;
    private static final int DIM = 0xFF9A9AA8;
    private static final int GOLD = 0xFFFFD34A;
    private static final int GREEN = 0xFF6CF08A;
    private static final int RED = 0xFFFF6A5A;
    private static final int SECTION = 0xFFE0A040;
    private static final int VALUE_W = 74;
    private static final int RESET_W = 34;
    private static final int LIST_TOP = 58;
    private static final String[] TABS = {"Settings", "Banker", "Commands"};

    // the last figures from the server (kept so the panel reopens where it was)
    private static List<String> settings = List.of();
    private static List<String> banker = List.of();
    private static int lastTab;
    // the Settings section showing (null: the first); a search looks through every section
    private static @Nullable String shownSection;
    // the Commands group showing (null: the first)
    private static @Nullable String shownCommands;

    // changes made but not saved yet (key -> new value), in the order they were made; Save sends them all
    private static final Map<String, String> pending = new java.util.LinkedHashMap<>();

    // (logging out) forget this server's figures and any unsaved changes, so none of it is shown or saved on the next server
    public static void forget() {
        settings = List.of();
        banker = List.of();
        pending.clear();
    }

    private int tab = lastTab;
    private int scroll;
    private final List<Row> rows = new ArrayList<>();
    private EditBox search;
    private EditBox editor;
    private Button addHeld;
    private Button save;
    private Button undo;
    private @Nullable Row editing;
    // Esc pressed once with unsaved changes (a second Esc throws them away)
    private boolean warned;
    // dragging the scroll bar
    private boolean dragging;
    // this frame's mouse, and the reset button's tooltip if it's under it
    private int mouseX, mouseY;
    private @Nullable Component resetTip;

    // one line of the list: a section heading, a setting, a Banker price or a command. value: what the server has;
    // def: the mod's default ("" if none)
    private record Row(Kind kind, String key, String title, String value, String note, String help, String type, @Nullable ItemStack icon, String def) {
        int height() {
            return kind == Kind.SECTION ? 16 : 24;
        }

        // what it shows: the unsaved value if there is one
        String shown() {
            return pending.getOrDefault(key, value);
        }

        boolean changed() {
            return pending.containsKey(key);
        }

        // differs from the default (so the reset button shows)
        boolean resettable() {
            return (kind == Kind.SETTING || kind == Kind.PRICE) && !def.isEmpty() && !same(shown(), def, type);
        }
    }

    // "6" and "6.0" are the same number; "true" and "TRUE" the same switch
    private static boolean same(String a, String b, String type) {
        if (a.equals(b)) return true;
        try {
            if (type.equals("D") || type.equals("I") || type.equals("L")) return Double.parseDouble(a) == Double.parseDouble(b);
        } catch (NumberFormatException ignored) {
            return false;
        }
        return a.equalsIgnoreCase(b);
    }

    private enum Kind { SECTION, SETTING, PRICE, COMMAND }

    // every operator command: what's typed, what it does (keep matching the commands; Economy.md > Admin panel)
    private static final String[][] COMMANDS = {
        {"Admin", null},
        {"/admin panel", "This panel."},
        {"/admin jobs reset <player>", "Back to the very start: no jobs, one Essential and one Fun slot. Asks to confirm if they'd lose Wishing Star slots."},
        {"/admin jobs clear <player>", "Clears their jobs so they pick again in /pick; their job slots are kept."},
        {"/admin jobs give <player> <job>", "Puts a job straight into a free slot (no /pick, no Changing Star). Says why not if there's no free slot or it clashes (Cook / Farmer)."},
        {"/admin jobs take <player> <job>", "Takes one job away; its slot stays, free (they pick again in /pick, or /admin jobs give)."},
        {"/admin jobs slot <player> <essential|fun> add", "One more job slot of that kind (2 at most): for a lost Wishing Star. remove: takes away an EMPTY extra slot."},
        {"/admin player <player>", "What they have: jobs and slots, health, food, water, drinks today, death tax owed, where they are."},
        {"/admin player <player> heal", "Health, food and water full (gold drops too), sober, fire out, warm and dry. For a death that was the mod's fault."},
        {"/admin stock bloodmoonmerchant <player> refill", "They can buy the Blood Merchant's Essential Wishing Star again."},
        {"/admin stock bloodmoonmerchant <player> drain", "They can't buy the Essential Wishing Star (counted as having had it)."},
        {"/admin world start", "Starts the game: calendar to Fall 18, jobs open, food and water start going down, Blood Moon / Purge countdowns after 5 quiet days, the slot jackpot back to 25 gold, the Order Board from scratch (Friendship 0, standings cleared, a fresh batch), the Boss Chart wiped (every boss a silhouette again)."},
        {"/admin world release", "Opens the park: everyone can leave it. (Late joiners after this are never held.)"},
        {"/admin world restart", "Back to pre-game: everyone to the park, held there, no job picks, food and water frozen. Jobs, gold and items are kept."},
        {"/admin world status", "Started or not, park open or held, the park's corners and how many spawn points."},
        {"/admin world park <from> <to>", "Sets the park: two corners (x and z; ~ ~ ~ works). Players are held inside it until the release."},
        {"/admin world spawn add", "A spawn point where you stand, facing your way (also: remove = the nearest one, list, clear confirm)."},
        {"Economy", null},
        {"/admin npc banker", "A Banker right where you stand, facing you. Can't be hurt, never despawns."},
        {"/admin npc banker remove", "Takes away the nearest Banker (within 6 blocks)."},
        {"/admin stock restock", "Every NPC shop's stock back to full now (the daily and 20-minute ones)."},
        {"/admin deathtax <player>", "What a player owes Death."},
        {"/admin deathtax <player> forgive", "Wipes a player's death tax debt (out of Purgatory)."},
        {"/admin property create <name>", "A new property from your selection. Then: /property <name> price|rent|sell|lease|evict."},
        {"/admin property delete <name>", "Removes a property."},
        {"Town & NPCs", null},
        {"/admin npc setspot <job>", "Where a job's NPC (or a shopkeeper, like the butcher) stands: here."},
        {"/admin npc removespot <job>", "Removes that NPC's spot."},
        {"/admin npc list", "Every NPC spot."},
        {"/admin npc challenger <bobby|holly|nigel|sleeves>", "In Friendsville: that card game challenger (Card Shop) stands where you stand, facing the way you look; kept for good. They're nowhere till placed. Also: <who> remove."},
        {"/admin npc islander <name> [remove|reset]", "In Friendsville: that islander (daisy, shellby, coco, salty, coral, sandy, marlin, or a challenger) stands where you stand, facing the way you look; remove: gone for good; reset: back at their building's own spot."},
        {"/admin npc removenearest", "Takes away the nearest of the mod's NPCs (within 8 blocks), whatever it is. A Friendsville islander goes for good (back with /admin npc islander <name> reset). Says what it was."},
        {"/admin npc bloodmerchant", "Places the Blood Merchant here (remove: /admin npc bloodmerchant remove)."},
        {"/admin npc bountyclerk", "Places the Bounty Clerk here. Also: tasks <player> [reset], winners [reset]."},
        {"/admin npc fisherman", "Places the Fisherman here. Also: collection <player> [reset]."},
        {"/admin npc salty logbook <player> [reset]", "Shows what a player has logged in Salty's Logbook (Friendsville's catches); reset wipes it and its prize."},
        {"/admin npc olmayor", "Places the Ol' Mayor here (hidden under the Town Hall). Also: remove, progress <player> [reset | set <chapter>]."},
        {"/admin npc olmayor trunk", "Places his Old Trunk here (opened with his key). Also: trunk remove."},
        {"/admin npc olmayor key <player>", "Gives a new Ol' Mayor's Key (for a lost one)."},
        {"/admin npc phoenix", "Places Grandpa Phoenix here (hidden under the docks). Also: remove, progress <player> [reset | set <1-9>]."},
        {"/admin npc phoenix progress", "Moves YOU one step on: Boot Camp chapters, then each crate mission (rewards and keys too). For others: progress <player> next."},
        {"/admin npc phoenix roomkey <player>", "A new Terrorist Room Key, for someone who lost theirs."},
        {"/admin npc bigwheel", "A Big Wheel exactly where you stand (even between two blocks), facing the way you look. Also: remove (the nearest; bets given back)."},
        {"/admin npc bosschart [remove [confirm]]", "The Boss Chart billboard (9 wide, 7 tall) 4 blocks ahead of you, facing you: nine bosses as black silhouettes until the server beats each, then painted and ticked. Only built in open space (never replaces anything). remove: the nearest one (asks first; its record is kept)."},
        {"/admin bosschart [reset [confirm] | mark <boss>]", "Shows which bosses the server has beaten. reset: every boss back to a silhouette (asks first; reset confirm does it). mark <boss>: tick one by hand."},
        {"/admin bigwheel reset", "The nearest Big Wheel starts over as if just placed (new round, seats find it again). If it gets out of sync. Bets and winnings are kept."},
        {"/admin markets close", "Rings the markets' closing bell now: Bitcoin's close, every AI startup's night, new pitches, everyone's report (DataCenters.md > Markets)."},
        {"/admin markets bitcoin <gold>", "Sets Bitcoin's price (gold a coin). Brings a dead Bitcoin back at that price (people keep their coins)."},
        {"/admin markets bitcoin reset [seed]", "Bitcoin back to 47,000 gold with a new random seed (or the one given). If it was dead, the dead coins are gone."},
        {"/admin npc orderboard", "An Order Board (Friendsville's orders: 3 wide, 2 tall) 2 blocks in front of you, facing you. Also: remove (the nearest; its orders are kept)."},
        {"/admin orderboard newbatch", "A new batch of Friendsville orders on the Order Board right now (the old ones come down, filled or not)."},
        {"/admin npc ferry", "A big wooden sailing ship (23 long), its stern 2 blocks ahead of you, bow the way you look, in open water. In Friendsville: sails home. On the mainland: sails TO Friendsville, but stays hidden until the town is Best Friends (300 orders). Stand on the dock: it finds open water ahead and slides clear of the dock. Also: show (the hidden ones appear now), remove confirm (takes the nearest away, blocks and all)."},
        {"/admin friendsville", "To Friendsville, the secret sister town's island world (built the first time anyone goes), to build it in creative. Also: home (back to where you left from)."},
        {"/admin friendsville build <piece|town>", "In Friendsville: builds one of the island's buildings (the fountain, card shop, bar, casino, mart, houses, fish hut) where you look, or the whole town round you (plaza, avenues, paths, lamps, gardens, a walk to the dock). Never over anything already built."},
        {"/admin friendsville tropics", "In Friendsville: livens up the island's open sand: palm groves, jungle patches (ferns, orchids, azaleas, bamboo), beach hangouts (umbrellas, towels, deck chairs), bonfires, tiki torches, driftwood, and parrots. Only on bare sand, never near anything built; running it again adds nothing twice."},
        {"/admin cards pool <card>", "A numbered trading card's pool (Epics): how many of its /25 Silver, /10 Diamond, /5 Molten and 1/1 Gold are left, and which numbers are out."},
        {"/admin cards give <card> <tier>", "You get the next free numbered copy of an Epic (tier 25, 10, 5 or 1), taken from its pool."},
        {"/admin cards ladder <player> <0-4>", "Sets how many of the Card Shop's four challengers a player has beaten, in order (2 unlocks Miner Glory packs, 4 End Stone)."},
        {"/admin cards pack <card> [tier]", "Opens a booster pack for you with that card last (numbered, from its pool, if you give a tier): to see a pack reveal."},
        {"/admin friendsville friendship [add|remove|set <orders>]", "The town's Friendship with Friendsville (its orders filled): shows the level and how far to the next; add, remove or set moves it by hand (no level-up messages or Big Orders; reaching Best Friends docks the hidden mainland ferries). /admin world start resets it to 0."},
        {"/admin friendsville complete [undo [<orders>]]", "DEV: makes the town Best Friends with Friendsville now (orders filled to 300), so every hidden mainland ferry docks (to see it). Plain undo puts the count back to what it was before (until a restart); undo <orders> sets any count (a docked ferry stays)."},
        {"/admin friendsville rebuild mart [confirm]", "In Friendsville: swaps the big old Friendly Mart for Daisy's little island shopping shack, in the same spot (Daisy moves behind her new counter). Without confirm it only says what it'd do; only blocks still as the old mart built them go."},
        {"/admin friendsville clear oldtown [confirm]", "In Friendsville: finds the first, plainer towns within 64 blocks and says what it would take down; with confirm, takes them down (only blocks still as they were built: your builds and full chests stay)."},
        {"/admin friendsville clear npcs", "In Friendsville: forgets any building on record that's no longer standing and sends away islanders whose building isn't up (or who aren't at their door)."},
        {"/admin friendsville clear water", "In Friendsville: wakes the water above the sea within 24 blocks of you, so stray spill (from a taken-down fountain) dries up; water that something feeds stays."},
        {"/admin friendsville sea [again]", "How far the sea's dressing (reefs, kelp, seagrass, wrecks, ruins) has got; again: start it over (only bare sand gets anything new)."},
        {"/admin friendsville crab", "Lets the Sand Crab rise again now (it waits 40 minutes after it's beaten; the geyser home closes again), the next time someone's down in its den."},
        {"/admin friendsville megalodon", "In Friendsville: puts the Megalodon in the sea 24 blocks ahead of you (any old one goes), to test it."},
        {"/admin villager woman <look>", "The nearest grown villager (within 6 blocks) becomes that Gender Hat woman (karen, grandma, rich_wife...) with a name to match."},
        {"/admin npc travelingmerchant arrive", "The Traveling Merchant arrives now (also: leave, status; no word = place him here)."},
        {"/townhall appoint <office> <player>", "Gives a player a town office."},
        {"/townhall remove <office>", "Empties a town office."},
        {"/admin teleport town [player]", "Sends you (or that player) to one of the park's spawn points in town."},
        {"/admin teleport far [player]", "(testing) Drops you (or that player) on the ground 100,000 blocks out in a random direction: further than anyone explores, far from the world's edge."},
        {"Calendar & events", null},
        {"/admin calendar set <season> <day>", "Moves the date (keeps the time of day). Year optional."},
        {"/admin calendar next", "Jumps to the next morning."},
        {"/admin calendar night", "Jumps to 8 pm tonight."},
        {"/admin calendar midnight", "Half a minute before midnight."},
        {"/admin calendar goto <festival>", "Jumps to a festival's morning."},
        {"/admin decorations auto", "Seasonal decorations follow the calendar (also: up, down to force them)."},
        {"/admin event schedule", "When the next natural Blood Moon and Purge come. reroll: picks both again from today with the panel's gaps (after changing them)."},
        {"/admin event postpone <days>", "The next natural Blood Moon and Purge come that many days later (add bloodmoon or purge to move just one)."},
        {"/admin event disable", "No natural Blood Moons or Purges till /admin event enable (same as the panel's naturalEvents)."},
        {"/admin event enable", "Natural Blood Moons and Purges come again."},
        {"/admin event bloodmoon", "When the next Blood Moon starts, or that one's on."},
        {"/admin event bloodmoon start", "Starts a Blood Moon now (a boss name picks the boss)."},
        {"/admin event bloodmoon end", "Ends the Blood Moon."},
        {"/admin event bloodmoon delay <time>", "Puts off the next Blood Moon."},
        {"/admin event bloodmoon tp", "Takes you to the Crimson Revenant."},
        {"/admin event purge start", "Starts the Purge now (also: schedule, end)."},
        {"Players", null},
        {"/admin cravings <player>", "A player's food and drink cravings today (add reroll for new ones)."},
        {"/admin discoveries all <player>", "Unlocks every guide entry for them (reset locks them again)."},
        {"/admin fishlog", "Recent rare catches. Also: <player>, restrict|unrestrict|clear <player>."},
        {"/admin phone list", "Everyone in the shared phone book."},
        {"/admin phone forget <name>", "Takes someone (like a test account) out of the phone book, with their texts."},
        {"Testing", null},
        {"/admin dmg <amount>", "Takes that much durability off the item in your hand (never breaks it): to try repairs."},
        {"/devpanel", "Debug info on screen."},
    };

    public AdminPanelScreen() {
        super(Component.literal("Admin Panel"));
    }

    // figures from the server: open the panel, or refresh it if it's open
    public static void receive(AdminPanelPacket packet) {
        settings = List.copyOf(packet.settings());
        banker = List.copyOf(packet.banker());
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof AdminPanelScreen open) open.rebuild();
        else if (packet.open()) mc.gui.setScreen(new AdminPanelScreen());
    }

    private int left() {
        return (this.width - panelW()) / 2;
    }

    private int panelW() {
        return Math.min(this.width - 16, 400);
    }

    private int top() {
        return 8;
    }

    private int bottom() {
        return this.height - 8;
    }

    private int listTop() {
        // the Banker: the price multiplier buttons above the list
        if (this.tab == 1) return this.top() + 55 + 18;
        List<int[]> chips = chips();
        int lowest = chips.isEmpty() ? this.top() + LIST_TOP - 16 : chips.getLast()[1];
        return lowest + 16;
    }

    // ── the section tabs (Settings: the config's sections; Commands: its groups) ──

    private static String currentSection() {
        List<String> sections = sections();
        if (shownSection != null && sections.contains(shownSection)) return shownSection;
        return sections.isEmpty() ? "" : sections.getFirst();
    }

    // the Commands tab's groups ("Admin", "Economy"...), in order
    private static List<String> commandSections() {
        List<String> out = new ArrayList<>();
        for (String[] command : COMMANDS) if (command[1] == null) out.add(command[0]);
        return out;
    }

    private static String currentCommandSection() {
        List<String> sections = commandSections();
        if (shownCommands != null && sections.contains(shownCommands)) return shownCommands;
        return sections.isEmpty() ? "" : sections.getFirst();
    }

    // this tab's section tabs: their names, the one showing, what they say
    private List<String> chipNames() {
        return this.tab == 0 ? sections() : this.tab == 2 ? commandSections() : List.of();
    }

    private String currentChip() {
        return this.tab == 0 ? currentSection() : currentCommandSection();
    }

    private String chipTitle(String name) {
        return this.tab == 0 ? sectionTitle(name) : name;
    }

    // ── the Banker's price multiplier (economy.bankPriceMultiplier) ──

    private static final String MULTIPLIER = "economy.bankPriceMultiplier";
    private static final String[] MULTIPLIERS = {"0.5", "1", "2", "3", "4", "5"};

    // what the server has for it ("1.0"), or "" if it hasn't said
    private static String serverMultiplier() {
        for (String line : settings) {
            String[] f = line.split(AdminPanel.SEP, -1);
            if (f.length > 3 && f[1].equals(MULTIPLIER)) return f[3];
        }
        return "";
    }

    private static String shownMultiplier() {
        return pending.getOrDefault(MULTIPLIER, serverMultiplier());
    }

    // each multiplier button's x (the label "Prices x" first), all on one row
    private int multiplierX(int i) {
        return left() + 8 + this.font.width("All prices x") + 6 + i * 34;
    }

    // the sections, in the order the settings come
    private static List<String> sections() {
        List<String> out = new ArrayList<>();
        for (String line : settings) {
            String s = line.substring(0, Math.max(0, line.indexOf(AdminPanel.SEP)));
            if (!s.isEmpty() && !out.contains(s)) out.add(s);
        }
        return out;
    }

    // each section tab's x, y, width (wrapping onto a second row if they don't fit)
    private List<int[]> chips() {
        List<int[]> out = new ArrayList<>();
        int x0 = left() + 8, x = x0, y = this.top() + 55, right = left() + panelW() - 8;
        for (String s : chipNames()) {
            int w = this.font.width(chipTitle(s)) + 10;
            if (x + w > right && x > x0) {
                x = x0;
                y += 15;
            }
            out.add(new int[] {x, y, w});
            x += w + 3;
        }
        return out;
    }

    private int listBottom() {
        return this.bottom() - 6;
    }

    @Override
    protected void init() {
        int l = left(), w = panelW();
        String typed = this.search == null ? "" : this.search.getValue();
        this.search = new EditBox(this.font, l + 8, this.top() + 36, w - 16 - 112, 14, Component.literal("Search"));
        this.search.setHint(Component.literal("Search...").withStyle(ChatFormatting.DARK_GRAY));
        this.search.setValue(typed);
        this.search.setResponder(s -> {
            this.scroll = 0;
            this.cancelEdit();
            this.rebuild();
        });
        this.addRenderableWidget(this.search);
        this.addHeld = Button.builder(Component.literal("+ Held item"), b -> send(List.of(AdminPanel.BANK_ADD), List.of("")))
            .bounds(l + w - 8 - 78, this.top() + 15, 78, 16).build();
        this.addRenderableWidget(this.addHeld);
        this.save = Button.builder(Component.literal("Save"), b -> this.saveAll())
            .bounds(l + w - 8 - 104, this.top() + 35, 52, 16).build();
        this.addRenderableWidget(this.save);
        this.undo = Button.builder(Component.literal("Undo"), b -> this.undoAll())
            .bounds(l + w - 8 - 50, this.top() + 35, 50, 16).build();
        this.addRenderableWidget(this.undo);
        this.editor = new EditBox(this.font, 0, 0, VALUE_W - 4, 14, Component.literal("Value"));
        this.editor.setMaxLength(40);
        this.editor.setVisible(false);
        this.addRenderableWidget(this.editor);
        this.editing = null;
        this.rebuild();
    }

    @Override
    protected void setInitialFocus() {
        this.setInitialFocus(this.search);
    }

    private void rebuild() {
        this.rows.clear();
        String find = this.search == null ? "" : this.search.getValue().trim().toLowerCase(Locale.ROOT);
        if (this.addHeld != null) this.addHeld.visible = this.tab == 1;
        if (this.tab == 0) {
            String section = null;
            for (String line : settings) {
                String[] f = line.split(AdminPanel.SEP, -1);
                if (f.length < 7) continue;
                String title = words(f[1].substring(f[1].lastIndexOf('.') + 1));
                String range = f[4].isEmpty() ? "" : "From " + f[4] + " to " + f[5] + ".";
                if (!matches(find, title, f[1], f[6])) continue;
                if (find.isEmpty() && !f[0].equals(currentSection())) continue;
                if (!find.isEmpty() && !f[0].equals(section)) {
                    section = f[0];
                    this.rows.add(new Row(Kind.SECTION, "", sectionTitle(section), "", "", "", "", null, ""));
                }
                this.rows.add(new Row(Kind.SETTING, f[1], title, f[3], range, f[6], f[2], null, f.length > 7 ? f[7] : ""));
            }
        } else if (this.tab == 1) {
            List<Row> priced = new ArrayList<>();
            for (String line : banker) {
                String[] f = line.split(AdminPanel.SEP, -1);
                if (f.length < 3) continue;
                Identifier id = Identifier.tryParse(f[0]);
                if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) continue;
                ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
                String name = stack.getHoverName().getString();
                if (!matches(find, name, f[0])) continue;
                String pays = f[2].isEmpty() ? "Not bought" : "Pays " + f[2];
                boolean capped = !f[2].isEmpty() && !f[2].equals(textOf(f[1]));
                priced.add(new Row(Kind.PRICE, AdminPanel.BANK + f[0], name, f[1], pays + (capped ? " (capped: an NPC shop or crafting sells it for less)" : ""),
                    f[0], capped ? "C" : "", stack, f.length > 3 ? f[3] : ""));
            }
            priced.sort(java.util.Comparator.comparing(Row::title));
            this.rows.addAll(priced);
        } else {
            // one group at a time (its tab); a search looks through them all, with headings
            String section = null;
            List<Row> inSection = new ArrayList<>();
            for (String[] command : COMMANDS) {
                if (command[1] == null) {
                    flushSection(find.isEmpty() ? null : section, inSection);
                    section = command[0];
                    continue;
                }
                if (find.isEmpty() && !currentCommandSection().equals(section)) continue;
                if (matches(find, command[0], command[1])) inSection.add(new Row(Kind.COMMAND, command[0], command[0], "", command[1], "", "", null, ""));
            }
            flushSection(find.isEmpty() ? null : section, inSection);
        }
        this.scroll = Mth.clamp(this.scroll, 0, maxScroll());
        if (this.editing != null) {
            // the edited row's new figures (or it's gone)
            Row was = this.editing;
            this.editing = this.rows.stream().filter(r -> r.key.equals(was.key)).findFirst().orElse(null);
            if (this.editing == null) this.cancelEdit();
        }
    }

    // a group's rows, under its heading (no heading: null)
    private void flushSection(@Nullable String section, List<Row> inSection) {
        if (!inSection.isEmpty()) {
            if (section != null) this.rows.add(new Row(Kind.SECTION, "", section, "", "", "", "", null, ""));
            this.rows.addAll(inSection);
        }
        inSection.clear();
    }

    private static boolean matches(String find, String... texts) {
        if (find.isEmpty()) return true;
        for (String t : texts) if (t.toLowerCase(Locale.ROOT).contains(find)) return true;
        return false;
    }

    // "1/2" -> what BankerEvents.Price.text says ("1 gold nugget for 2"), to spot a capped price
    private static String textOf(String raw) {
        try {
            int slash = raw.indexOf('/');
            int nuggets = Integer.parseInt(slash < 0 ? raw : raw.substring(0, slash));
            int per = slash < 0 ? 1 : Integer.parseInt(raw.substring(slash + 1));
            return new com.alexh.capitalism.economy.BankerEvents.Price(nuggets, per).text();
        } catch (RuntimeException e) {
            return raw;
        }
    }

    // "investmentDailyPercent" -> "Investment daily percent"
    static String words(String key) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            boolean upper = Character.isUpperCase(c), digit = Character.isDigit(c);
            if (i > 0 && ((upper && !Character.isUpperCase(key.charAt(i - 1))) || (digit && !Character.isDigit(key.charAt(i - 1))))) out.append(' ');
            out.append(i == 0 ? Character.toUpperCase(c) : Character.toLowerCase(c));
        }
        return out.toString();
    }

    private static final Map<String, String> SECTIONS = Map.ofEntries(
        Map.entry("thirst", "Thirst & water"), Map.entry("weaponsmith", "Wear & tear"),
        Map.entry("difficulty", "Mobs"), Map.entry("chef", "Cooks & food"), Map.entry("economy", "Economy"),
        Map.entry("wellness", "Diet"), Map.entry("occupations", "Jobs"), Map.entry("town", "The town"),
        Map.entry("events", "Events"), Map.entry("insurance", "Death tax"), Map.entry("fishing", "Fishing"), Map.entry("datacenter", "Data centers"));

    private static String sectionTitle(String section) {
        return SECTIONS.getOrDefault(section, words(section));
    }

    // ── changes ──

    private static void send(List<String> keys, List<String> values) {
        ClientPacketDistributor.sendToServer(new AdminSetPacket(keys, values));
    }

    // a change waits until Save (back to what the server has = no change at all)
    private void change(Row row, String value) {
        value = value.trim();
        if (same(value, row.value, row.type)) pending.remove(row.key);
        else pending.put(row.key, value);
        this.warned = false;
    }

    private void saveAll() {
        if (this.editing != null) this.commitEdit();
        if (pending.isEmpty()) return;
        send(new ArrayList<>(pending.keySet()), new ArrayList<>(pending.values()));
        pending.clear();
        this.warned = false;
    }

    private void undoAll() {
        this.cancelEdit();
        pending.clear();
        this.warned = false;
    }

    private void startEdit(Row row, int y) {
        this.editing = row;
        this.editor.setValue(row.shown());
        this.editor.setVisible(true);
        this.editor.setX(valueX() + 2);
        this.editor.setY(y + 5);
        this.setFocused(this.editor);
        this.editor.moveCursorToEnd(false);
        this.editor.setHighlightPos(0);
    }

    private void commitEdit() {
        if (this.editing == null) return;
        this.change(this.editing, this.editor.getValue());
        this.cancelEdit();
    }

    private void cancelEdit() {
        this.editing = null;
        if (this.editor != null) {
            this.editor.setVisible(false);
            if (this.getFocused() == this.editor) this.setFocused(null);
        }
    }

    private int valueX() {
        return left() + panelW() - 14 - VALUE_W;
    }

    // ── input ──

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.editing != null) {
            if (event.isEscape()) {
                this.cancelEdit();
                return true;
            }
            if (event.isConfirmation()) {
                this.commitEdit();
                return true;
            }
        }
        // closing with unsaved changes: the first Esc warns, a second throws them away
        if (event.isEscape() && !pending.isEmpty()) {
            if (!this.warned) {
                this.warned = true;
                return true;
            }
            pending.clear();
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (this.editing != null && this.editor.isMouseOver(mx, my)) return super.mouseClicked(event, doubleClick);
        // the tabs
        for (int i = 0; i < TABS.length; i++) {
            if (my >= this.top() + 16 && my < this.top() + 30 && mx >= tabX(i) && mx < tabX(i) + tabW()) {
                if (i != this.tab) {
                    this.tab = lastTab = i;
                    this.scroll = 0;
                    this.cancelEdit();
                    this.rebuild();
                }
                return true;
            }
        }
        // a section tab (Settings, Commands)
        List<String> names = chipNames();
        List<int[]> chips = chips();
        for (int i = 0; i < chips.size(); i++) {
            int[] r = chips.get(i);
            if (mx >= r[0] && mx < r[0] + r[2] && my >= r[1] && my < r[1] + 13) {
                if (this.tab == 0) shownSection = names.get(i);
                else shownCommands = names.get(i);
                this.scroll = 0;
                this.cancelEdit();
                if (!this.search.getValue().isEmpty()) this.search.setValue("");
                this.rebuild();
                return true;
            }
        }
        // the Banker's price multiplier: waits for Save like any change
        if (this.tab == 1 && my >= this.top() + 55 && my < this.top() + 69) {
            for (int i = 0; i < MULTIPLIERS.length; i++) {
                if (mx >= multiplierX(i) && mx < multiplierX(i) + 30) {
                    if (this.editing != null) this.commitEdit();
                    String server = serverMultiplier();
                    if (!server.isEmpty() && same(MULTIPLIERS[i], server, "D")) pending.remove(MULTIPLIER);
                    else pending.put(MULTIPLIER, MULTIPLIERS[i]);
                    this.warned = false;
                    return true;
                }
            }
        }
        // the scroll bar: grab it (or click the track) and drag
        if (maxScroll() > 0 && mx >= left() + panelW() - 7 && mx < left() + panelW() && my >= listTop() && my < listBottom()) {
            if (this.editing != null) this.commitEdit();
            this.dragging = true;
            this.dragTo(my);
            return true;
        }
        // a row
        if (my >= listTop() && my < listBottom() && mx >= left() + 6 && mx < left() + panelW() - 6) {
            int y = listTop() - this.scroll;
            for (Row row : this.rows) {
                if (my >= y && my < y + row.height()) {
                    if (this.editing != null) this.commitEdit();
                    click(row, mx, y);
                    return true;
                }
                y += row.height();
            }
        }
        if (this.editing != null) this.commitEdit();
        return super.mouseClicked(event, doubleClick);
    }

    // the reset-to-default button, just left of the value
    private int resetX() {
        return valueX() - RESET_W - 3;
    }

    private void click(Row row, int mx, int y) {
        if (row.resettable() && mx >= resetX() && mx < resetX() + RESET_W) {
            this.change(row, row.def);
            return;
        }
        switch (row.kind) {
            case SETTING -> {
                if (row.type.equals("B")) this.change(row, String.valueOf(!Boolean.parseBoolean(row.shown())));
                else startEdit(row, y);
            }
            case PRICE -> startEdit(row, y);
            case COMMAND -> {
                // typed into chat up to the first thing to fill in
                String text = row.key;
                int arg = text.indexOf(" <");
                if (arg >= 0) text = text.substring(0, arg + 1);
                this.minecraft.gui.setScreen(new ChatScreen(text, false));
            }
            default -> {
            }
        }
    }

    // the scroll bar's knob centred on the mouse
    private void dragTo(int my) {
        int track = listBottom() - listTop(), max = maxScroll();
        int knob = Math.max(16, track * track / (track + max));
        if (track <= knob) return;
        this.scroll = Mth.clamp((int) ((long) (my - listTop() - knob / 2) * max / (track - knob)), 0, max);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.dragging) {
            this.dragTo((int) event.y());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        this.dragging = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.editing != null) this.commitEdit();
        this.scroll = Mth.clamp(this.scroll - (int) (scrollY * 24), 0, maxScroll());
        return true;
    }

    private int contentHeight() {
        int h = 0;
        for (Row row : this.rows) h += row.height();
        return h;
    }

    private int maxScroll() {
        return Math.max(0, contentHeight() - (listBottom() - listTop()));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int tabW() {
        return 70;
    }

    private int tabX(int i) {
        return left() + 8 + i * (tabW() + 4);
    }

    // ── drawing ──

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
        int l = left(), w = panelW(), t = top(), b = bottom();
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.resetTip = null;
        g.fill(0, 0, this.width, this.height, 0x90000000);
        g.fill(l - 2, t - 2, l + w + 2, b + 2, EDGE);
        g.fill(l - 1, t - 1, l + w + 1, b + 1, EDGE_LIGHT);
        g.fill(l, t, l + w, b, PANEL);
        Component title = Component.literal("ADMIN PANEL").withStyle(ChatFormatting.BOLD);
        g.text(this.font, title, l + 8, t + 5, RED, false);
        this.save.active = this.undo.active = !pending.isEmpty();
        String note;
        int noteColor;
        if (this.warned && !pending.isEmpty()) {
            note = "Not saved! Save, or Esc again to throw away";
            noteColor = RED;
        } else if (!pending.isEmpty()) {
            note = pending.size() + " unsaved change" + (pending.size() == 1 ? "" : "s") + ": press Save";
            noteColor = GOLD;
        } else {
            note = this.tab == 2 ? "Click a command to type it into chat" : "All changes saved";
            noteColor = DIM;
        }
        g.text(this.font, note, l + w - 8 - this.font.width(note), t + 5, noteColor, false);
        for (int i = 0; i < TABS.length; i++) {
            int x = tabX(i);
            boolean on = i == this.tab, hover = mouseX >= x && mouseX < x + tabW() && mouseY >= t + 16 && mouseY < t + 30;
            g.fill(x, t + 16, x + tabW(), t + 30, on ? EDGE_LIGHT : hover ? 0xFF5A3A2A : 0xFF3A2A2A);
            g.centeredText(this.font, TABS[i], x + tabW() / 2, t + 19, on ? 0xFF201008 : TEXT);
        }
        int count = (int) this.rows.stream().filter(r -> r.kind != Kind.SECTION).count();
        String counted = count + (this.tab == 0 ? " settings" : this.tab == 1 ? " items" : " commands");
        if (this.tab != 1) g.text(this.font, counted, l + w - 8 - this.font.width(counted), t + 19, DIM, false);
        List<String> names = chipNames();
        List<int[]> chips = chips();
        boolean searching = !this.search.getValue().trim().isEmpty();
        for (int i = 0; i < chips.size(); i++) {
            int[] r = chips.get(i);
            boolean on = !searching && names.get(i).equals(currentChip());
            boolean hover = mouseX >= r[0] && mouseX < r[0] + r[2] && mouseY >= r[1] && mouseY < r[1] + 13;
            g.fill(r[0], r[1], r[0] + r[2], r[1] + 13, on ? 0xFFB07A30 : hover ? 0xFF4A3A30 : 0xFF2E2A2A);
            g.centeredText(this.font, chipTitle(names.get(i)), r[0] + r[2] / 2, r[1] + 3, on ? 0xFF201008 : TEXT);
        }
        if (this.tab == 1) {
            // the price multiplier: every Banker price times this
            int my0 = t + 55;
            g.text(this.font, "All prices x", l + 8, my0 + 3, TEXT, false);
            String shown = shownMultiplier();
            boolean unsaved = pending.containsKey(MULTIPLIER);
            for (int i = 0; i < MULTIPLIERS.length; i++) {
                int x = multiplierX(i);
                boolean on = !shown.isEmpty() && same(MULTIPLIERS[i], shown, "D");
                boolean hover = mouseX >= x && mouseX < x + 30 && mouseY >= my0 && mouseY < my0 + 14;
                g.fill(x, my0, x + 30, my0 + 14, on ? (unsaved ? GOLD : 0xFFB07A30) : hover ? 0xFF4A3A30 : 0xFF2E2A2A);
                g.centeredText(this.font, MULTIPLIERS[i], x + 15, my0 + 3, on ? 0xFF201008 : TEXT);
            }
            // set to something else (in the file or the Settings tab): say so
            boolean other = !shown.isEmpty() && java.util.Arrays.stream(MULTIPLIERS).noneMatch(m -> same(m, shown, "D"));
            String about = other ? "now x" + shown : unsaved ? "press Save" : "";
            if (!about.isEmpty()) g.text(this.font, about, multiplierX(MULTIPLIERS.length) + 2, my0 + 3, unsaved ? GOLD : DIM, false);
        }
        g.fill(l + 6, listTop() - 2, l + w - 6, listTop() - 1, 0x60E0A040);

        // the list
        @Nullable Row hovered = null;
        g.enableScissor(l + 6, listTop(), l + w - 6, listBottom());
        int y = listTop() - this.scroll;
        for (Row row : this.rows) {
            int h = row.height();
            if (y + h > listTop() && y < listBottom()) {
                boolean hover = mouseY >= Math.max(y, listTop()) && mouseY < Math.min(y + h, listBottom()) && mouseX >= l + 6 && mouseX < l + w - 6;
                if (hover && row.kind != Kind.SECTION) hovered = row;
                drawRow(g, row, l, w, y, hover);
            }
            y += h;
        }
        g.disableScissor();
        if (this.rows.isEmpty()) g.centeredText(this.font, settings.isEmpty() ? "Waiting for the server..." : "Nothing matches.", l + w / 2, listTop() + 12, DIM);

        // the scroll bar
        int max = maxScroll();
        if (max > 0) {
            int track = listBottom() - listTop();
            int knob = Math.max(16, track * track / (track + max));
            int ky = listTop() + (track - knob) * this.scroll / max;
            g.fill(l + w - 5, listTop(), l + w - 2, listBottom(), 0x30FFFFFF);
            g.fill(l + w - 5, ky, l + w - 2, ky + knob, EDGE_LIGHT);
        }
        super.extractRenderState(g, mouseX, mouseY, a);
        String about = hovered == null ? "" : hovered.kind == Kind.SETTING ? hovered.help : hovered.kind == Kind.COMMAND ? hovered.note : "";
        if (this.resetTip != null && mouseY >= listTop() && mouseY < listBottom()) {
            g.setComponentTooltipForNextFrame(this.font, List.of(this.resetTip), mouseX, mouseY, ItemStack.EMPTY);
        } else if (hovered != null && this.editing == null && !about.isEmpty()) {
            List<Component> tip = new ArrayList<>();
            tip.add(Component.literal(hovered.title).withStyle(ChatFormatting.GOLD));
            for (var part : this.font.split(Component.literal(about), 240)) {
                StringBuilder sb = new StringBuilder();
                part.accept((i, style, cp) -> {
                    sb.appendCodePoint(cp);
                    return true;
                });
                tip.add(Component.literal(sb.toString()).withStyle(ChatFormatting.GRAY));
            }
            if (hovered.kind == Kind.SETTING) {
                tip.add(Component.literal("Default: " + hovered.def + (hovered.note.isEmpty() ? "" : "   " + hovered.note)).withStyle(ChatFormatting.DARK_AQUA));
                if (hovered.changed()) tip.add(Component.literal("Saved: " + hovered.value + "  (not saved yet: " + hovered.shown() + ")").withStyle(ChatFormatting.YELLOW));
                tip.add(Component.literal(hovered.key).withStyle(ChatFormatting.DARK_GRAY));
            }
            g.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY, ItemStack.EMPTY);
        }
    }

    private void drawRow(GuiGraphicsExtractor g, Row row, int l, int w, int y, boolean hover) {
        if (row.kind == Kind.SECTION) {
            g.text(this.font, Component.literal(row.title.toUpperCase(Locale.ROOT)).withStyle(ChatFormatting.BOLD), l + 10, y + 5, SECTION, false);
            return;
        }
        g.fill(l + 8, y + 1, l + w - 8, y + row.height() - 1, hover ? ROW_HOVER : ROW);
        // unsaved: a gold bar down the left
        if (row.changed()) g.fill(l + 8, y + 1, l + 10, y + row.height() - 1, GOLD);
        int textX = l + 12;
        if (row.icon != null) {
            g.item(row.icon, l + 11, y + 4);
            textX = l + 31;
        }
        int textW = resetX() - textX - 4;
        if (row.kind == Kind.COMMAND) textW = l + w - 14 - textX;
        g.text(this.font, this.font.plainSubstrByWidth(row.title, textW), textX, y + 3, row.kind == Kind.COMMAND ? GOLD : TEXT, false);
        // the line under it, small
        String under = row.kind == Kind.SETTING ? row.help : row.note;
        int underColor = row.kind == Kind.PRICE ? (row.type.equals("C") ? RED : row.note.startsWith("Not") ? DIM : GREEN) : DIM;
        g.pose().pushMatrix();
        g.pose().translate(textX, y + 14);
        g.pose().scale(0.75F, 0.75F);
        g.text(this.font, this.font.plainSubstrByWidth(under, (int) (textW / 0.75F)), 0, 0, underColor, false);
        g.pose().popMatrix();
        if (row.kind == Kind.COMMAND) return;
        // the value, right
        int vx = valueX();
        // back to the default: a little circling arrow, when it isn't the default
        if (row.resettable()) {
            int rx = resetX();
            boolean over = this.mouseX >= rx && this.mouseX < rx + RESET_W && this.mouseY >= y + 5 && this.mouseY < y + 19;
            g.fill(rx, y + 5, rx + RESET_W, y + 19, over ? 0xFF8A5A20 : 0xFF3A3040);
            g.centeredText(this.font, "Reset", rx + RESET_W / 2, y + 8, over ? TEXT : EDGE_LIGHT);
            if (over) this.resetTip = Component.literal("Back to the default: " + row.def);
        }
        if (this.editing != null && this.editing.key.equals(row.key)) return;
        String value = row.shown();
        if (row.type.equals("B")) {
            boolean on = Boolean.parseBoolean(value);
            g.fill(vx, y + 5, vx + VALUE_W, y + 19, on ? 0xFF2A6A3A : 0xFF6A2A2A);
            g.centeredText(this.font, on ? "ON" : "OFF", vx + VALUE_W / 2, y + 8, on ? GREEN : RED);
        } else {
            g.fill(vx, y + 5, vx + VALUE_W, y + 19, 0xFF000000);
            g.fill(vx, y + 5, vx + VALUE_W, y + 6, 0xFF505060);
            String shown = this.font.plainSubstrByWidth(value, VALUE_W - 6);
            g.text(this.font, shown, vx + VALUE_W - 4 - this.font.width(shown), y + 8,
                row.changed() ? 0xFFFFFF80 : row.kind == Kind.PRICE && value.equals("0") ? DIM : GOLD, false);
        }
    }

    // (client/PhotoShoot) an unsaved change
    public static void photoChange(String key, String value) {
        pending.put(key, value);
    }

    // (client/PhotoShoot) which Settings section shows
    public static void showSection(String section) {
        shownSection = section;
    }

    // (client/PhotoShoot) a tab, and what's typed in the search box
    public void showTab(int tab, String find) {
        this.tab = lastTab = tab;
        this.scroll = 0;
        this.cancelEdit();
        this.search.setValue(find);
        this.rebuild();
    }

    @Override
    public void removed() {
        lastTab = this.tab;
        super.removed();
    }
}
