# V3 match calibration · 27 December 2026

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
