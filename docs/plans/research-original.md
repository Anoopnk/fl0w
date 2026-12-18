# Plan: research the original flOw

**Helper:** `research-original` (research only — no code)
**Writes exactly one file:** `docs/ORIGINAL_RESEARCH.md`. Do not create or change any other file.

## Goal

We are building a faithful fan re-implementation of the game **flOw** for Android TV.
Your job is to establish, with sources, how the original game actually works and looks, so that
the re-implementation can match it. The team will build from your document, so accuracy matters
more than volume: mark every claim with a confidence level and a source, and say plainly when
something could not be confirmed.

Cover BOTH versions, in separate subsections, and state their differences clearly:

- **Flash original (2006)** — Jenova Chen / Nicholas Clark, browser game.
- **PS3 version (2007)** — thatgamecompany. (Mention later ports only where they differ.)

## Questions to answer

A. **Identity and rights.** Authors, year, platforms, original host URL. Is any source code or
   asset officially released under an open licence? Who owns the name? (We must know what a
   non-commercial fan re-implementation may and may not reuse.)
B. **Controls (Flash).** How steering follows the mouse; what happens when the cursor is on or
   near the creature; what the left button does; any right-click or keyboard controls; how the
   game is paused. Then the same for PS3.
C. **Core rules.** The eating rule (mouth size versus body size); whether a smaller creature can
   bite pieces off a larger one; what happens when something bigger eats the player (where and at
   what size the player returns); how the player grows (segments, girth, visible changes);
   whether speed changes with size; any limit to growth.
D. **Levels / strata.** How many levels the Flash game has and the PS3 game has; where the player
   starts; what the blue-glow and red-glow organisms do (confirm the colours and directions);
   what each level looks like; which creatures live in each level (appearance, behaviour, size,
   edible or dangerous).
E. **Progression and ending.** How the game is finished, what must be eaten, what the ending
   sequence shows, whether there are credits, whether progress is saved.
F. **Interface.** Title-screen text and options, whether any HUD or tutorial text exists, what the
   pause screen shows.
G. **Visual style.** How creatures are drawn (segments, cilia, nuclei, transparency), food
   particles, glow organisms, background (particles, light shafts), camera behaviour (zoom with
   size), descend/ascend transitions, the death effect.
H. **Audio.** Music and sound of the Flash version (who, style); style of the PS3 score.
I. **Flash versus PS3 differences.** Level count, creatures, extra abilities, controls.
J. **Design intent.** What Jenova Chen's thesis *Flow in Games* (2007) says about flOw's rules
   (food chain, no HUD, player-chosen difficulty, and so on).
K. **Existing remakes.** Notable open-source remakes or ports, and what they got right or wrong
   (reference only — we copy no code or assets).

## How to work

- Load the web tools first with `ToolSearch` (query `select:WebSearch,WebFetch`); the MCP tools
  `mcp__web-search-prime__web_search_prime` and `mcp__web-reader__webReader` are also available
  via `ToolSearch` (query `+web search` / `+web reader`).
- Prefer primary and near-primary sources: Jenova Chen's own site and thesis, thatgamecompany's
  site, contemporary reviews and interviews, developer postmortems, detailed walkthroughs or
  long-form videos described in text. Use encyclopedias only as a cross-check.
- When sources disagree, say so and list both.
- Do not guess. An honest "not confirmed" is more useful than a plausible invention.

## Output

Write `docs/ORIGINAL_RESEARCH.md`:

- One section per question A–K, each opening with a short "Established facts" list.
- Every fact ends with a confidence tag — `[certain]`, `[likely]`, `[uncertain]` — and a source URL.
- End with a section `## Suggested re-implementation brief (Flash)` and
  `## Suggested re-implementation brief (PS3)`: a compact, ordered list of rules and content a
  programmer could implement directly (level table, creature table, controls, states).

## Environment rules

- Working directory: `/Volumes/source/projects/flOw`. It is not a git repository: do not run
  `git init`, `git commit`, or anything GitHub-related.
- Do not install anything and do not build anything.
- Bash runs in a sandbox and some commands may be blocked by a moderator; if a command is
  refused, do not repeat it unchanged — use the built-in Read/Write tools for files instead.

## Return

Reply with at most 25 lines: the most decision-relevant facts (controls, level counts, start
level, blue/red rule, ending, any licensing constraint), the open questions you could not settle,
and the path of the document. If you are stuck or unsure, stop and ask.
