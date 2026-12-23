# Phone

Every player has a phone. It's **free**: no bill, no cost per text or call. Typed chat stays global; the phone is for
reaching one person (and calling someone for their services).

## Opening it
- The **Phone tab** on the left of the survival inventory, right under the Wellness tab (`client/PhoneTabButton`).
  A red badge shows unread texts; the tab flashes green while a call rings in.
- The **Phone key**, `P` by default (Controls > Miscellaneous, `client/PhoneClient`), opens it on the home screen.
  It used to be K: once per game folder a phone key still on K moves to P, and vanilla's Social Interactions (also P)
  is unbound so they don't fight (bind it again in Controls). Simple Voice Chat's V does nothing: its panel is
  blocked, everything on it is in Settings.

## The apps (`client/PhoneScreen`)
- **Home:** the **game's** time and date (the calendar's, like the clock top right: "9:40 pm", "Winter 25, Year 1"; not
  the real world's; text timestamps are still real time), the apps (Messages and Contacts side by side, Yellow Pages and Settings under them, the E-Wallet under those), and whether
  voice chat is on (top right: "♪ Voice" or "Text only").
- **Messages:** conversations, newest first, with the last line and unread counts.
- **Contacts:** **your own list**: only the people you added (online first, green dot), saved with the world
  (`PhoneData.added`). **+ Add** (top right) lists the players on right now who aren't in it; tap one to add them
  (`Phone.ADD_CONTACT`: only someone online). The **✕** on a contact takes them off (`REMOVE_CONTACT`). Anyone can still
  text you, and Messages and the Yellow Pages still show everyone.
- **Yellow Pages:** the job directory: pick a job with the arrows, see who has it (so you can find a Cook, a
  Weaponsmith...).
- **E-Wallet** (under the others): your gold kept in Data Center Cores, taken out anywhere: the balance (and what's frozen, and winnings waiting for room in your data centers), pick 1 g / 5 g /
  10 g / 25 g / 64 g / All or type an amount, then Withdraw; each data center it's in. Two more tabs: **Bitcoin** (buy and sell while
  the market's open, today's chart) and **AI** (fund the day's silly startups for 1, 3, 5, 7 or 9 nights, each pitch paying its own odds: all or nothing on their % of success; E-Wallet gold only); the closing
  bell rings at nightfall (`DataCenters.md` > Markets).
- **A chat:** the conversation (your texts blue on the right), a text box (Enter sends) and a green call button at the
  top (grey when they're offline). Missed calls, declined calls and finished calls (with how long they lasted) show
  in the conversation too.

## Settings (`client/VoiceSettings`, the 4th app)
Where players set up and control voice chat: it's the voice chat's whole menu. **Simple Voice Chat's V key opens nothing**: its own little "Voice Chat" panel is blocked
(`PhoneClient.onScreenOpening`) because everything on that panel is here.
- **Switches** (each only shown when the voice chat answers for it): **Voice chat** on/off (off: you hear nobody),
  **Your mic** on/muted, **Voice icons** shown/hidden (over heads and on screen). No **Record voice chat** switch: recording
  isn't offered (set `allow_recording=false` in the server's `config/voicechat/voicechat-server.properties` too). The voice chat's API can't change these, so they call its own methods by name
  (`ClientManager.getPlayerStateManager().setMuted/setDisabled`, `getClient().toggleRecording()`, the `hideIcons`
  config); if a version renames them, the switch just disappears.
- **Voice group** (only when the server has groups on): the group you're in, or join / make one.
- **Voice status** at the top: On / Muted / Off / Set up needed / Not connected / Starting / Not installed, with a line
  saying what to do. Read through the voice chat's client API (`VoicechatClientApi`: muted, disabled, disconnected,
  and its config's `onboarding_finished`).
- **Rows, one tap each into Simple Voice Chat's own screens** (opened by class name, since its API can only read
  settings; if a version renames them the row says "press V" instead of crashing):
  - **Set up voice chat** (yellow until done; then "Run the setup again"): its step-by-step setup (mic, speakers, push
    to talk or voice activation, a mic test).
  - **Microphone** / **Speakers**: the device in use ("Default" = the computer's), tap to pick another.
  - **More voice settings**: how you talk ("Talk key: Caps Lock", "Talk key: none set!", "Talks when you speak");
    all its settings, mic test included.
  - **People's volumes**: louder or quieter per person.
- Their Back buttons come back to the phone; Esc does too (`VoiceSettings.tick` reopens the phone at Settings).
- **Phone** section: the Phone key; tapping it opens Minecraft's Controls (Key Binds) to change it, and Back returns to the phone.
- The Settings app shows a red **!** while voice chat is installed but not set up, the home screen says "Set up voice
  chat in Settings", and once per session a chat line says so too (`PhoneClient`).
- Without Simple Voice Chat it just says **Not installed** (the rows are hidden).

## Texts (`phone/Phone.text`, `phone/PhoneData`)
- Up to 200 characters, no colour codes or new lines. Anyone who has ever joined can be texted, even offline: it waits
  for them, and on login they're told how many unread texts they have.
- The receiver gets a chat line ("✉ Sam: ...") and a chime, heard where they stand.
- Each conversation keeps its last 100 lines (saved with the world, `capitalism:phones`).

## Calls (`phone/Phone.call` ...)
- Only someone online can be called. Calling someone offline, or already on a call, just leaves them a missed call.
- Their phone **rings out loud where they stand** (a bell every 2 seconds), so people nearby hear it too, and a card
  at the top of their screen says who's calling and which key to press. They answer or decline on the phone.
- It rings for **30 seconds**, then it's a missed call. Hanging up before they answer is a missed call too.
- **Closing the phone doesn't end a call**: mine, build, walk around while you talk. The whole time, a bar at the top
  of the screen says **"On Call: <name>"** and the timer. The call ends only when one of you opens the phone and taps
  Hang up (P opens it straight onto the call), or one of you logs out.
- **Group calls**: anyone on an answered call can tap **Add** on the call screen and pick someone online (not already
  on it) to ring in, up to 6 people on a call (`Phone.MAX_ON_CALL`). They hear "X is adding you to a call with ..."
  and answer or decline as usual. Voice and call lines go to everyone on it. Someone leaving doesn't end it for the
  rest; it ends when one person is left with nobody being rung in. Each person's time on it is noted in their chat
  with whoever rang them in (the one who started it has those notes in their chats with everyone they rang). A
  decline or no answer is noted the same way. The bar at the top shows the first name and "+N" for the rest.
- **Blocking** (the ✕ next to the call button at the top of a chat; tap it again to unblock, saved in
  `PhoneData.blocked`): someone you've blocked can't call you or ring you into a call. To them it just "didn't pick
  up", and you hear nothing, not even a missed call. Their texts still look sent on their side, but you get no alert
  and they're never unread. You can't text or call them either until you unblock them. Blocking is one way.

## Voice: Simple Voice Chat (`phone/PhoneVoice`)
- Voice comes from **Simple Voice Chat** (by henkelmax), installed on the server and on each player's game. It's All
  Rights Reserved, so we never bundle or change it: our mod is an add-on built on its API (`voicechat-api`). Without
  it the phone works the same, but calls are typed (a text box on the call screen; only the two of them see the lines).
- **Proximity voice** is Simple Voice Chat's own: you hear people near you, louder up close, quieter far away. The
  distance is in the server's `config/voicechat/voicechat-server.properties` (`max_voice_distance`).
- **No port to open** (`phone/VoiceTunnel`): Simple Voice Chat normally needs its own UDP port opened on the host. We
  replace its sockets on both sides (its API allows it: `TunnelServerSocket`, `client/TunnelClientSocket`), so the
  voice bytes travel inside the normal game connection (`VoiceUpPacket` / `VoiceDownPacket`, handled on the network
  thread). Anyone who can join the server has voice. Its log says "Voice chat server started at port 0": nothing is
  opened. Each player gets a made-up address (10.x.x.x) so voice chat can tell them apart. The cost: voice rides TCP,
  so on a bad connection it can lag a moment rather than skip; for a small server that's fine.
- **On a call**, everything you say also goes straight to the other person, wherever they are (any distance, any
  dimension), on its own **"Phone calls"** volume slider in the voice chat settings. People standing near you still
  hear your side, the normal way. Closer than 6 blocks, nothing extra is sent (they already hear you).
- The "♪ Voice" sign updates the moment someone's voice chat connects or is switched off.

## Demo (`phone/PhoneDemo`: game tests and the photo shoot only)
There's no command for it any more (removed for launch). What it does:
- `PhoneDemo.fill`: 7 made-up people (a Cook, a Weaponsmith, a Farmer...) join the phone book with conversations,
  a few unread texts, a missed call and a past call. They show as online. Text one and they answer ~3 seconds later
  (a random short reply); call one and they pick up after 3 seconds, say a line, and stay on the call until you hang up.
- `PhoneDemo.call`: one of them calls you (it rings like a real call).
- `PhoneDemo.clear`: takes every made-up person and their conversations off all phones; real players' texts
  are untouched. Their ids all start `de30de30-` (`PhoneDemo.isDemo`).
- **Every server start clears them** (`Phone.onServerStarted`), so a world that was tested with them is clean for
  real play.

## Admin (`phone/PhoneAdmin`)
- `/admin phone list`: everyone in the shared phone book.
- `/admin phone forget <name>`: takes someone out of the phone book with every conversation they're in, e.g. a test
  account that will never be back. Not someone online.

## Dev
- `gradlew runClient` / `runPhoto` load the real Simple Voice Chat (`runtimeOnly`, from Modrinth's maven); add
  `-PnoVoice` to leave it out and see the text-only phone.
- Tests: `phone/PhoneTests` (`phone_texts`, `phone_calls`, `phone_demo`, `phone_block`, `phone_group_call`). Voice itself needs two real clients: try it
  in game. The photo run does show voice connecting through the tunnel ("successfully connected to voice chat").
- Photos: `gradlew runPhoto -Pphoto=phone` (the tab, home, Messages, Yellow Pages, a chat, a call ringing in, the call
  card), with the demo people.
