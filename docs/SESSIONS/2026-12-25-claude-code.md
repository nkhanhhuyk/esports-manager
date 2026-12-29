# Session report: Claude Code, 25 Dec 2026

Agent: Claude Code (cloud session). Branch `claude/ultimate-esports-manager-et6ogw`. Continues `2026-12-24-claude-code.md`.

## Asked for

1. "okay add all your new features. i think codex also suggested some new features so add them too." with a question about how satisfied
   Claude Code is with the game, because a third version (a generic 6v6 MOBA and 6v6 shooter, a new design) may follow: "dont do it yet i just
   wanna know". Nothing of the third version was started.
2. "btw the game keeps crashing LOL cant even open the app after updating please fix. fix the crash first and send the apks before u continue
   adding the features".

## The start-up crash (`2273f37`, third build of the day)

Both builds sent earlier that day (`449fcc3`, `628b429`) crashed at every start on a phone. `ui/Links.kt` read the list of games when its
object was created, which since these builds happened with the first frame, while `GameVm.init` was still reading the game data on another
thread. An exception in an object's initialiser is an `Error`, which no `catch (e: Exception)` sees.

| Why it was not noticed | What was changed |
| --- | --- |
| The start-up test ran in a process in which another test had already loaded the data | `ui.ColdStartTest` starts the app with a class loader of its own, so that every object is created anew; it fails on the old code |
| The APK itself was only checked as a file (signature, size, manifest) | the release APK is opened on a virtual phone before a build goes out (`docs/BUILD_AND_TEST.md`) |
| An app that dies at every start shows nothing | the safety page (`StartGuard.kt`): after two starts that did not reach the title screen the next one shows the report |

## The seventeen features

What each of them does and where its code is: `docs/GAME_MECHANICS.md` → The features of 25 Dec 2026. The table with the tests:
`docs/TASK_BOARD.md` (QH).

| Measured or counted | Result |
| --- | --- |
| Draws of groups of four, five and six, uneven fields and a first Swiss round | a club of every pot in every group, and no more clubs of one league in a group than the numbers force (`DrawTest`) |
| Final day, 61 tables of a season's first months on every day of their last rounds, against what happened | all 1,546 fates called certain came true; the 1,505 open ones were given 42 % on average and 42 % came true (`FinalDayTest`) |
| The last places of 21 leagues | 578 of 843 fates certain, none of them wrong |
| Amateurs of one game whose handle a player already has | 2,020 of 14,418 (14 %): they get a natural variant when they turn into a player |
| Second teams without a league | they play no official match in any of the seven games, so nobody goes there on loan |

Found and corrected on the way:

| Found | Put right |
| --- | --- |
| The setting for covered results stood inside a part only spectators see | a card of its own in Settings and the Match centre |
| A covered result could be read from the next round's fixture, the champion in the list of events, trophies, the cup line of a club's page, an award on a player's page | later rounds are not listed before the result is seen; `settled` and `trophies` for the rest |
| "Boom2", "Kulj4nro2": a number behind a taken name | `NameBank.variant`; 64 words such names can form are kept from being names in texts |
| A pick booked for a rehearsal was banned by the practice partner | it stays open |
| A chance that is still open was written as "100%" or "0%" | "over 99%", "under 1%" |
| The board's dismissal ended a test career in its second season | tests that run seasons keep the board confident |
| The message about your Pick'em call named the champion while the final was covered | message, points and years wait until the results have been seen |
| "Needs a Bot (ADC)", "plays the EXP Lane": labels of positions inside sentences | `RoleDef.spot` ("bot") and `RoleDef.who` ("ADC") for sentences; the label stays in tables and headings |
| League names that could not be tapped, texts that touched, a legend that named one edition's accent colour | the page tests of the new features now ask every page they open what the link audit asks (`ui/PageAudit.kt`), in both themes and on an unfolded screen |
| A page test failed now and then because a report got ready while the test was playing days | `PageShots.quiet`; only the test's clock does this, the app hands reports to the main thread |

## Tests

Run on 29 Dec 2026 on the code that went out: [that day's report](2026-12-29-claude-code.md).

## The build

Sent on 29 Dec 2026: [the same report](2026-12-29-claude-code.md).
