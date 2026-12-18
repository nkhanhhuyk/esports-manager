# Roadmap

What comes next, in the owner's order. Only the **approved** section is work the owner asked for; suggestions are
ideas nobody has approved. Task IDs match `docs/TASK_BOARD.md`.

## Approved (asked for by the owner), in order

18 Dec — patch impact, Fearless planning, partnership statistics and championship skins (NF6–NF9) are implemented on codex/next-features and await integration.

Everything asked for up to 17 Dec 2026 is done: the 16 Dec handover (UI3, CX1, CX2, faces), the 17 Dec batch (CF1–CF5,
NM1, CX5, WS1, CT1, LK1) and the evening batch (UI4 by Codex, merged and built; SR1, NS1, NP1, SI1, RD1). See
`docs/TASK_BOARD.md` and `docs/CHANGELOG.md`. NF1–NF5 below are implemented on codex/next-features and await integration. CX4 remains open.

0. **UI4 feedback**: the owner compares the original and Arena installs; fix what they report first.
1. **NF1 Region standings page**: each region's international results, strength, prestige and the standing the format
   reviews use; its places at First Stand, MSI and Worlds; regions close to gaining or losing a place.
2. **NF2 Opponent early-game scouting** in Prepare for Match, from the early-game statistics (CF2).
3. **NF3 Player milestones**: career kills, games, wins, titles and seasons, with news, social posts and a section
   on the player page.
4. **NF4 Form chart**: a player's rating game by game this season, on the player page.
5. **NF5 Transfer-window planner** (Codex's idea 1 below): keep, promote or sign side by side by position.
6. **CX4** "Fix whatever issues as well": the open problems in `docs/KNOWN_ISSUES.md`, in the order of
   the current handover.

Standing:

1. **Every build**: both APKs in the chat and on the Releases page (`AGENTS.md` §8).
2. The owner's next requests, when they come.

## Open problems to keep working on (approved earlier)

`docs/KNOWN_ISSUES.md` → Open: academy players who outgrow their seniors between windows, MLBB's mage APC meta, memory
growth over long careers, league dynasties, phone profiling (needs a recording from the owner), long LoL league games,
the farm that is left, winners' deaths a little above pro games, supports with few items,
play-in wins counted as trophies in the unfiltered GOAT rankings, the slowest season-close steps, help texts that link
ordinary words. (Resolved on 17 Dec: academy stand-ins for most of a season, SI1; the one-world kill-order test, RD1.)

## Deferred by the owner

* Press conferences and promises (the web version's plan; postponed by the owner).

## Suggestions (not approved)

Claude Code's current list of suggested next features is in `docs/HANDOVER.md` → Suggested next features (kept
current with every push, the owner's request of 16 Dec 2026). Its earlier suggestions were approved and built (CF1–CF5
on 17 Dec) or handed to Codex (NF1–NF5).

Ideas requested by the owner on 16 Dec 2026 (recorded by Codex). Await approval before scheduling any of these.

1. **Transfer-window planner** (approved on 17 Dec as NF5). Compare keeping a starter, promoting an academy player and signing a
   shortlisted import side by side. Reuse the chemistry, import, salary cap and cash forecast rules. Show
   which choices leave a role uncovered or run out of money before next season. Previewing a plan should
   never submit a bid, advance time or change a lineup.
2. **Academy class tracker.** Pick an intake year to follow the whole class through promotions, loans, sales,
   national call-ups and trophies. Link each graduate to their current team. Show how many reached a first
   team and how much the club earned in fees. Extend the existing former players view.
3. **Transfer review.** Open a completed deal from Transfers one or two seasons later. Compare fee, games
   started, performance relative to others in the same role and the selling club’s replacement. Use retained
   career records and make missing historical data explicit.
