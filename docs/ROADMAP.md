# Roadmap

What comes next, in the owner's order. Only the **approved** section is work the owner asked for; suggestions are
ideas nobody has approved. Task IDs match `docs/TASK_BOARD.md`.

## Approved (asked for by the owner), in order

The owner's requests of 10–15 Dec 2026 are done (BD2 no blocking pages, BD4 men only, the BC batch measured and
finished, BE2 the GOAT and Hall of Fame filter, BF1 the agent skills; see `docs/TASK_BOARD.md` and
`docs/CHANGELOG.md`). Asked on 16 Dec 2026, when the owner handed over to Codex (CX1, FC1, FC2 and CX2 are done):

0. **UI3** Compare Arena and the original as two installed apps. Code and UI tests complete on `codex/ui3-arena`. Claude Code to merge and deliver both optimised builds.
1. **CX1** Mobile Legends and Honor of Kings: heroes buy items anywhere on the map. *Done.*
2. **CX2** Farm follows the game: the losers should not be close to the winners in creep score unless the game was
   close. *Done.*
3. **CX4** "Fix whatever issues as well": the open problems in `docs/KNOWN_ISSUES.md`, in priority order.
4. **Features to implement next**: the owner asked Claude Code to name them for Codex. Claude Code proposed CF1–CF3
   below; they go to Codex in the owner's handover prompt.
   * **CF1 League awards per split**: All-Pro first, second and third teams for every league and split, Rookie of the
     Split, Coach of the Split and a yearly Most Improved award, on league pages, Awards tabs and history, balanced by
     position like the MVP awards. The game already gives season awards per game (Season MVP, Rookie of the Year,
     one All-Pro team, Worlds MVP), each league's Player of the Year, academy awards, and competition, stage and
     finals MVPs.
   * **CF2 Early-game and objective statistics**: gold, XP and creep score difference at 10 and 15 minutes, first
     blood, first tower and first objective rates, objective control shares, kill participation and damage share, on
     match, player and team pages and leaderboards, with the Year / Split / League / Competition filters used
     elsewhere. These also show the owner whether CX2 worked.
   * **CF3 Player contract clauses**: buyout (release) clauses that a club can pay without the selling club's
     agreement, negotiable signing bonuses (today a flat 5 % of the salary) and performance bonuses (trophies, awards,
     games played), paid through the organisation's ledger; AI clubs use them too; old saves get contracts without
     clauses.

Standing:

1. **Every build**: both APKs in the chat and on the Releases page (`AGENTS.md` §8).
2. The owner's next requests, when they come.

## Open problems to keep working on (approved earlier)

`docs/KNOWN_ISSUES.md` → Open: winners' deaths a little above pro games, academy players who outgrow their seniors
between windows, memory growth over long careers, phone profiling (needs a recording from the owner), league
dynasties, the slowest season-close steps, long LoL league games, supports with few items. (The farm gap was resolved
by CX2 on 16 Dec 2026.)

## Deferred by the owner

* Press conferences and promises (the web version's plan; postponed by the owner).

## Suggestions (not approved)

Claude Code's current list of suggested next features is in `docs/HANDOVER.md` → Suggested next features (kept
current with every push, the owner's request of 16 Dec 2026). Besides CF1–CF3 above it proposes a crest maker for
club logos (facesjs has no logo maker) and faces through the years on a player's page.

Ideas requested by the owner on 16 Dec 2026 (recorded by Codex). Await approval before scheduling any of these.

1. **Transfer-window planner.** Compare keeping a starter, promoting an academy player and signing a
   shortlisted import side by side. Reuse the chemistry, import, salary cap and cash forecast rules. Show
   which choices leave a role uncovered or run out of money before next season. Previewing a plan should
   never submit a bid, advance time or change a lineup.
2. **Academy class tracker.** Pick an intake year to follow the whole class through promotions, loans, sales,
   national call-ups and trophies. Link each graduate to their current team. Show how many reached a first
   team and how much the club earned in fees. Extend the existing former players view.
3. **Transfer review.** Open a completed deal from Transfers one or two seasons later. Compare fee, games
   started, performance relative to others in the same role and the selling club’s replacement. Use retained
   career records and make missing historical data explicit.
