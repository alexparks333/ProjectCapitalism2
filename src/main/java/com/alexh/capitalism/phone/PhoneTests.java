package com.alexh.capitalism.phone;

import com.alexh.capitalism.gametest.GameTests;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

// The phone (Phone.md): texts (stored, unread counts, offline players, cleaning), and calls: ring, answer, a line of
// text on the call, hang up, decline, no answer, busy, offline. Voice itself needs real clients (Simple Voice Chat):
// try it in game.
public final class PhoneTests {

    static {
        GameTests.register("phone_texts", PhoneTests::texts);
        GameTests.register("phone_calls", PhoneTests::calls);
        GameTests.register("phone_demo", PhoneTests::demo);
        GameTests.register("phone_block", PhoneTests::block);
        GameTests.register("phone_group_call", PhoneTests::groupCall);
    }

    // PhoneDemo: made-up people with texts (some unread), shown online, a demo call rings and can be answered;
    // clear takes only them away
    private static void demo(GameTests.Checks c) {
        ServerPlayer me = c.player("demo-me", UUID.randomUUID());
        ServerPlayer friend = c.player("demo-friend", UUID.randomUUID());
        MinecraftServer server = c.level().getServer();
        PhoneData data = PhoneData.get(server);
        Phone.text(friend, me.getUUID(), "a real text");

        int n = PhoneDemo.fill(me);
        List<UUID> demo = data.contacts().keySet().stream().filter(PhoneDemo::isDemo).toList();
        c.check(n == 7 && demo.size() == 7, "7 made-up people join the phone book (" + demo.size() + ")");
        int unread = 0;
        for (UUID id : demo) unread += data.unread(me.getUUID(), id);
        c.check(unread >= 3, "some of their texts are unread (" + unread + ")");
        c.check(!PhoneDemo.isDemo(me.getUUID()) && !PhoneDemo.isDemo(friend.getUUID()), "real players aren't made-up");

        c.check(PhoneDemo.call(me), "a made-up person can call you");
        c.check(Phone.state(me.getUUID()) == Phone.RINGING, "...it rings");
        c.check(Phone.answer(me) && Phone.state(me.getUUID()) == Phone.ACTIVE, "...and you can answer");
        Phone.hangUp(me);
        c.check(Phone.call(me, demo.getFirst()) && Phone.state(me.getUUID()) == Phone.CALLING, "you can call a made-up person");
        Phone.hangUp(me);

        PhoneDemo.clear(server);
        c.check(data.contacts().keySet().stream().noneMatch(PhoneDemo::isDemo), "clear takes every made-up person away");
        PhoneData.Message real = last(server, friend.getUUID(), me.getUUID());
        c.check(real != null && real.text().equals("a real text"), "...but not real players' texts");
    }

    private PhoneTests() {
    }

    public static void init() {
    }

    private static PhoneData.Message last(MinecraftServer server, UUID a, UUID b) {
        List<PhoneData.Message> thread = PhoneData.get(server).thread(a, b);
        return thread.isEmpty() ? null : thread.getLast();
    }

    private static void texts(GameTests.Checks c) {
        ServerPlayer a = c.player("phone-a", UUID.randomUUID());
        ServerPlayer b = c.player("phone-b", UUID.randomUUID());
        MinecraftServer server = c.level().getServer();
        PhoneData data = PhoneData.get(server);
        c.check(data.contacts().containsKey(a.getUUID()) && data.contacts().containsKey(b.getUUID()), "logging in puts you in the phone book");

        c.check(Phone.text(a, b.getUUID(), "hey, need a sword?"), "a text to another player goes");
        PhoneData.Message m = last(server, a.getUUID(), b.getUUID());
        c.check(m != null && m.text().equals("hey, need a sword?") && m.from().equals(a.getUUID()), "the text is kept in their conversation");
        c.check(data.unread(b.getUUID(), a.getUUID()) == 1, "the receiver has 1 unread");
        c.check(data.unread(a.getUUID(), b.getUUID()) == 0, "the sender's own text isn't unread for them");
        Phone.handle(b, Phone.OPEN_THREAD, a.getUUID(), "");
        c.check(data.unread(b.getUUID(), a.getUUID()) == 0, "opening the conversation reads it");

        c.check(!Phone.text(a, a.getUUID(), "me"), "you can't text yourself");
        c.check(!Phone.text(a, b.getUUID(), "   "), "an empty text doesn't go");
        c.check(!Phone.text(a, UUID.randomUUID(), "hi"), "a text to someone who never joined doesn't go");

        UUID away = UUID.randomUUID();
        Phone.rememberOffline(server, away, "phone-away");
        c.check(Phone.text(a, away, "see this when you're back"), "an offline player can be texted");
        c.check(data.unread(away, a.getUUID()) == 1, "and it waits for them, unread");

        Phone.text(a, b.getUUID(), "x".repeat(500) + "\n§cred");
        PhoneData.Message longOne = last(server, a.getUUID(), b.getUUID());
        c.check(longOne != null && longOne.text().length() == Phone.MAX_TEXT, "a long text is cut to " + Phone.MAX_TEXT);
        c.check(Phone.clean("hi\n§cthere").equals("hi  cthere"), "newlines and colour codes are taken out");
    }

    private static void calls(GameTests.Checks c) {
        ServerPlayer a = c.player("call-a", UUID.randomUUID());
        ServerPlayer b = c.player("call-b", UUID.randomUUID());
        ServerPlayer third = c.player("call-c", UUID.randomUUID());
        MinecraftServer server = c.level().getServer();
        UUID ida = a.getUUID();
        UUID idb = b.getUUID();

        c.check(Phone.call(a, idb), "a call to an online player rings");
        c.check(Phone.state(ida) == Phone.CALLING && Phone.state(idb) == Phone.RINGING, "caller is Calling, callee is Ringing");
        c.check(Phone.activePartner(ida) == null, "no voice goes through before they answer");
        c.check(!Phone.call(a, third.getUUID()), "you can't make a second call while on one");
        c.check(!Phone.call(third, idb), "calling someone already on a call doesn't ring");
        PhoneData.Message busy = last(server, third.getUUID(), idb);
        c.check(busy != null && busy.kind() == PhoneData.MISSED, "...it goes down as a missed call");
        c.check(!Phone.answer(a), "the caller can't answer their own call");
        c.check(!Phone.callLine(a, "hello?"), "no call lines before it's answered");

        c.check(Phone.answer(b), "the callee answers");
        c.check(Phone.state(ida) == Phone.ACTIVE && Phone.state(idb) == Phone.ACTIVE, "both are on the call");
        c.check(idb.equals(Phone.activePartner(ida)) && ida.equals(Phone.activePartner(idb)), "each one's voice goes to the other");
        c.check(Phone.callLine(a, "can you hear me?"), "a line of text on the call goes");
        c.check(Phone.hangUp(b), "either side can hang up");
        c.check(Phone.state(ida) == Phone.NONE && Phone.state(idb) == Phone.NONE, "the call is over for both");
        PhoneData.Message ended = last(server, ida, idb);
        c.check(ended != null && ended.kind() == PhoneData.ENDED && ended.text().matches("\\d+:\\d\\d"), "the call is noted with how long it lasted");

        Phone.call(a, idb);
        c.check(Phone.decline(b), "the callee can decline");
        c.check(Phone.state(ida) == Phone.NONE, "declining ends it");
        PhoneData.Message declined = last(server, ida, idb);
        c.check(declined != null && declined.kind() == PhoneData.DECLINED, "...noted as declined");

        Phone.call(a, idb);
        Phone.expireRinging(server);
        PhoneData.Message missed = last(server, ida, idb);
        c.check(Phone.state(idb) == Phone.NONE && missed != null && missed.kind() == PhoneData.MISSED, "no answer: a missed call");
        c.check(PhoneData.get(server).unread(idb, ida) > 0, "a missed call shows as unread for them");

        Phone.call(a, idb);
        c.check(Phone.hangUp(a), "the caller can give up before an answer");
        PhoneData.Message gaveUp = last(server, ida, idb);
        c.check(gaveUp != null && gaveUp.kind() == PhoneData.MISSED, "...a missed call for the callee");

        UUID away = UUID.randomUUID();
        Phone.rememberOffline(server, away, "call-away");
        c.check(!Phone.call(a, away), "an offline player's phone is off");
        PhoneData.Message off = last(server, ida, away);
        c.check(off != null && off.kind() == PhoneData.MISSED, "...they get a missed call");
        c.check(Phone.state(ida) == Phone.NONE, "nothing is left ringing");
    }

    // Blocking: a blocked person's texts don't reach you, their calls and call invites never ring; unblocking undoes it
    private static void block(GameTests.Checks c) {
        ServerPlayer me = c.player("block-me", UUID.randomUUID());
        ServerPlayer pest = c.player("block-pest", UUID.randomUUID());
        ServerPlayer friend = c.player("block-friend", UUID.randomUUID());
        MinecraftServer server = c.level().getServer();
        PhoneData data = PhoneData.get(server);
        UUID idMe = me.getUUID();
        UUID idPest = pest.getUUID();

        Phone.handle(me, Phone.BLOCK, idPest, "");
        c.check(data.isBlocked(idMe, idPest) && !data.isBlocked(idPest, idMe), "blocking is one way");
        Phone.text(pest, idMe, "buy my stuff");
        c.check(data.unread(idMe, idPest) == 0, "a blocked person's text never shows as unread");
        c.check(!Phone.text(me, idPest, "hi"), "you can't text someone you blocked");
        c.check(!Phone.call(pest, idMe) && Phone.state(idMe) == Phone.NONE, "a blocked person's call never rings");
        c.check(!Phone.call(me, idPest), "you can't call someone you blocked");

        Phone.call(pest, friend.getUUID());
        Phone.answer(friend);
        c.check(!Phone.call(pest, idMe) && Phone.state(idMe) == Phone.NONE, "...nor can they ring you into a call");
        Phone.hangUp(pest);

        Phone.handle(me, Phone.UNBLOCK, idPest, "");
        c.check(!data.isBlocked(idMe, idPest), "unblocking");
        c.check(Phone.call(pest, idMe) && Phone.state(idMe) == Phone.RINGING, "...and their calls ring again");
        Phone.hangUp(pest);
    }

    // Group calls: someone on an answered call rings a third in; all hear each other; leaving keeps the rest on
    private static void groupCall(GameTests.Checks c) {
        ServerPlayer a = c.player("group-a", UUID.randomUUID());
        ServerPlayer b = c.player("group-b", UUID.randomUUID());
        ServerPlayer d = c.player("group-c", UUID.randomUUID());
        ServerPlayer e = c.player("group-d", UUID.randomUUID());
        MinecraftServer server = c.level().getServer();
        UUID ida = a.getUUID(), idb = b.getUUID(), idd = d.getUUID(), ide = e.getUUID();

        Phone.call(a, idb);
        c.check(!Phone.call(a, idd), "no adding before the call is answered");
        Phone.answer(b);
        c.check(Phone.call(b, idd), "anyone on the call can ring someone else in");
        c.check(Phone.state(idd) == Phone.RINGING && Phone.state(ida) == Phone.ACTIVE, "they ring; the call goes on");
        c.check(Phone.partners(ida).size() == 1, "...no voice to them before they answer");
        c.check(!Phone.call(a, idd), "someone already ringing can't be rung again");
        c.check(Phone.answer(d), "they answer into the call");
        c.check(Phone.partners(ida).size() == 2 && Phone.partners(idd).containsAll(java.util.List.of(ida, idb)), "all three hear each other");
        c.check(Phone.callLine(d, "hi all"), "call lines go to everyone");

        Phone.call(a, ide);
        c.check(Phone.decline(e) && Phone.state(ida) == Phone.ACTIVE, "declining an invite leaves the call on");
        PhoneData.Message declined = last(server, ida, ide);
        c.check(declined != null && declined.kind() == PhoneData.DECLINED, "...noted with whoever rang them");

        Phone.hangUp(a);
        c.check(Phone.state(ida) == Phone.NONE && Phone.state(idb) == Phone.ACTIVE && Phone.state(idd) == Phone.ACTIVE, "the one who started it can leave; the rest stay on");
        PhoneData.Message noted = last(server, idb, idd);
        c.check(Phone.hangUp(d) && Phone.state(idb) == Phone.NONE, "down to one person, the call is over");
        PhoneData.Message ended = last(server, idb, idd);
        c.check(ended != null && ended.kind() == PhoneData.ENDED && ended != noted, "each one's time on it is noted");

        Phone.call(a, idb);
        Phone.answer(b);
        Phone.call(a, idd);
        Phone.hangUp(a);
        c.check(Phone.state(idd) == Phone.RINGING, "someone ringing in stays ringing while the call is still on");
        Phone.hangUp(b);
        c.check(Phone.state(idd) == Phone.NONE, "...and stops when it's over");
        PhoneData.Message missed = last(server, ida, idd);
        c.check(missed != null && missed.kind() == PhoneData.MISSED, "...a missed call from whoever rang them");
    }
}
