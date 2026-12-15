# Known issues

Open problems, with how to reproduce or measure them and what was tried. The long-form history of each (with
numbers from every run) is in `native-android/docs/QA_RESULTS.md` §4 and `native-android/docs/UPGRADE_REPORT.md`.
Add new issues at the top of the right section; never delete an entry without saying how it was resolved.

## Open

| Priority | Issue | Reproduce / measure | State |
| --- | --- | --- | --- |
| low | Season close: a few of its steps take up to ~0.27 s each on the main thread on the build machine (yearly ratings 272 ms, staff 266 ms, rating swings 223 ms, academy scouting 204 ms, awards 136 ms); ordinary days already have steps of ~0.3 s (circuits, market). The screens stay usable but may pause briefly | `DayPhaseProbeTest` → `app/build/day-phases-fast.txt` ("long days" and slowest steps) | could be split further (yearly ratings loop in chunks; `Swings.offSeason` per player, its RNG is derived per player); not done to keep the season's results identical |
| low | Male-only (BD4) limits: news items written before the change keep the women's names they were written with; telling a woman's given name from a man's relies on the name pools, so a name found in both (Vietnamese "Ngọc", Korean unisex names) is decided by its other words and may be left as it is | old save: look through the inbox note "Players and staff are men only" and older news | by design: old news is a record; a wrong rename would be worse than a missed one |
| medium | MLBB, HoK and Wild Rift: winners die more often than in pro games (winners' deaths / losers' about 0.7–0.8; pro games about 0.5) | `FightOutcomeTest` (writes `app/build/fights.txt`), `BoxScoreTest` | improved several times (death timers by level, hunts by strength, vision); engine knobs changed again in `33d3f5d`, **not re-measured since** |
| medium | MLBB, HoK and Wild Rift: the losing side shows more creep score a minute than the winners (−17 / −35 / −24 % in the 9 Dec build) | `UEM_FARM=1 UEM_FARM_N=200 …FarmDiagTest` | four engine changes tried and removed; needs the team ahead to keep its side lanes pushed between objectives. Not re-measured after `33d3f5d` |
| medium | Ratings and MVP awards by position: supports may rate too high in some games; the owner wants each position to take about 20 % of MVP awards | `UEM_AWARDS_PROBE=1 UEM_AWARDS_DAYS=368 …RoleAwardsProbeTest` | per-engine rating calibration with an anchor added (`sim/Context.kt`); **not re-measured over a season since** |
| medium | Real careers: national teams may still call up academy players, and good players may stay in or join academies | long run; look at national squads and academy rosters | penalty for academy players in national scores, academy players listed / moved up when too good (`Nations.kt`, `Academies.kt`); **not measured over seasons yet** |
| medium | Mage APC meta in Mobile Legends: only about a third of gold laners switch to a mage (80–90 % in LoL, Wild Rift, HoK) | `MetaTest.botLaneMetaDrivesTheDraft` → `app/build/bot-meta.txt`; `UEM_BOTSCAN=1 …BotMetaScanProbeTest` | within the test's bounds (30–95 %); MLBB's mage pool competes with its mid laners and the strongest "mages" there are hybrids (supports / assassins) that no longer count fully |
| medium | A long career's memory still grows every season | `HeapSoakTest` with `UEM_TEST_HEAP=448m` | much improved by packing; new players, events and records still add to it each season |
| medium | Phone heat, lag and memory measured only on the build machine | `DayPhaseProbeTest`; on a phone Settings → Performance log | the app records a performance log on the phone; no recording from the owner yet |
| medium | League dynasties in fictional leagues built from their own academies | `UEM_DYN=1 UEM_DYN_SEASONS=24 …DynastyProbeTest` | improved; still listed |
| low | Quick model and positional engine give different results for the same seed | — | by design |
| low | Signing key lives only in Claude Code's environment | `docs/BUILD_AND_TEST.md` → Signing | an APK built elsewhere cannot install over the owner's app without uninstalling (saves must be exported first) |

## Resolved recently

| When | Issue | Resolution |
| --- | --- | --- |
| 15 Dec 2026 | Female players and staff existed; the owner wants a male-only game | generated names are men's only (`NameBank.FEMALE = 0`), fictional players get men's portraits (the 46 women's portraits were removed), the VALORANT Game Changers circuit is no longer created (`Circuits.GAME_CHANGERS`). Old saves, once (`MaleOnly.migrate`, `World.maleFix`): fictional players and staff with women's names get men's names of the same country (handles, careers, stats and honours kept; coaches who were players keep matching names), unstarted Game Changers events are cancelled and its clubs fold after their last event; an inbox note explains it. Real people and game heroes are unchanged. `MaleOnlyTest` (3) |
| 15 Dec 2026 | Long days blocked the screens: when national teams named their squads or a season closed, a full-screen "working" page showed until done | those days now run as small steps on the main thread like every other day, with the label in the sim strip; the world they produce is identical to before (checked with `StepsEquivalenceProbeTest`) |
| 15 Dec 2026 | Players became nationals of countries they never played in (e.g. a US player "naturalised in Indonesia" after seasons at an American academy) | seasons were counted toward the club's organisation's country, and an organisation with teams in several regions (NAVI, Team Liquid…) took the country of whichever of its teams was made first. Each club now has its own country (`Team.country`, `Naturalise.clubCountry`); old saves are recounted from every player's clubs once (`Naturalise.repair`, `World.natFix = 3`), nationalities gained the wrong way are removed (games already played for those nations stay in the records) and the inbox explains it. Heritage nationalities (one in a thousand players a season instead of four) no longer look random |
| 15 Dec 2026 | Mage APC meta: the bot slot went to hybrids (supports / tanks / assassins that are also mages) or, once fixed, to mages in 96–100 % of drafts | hybrids count less; the meta's pull halved (`RoleMeta.BOT_SWITCH`) |
| 9 Dec 2026 and before | See `native-android/docs/QA_RESULTS.md` §4 ("fixed" rows) | |
