# V3 match calibration · 27 December 2026

## Breachwire 36 · Cinnabar follow-up · 30 December 2026

V34's new shot model exposed an attacker advantage in SpatialTest. On Cinnabar, 19 of 77 detonations in the first sample happened during a defuse. V36 adds four ticks (one second) to this map's post-plant timer. All weapons, damage, purchase logic, defuse duration and other maps keep v34 rules. Results from the timing probe use the same plan rotation and pairings as SpatialTest, 45 Cinnabar matches per world. A separate shoreline seed checks the direction on another set of clubs.

| Cinnabar attacking wins | v34 | v36 |
| --- | ---: | ---: |
| crosscheck | 555 / 908 (61.1%) | 549 / 948 (57.9%) |
| outsideSample | 560 / 897 (62.4%) | 489 / 866 (56.5%) |
| shoreline | 562 / 901 (62.4%) | 544 / 911 (59.7%) |

**Final v36 profile** across the same 64 fixtures as below. There were 1,317 rounds, 1,128 plants and 9,061 eliminations. Headshot finishes were 4,767 (52.61% of all kills or 53.30% of 8,943 firearm kills). Of these, 2,422 were one-taps, including 1,194 dealing 100 HP. Gun contact zones in order were 4,767 head, 2,336 chest, 1,177 stomach, 459 arm and 204 leg.

| Family | Kills | Share of all | Sydney share | Head finishes in family |
| --- | ---: | ---: | ---: | ---: |
| Rifle | 6,346 | 70.04% | 73.17% | 53.51% |
| Pistol | 1,374 | 15.16% | 12.03% | 72.93% |
| Scope | 723 | 7.98% | 7.99% | 12.72% |
| SMG | 466 | 5.14% | 5.14% | 56.65% |
| Shotgun | 34 | 0.38% | 0.46% | 38.24% |
| Fragments, flames and blades | 118 | 1.30% | 1.21% | — |

The changed timing can alter the next round's economy and match length. The largest remaining difference in weapon mix is 3.13 percentage points each for rifles and pistols.

### Independent seeds

After the timing choice, replayed the GunProfileTest fixture matrix with four previously unused world seeds (willow-branch, sable-bridge, aurora-west, kelp-farm) on the JVM. That produced another 64 matches, 1,267 rounds, 1,066 plants and 8,702 kills. There were 4,603 head finishes (52.90%), 6,142 rifle kills, 1,307 pistol, 706 scoped, 381 SMG, 40 shotgun and 126 other. One-taps totalled 2,343, of which 1,130 dealt 100 HP.

Across the two sets combined, 17,763 kills in 128 matches included 9,370 headshots (52.75%). Rifle share was 70.30%, pistol 15.09%, scope 8.04%, SMG 4.77%, shotgun 0.42% and other 1.37%. The two runs use the same map and plan schedule, so they test different rosters and world randomness, with the same tactics.

## Breachwire 34 · opposing kills · 30 December 2026

[CS2 S-tier demos, member A](https://www.kaggle.com/datasets/zhangx1ang/cs2-s-tier-demos-member-a) supplies the professional comparison. Run `python3 v3/tools/kill-profile.py PATH_TO_E01_Intel_Extreme_Masters_Sydney_2023` with DuckDB installed outside the app. Read the 67 paired segments in 27 match directories from IEM Sydney 2023. Segments may split a map. All 8,271 opposing-side kill rows were distinct. Omit team kills and unknown sides. This single 5v5 tournament gives a reference for fictional 6v6 gunplay. It cannot establish universal rates for other shooters.

GunProfileTest uses field-check, rally, mirror and lantern in that order. Each seed plays all 16 districts once in 2027 with different club and plan pairings. The baseline is Breachwire 32, the candidate is 34. Same inputs, different round outcomes. All percentages below use **all opposing kills**. Headshots overlap the weapon categories.

| Measure | Sydney | v32 | v34 |
| --- | ---: | ---: | ---: |
| Kills | 8,271 | 8,033 | 8,932 |
| Headshot finishes | 51.93% | 43.50% | 52.65% |
| Rifles including heavy guns | 73.17% | 48.26% | 69.76% |
| Pistols including automatic pistols | 12.03% | 14.95% | 15.44% |
| Sniper and marksman rifles | 7.99% | 6.49% | 8.06% |
| SMGs | 5.14% | 8.85% | 5.00% |
| Shotguns | 0.46% | 16.66% | 0.38% |
| Other | 1.21% | 4.79% | 1.35% |

The CS2 rifle group includes AUG and SG, the scoped group includes AWP, Scout and automatic snipers. The script lists the exact mapping. The 100 other pro finishes were 65 HE and 35 incendiary. The 121 other v34 finishes were 100 fragments, 14 flames and 7 blades.

| Family | Pro head contacts per damage event | Pro head finishes per family kill | v34 head finishes per family kill |
| --- | ---: | ---: | ---: |
| Rifle | 20.19% | 53.17% | 3,339 / 6,231 (53.59%) |
| Pistol | 33.24% | 74.47% | 1,009 / 1,379 (73.17%) |
| Scope | 10.55% | 11.80% | 92 / 720 (12.78%) |
| SMG | 21.11% | 55.76% | 250 / 447 (55.93%) |
| Shotgun | 19.38% | 55.26% | 13 / 34 (38.24%) |

The damage column uses hitgroup on 26,030 firearm damage rows. The kill columns use the headshot flag on kills. Five records differ between the two head classifications in the kill file. For anatomical comparisons, the pro gun kill hitgroups were 4,290 head, 2,225 chest, 970 stomach, 496 arms, 179 legs and 11 neck. V34 recorded 4,703 head, 2,286 chest, 1,148 stomach, 474 arm and 200 leg finishes. V3 has no neck zone.

V32 had 1,020 planted rounds out of 1,213, with 1,750 one-taps including 721 dealing 100 HP. V34 had 1,118 out of 1,300 with 2,399 one-taps including 1,180 dealing 100 HP. The demo kill flags cannot establish the number of bullets fired. There is no external one-tap target. The V3 one-tap count is a subset of headshots.

The pistol share remains high and rifle share low by roughly 3.4 points. Shotgun head rates are uncertain with only 38 reference kills and 34 simulated kills. The regression uses broad bands and skips a shotgun head-rate assertion. Future checks should compare other tournaments and held-out world seeds, including how buy rounds, plants and retakes interact. The game has no target-count adjustment during or after a match.

## Aim and river checks · 30 December 2026

Recorded a fixture in each of the 16 competition districts, seed rally, 2027 week 1, clubs 12 and 13, balanced against control. This is a simulation sample. No external target rate was assumed. A firing event may contain a burst or a shell.

| Measure | v28 | v32 |
| --- | ---: | ---: |
| Rounds played | 277 | 244 |
| Rounds with a plant | 232 | 179 |
| Firing events | 10,007 | 7,009 |
| No health or armour damage | 2,175 | 1,615 |
| Gun kills | 1,650 | 1,558 |
| Headshot kills | Untracked | 742 (47.6%) |
| One-taps | Untracked | 369 (23.7%) |
| One-taps dealing 100 HP | Untracked | 154 |

The rifle rig recorded 538 headshot kills out of 853 gun kills. The SMG rig recorded 38 of 174. Shotguns had 10 of 234 and zero one-taps. The plant share fell from 83.8% to 73.4% in this matchup. Recheck with more seasons and club strengths before changing objective timing.

RiverAndAimTest varies the teams across the 16 maps using seed field-check and control against rush. The run produced 2,227 gun kills, 973 headshot kills (43.7%), 491 one-taps (22.0%) and 191 full-health one-taps. It retained 1,793 completely missed firing events and 5,377 multi-round events. On six MOBA fixtures it counted 5,976 deployed ward samples, 3,481 in brush and 2,604 enemy contacts within unsuppressed, unobstructed ward vision. These are frame observations, not distinct players or unique deployments.

Moving the pits has a trade-off. Repeating the 48 RotationTest fixtures on v33 gave 71/96 teams with an early gank, 15/48 games with a 4v4 or larger damage event, zero 6v6 events and 991 kills. On v31 the counts were 78/96, 17/48, zero and 1,035. This uses the same eight-tile grouping check for both maps. The test's existing v31 assertions still cover v31 only. The v33 figures are a separate run of its sample method. Recheck approach times over more seeds before tuning calls. In a separate 120-game ContactTest sample the median first tower came at 37.4% of match length and first blood at 14.3%. No tower fell before the first pit opened.

## External evidence

* [Professional League match timelines](https://www.kaggle.com/datasets/chuckephron/leagueoflegends) supplied match, structure, neutral and kill logs. The 2017 and 2018 rows give 3,552 address-matched games (3,311 and 241). Run `python3 v3/tools/pro_timings.py path/to/archive.zip` to repeat the analysis. The calculation uses recorded events and match lengths in whole minutes. It includes every match with a valid tower, kill and objective time. Median first blood was 5.12 minutes (14.7% of match duration) and first tower 12.44 minutes (35.1%, interquartile range 28.1–42.9%). 190 of 3,552 games (5.35%) lost a tower before one fifth of game time. Mean kills 24.63. Median first neutral **capture** 11.97 minutes. This dataset does not tell us when a camp spawned.
* [Riot patch 14.1](https://www.leagueoflegends.com/en-us/news/game-updates/patch-14-1-notes/) places the first Voidgrubs at 5:00 and raises backdoor damage reduction to 80%. V3 borrows that reduction and uses its own clock and creatures. [Games of Legends, Worlds Main Event 2024](https://gol.gg/tournament/tournament-stats/Worlds%20Main%20Event%202024/) reports 82 matches, mean length 33:06 and 27 kills. These are separate eras and populations.
* [VLR, Champions 2024 maps](https://www.vlr.gg/event/agents/2097/valorant-champions-2024) reports 52% attack wins across 86 maps. Summing CL from its [80 player rows](https://www.vlr.gg/event/stats/2097/valorant-champions-2024) gives 306/2,023 (15.1%). This is all clutch situations. It cannot establish a 1v2 rate or point-blank miss rate. [Riot patch 9.10](https://playvalorant.com/en-us/news/game-updates/valorant-patch-notes-9-10/) describes increased inaccuracy while running. V3 uses its own movement, aim and cover rules.

## Method and limits

V3 is a fictional 6v6 simulation with compressed time, more positions and different objectives. Use timing fractions and distributions, never predetermined kills, wins, minimum turret lifetimes or forced failed clutches. The samples above are from 5v5 games. No downloaded match data, characters, branded maps or assets are distributed in V3.

The initial 120 paired baseline fixtures (crosscheck, 2027, fixture n uses week n mod 8, clubs 2n and 2n+1, plan indices floor(n/8) and floor(n/24) modulo three) had median first tower at 38.0% and first blood at 32.2% on Sundertide 11. 45 lost a turret before the 28s pit. Breachwire 12 had 7,555 damaging or shield hits on 8,800 adjacent bursts and fired 1,774 times past a visible adjacent target. This counts shots at another opponent, not invisible, dead or obscured threats.

## First contact pass

Sundertide 13 over the same 120 matches gave median first tower 33.9%, first blood 16.4%, 23.58 kills per game and zero towers before the first pit at 22 seconds. The first Breachwire 14 test over both venue pools had 3,615 hits including shield hits on 3,651 adjacent shots and 0 adjacent enemies ignored. These are regression samples. The 99% hit rate is a short-range design decision, not a professional statistic.

Retake retest on 2 × 360 recorded matches, first eight maps, crosscheck and outsideSample respectively. Attack won 49.65% and 51.44%, individual venue rates 42.3–57.7%. Last survivors won 552/4,491 and 605/4,566 rounds where they were alone against at least one live enemy. This definition includes 1v1s. No shots past visible adjacent opponents across 20,478 close shots. Host JVM probe, separate from Gradle.

## Draft and side check · 15 and 16

Compare 360 pairings played on both sides with plans swapped for each of the seeds `southbank` and `crosscheck`. Use year 2027 + floor(n/8) modulo two for the offset, week n modulo eight, clubs 2n and 2n+1, and plans floor(n/7) and floor(n/17) modulo three. Swapping the clubs also changes the match seed. This probes aggregate side balance.

In this JVM probe the first side initially won 589/1,440 (40.9%). Reversing only the pit order in a trial with updated Sigils gave 583/1,440. We kept the original pits, alternated first movement and sent junglers to cover the weaker outer lane in an automatic opening. The first side won 674/1,440 (46.8%), including 337 on each seed. Median first turret fell at 32% of match time in each world. Seven fell before the first pit. Mean kills were 28.28 and 28.26. There is still a side difference. Continue checking per arena and plan before treating the maps as balanced.

In separate shooter retake probes, shortening Cinnabar's relay timer by three ticks gave the attacking side 198/454, 466/916 and 477/917 round wins for southbank, crosscheck and outsideSample respectively. This leaves a spread from 43.6% to 52.0% between the three draws.

## One player against two

[Skybox tournament snapshots, flattened by Christian Lillelund](https://www.kaggle.com/datasets/christianlillelund/csgo-round-winner-classification) sample 2019–20 professional CS:GO play every 20 seconds. Run `python3 v3/tools/pro_survivors.py path/to/archive.zip`. The file has 122,410 data rows. Filter to 1 CT versus 2 T or the reverse. Count the eventual winning side in each such snapshot. These are time-weighted observations. They do not identify unique clutch attempts or show aim, range, mutual visibility or facing.

| Lone player | Before plant | After plant | Both states |
| --- | --- | --- | --- |
| Attacker | 101/929 (10.9%) | 142/508 (28.0%) | 243/1,437 (16.9%) |
| Defender | 77/498 (15.5%) | 40/1,014 (3.9%) | 117/1,512 (7.7%) |
| Both roles | 178/1,427 (12.5%) | 182/1,522 (12.0%) | 360/2,949 (12.2%) |

Breachwire uses a compressed clock. Read the per-frame 1v2 rows separately from first-entry counts. The latter count a team when it first drops to one remaining, which can happen after planting, before the first shot, or behind cover. The close sample instead requires two living opponents, each within three tiles of the survivor with a clear unclouded sight line on the same frame. Count only the first such frame per team per round. An objective win counts even if the survivor dies. No win, death or miss is forced by the number of players alive.

## Current opening and relay trials

In the 120-game crosscheck sample at 30b3552 the first tower fell at a median **32.46%** of match time and first blood at **14.68%**. Two towers fell before the first 22-second pit. There were 3,429 eliminations (28.58 per match). The old opening had a later pit, so 45/120 before 28 seconds and 2/120 before 22 seconds use different deadlines. The historical 5v5 samples above give context for the time fractions.

The 18 shooter survey (360 fixtures, southbank) found 1,177 wins in 3,534 live 1v2 frames, including 655/1,443 for lone defenders after a plant. In a trial, making the closest attacker always return and bringing more teammates back on a cut overcorrected to 4,381/7,139 attacking round wins on crosscheck. That failed the venue test. A narrower rule on the last pair with a clear angle and an early response to fire produced 3,816/7,246 and 3,624/7,332 wins on the two 360-fixture league samples. One second-pool venue, Rivet Works, had 63.4% attacking wins in a separate trial. Revision 20 gives its defenders two more ticks. See the final survey before drawing conclusions about retakes.

## Revision 20 · 28 December

The southbank run produced 3,739 attacking round wins out of 7,137 (52.4%). The range across all 16 venues was 46.1–58.1%, with Rivet Works at 56.7%. All 180 shop entries were purchased, including consumed components and tonics. Final inventories had 114 distinct items. The sample covered all 60 Sigils, 16 Spells, 60 firearms, 24 gadgets, 6 guards and 12 thrown grenades. See [heroes](HEROES.md), [Operatives](OPERATIVES.md) and [loadouts](LOADOUTS.md). These tables are snapshots of the live definitions. Character kits draw on shared effect families.

The 360-fixture survey recorded 900/3,967 winning 1v2 frames (22.7%), including 420/1,758 lone-defender frames after a plant (23.9%). Separate the timer and eliminations when reviewing video. At first simultaneous close exposure there were 9 wins in 39 rounds. Six came by detonation, two by cut and one by wiping the other side.

### Independent fixtures

A standalone JVM comparison played 384 fixtures for each of three additional seeds (orchard, rail, turntable) under both revisions. Start each world in 2027. Use year 2027 + (floor(n/8) mod 2), week n mod 8, clubs 2n and 2n+1, and plans n mod 3 and floor(n/3) mod 3. Record each scene and count its round winner from the change in score. Do not count the last frame in snapshot rates. The same fixture inputs can produce different numbers of rounds and different situations. These are time-weighted samples with many frames from the same round.

| Measure | Revision 18 | Revision 20 |
| --- | ---: | ---: |
| Attacking rounds won | 11,001 / 22,898 (48.0%) | 11,967 / 22,988 (52.1%) |
| Lone side won, all 1v2 frames | 2,963 / 10,603 (27.9%) | 2,832 / 11,817 (24.0%) |
| Lone defender after plant | 1,932 / 5,018 (38.5%) | 1,368 / 5,531 (24.7%) |
| Lone attacker after plant | 577 / 3,042 (19.0%) | 916 / 3,477 (26.3%) |
| Lone defender before plant | 222 / 1,039 (21.4%) | 155 / 1,028 (15.1%) |
| Lone attacker before plant | 232 / 1,504 (15.4%) | 393 / 1,781 (22.1%) |
| Lone side won after simultaneous close exposure | 14 / 82 (17.1%) | 29 / 120 (24.2%) |
| Survivor personally eliminated both after close exposure | 3 / 82 (3.7%) | 12 / 120 (10.0%) |

For the final row, count two subsequent lethal strikes credited to the lone player after the first close frame. This includes lingering utility. Of 29 close wins on revision 20, 16 ended by detonation, 3 by cut and 10 by elimination. A double kill can overlap an objective result. The 16 attacking venue rates ranged from 47.5% to 54.5%. Total lone-side wins moved down, but the close sample moved up. Review weapon readiness, HP, remaining fuse time and smoke in more examples before any further tuning. Neither professional source establishes a point-blank clutch target.

## Match checks on 305c456 · 28 December

ContactTest, 120 fixtures per sport. Median first tower fell at 32.46% of match time and first kill at 14.68%. Two games lost a tower before the first pit opened at 22 seconds. There were 3,429 kills (28.58 per game). The earlier trial used a 28-second pit, so the pre-pit counts measure different windows.

Across both seasonal pools, no shot passed over a clearly visible adjacent opponent to target a more distant one. Of 5,304 adjacent bursts, 5,261 hit a player, shield or cover. This measures targeting and contact, not kills. The separate cover test recorded 568 interceptions and 28 breaches over 904 barrier frames. [See the replays and gear](PREVIEW.md).

## Expanded basins · revision 21

ReachTest compares 48 recorded matches per version using the same crosscheck fixtures as ContactTest. Count from the first damaged frame until capture, starting over on a full reset. Four ticks equal one second. Median elapsed engagement rose from 4 ticks (1s) to 23 (5.75s). Completed captures fell from 340 to 163. These are compressed match times. 39 of 48 games featured at least one paired raid order. The three grids have 1,024, 1,019 and 1,008 open cells before Cinders, respectively.

In 120 ContactTest fixtures the first turret fell at a median 31.82% and first blood at 18.97% of match duration. Three games lost a turret before 22s and the mean was 24.50 kills. First blood is later than in the professional sample. Do not force a kill to hit a target. In WildsTest, both pits were taken in 30 of 36 games, down from 36. All 28 creature types were taken across those fixtures.

The paired side check repeated the 360 matchups per seed in both directions. The first side won 361/720 on southbank and 366/720 on crosscheck (727/1,440 or 50.5%, previously 46.8%). Broken down by basin, Estuary gave 201/452, Glass Caldera 276/540 and Winter Shoals 250/448. The aggregate conceals a remaining map difference.

## Breachwire 22 · Coordination

Repeated the same 1,152 fixtures per revision on orchard, rail and turntable. The baseline rerun matched the figures above. Results for 22 follow.

| Measure | Revision 20 | Revision 22 |
| --- | ---: | ---: |
| Rounds won on attack | 11,967 / 22,988 (52.06%) | 11,837 / 23,142 (51.15%) |
| Winning side had one against two, time-weighted | 2,832 / 11,817 (23.97%) | 2,928 / 12,338 (23.73%) |
| Lone attacker before plant | 393 / 1,781 (22.1%) | 526 / 1,852 (28.4%) |
| Lone attacker after plant | 916 / 3,477 (26.3%) | 797 / 3,458 (23.1%) |
| Lone defender before plant | 155 / 1,028 (15.1%) | 186 / 1,258 (14.8%) |
| Lone defender after plant | 1,368 / 5,531 (24.7%) | 1,419 / 5,770 (24.6%) |
| Win after simultaneous close exposure | 29 / 120 (24.2%) | 16 / 114 (14.0%) |
| Lone player later eliminated both | 12 / 120 (10.0%) | 10 / 114 (8.8%) |

Of the 16 close wins, 5 ended by detonation, 4 by cut and 7 by squad elimination. Small close samples and different sequences of events limit conclusions. The overall 1v2 outcome barely changed. The pre-plant attacker sample worsened. Map attack rates ranged from 46.29% on Glasshouse to 58.28% on Night Arcade.

EntryTest on 48 different trade-seed games found 17,050 corner checks, 2,491 frames with two players in the same entry window, 2,590 spacing moves, 3,415 crossfire shots and 998 retreats. Counts represent actions or frames, not unique rounds. ContactTest on 120 fixtures had 5,546 contacts including shield and cover out of 5,597 adjacent bursts. It found zero shots past a clear adjacent enemy. SpatialTest on crosscheck and outsideSample passed the per-map, objective and aggregate bounds. The three-seed comparison is a separate host JVM run.

## Sundertide 23 · stacked waves and monsters

On CurrentTest's 48 recorded crosscheck fixtures, there were 1,845 side-lane observations with living packs within two tiles of one another. In this count each side and each of the three lanes is checked separately on every tick. Of 661 observed tower approaches, 559 were followed by a returning defensive wave. The test counts a return when the attack has left the six-tile tower radius and the defending pack is six to ten tiles out on the attacking side of the tower within 4–44 ticks. This is a proxy for a bounce. It does not measure the intention of the defence.

Median elapsed pit engagement was 27 ticks (6.75 seconds), up from 23 in 21. There were 134 captures and 39 last hits against the team that dealt the majority of the damage. The sample had 124 ward clears and five attacks from concealment. WildsTest originally missed Winter Crown in 36 fixtures. All 28 creatures appeared among the captures over 108 fixtures, with no change to its coverage assertion.

ContactTest over 120 fixtures saw 2,982 kills. One first turret fell before the first pit opened, and median first turret time was 31.37% of game time. The 1,440-game swapped-side probe on crosscheck and southbank put the first side at 739/1,440 (51.32%). Estuary was 232/452, Glass Caldera 270/540 and Winter Shoals 237/448. Six first towers fell before the first pit opened in that probe. These are synthetic samples from the V3 rules.

## Breachwire 24 · coordination

Same 1,152 pairings as the revision 22 comparison above, over orchard, rail and turntable. In the first experiment the attacking side won 12,880/23,017 rounds (55.96%). A first-pool venue failed SpatialTest. Defenders now call nearby sounds, report contact before incoming utility, and keep moving while rotating. The successive samples below use those rules. The final display-only shortening of a sound pointer leaves the AI's remembered position intact.

| Observation | 22 | 24 |
| --- | ---: | ---: |
| Attack round wins | 11,837 / 23,142 (51.15%) | 12,446 / 22,830 (54.52%) |
| Lone side won, 1v2 frames | 2,928 / 12,338 (23.73%) | 2,774 / 12,651 (21.93%) |
| Lone attacker before plant | 526 / 1,852 (28.4%) | 384 / 1,971 (19.48%) |
| Lone attacker after plant | 797 / 3,458 (23.1%) | 992 / 3,863 (25.68%) |
| Lone defender before plant | 186 / 1,258 (14.8%) | 205 / 1,134 (18.08%) |
| Lone defender after plant | 1,419 / 5,770 (24.6%) | 1,193 / 5,683 (20.99%) |
| Close exposure wins | 16 / 114 (14.0%) | 26 / 119 (21.85%) |
| Lone side later eliminated both | 10 / 114 (8.8%) | 8 / 119 (6.72%) |

Of the 26 close wins, 18 came from detonation, 4 from a cut and 4 from a squad wipe. Attack wins range from 47.13% on Keelwater to 60.69% on Hill Market. Kiln also has 60.41%. This broader comparison is different from the two 360-match first-pool regression samples. Follow up on time-to-site, late defuses and the effect of hearing on defenders. No claims of parity with real five-player titles.

In 48 trade-seed fixtures EntryTest recorded 1,082 footstep responses, 8,543 gunfire responses, 801 eliminations answering a recent teammate death, 1,676 covering bursts and 136 linked smokes following another player's flash. Those are actions, not distinct rounds. A cover burst alone does not establish that the teammate survived.

## Revision 25 · 48 matched fixtures on the rally seed

RotationTest compares 23 against 25. Count a team once if its jungler damages a laner with a friendly laner within eight cells of the victim before 22s. Count a match once for a post-opening damage event with at least four members per side within eight cells of the victim. Both are proximity measures. A separate StudioTest follows all twelve damage participants in a single fight.

| Measure | 23 | 25 |
| --- | ---: | ---: |
| Teams with an early gank | 32/96 | 71/96 |
| Matches with a four-on-four or larger engagement | 1/48 | 20/48 |
| All twelve in range on a single impact | 0/48 | 0/48 |
| Kills | 1181 | 1287 |

First trial reached 22/48 group contests but delayed the median first turret to 46.46% of duration. Second trial stayed too spread out with 12/48. The final version staggers side pressure and the approach. ContactTest's 120 fixtures gave median first turret 34.41%, first blood 14%, 3,137 kills and zero pre-pit turrets. The separate fixture n=116 is deliberately selected. All twelve dealt or received opponent damage across 27 hits within ten cells of the same pit over ticks 17–41 in chapter 2. This is a replay example, not a prevalence estimate.

## Crossing the larger island

The same 48 fixtures and plan pairings in RotationTest give the following counts. An early gank counts once per team before the first pit. A group contest requires an enemy damage event with at least four from each side within eight cells of its target after the opening. The final column counts all twelve in that radius on one impact. These are tuning fixtures. They do not measure the frequency of fights in all careers.

| Rules | Early ganks | Group contests | All twelve |
| --- | ---: | ---: | ---: |
| 25, previous map | 71/96 | 20/48 | 0/48 |
| 27, extended bases | 64/96 | 12/48 | 1/48 |
| 29, shorter wait before reconsidering | 64/96 | 22/48 | 0/48 |

Earlier first calls alone gave 9/48. Extending the commitment alone gave 8/48. Reassessing after 28 ticks allows a team to reach the next objective instead of unnecessarily waiting out its respawn. The 16/48 minimum remains in force. In ContactTest's separate 120 games the median first tower moved from 31.48% of game length to 31.19%, first blood from 12.75% to 12.61%, pre-pit turrets stayed at two and kills moved from 2,917 to 2,927. Revision 27's showcase features all twelve in a six-second exchange in a separate selected game. This is a different measure from all twelve being in range simultaneously.

## Larger grids · Sundertide 31 and Breachwire 28

These are deterministic V3 samples, not external esports benchmarks. The final Android checks ran before the bomb display change, which reuses the same simulation.

* WaveCombatTest compares the first 64 ticks of 16 matches with revision 29. Heroes hit minions 552 times (146 top, 233 mid, 173 bottom). Melee heroes made 241 strikes and ranged heroes made 311. Hero last hits went from 531 to 292. The larger map delays first contact and a tougher wave lasts longer. The test reconciles every member's HP against incoming attacks and every hero's CS against actual killing blows.
* ContactTest ran 120 matches. The median first tower fell at 32.6% of match length and the first kill at 13.1%. Zero towers fell before the first neutral objective spawned. Across 48 other matches the median pit contest lasted 23 ticks.
* On RotationTest the first larger island gave 15 grouped contests in 48 matches. Letting teams reconsider the next objective after 20 ticks raised that to 17, still below 22 on revision 29. Early ganks rose from 64 to 78 of 96 team openings. The next balance check should include the share of waves last-hit by heroes versus towers and compare sustained teamfight participation.
* SpatialTest initially measured 581 attacking wins in 908 rounds on Cinnabar. With the revised travel allowances this became 446/894 and 490/876 in two independent seeded samples. Across the eight 2027 venues combined, attacks won 3,581/7,145 and 3,609/7,139. Every venue in these samples passed the existing 40–60% test. All 16 districts passed traversal checks. The other season's eight venues still need their own large balance sample.
