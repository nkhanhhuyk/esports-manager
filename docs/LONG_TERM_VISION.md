# Where Ultimate Esports Manager is going

Owner direction recorded on 22 Dec 2026 for Claude Code, Codex and future collaborators.

## Destination

The owner wants to move from real-world esports to a **fully fictional world**. The eventual games are original **6v6 MOBAs** and **6v6 shooters**. This includes fictional players, staff, organisations, competitions, histories and game content. Generating new players in the current seven real-world titles would only be an intermediate step.

**Live matches in both genres** should have the spectator appeal of *Teamfight Manager*. A manager should be able to watch the team they built play out a match and understand how their decisions mattered. Use original art, rules and presentation. Keep management easy to pick up and long careers practical on a phone.

## What the owner has already decided or considered

- **Direction.** Earlier, the owner considered keeping a real-world app alongside a separate fictional one. The more recent goal is to move fully into fiction. Which versions ship together is still open. Keep the current real game playable throughout development.
- **Management.** The owner wants an easy game to play over many seasons. Preserve the route from unsigned amateur and academy prospect to first team, national selection, retirement and club history. A manager who delegates a lineup or advances to the next important event should still get a coherent season.
- **Phone.** The existing target is the Find N5 folded and open, in portrait and landscape. Check 400×920, 920×400, 860×946 and 946×860 dp with both themes. Keep long simulations practical without losing old results or raising the heap limit.
- **Scope.** Captains, shotcallers and player preferences fit the current game. The owner declined player agents, relationship systems and language management. Press conferences and promises remain deferred. Do not infer approval for them from the shift to fiction.

The separate 6v6 design conversation is still missing here. Its shared page returned only a preview. The points above come from the owner's instructions in the development thread. When a transcript is available, summarise all design points here by genre, distinguish owner decisions from suggestions, keep rejected alternatives and flag unresolved trade-offs. Keep the raw conversation and share link out of Git.

## Examples to explore later

These are proposals for design review. The owner has yet to specify the detailed rules here.

- In a MOBA, follow all twelve players as they split up, regroup, commit to a fight and contest an objective. Show who arrived late and how that affected the fight.
- In a shooter, follow an opening pick, a defensive rotation and a retake. Keep the remaining players, round state and objective legible on a folded phone.
- Let managers watch or skip. The live action, score, replay and final report should agree. Keep tactical decisions optional and allow other leagues to simulate quickly.

## What to preserve now

Support the existing seven 5v5 games, real data, saves and both Android interfaces. Original and Arena are UI editions. They do not decide how fictional careers will ship. This direction does not authorise removing real content, changing current lineups, converting saves or starting a second app.

When the owner starts this work, review the current positional engines, Watch and Broadcast screens, replay formats and quick simulation. Check five-player assumptions in lineups, substitutions, eligibility, drafting, map geometry, ratings, packed stats, saves and both layouts. Propose the migration and compatibility plan before changing architecture. Verify it against copies of existing careers and preserve historical reports.

## What Claude can reuse and what needs checking

The following are code observations at f26644e and proposed checks for design review. They do not specify a new ruleset. Paths are relative to `native-android/app/src/main/java/dev/uem/em/`.

| Area | Existing code | First check for a future prototype |
| --- | --- | --- |
| Lineups | `titles/Titles.kt` exposes `TitleDef.teamSize`. Review `sim/Lineups.kt`, `Draft.kt` and `Subs.kt`. | Both teams field six distinct eligible people. The last slot can be drafted, substituted and credited in a series. |
| MOBA | `sim/MobaEngine.kt` indexes a hero as side × 5 + slot and allocates ten entries for damage history and score lines. `ui/MobaView2.kt` reads five assist bits. | Slot six on side one must never collide with slot one on side two. Credit the last assister in the live feed, replay and report. |
| Shooter | `sim/TacticalEngine.kt` and `sim/QuickSim.kt` already size parts of the round by team size. `sim/Broadcast.kt` recognises an ace at five kills. | Check `sim/ShooterRound.kt`, economy, spawns and `ui/ShooterView2.kt` with twelve participants. Define an ace for the new rules before displaying it. |
| Watching | `sim/Replay.kt` records events. `sim/Broadcast.kt` derives moments and camera cuts. `ui/Watch.kt` and `ui/LiveScreens.kt` are existing entry points. | Compare the live result against playback from a saved record. Watching or skipping the same already simulated game should keep its result. |
| Careers | `sim/Early.kt` stores data per score line. Quick simulation, player ratings, season totals, call-ups and awards also use title-specific assumptions. | Round-trip a twelve-player fixture and a legacy ten-player fixture independently. Reopen old weekly pages after a save, load and season change. |

## Open decisions

Confirm the detailed ideas from the owner's separate conversation before specifying the sixth role, maps, economies, roster rules, drafts or rounds. The number of titles, visual style, release sequence and whether real careers ultimately live in a separate app remain open. Record decisions here as they are agreed.
