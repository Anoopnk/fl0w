# flOw — how the original games work and look

Research document for the Android TV fan re-implementation. Compiled 19 December 2026.

## 0. How to read this document

- **Confidence tags.** Every fact ends with `[certain]`, `[likely]` or `[uncertain]`, followed by one or more
  source links such as `[S6]`. Each `S…` is a Markdown link whose full URL is listed in "Sources" below.
  - `[certain]` = stated by a primary source, or read directly from the original game files by the author.
  - `[likely]` = stated by two or more independent secondary sources, or one detailed source, or interpreted
    from the original code with small residual doubt.
  - `[uncertain]` = single weak source, inference, or recollection that could not be checked.
- **Primary artefacts.** The original Flash game is still served by USC. The author downloaded the game
  program (`core.swf`, 55,793 bytes, SHA-256 `bd5a2682…c3e5bc`) and read its ActionScript bytecode and
  vector shapes with purpose-written scripts, and read the level file `levels.xml`. Facts marked **(code)**
  come from that static reading. They have **not** been verified by playing the game; treat a (code) fact as
  a very strong lead and confirm it against the live game before relying on a fine detail. [likely] [S5] [S6] [S7]
- **Three recollections to correct.** (1) "Mouse steering with a click to speed up" is correct for the Flash
  game. [certain] [S3] [S6] [S8] (2) "Blue glow = descend, red glow = ascend" is **inverted**: in both the
  Flash and the PS3 game **red goes deeper and blue goes back up**. [certain] [S3] [S6] [S8] [S13] [S14] [S15] [S18]
  (3) "Death = restart the current level smaller" is **wrong in both versions**: Flash death sends the player
  **up one level** and then shrinks it segment by segment back to its starting length; PS3 death sends the
  player **up one level** with its size intact and one health circle restored. [certain] [S1] [S6] [S13] [S17]

## Sources

| ID | Source | Used for |
|----|--------|---------|
| [S1] | Jenova Chen, *Flow in Games* (MFA thesis, PDF; web chapters at `jenovachen.com/flowingames/*.htm`) | design intent, level count, death rule |
| [S2] | Jenova Chen, flOw project page (thesis site) | design feature list, download numbers, awards |
| [S3] | Official "How to Play?" page (USC host) | Flash controls, red/blue rule |
| [S4] | Official credits page (USC host) | Flash credits, description, videos |
| [S5] | Official game page `core.html` and `index.htm` (USC host) | build date, offline package |
| [S6] | Original program `core.swf` (USC host) | all (code) facts: rules, constants, visuals |
| [S7] | Original level data `levels.xml` (USC host) | Flash level tables |
| [S8] | Jay Is Games review of flOw, 11 March 2006 | Flash gameplay, contemporary description |
| [S9] | Jay Is Games interview with Austin Wintory, 3 February 2007 | audio of both versions |
| [S10] | Joystiq Q&A with Jenova Chen, 18 September 2006 | design intent, level 5 monster |
| [S11] | *Game Developer* (Gamasutra), "Finding A New Way", 5 May 2008 | development history, what was cut |
| [S12] | Wikipedia, *Flow (video game)* (cross-check only) | dates, reception, overview |
| [S13] | GameFAQs, *flOw and flOw expansiOn FAQ — PS3* by PrincessArtemis (v1.4, 2008) | PS3 rules, creatures, level contents |
| [S14] | GameFAQs, *flOw FAQ — PSP* by PrincessArtemis (2008) | PSP differences, controls |
| [S15] | Eurogamer review, 1 April 2007 | PS3 controls, red/blue, audio, visuals |
| [S16] | GameSpot review, 22 February 2007 | PS3 controls, abilities, death, audio |
| [S17] | IGN PS3 review, 20 February 2007 | PS3 start-up, pause, death, abilities |
| [S18] | IGN PSP review, 4 March 2008 | red/blue arrows, audio, controls |
| [S19] | Archived thatgamecompany forum thread "flOw flash version source code" (Sept 2009) | source-code status |
| [S20] | itch.io page by USC Game Innovation Lab | current official hosting of the Flash game |
| [S21] | thatgamecompany blog, 25 October 2013 | ownership, ports, resolution |
| [S22] | TrueTrophies, flOw trophy list | PS3/Vita/PS4 goals |
| [S23] | Speedrun.com, flOw (rules via its public API) | version naming, end of the Flash run |
| [S24] | GitHub `br3nt/flow-tribute` | existing remake (reference) |
| [S25] | GitHub `gb999/flOw` | existing remake (reference) |
| [S26] | Sony fact sheet via WorthPlaying, 2006 | PS3 feature list, release dates |

---

## A. Identity and rights

### Established facts

- The Flash game was made by **Jenova Chen** (producing, game design, engineering, visual art) and
  **Nicholas Clark** (game design, engineering), with **Austin Wintory** (sound design, music). [certain] [S4]
- It was made as part of Chen's MFA thesis at the USC School of Cinematic Arts and is described by its
  authors as a test bed for "Embedded Difficulty Adjustment". [certain] [S4] [S1]
- It is a browser game built with Macromedia Flash 8. [certain] [S1]
- Jay Is Games reviewed it on **11 March 2006**, when it was still unfinished ("a final boss" still planned);
  the last build is dated **14 April 2006**. [certain] [S8] [S5]
- Original host: `intihuatani.usc.edu/cloud/flowing/` (dead). The game is still served at
  `interactive.usc.edu/projects/cloud/flowing/` and is also posted on itch.io, running through the Ruffle
  emulator (posting date not established). [certain] [S5] [S20]
- The PS3 version was developed by **thatgamecompany** (founded after Sony offered a three-game deal), with
  Santa Monica Studio, published by Sony: NA 22 February 2007, PAL 23 March 2007. [likely] [S12] [S26]
- PSP (2008), PS4 and Vita (2013) versions were made by **SuperVillain Studios**; the PSP game was rebuilt
  from scratch. [certain] [S11] [S21]
- Sony owns the console game: thatgamecompany states "Sony is in charge of everything regarding flOw, Flower,
  and Journey". [certain] [S21]
- **No open licence was found for any flOw code or art.** The Flash page and credits carry "All rights
  reserved 2006"; the SWF is flagged "Protect" (import-protected) and carries no licence text. [certain] [S4] [S5] [S6]
- Wikipedia states "the game's source code was later released in 2009", citing a forum thread in which a fan
  asks where to get the "public domain" source and Chen replies "You can get it here." The thread shows no
  licence, no terms, and the download link was not recoverable from the archive. [likely] [S12] [S19]
- In that thread a fan speculates that the source "has been withdrawn since the incident with some developers
  making an iPhone clone"; this is not confirmed by any primary source. [uncertain] [S19]

### Flash (2006)

- Chen's own page calls the game a thesis project with "embedded design of active DDA" and lists "All rights
  reserved 2006". [certain] [S2]
- The SWF metadata gives the title "Flow" and the description "http://www.jenovachen.com". (code) [certain] [S6]
- The offline download was offered as `flOw_04142006.zip` ("PC & Mac, 8.4–9.6 Mb") with three mirrors. [certain] [S4] [S5]

### PlayStation 3 (2007) and later ports

- Price at launch: US$7.99, £3.49. [likely] [S16] [S15]
- The PS3 game runs at 1080p and its audio was marketed as THX-certified. [likely] [S15] [S21]
- An expansion released in November 2007 and built by SuperVillain Studios added a new playable creature with a
  shield ability, new enemies and food, and creature choice for players joining a game. [likely] [S12] [S11] [S13]
- The Vita version has no multiplayer. [certain] [S21]

### What a non-commercial fan re-implementation may reuse

- **Not legal advice.** Practical reading of the above: the *rules and ideas* can be re-implemented, but the
  SWF, `levels.xml`, vector art, the name and logo, and all audio are all-rights-reserved and must not be
  shipped, bundled or copied. [likely] [S4] [S5] [S6] [S21]
- Avoid presenting the project as official or using the name commercially; the console name and brand sit
  with Sony and the Flash name with Chen. [uncertain] [S21] [S4]
- An existing fan project that bundles the original SWF and music is explicitly "a fan tribute with no
  affiliation" and offers take-down on request. [certain] [S24]

---

## B. Controls

### Established facts

- **Flash:** the creature follows the mouse cursor; **holding the left mouse button accelerates** it. [certain] [S3] [S6] [S8]
- **Flash:** no right-button control and no player-facing keyboard control exist; a hidden debug "cheat mode"
  is switched on with the back-quote key. (code) [certain] [S6]
- **Flash:** there is no pause function at all. (code; no pause routine, key or menu in the script) [likely] [S6]
- **PS3:** steering by tilting the SIXAXIS controller; **any other button** triggers the creature's special
  ability; **Start** pauses. [certain] [S13] [S15] [S16] [S17]
- **PSP:** analogue stick to steer, any button for the ability, Start to pause. [certain] [S14] [S18]

### Flash (2006)

- Goal line on the official help page: "Dive deep into the space eat and evolve"; tips: red dives down, blue
  brings you back up, "Filling up your body to grow longer", "+ makes your current body segment evolve",
  "Move slowly to make smaller turns". [certain] [S3]
- Steering: each frame the desired heading is the direction from the creature's **screen position** to the
  cursor. The creature turns toward it at (8 + 0…2)° per frame (240–300°/s at 30 fps); there is no dead zone. (code) [certain] [S6]
- Cursor on or very near the creature: the direction is ill-defined, so small cursor movements cause large
  swings of heading — the reason for the official tip "Move slowly to make smaller turns". [likely] [S3] [S6]
- Speed: cruising speed is 20 % of maximum (40 px/s). Holding the button adds 400 px/s² up to the maximum
  (200 px/s); releasing decays back to cruising at 5 % per frame. (code) [certain] [S6]
- The contemporary review notes that holding the button makes steering and sharp turns harder. [certain] [S8]
- If the cursor does not move for more than 3 s, the target becomes the centre of the screen and the creature
  drifts there at cruising speed. (code) [certain] [S6]
- Hidden debug keys (cheat mode): left/right change camera depth offset, up/down force a level change, H/Z
  jump to the top/bottom level, A switches campaign, C kills the player, G grows a segment, R heals, E/D/F/J
  spawn food, B spawns a dart, I kills the first fish, T toggles a frame-rate text, P toggles target lines,
  S shakes the camera. (code) [certain] [S6]
- A mouse-wheel variable exists but is reset every frame and never used. (code) [certain] [S6]

### PlayStation 3 (2007)

- Start-up shows a screen describing the controls (IGN counts four instructions: move, boost, pause, and that
  other players can join at any time). [certain] [S13] [S17]
- Tilt = steering: tilt slowly to swim slowly, faster to swim fast; the same for turning; a quick flick turns
  the creature immediately. [likely] [S13]
- The direction comes from the **angle** of the controller, not from how it is turned; reviewers describe it
  as steering rather than pushing. [certain] [S17]
- Any button other than Start performs the ability: boost (first creature), spin (second), poison/stun
  (another), and so on. [certain] [S16] [S17]
- **Pause (Start):** there is no pause screen. The creature rises half a level to an empty plane that holds
  only the two advancement foods and drifts on its own; Start or the red food resumes, the blue food goes to
  the creature-selection pool. The same "dormant" state is entered automatically after a few seconds without
  input. [certain] [S13] [S17]
- Rumble on a DualShock 3 controller (small shake when evolving or regaining a health circle). [likely] [S13]
- Sony's 2006 fact sheet advertised an analogue-stick option and online statistics; the reviews describe
  motion control only, so the stick option may not have shipped. [uncertain] [S26] [S15] [S16] [S17]

---

## C. Core rules

### Established facts

- **Eating (Flash):** anything edible whose centre comes within the creature's mouth radius is swallowed:
  food particles of 1–5 dots, the "+" evolution food, a power-up, the red/blue travel organisms, and the
  "bright circular cells" (weak points) of other creatures. [certain] [S6] [S8]
- **Eating (PS3):** direct food into the mouth; smaller creatures are devoured at once, larger ones must be
  eaten circle by circle. [likely] [S16] [S13]
- **Growth (both):** eaten dots travel down the body and fill the segments; when the body is full a new
  segment is added. [certain] [S3] [S6] [S13]
- **Evolution:** special food upgrades segments; in the PS3 game the first upgrade of a segment adds a
  **health circle**, which is also the only way to gain health. [certain] [S13]; (code) [certain] [S6]
- **Death (both):** losing every weak point / health circle moves the player one level **up**; the thesis
  calls it "a minimal death penalty". [certain] [S1] [S6] [S13]
- **Speed grows with size** in both versions. (code) [certain] [S6]; [likely] [S13]
- Nothing in either game "wins" in the usual sense; see section E. [certain] [S6] [S12] [S13]

### Flash (2006) — rules read from the code

- **Mouth.** For snake-like and jellyfish creatures the mouth radius equals the head scale (segment length,
  15 px by default). During a power-up boost the head is scaled to 200 % (tapering off in the last tenth). (code) [certain] [S6]
- **Targeting.** Each creature looks for the nearest food particle and for the nearest intact weak point of any
  other creature that lies **in front of it** (within 90° of its heading) and within 15 × its segment length. (code) [certain] [S6]
- **Bite.** When a chosen target is closer than the mouth radius, the mouth animates and: a food particle is
  consumed; a weak point is removed from the victim ("wound"). One bite removes exactly one weak point. (code) [certain] [S6]
- **Can a small creature bite a big one?** Yes. There is no size comparison anywhere in the targeting or bite
  code: reach depends only on the biter's own segment length and mouth. A creature with no evolved segments has
  **no weak points and cannot be bitten at all** (it is simply never a target). (code) [certain] [S6]
- **Weak points.** A body segment gains a weak point when it reaches evolution state 2 (states run 1–4). When all
  of a creature's weak points are gone it dies. [certain] [S8]; (code) [certain] [S6]
- **Being bitten.** The victim turns light blue (0x00BFFF), becomes "wounded" and flees from the attacker for up
  to 3 s at a burst speed; its own speed falls by 6 px/s per evolution level of the lost circle. The screen
  shakes when the player is bitten. (code) [certain] [S6]
- **Dots and growth.** Food of type *n* carries *n* dots. The swallowed bolus moves head-to-tail, one segment per
  0.25 s (2.5× faster during a boost), swelling each segment as it passes. A dot fills the current segment up to
  its evolution state (1–4 dots). When the last segment is already full, every segment is emptied and **one new
  segment** is added; leftover nutrition is released at the tail as a new food particle. (code) [certain] [S6]
- **"+" food (type 0)** evolves one segment: the head if it can still evolve, otherwise the first body segment
  below state 4. Each evolution step adds 6 px/s. (code) [certain] [S6]
- **Power-up (type 99)** starts a 12-second boost: mouth 200 %, faster digestion. Big creatures (more than 10
  segments) drop one when they die. (code) [certain] [S6]
- **Limits.** The player starts with 3 segments and may grow to 16 body segments (17 with the head); beyond
  that, food only evolves segments. Speed rises 3 px/s per new segment. An absolute cap of 64 segments resets
  the body to 3. (code) [certain] [S6]
- **Player death.** All weak points lost → "death" sound, **switch to the level above**, and the body loses one
  segment per second (each lost segment drops a food particle) until 3 remain; then one weak point is restored
  and a food particle appears. Switching levels is blocked while the player is on the top or bottom level. (code) [certain] [S6]
- **Creature death (non-player).** The body explodes over 2 s, each segment becoming a food particle of the type
  it held; the head yields a "+" and, for large creatures, a power-up. Bosses dissolve in 0.1 s per segment and
  yield several "+" foods and power-ups. (code) [certain] [S6]
- **Colour language.** Normal = the level's foreground colour (white); light blue = hurt/panicking;
  red-orange (0xFF4C44) = has a creature or the player as its target. (code) [certain] [S6]

### PlayStation 3 (2007)

- Every creature starts with **one health circle** shown on its body; an injured circle goes dim and is
  recharged with basic food. [likely] [S13]
- **Basic food:** white, 1–5 dots or spikes; more dots = more nutritious; it swims about and sometimes flees. [likely] [S13]
- **Evolution food:** coloured triangle; it travels to the last lit segment. Its first effect on a segment is a
  new health circle; each segment has five evolution stages; a fully evolved fish ejects it unused. [likely] [S13]
- **Growth model:** each dot eaten becomes a white disk in the fish; an unevolved segment holds 1 dot, evolved
  segments up to 5; when all are full a new unevolved segment is added and the disks are cleared. [likely] [S13]
- **Flowers:** a white puff-ball; eating one turns the fish red ("angry"), enlarges the mouth and speeds growth
  for a while. [likely] [S13]
- **Status colours:** white normal, blue just hurt, red angry (bigger mouth, faster), yellow stunned (sluggish,
  no ability). [likely] [S13]
- **Biting and death.** A fish is killed by eating all its health circles; each circle eaten also recharges the
  eater. "You can't really die": losing all circles moves the fish one level up with one circle back. The
  Predator additionally loses a tail segment each time. [likely] [S13]
- Small creatures can take circles from big ones: the guide's strategies are to "sneak up" on large snakes,
  eels and predators and bite a circle. No source states a formal mouth-versus-size rule; reviews describe it
  as a food chain of small versus large. [likely] [S13] [S16]
- Speed: "the larger and more evolved the fish is, the faster it can swim" (guide, about the first creature). [likely] [S13]
- Growth limit: "some fish seem to have an upper limit"; the Manta's tail has a visible limit. A trophy
  requires a 25-segment creature, so at least 25 is reachable. [likely] [S13] [S22]
- Defeated fish release food according to how many circles and lit segments they had. [likely] [S13]
- Nothing is ever saved of the creature itself; each campaign starts the creature anew. [certain] [S16] [S17]

---

## D. Levels / strata

### Established facts

- **Flash: 20 levels per campaign**, the first being the title screen; the player **starts at the top
  (level 1 of 20)** with the flOw logo behind it. [certain] [S1] [S7] [S8]; (code) [certain] [S6]
- **PS3: 16 levels per creature**, the player starts at level 1 of 16; a separate "menu" pool sits above. [certain] [S13]
- **Red goes deeper, blue goes back up** in both games. [certain] [S3] [S6] [S8] [S13] [S15] [S18]
- Every level is a single two-dimensional plane seen from above; the plane below is visible, smaller and
  blurred, and it is **active** (its creatures eat and grow). [certain] [S12] [S13] [S15] [S18]
- Levels can be visited in any order; there is no requirement to clear a level. [certain] [S1] [S13]

### Flash (2006)

- Structure (code): a campaign is a stack of levels; each level is an 800 × 800 px world (the title level
  600 × 600), stacked 300 z-units apart. The camera shows the current level full size; one level below is drawn
  at 66.7 % and progressively blurred (up to 16 px) and faded (to 30 % alpha); nothing further down is drawn. [certain] [S6] [S7]
- Level 1 shows the animated flOw title; level 2 of the first campaign shows the **credits** behind the play
  field; the second campaign has "to be continued" and "warning" billboards on levels 2 and 3. (code) [certain] [S6] [S7]
- **Travel organisms:** one red and one blue per level, both present except that the top level has no blue one
  and the bottom level has no red one. They are 35 px, drift like food, and **reappear 3 s after being eaten**.
  When one is off-screen, an animated arrow in matching colour is shown at the screen edge. (code) [certain] [S6] [S8]
- Their colours from the vector art: the red organism has a pure red core (FF0000), the blue one a cyan core
  (00FFFF); both also have an outline and a tail whose colour was not verified. [likely] [S6] [S3]
- The developer's own comments in the level file label level 7 "Jelly Boss", level 12 "Manta Boss", level 20
  "Spawn final boss", and the second campaign "Crap" (unfinished). [likely] [S7]

**Level table, campaign 1 — player: Snakefish.** Source: original level data, read twice with consistent
results. Counts and types [certain] [S7]; individual numeric attributes [likely] [S7]. Index is 0-based as in the code.

| Idx | Background | Contents (from `levels.xml`) |
|----:|------------|------------------------------|
| 0 | 0x00BFFF | billboard `flowing_title`; level size 300 |
| 1 | 0x009EE7 | billboard `credits`; 15 × food type 1 |
| 2 | 0x008DD8 | 15 × food 1; 2 small snakes (3 seg, speed 60, panic) |
| 3 | 0x007CC9 | 10 × food 1; 1 snake (8 seg, evolved 1) |
| 4 | 0x006DBB | 10 × food 2; 3 jellyfish (7 seg, evolved 1, speed 15) |
| 5 | 0x0066AD | 10 × food 2 |
| 6 | 0x00619E | 10 × food 2; **1 big jellyfish** (20 seg, seg length 25, evolved 4, still) |
| 7 | 0x005C8F | 10 × food 3 |
| 8 | 0x005780 | 10 × food 3; 2 long snakes (21 seg, evolved 3, speed 15) |
| 9 | 0x00516F | 3 mantas (4 seg, segment 25, speed 20–40) |
| 10 | 0x024C5F | 10 × food 4 |
| 11 | 0x044553 | **1 boss** (10 seg, segment 100, speed 30–40) |
| 12 | 0x074047 | 10 × food 5; 2 fast mantas (segment 40, speed 20–100) |
| 13 | 0x0A3A3F | 10 × food 5; 3 flock fish (6 seg, evolved 2, speed 15) |
| 14 | 0x0E3437 | 10 × food 5 |
| 15 | 0x0E2E2F | **1 boss** + 2 mantas (segment 30) |
| 16 | 0x0B2626 | 10 × food 5 |
| 17 | 0x071E1C | 5 flock fish (6 seg, evolved 1) |
| 18 | 0x051613 | 10 × food 5 |
| 19 | 0x03110E | 10 × food 5; **1 giant still snake (40 seg, evolved 4)** — carries the gold egg |

**Level table, campaign 2 — player: Jellyfish.** [likely] [S7]

| Idx | Background | Contents |
|----:|------------|----------|
| 0 | 0xFFA900 | billboard `flowing_title`; size 300 |
| 1 | 0xF4A800 | billboard `tobecontinued`; 8 × food 1 |
| 2 | 0xE7A700 | billboard `warning`; 8 × food 1; 2 small snakes (speed 30) |
| 3 | 0xD8A500 | 10 × food 2 |
| 4 | 0xC99F00 | 10 × food 2; 1 snake (13 seg, evolved 2) |
| 5 | 0xBB9B00 | 5 × food 2; 4 jellyfish (3 seg, evolved 1, speed 30) |
| 6 | 0xAD8F00 | 10 × food 2; 2 still jellyfish (10 seg, evolved 3) |
| 7 | 0x9F7F00 | 10 × food 3 |
| 8 | 0x8F6E00 | 10 × food 3; 1 still snake (20 seg, evolved 8) |
| 9 | 0x805E00 | 3 mantas (segment 30, speed 30–40) |
| 10 | 0x6F4C00 | 10 × food 4 |
| 11 | 0x603D02 | 5 × food 4; 2 fast mantas (segment 40, speed 20–100) |
| 12 | 0x523104 | 10 × food 4 |
| 13 | 0x482A07 | **1 boss** (10 seg, segment 100) |
| 14 | 0x3F250A | 3 flock fish (speed 25) |
| 15 | 0x37220E | 10 × food 5 |
| 16 | 0x2F1D01 | 3 still snakes (20 seg, evolved 8) |
| 17 | 0x26160B | 10 × food 5 |
| 18 | 0x1E0F07 | 10 × food 5; **1 giant still jellyfish (40 seg, evolved 4)** |
| 19 | 0x160903 | 10 × food 5 — plus the player's former self once it exists (see E) |

- All food spawns use size 15 + random(10). Attributes per creature: number, segments, maximum segments,
  random evolution level, segment length, minimum speed + random range, turn rate + random range, panic flag. [likely] [S7]
- The background gets darker with depth: campaign 1 from bright blue to almost black-green, campaign 2 from
  orange to almost black-brown. [certain] [S7]
- An extra level is appended below the campaign once the player has finished it once (section E). (code) [certain] [S6]

**Creature table (Flash), from the code.** [likely] [S6]

| Class | Look | Behaviour | Notes |
|-------|------|-----------|-------|
| Snakefish | chain of round segments, C-shaped head | seeks nearest food or weak point in front; bites; panics and flees when bitten | the player's first form; also the common small fish |
| Jellyfish | round body with segments on a ring, mouth at the centre | same targeting; ring breathes and turns; pressing the button tightens the ring | the player's second form |
| Flock fish | snake body with a jellyfish mouth | packs: attack the player when enough fellows are near and he is within 250 px, otherwise flee from him within 250 px, otherwise eat | panic speed 2.5× |
| Manta | one large ray sprite with 2 weak points | waits, charges the player from up to 3× its mouth reach, also eats food | panics at 7× speed briefly |
| Boss | one large sprite with 3 weak points | charges the player only; shoots darts when wounded | panics at 10×; "Jelly Boss"/"Manta Boss" levels |
| Bullet (dart) | small single segment | flies straight or homes on the player; dies on biting | spawned by bosses |

### PlayStation 3 (2007)

- Each level holds at least the two advancement foods, the creatures, and the blurred level beneath. If a
  computer creature eats an advancement food, another appears at once. [likely] [S13]
- **Advancement food:** a circle with a flagellum and flashing arrows — **red arrows dive one level, blue
  arrows go up one level**. [certain] [S13] [S14] [S18]
- The last level of every creature has the **game-complete ball** in its centre, surrounded by small harmless
  creatures and food. [certain] [S13]
- Each creature's campaign has its own palette and its own wildlife. [certain] [S15] [S16]

**Level contents by campaign (paraphrased from the PS3 guide).** [likely] [S13]

| Level | Snake | Jellyfish | Manta | Electric Eel | Predator |
|------:|-------|-----------|-------|--------------|----------|
| 1 | food only | evolution food + few basic | little food; mantas below | little food; snake + jellyfish below | 1 small snake + food |
| 2 | 2 small snakes | 3 jellyfish | 5 mantas | 1 snake + 1 jellyfish | 2 snakes |
| 3 | 1 longer snake | 2 small + 1 large snake | 2 large snakes | 2 snakes + 1 eel | 3 small + 1 medium snake |
| 4 | several jellyfish | evolution food | food + evolution food; eels below | 2 jellyfish | **1 very big snake** (chases) |
| 5 | mixed food | 3 puffer fish | 5–6 eels | food-spitting fish | flowers + food |
| 6 | 1 large jellyfish | rich food; mantas below | **1 giant snake** (chases) | ~5 fast snakes | 4 puffer fish + 2 eels |
| 7 | 2 small + 1 large snake | several mantas | food | 4 jellyfish | 2 eels |
| 8 | flowers + food | small fast snakes | 1 eel + puffer fish | 1 fast snake + food-spitter | **1 big eel** |
| 9 | several jellyfish + flowers | rich food | ~5 jellyfish | 2 predators | food-spitters + 1 jellyfish |
| 10 | rich food | ~7 puffer fish + 1 snake | 3 food-spitters | food | 6 jellyfish |
| 11 | **1 extra-large snake** | swarm of small snakes | swarm of angry snakes | **swarm of small predators** | 2 large jellyfish |
| 12 | fleeing food; predators below | food + flowers | 2 large eels | 2 fast snakes | **1 giant jellyfish** |
| 13 | 3 predators | food + ~6 mantas | 4 medium + 2 large mantas | 1 very large snake | food; predator swarm below |
| 14 | rich food | rich food | food + flowers | food-spitters; big predator below | **predator swarm** |
| 15 | **1 extra-large predator** | **1 six-circle fish that shoots tiny fish** | **2 very big snakes** | big predator + swarm | **1 very big predator** |
| 16 | 4 tiny jellyfish + complete ball | 6 tiny mantas + complete ball | ~3 tiny eels + complete ball | 6 tiny predators + complete ball | complete ball (tiny Man O' Wars with the expansion) |

- Expansion campaign (Man O' War), 16 levels: baby fish of every kind, 3 small predators, puffer fish,
  food-spitters, swarm of small mantas, (often empty), fast small predators, bigger manta swarm, big snake,
  (often empty), big eel, flower + evolution food, **spike fish** (chained spheres), many small spike fish,
  final level with complete ball. [likely] [S13]
- Credit campaign: lines of credit text, each beside a health circle that grows the snake by one segment;
  red advancement food only; a few harmless fish; complete ball on the last level. [likely] [S13]

**Creature table (PS3).** [likely] [S13] [S16] [S17]

| Creature (guide's name) | Shape | Special ability (any button) | Growth quirk |
|------------------------|-------|------------------------------|--------------|
| Snake | C-shaped mouth, segmented | swim faster (more when large, evolved or red) | standard |
| Jelly Fish | round, circles on the rim, mouth at centre | spin: pulls circles in, bigger mouth, suction; gets dizzy afterwards | standard |
| Manta | fish-like, pointed mouth, tail | rush/charge: turns red, uses one tail segment; tail regrows | food only lengthens the tail; evolution food adds decorations, then a new circle; at most 3 circles |
| Electric Eel | yellow spots, hooked tail | cloak (hides white parts, slow) and stun on bite; spots recharge over time | up to six spots, wing-like fins |
| Predator | like Snake with barbed mouth | lunge at health circles of nearby creatures; works on anything after eating a flower | **loses a tail segment on death** |
| Man O' War (expansion) | jellyfish-like, blades | harden shell (attackers bounce off), then spinning attack that stuns | levels react to difficulty adjustment |
| Credit Snake | snake | swim faster | grows only by eating credit circles; never gains circles |

- Enemy kinds: snakes, jellyfish, mantas, eels, predators (all also playable), **puffer fish** (harmless;
  puff up and repel; two circles), **food-spitting fish** (useful; release clouds of basic food),
  **spike fish** (expansion), and tiny harmless versions on final levels. [likely] [S13]
- "Difficulty adjustment" in the guide's experience changes the number and size of creatures on a level, not
  its layout. [likely] [S13]

---

## E. Progression and ending

### Established facts

- **Flash has no final ending.** It cycles between two creatures: finish the snake campaign → play as a
  jellyfish → defeat your former snake self → back to the snake, and so on. [certain] [S6]; [likely] [S12] [S23]
- The Flash credits are a text animation on level 2 of the first campaign, not an end sequence. [certain] [S4] [S6] [S7]
- The Flash game saves nothing. (code: no save object anywhere in the program) [certain] [S6]
- **PS3:** each creature's campaign ends by eating the game-complete ball on level 16, which unlocks the next
  creature; after the fifth creature a **credits creature** is unlocked; the expansion inserts a sixth creature
  before the credits. [certain] [S13]
- The PS3 game auto-saves unlocked creatures (and, with the expansion, screenshots). [likely] [S13]

### Flash (2006)

- Level 20 of campaign 1 holds a giant, almost motionless 40-segment snake that carries a **gold egg**
  (orange-yellow, type 102). [likely] [S7]; (code) [certain] [S6]
- Eating the gold egg: the player's creature is left behind on that level as an ordinary creature, the player
  turns into an egg at that spot, and the camera **floats up through all 20 levels** to the top. (code) [certain] [S6]
- At the top the campaign switches (2-second colour cross-fade, 1-second hold) to campaign 2, the egg hatches
  over 1 second into a **jellyfish** with 3 segments, and play resumes at the title level. (code) [certain] [S6]
- The player's former snake is placed as the single creature of a new level appended below campaign 2 (with a
  blue travel organism and ten 5-dot foods); the last regular level then gains a red organism leading to it. It
  keeps the size it had, at half its former speed. (code) [certain] [S6]
- Defeating that former self drops the gold egg again, the player becomes an egg, floats
  up, and the campaigns swap back — now with the jellyfish as the boss below campaign 1. Earlier selves are
  re-spawned from a stored copy and additionally drop a red organism. (code) [certain] [S6]
- Speedrunners treat the run as finished when control returns as the snake after the egg. [certain] [S23]
- The credits page offers three recordings: "blue campaign", "orange campaign" and "duel with sound", matching
  the blue (snake) and orange (jellyfish) level palettes and the duel with one's former self. [certain] [S4] [S7]

### PlayStation 3 (2007)

- Sequence: Snake → Jelly Fish → Manta → Electric Eel → Predator → (Man O' War) → Credit Snake. [certain] [S13]
- Finishing a creature: eat the ball, leave that creature behind, become the egg of the next creature and return
  to the selection pool. Any unlocked creature can be chosen at any time; choosing resets its evolution. [certain] [S13] [S17]
- Credits: a short snake swims down through levels of credit text; eating the circles beside each line dims
  the text and lengthens the snake; the last level has the complete ball, which returns the player to the pool. [certain] [S13]
- There is no final screen; a trophy asks the player to idle for 30 minutes at the end of the credits. [likely] [S22]

---

## F. Interface

### Established facts

- **Flash:** no title menu, no HUD, no tutorial text and no pause screen. Play starts at once on the title
  level with the flOw logo drawn behind the action. [certain] [S6] [S8] [S12]
- **PS3:** practically no menus; one start-up screen with the controls, a logo screen, and a "menu" that is a
  play field with eggs in it. [certain] [S16] [S17] [S13]

### Flash (2006)

- The only on-screen text is the animated `flOw` logo (4 s loop) and the credits animation (13 s loop), both
  drawn as vector outlines in the level's foreground colour. [likely] [S6]
- The only library symbol named "hud" is a single solid black vector shape placed above everything else,
  covering at least the stage area — most likely a frame with a cut-out that hides whatever leaves the
  800 × 400 stage. It shows no information. (code) [likely] [S6]
- All instruction is on the surrounding web page: goal, control, tips (quoted in section B). [certain] [S3]
- A frame-time/fps text field exists but is hidden unless debug mode is toggled. (code) [certain] [S6]
- The page came in a white and a black ("Play in Black") variant. [certain] [S5]

### PlayStation 3 (2007)

- Screen 1: controls (and, on PSP, a note that the game auto-saves). Screen 2: the flOw logo with a small fish
  swimming; guide it to the food to reach the "menu". [certain] [S13] [S14]
- "Menu": the current fish, up to six eggs (ordered Snake, Jelly Fish, Manta, Electric Eel, Predator, Man O' War,
  Credit Snake) and a red advancement food. Eating an egg hatches that creature; eating the red food starts. [certain] [S13]
- Pause: no overlay — see section B. [certain] [S13] [S17]
- No score, life bar or text during play. [certain] [S16] [S17]

---

## G. Visual style

### Established facts

- Everything is abstract, soft and translucent: creatures made of simple circles and shapes with a glow, on a
  single-colour background that darkens with depth. [certain] [S8] [S15] [S16]
- Depth of field is the main effect: the level below is smaller, blurred and dimmed. [certain] [S8] [S13] [S15]
- Creatures are drawn in one colour per level and tinted by state (blue hurt, red angry, yellow stunned in
  the PS3 game). [likely] [S6] [S13]

### Flash (2006)

- Stage 800 × 400 px, 30 fps, pure vector art (no bitmaps, no fonts); the body parts are morphing shapes for
  smooth wobble; Flash 8 glow and blur filters. [certain] [S6] [S8]
- Palette: foreground white by default; level backgrounds from the level file (see D); panic colour 0x00BFFF;
  target colour 0xFF4C44; gold egg 0xFFCC00. [likely] [S6] [S7]
- Perspective: scale = 600 / (600 + depth distance), so the next level is at 66.7 %. Every object carries a
  glow in its own colour; objects below the camera are blurred up to 16 px and faded to 30 %; objects above are
  drawn larger and without blur. [certain] [S6]
- **Camera:** it does not zoom with the creature's size. It pans toward the cursor at up to the creature's
  current speed, the amount growing with the cursor's distance from the screen centre. [certain] [S6]
- **Level change:** a dolly in depth — descending eases over about 1.2 s, ascending over about 0.5 s — with the
  background colour cross-fading between the two levels. [certain] [S6]
- **Float to the top:** the camera accelerates upward through all levels, which stay visible longer during the
  ride, then a 2-second dissolve into the other palette. [certain] [S6]
- Food: white dots with 1–5 bumps, drawn small (a few pixels up to roughly 25 px), drifting in a slowly
  wandering direction; the "+" food is an outlined plus; the power-up is an outline-only sprite. [likely] [S6]
- Ten large, soft particles drift in the foreground above the play field on a 5-second cycle. [certain] [S6]
- Eating: a visible bulge swells each segment in turn; small expanding rings mark bites and growth. [certain] [S6]
- Death effect: a creature comes apart segment by segment, each segment turning into a food particle with a
  ring; the screen shakes when the player is bitten. [certain] [S6]
- Sound sources fade with depth and distance. [certain] [S6]

### PlayStation 3 (2007)

- 1080p, high-dynamic-range lighting and water-like motion; "basic but well designed" shapes layered with
  lighting tricks; slow-down at times, especially on level changes. [likely] [S15] [S16] [S17]
- Large creatures do not fit on screen — the tail trails off view — so the camera does not zoom out much for
  size. [likely] [S17]
- Each creature's environment has its own palette; creatures "evolve beautifully" from a small claw-mouthed
  organism into a long, segmented, winged form with different colours. [certain] [S16] [S17]
- Health circles are coloured circles on the body that go dim when injured; eaten food travels through the
  body as a light. [likely] [S13]
- Eating a cell produces a small light effect and a musical note. [likely] [S15]

---

## H. Audio

### Established facts

- Both versions were scored by **Austin Wintory**, who also did the sound design of the Flash game. [certain] [S4] [S12]
- The music is a sparse ambient bed to which the player's actions add small notes; there are no conventional
  creature sound effects. [certain] [S9] [S16]

### Flash (2006)

- The game streams 24 shared files from the server: one ambient **"drone" per level** (20, named by level
  number) and four one-shots: `red`, `blue`, `death`, `heal`. [certain] [S6]
- Each drone loops and fades in as its level approaches: silent beyond two levels, full volume on the level. [certain] [S6]
- Creatures load five short "Food-samples" each (snake: `…a`, jellyfish: `…b`); bosses have four sounds and
  mantas three. Eating plays a random sample; volumes fall with depth and distance. [certain] [S6]
- Wintory: the aim was "atmospheric and electronic but not stark", warm and organic; hundreds of small audio
  files triggered by player interaction over a steady background track; the game grows darker the deeper you go. [certain] [S9]
- Contemporary review: the music is "a perfect match", the eating sounds add "texture and depth". [certain] [S8]

### PlayStation 3 (2007)

- Ambient soundtrack of "delicate strings and meandering choirs"; piano-like notes when something is eaten;
  reviewers call it "eerily beautiful" and "haunting". [certain] [S18] [S17]
- One campaign has "a strong jazz influence filtered through the flOw aesthetic"; each campaign differs in mood. [likely] [S9]
- Marketed as THX-certified 5.1 surround. [likely] [S15] [S13]

---

## I. Flash versus PS3 differences

| Aspect | Flash (2006) | PS3 (2007) | Conf. |
|--------|--------------|------------|-------|
| Levels | 20 per campaign, first is the title | 16 per creature, plus a selection pool | [certain] [S6] [S13] [S7] |
| Playable creatures | 2 (snake, jellyfish), cycling for ever | 5 at launch, 6 with the expansion, plus a credits creature | [certain] [S6] [S12] [S13] |
| Final opponent | your own former creature on an extra level | game-complete ball on level 16 | [certain] [S6] [S13] |
| Controls | mouse; left button = accelerate | tilt; any button = special ability | [certain] [S3] [S13] |
| Special abilities | none beyond speed | boost, spin, rush, cloak/stun, lunge, shield | [certain] [S13] [S16] |
| Health | weak points on evolved segments; new ones only by evolving | health circles, rechargeable with food | [certain] [S6] [S13] |
| Death | one level up, then shrink to 3 segments | one level up, one circle back, size kept | [certain] [S6] [S13] |
| Power-up | one item: 12 s big mouth, fast digestion | flowers (red, bigger mouth, faster growth) | [certain] [S6] [S13] |
| Multiplayer | none | drop-in co-op (2 at launch, 4 later) | [certain] [S6] [S16] [S13] |
| Pause | none | Start lifts the creature to an empty plane | [certain] [S6] [S13] [S17] |
| Saving | none | unlocked creatures auto-saved | [certain] [S6] [S13] |
| Look | 800 × 400 vector, glow and blur filters | 1080p, dynamic lighting, per-campaign palettes | [certain] [S6] [S15] [S16] |
| Scope | a few weeks of work | eight months, "half of the original design" delivered | [certain] [S11] |

- Wikipedia adds that the PS3 version made the worm faster and gave the jellyfish a vortex/spin move, and that
  the PSP version has smaller planes. [likely] [S12]
- The PS3 game started with two-player co-op; four players and creature choice for joiners came later
  (expansion or update). [likely] [S16] [S12] [S13]

---

## J. Design intent — *Flow in Games* (2007)

### Established facts

- The thesis uses Mihaly Csikszentmihalyi's Flow theory: enjoyment needs a balance of challenge and ability, a
  fuzzy "Flow Zone" around it, and a sense of personal control. [certain] [S1]
- Three design methods follow: (1) widen the range of gameplay difficulty and flavour; (2) build a
  **player-oriented active difficulty adjustment** so players set their own pace; (3) **embed those choices in
  the core mechanics** so they are made through play. [certain] [S1]
- flOw is the proof of (3): "the only action players can perform is to swim around and eat other organisms in
  front of its mouth"; "minimal control" for casual players, with "strategically evolving and intensive
  fighting" for experts. [certain] [S1]
- The game is "divided into 20 levels"; "by choosing different food to eat, players can advance to the more
  difficult level and return to the easier level at any time"; "if player died in one level, he will be pushed
  back to the previous level". [certain] [S1]
- Chen's own feature list: transparent and meaningful choices; "Small risk, small reward; Big risk, big
  reward"; "Minimal penalty, no Flow breakers"; balance of speed and turning leaves room to master. [certain] [S2]
- In a 2006 interview he pointed to "this ring monster that is really hard to defeat" around level 5: players
  may skip it, go back, eat more and grow, then return. [certain] [S10]
- The thesis makes no mention of a "no HUD" rule or of specific creatures; the interface-free presentation is
  evident from the game itself and reviews. [certain] [S1] [S16] [S17]
- Results claimed: 350,000 downloads in the first two weeks, over 600,000 in total, "Addicting" as the most
  common fan word, EDGE "Internet Game of the Month" (May 2006), shown at the GDC 2006 Experimental Gameplay
  Workshop. [certain] [S1] [S2]
- For the PS3 game Chen later said the team had delivered only half of the original design and "400%
  under-delivered". [certain] [S11]

---

## K. Existing remakes (reference only — no code or assets to be copied)

### Established facts

- **No notable open-source re-implementation of flOw was found** in web and GitHub searches. [likely] [S24] [S25]
- The original Flash game is now officially hosted on itch.io by the USC Game Innovation Lab through the
  Ruffle emulator ("some bugs may exist"). It is free but not open source. [certain] [S20]
- `br3nt/flow-tribute` is **not a remake**: it wraps the untouched original SWF, level file and 41 music files
  in a page running Ruffle, with optional alternative level sets. Page code is MIT; the game folder is
  explicitly excluded from the licence. [certain] [S24]
  - Useful observations from it: copies of the SWF on archive sites "boot into an empty black sea" because
    the SWF alone lacks `levels.xml` and the music; it calls the jellyfish campaign "hidden, unfinished". [likely] [S24]
- `gb999/flOw` is a Java student project "based on Jenova Chen's flOw", without a licence and with almost no
  documentation; its fidelity could not be assessed. [certain] [S25]
- Lesson for this project: the original loads its levels from a separate data file and its sound from separate
  files; a re-implementation should likewise keep level data and audio outside the program. [uncertain] [S6] [S24]

---

## Open questions (not settled)

1. Exact licence terms, if any, of the 2009 source-code pointer. [uncertain] [S19]
2. Whether the PS3 game enforces a mouth-versus-size rule; only informal descriptions exist. [uncertain] [S13] [S16]
3. Exact PS3 growth limits and speed formulas. [uncertain] [S13]
4. The wording of the Flash title, credits, "to be continued" and "warning" graphics (vector outlines, not
   readable as text). [uncertain] [S6]
5. Whether the Flash player creature is bounded by the level world; no wall was found in the code. [uncertain] [S6]
6. Whether an analogue-stick option existed in the shipped PS3 game. [uncertain] [S26]
7. Colours of outlines in the original vector art (stroke data was only partly decoded). [uncertain] [S6]
8. Everything marked (code) above still needs a check against the running game. [likely] [S6]

---

## Suggested re-implementation brief (Flash)

A compact, ordered specification derived from the findings above. Values marked (code) are read from the
original program; tune the rest. Target: Android TV with a directional pointer (remote pointer or
analogue stick acting as the cursor) and one button.

### F1. Presentation

1. Logical stage 800 × 400 (2:1), letter-boxed; 30 fps or more. (code) [S6]
2. Each level is an 800 × 800 px plane; the title plane is 600 × 600. Levels are stacked 300 units apart. (code) [S6]
3. Draw order: background colour, plane below (scale 0.667, blur up to 16 px, alpha down to 0.3), current
   plane (scale 1, glow), foreground particles. Only the current plane and the one below are visible. (code) [S6]
4. Background colour per level from the table in section D, cross-fading during level changes. [S7]
5. Foreground colour white; creature tint: white normal, 0x00BFFF hurt, 0xFF4C44 targeting. Colour changes
   ease over 0.66 s (0.1 s when panicking). (code) [S6]
6. Creatures: chain of circles of diameter 15 (segment), with a head sprite; evolution states 1–4 change the
   segment art; the dots stored in a segment are drawn inside it; weak points are bright circles. (code) [S6]
7. Effects: segment swell while a bolus passes; expanding ring on bite, growth and death; screen shake when the
   player is bitten. Ten large soft particles drifting in the foreground on a 5 s cycle. (code) [S6]

### F2. Controls

1. The creature steers toward the cursor: heading = direction from creature's screen position to the cursor.
2. Turn toward the heading at 8–10° per frame (30 fps equivalent); no dead zone.
3. Cruising speed 40 px/s. While the button is held, accelerate at 400 px/s² up to 200 px/s; on release decay
   toward cruising at 5 % per frame.
4. Cursor idle for 3 s → treat the cursor as being at the screen centre.
5. Camera: pan toward the cursor at (player speed × cursor offset from centre), separately on each axis.
6. No pause, no menus, no saving. (Optional TV concession: a pause that freezes the simulation is an addition,
   not part of the original.)

### F3. Player

1. Start: Snakefish, head + 2 body segments, segment length 15, maximum 16 body segments.
2. New body segment: +3 px/s. Evolution step: +6 px/s. Evolution state 4 is the maximum per segment.
3. A segment at evolution state ≥ 2 carries a weak point. The player can only be hurt once it has one.

### F4. Food

| Type | Meaning | Nutrition | Respawn |
|-----:|---------|-----------|---------|
| 1–5 | basic dots | *n* dots | never |
| 0 | "+" evolution food | evolves one segment | never |
| 99 | power-up | 12 s boost: mouth ×2, digestion ×2.5 | never |
| 100 | **red travel organism** | go one level **deeper** | 3 s |
| 101 | **blue travel organism** | go one level **up** | 3 s |
| 102 | gold egg | finish the campaign | never |

- Scale value 15 + random(10); travel organisms 35 (the art is drawn at that percentage of its design size, so a
  few pixels up to roughly 25 px on screen). All food drifts at a speed in px/s equal to that value, changing
  heading by about 3° per frame at random. (code) [S6]
- One red and one blue organism per level: no blue on the top level, no red on the bottom level. Off-screen
  ones get an animated arrow at the screen edge.

### F5. Eating and digestion

1. Every creature picks the nearest food particle and the nearest intact weak point of another creature that is
   in front of it (within 90°) and within 15 × its segment length.
2. Bite when the target is closer than the mouth radius (= segment length; ×2 while boosted). Not while already
   digesting.
3. Biting a weak point removes it; the victim turns blue and flees for up to 3 s; when the last weak point is
   gone the victim dies.
4. Digestion: the bolus moves one segment per 0.25 s from head to tail. Each dot fills the current segment up to
   its evolution state. When the last segment is full: clear all dots, add a segment (or evolve the least-evolved
   segment if at the limit), release leftover nutrition as food at the tail.

### F6. Death

1. Player: move one level up (unless already at the top); lose one segment per second until 3 remain, each
   dropped as a food particle; then restore one weak point and spawn one food.
2. Other creatures: explode over 2 s, each segment becoming food of its stored type; the head gives a "+" and,
   if the creature had more than 10 segments, a power-up.

### F7. Creatures

| Creature | Speed | Behaviour |
|----------|-------|-----------|
| Snakefish | from level data | seeks food and weak points; panic burst 1.2× |
| Jellyfish | from level data | same targeting; segments on a breathing ring; button accelerates at 500 px/s² |
| Flock fish | from level data | pack logic: attack if ≥ 1 fellow within 200 px and player within 250 px; flee if player within 250 px; else eat |
| Manta | from level data | waits; charges the player; also eats; panic burst 7× |
| Boss | from level data | charges the player only; shoots homing darts; panic burst 10× |

- Creatures on planes that are not visible are not simulated.
- Speed, segment count, evolution level, turn rate and panic flag come from the level tables in section D.

### F8. Levels

- Use the two 20-level tables in section D as the reference layout (title plane, credits plane, then food and
  creatures as listed; "Jelly Boss" at index 6, "Manta Boss" at 11 and 15, giant final snake at 19).

### F9. Game states

1. **Load** — read level data, start audio loading, show nothing.
2. **Title level** — play begins at once on level 1 with the logo behind the action.
3. **Play** — simulation as above.
4. **Level change** — dolly in depth: down at rate 2.5/s, up at 6/s, snap when within 3 units; colour cross-fade.
5. **Dying** — the player is one level up and shrinking.
6. **Egg and ascent** — after the gold egg: camera rises through all levels with an ease-in; 2 s colour
   dissolve with a 1 s hold; the new creature hatches over 1 s.
7. **Campaign swap** — snake ↔ jellyfish; the finished creature becomes the single creature of a new level
   appended below the other campaign, carrying the next gold egg.

### F10. Audio

- One ambient loop per level, cross-faded by depth; one-shot cues for red, blue, death and heal; five short
  eating samples per creature type chosen at random; volume falls with depth and distance (range 500 px).
  All audio must be original.

---

## Suggested re-implementation brief (PS3)

Derived from the PS3 guide and reviews. Numeric values are **not** published; the ones given are starting
points to tune. Target: Android TV with an analogue stick or directional pad and two buttons.

### P1. Presentation

1. 16 levels stacked vertically per creature; each level a single top-down plane; the level below visible,
   smaller and blurred, and simulated.
2. Each creature campaign has its own palette; levels darken with depth.
3. Creatures drawn in one colour with health circles on the body; status tints white / blue / red / yellow.

### P2. Controls

1. Stick or pad deflection = steering direction; amount = speed (gentle = slow).
2. Button 1 (any face button) = the creature's special ability.
3. Button 2 (Start / menu) = pause: the creature rises half a level to an empty plane with the two travel
   foods and drifts; same button or the red food resumes, the blue food goes to the selection pool.
4. No input for a few seconds → dormant drifting.

### P3. Food

| Item | Effect |
|------|--------|
| Basic food (1–5 dots) | fills segments, recharges circles; more dots = more growth |
| Evolution food (triangle) | travels to the last lit segment: adds a health circle first, then evolves (5 stages) |
| Flower | red "angry": bigger mouth, faster growth, temporary |
| Red advancement food (arrows) | dive one level |
| Blue advancement food (arrows) | go up one level; reappears at once if a computer creature eats it |
| Game-complete ball | finish the creature's campaign (last level, centre) |
| Camera food (expansion) | takes a screenshot |
| Winged food (expansion) | decorative |

### P4. Rules

1. Every creature starts with one health circle. Food dots fill segments (1 per unevolved segment, up to 5 per
   evolved one); when all are full a new segment is added and the dots cleared.
2. Biting removes one health circle and recharges the eater. A creature dies when all circles are gone, releasing
   basic and evolution food.
3. Losing all circles: move one level up, restore one circle, keep size. The Predator also loses a tail segment.
4. Any creature can bite any other's circle if it gets it into its mouth; larger creatures have larger mouths.
5. Larger and more evolved creatures swim faster.

### P5. Creatures

| Creature | Ability | Growth |
|----------|---------|--------|
| Snake | speed boost | standard |
| Jelly Fish | spin: pulls circles in, suction, bigger mouth; dizzy afterwards | standard |
| Manta | rush (uses a tail segment; tail regrows) | food lengthens the tail; evolution adds decorations, then a circle (max 3) |
| Electric Eel | cloak and stun | six spots, growing fins |
| Predator | lunge at nearby circles | loses a segment on death |
| Man O' War (optional) | harden shell, then spinning stun attack | standard |
| Credit Snake | speed boost | grows by eating credit circles |

### P6. Levels

- Use the 5 × 16 table in section D for the order of encounters; each campaign escalates from food-only
  levels to small creatures, then one "boss" creature on levels 11–15 and a harmless final level with the
  game-complete ball.
- Enemy kinds to implement: snakes, jellyfish, mantas, eels, predators, puffer fish (harmless, repel),
  food-spitting fish (useful).

### P7. Game states

1. **Controls screen** — one screen of instructions.
2. **Logo screen** — a small fish swims toward a food item.
3. **Selection pool** — eggs of unlocked creatures plus a red advancement food.
4. **Play** — simulation as above.
5. **Level change** — dive or rise between planes.
6. **Hurt** — retreat one level up with one circle.
7. **Campaign complete** — eat the ball, become the next egg, return to the pool; unlock saved automatically.
8. **Credits** — the Credit Snake campaign.
9. **Pause / dormant** — as in P2.

---

[S1]: https://jenovachen.com/flowingames/Flow_in_games_final.pdf
[S2]: https://jenovachen.com/flowingames/flowing.htm
[S3]: https://interactive.usc.edu/projects/cloud/flowing/flowhelp.htm
[S4]: https://interactive.usc.edu/projects/cloud/flowing/flowcredits.htm
[S5]: https://interactive.usc.edu/projects/cloud/flowing/core.html
[S6]: https://interactive.usc.edu/projects/cloud/flowing/core.swf
[S7]: https://interactive.usc.edu/projects/cloud/flowing/levels.xml
[S8]: https://jayisgames.com/review/flow.php
[S9]: https://jayisgames.com/review/interview-with-flow.php
[S10]: https://www.engadget.com/2006-09-18-joystiq-qanda-jenova-chen.html
[S11]: https://www.gamedeveloper.com/design/finding-a-new-way-jenova-chen-and-thatgamecompany
[S12]: https://en.wikipedia.org/wiki/Flow_(video_game)
[S13]: https://gamefaqs.gamespot.com/ps3/935675-flow/faqs/50901
[S14]: https://gamefaqs.gamespot.com/psp/944710-flow/faqs/52056
[S15]: https://www.eurogamer.net/articles/flow-review
[S16]: https://www.gamespot.com/ps3/puzzle/flow/review.html
[S17]: http://ps3.ign.com/articles/765/765822p1.html
[S18]: https://www.ign.com/articles/2008/03/04/flow-review
[S19]: https://web.archive.org/web/20160401045349/http://www.thatgamecompany.com/forum/viewtopic.php?t=993
[S20]: https://gameinnovationlab.itch.io/flow
[S21]: https://thatgamecompany.com/flow-and-flower-headed-to-ps4-and-ps-vita-in-nov
[S22]: https://www.truetrophies.com/game/flOw/trophies
[S23]: https://www.speedrun.com/flow
[S24]: https://github.com/br3nt/flow-tribute
[S25]: https://github.com/gb999/flOw
[S26]: https://worthplaying.com/event/Sony_Gamers_Day/Sony_Gamers_Day_2006/66398-flow-ps3-features-screens
