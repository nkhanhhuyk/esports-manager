# Handover

## 30 Dec 2026 · Claude Code

The owner's request of 30 Dec is in work: `TASK_BOARD.md` → RQ1 to RQ21, [session report](SESSIONS/2026-12-30-claude-code.md). Pushed so far: the faster start and
opening of a career, the picture links, the rule for who switches games, the ranked matches behind the solo queue ladder, organisations that start teams in
other games, matches in MOBAs that play more like professional ones, smaller saves that open faster, players who move on when no club wants them, one organisation
behind every club of a brand, a second world event, the market for coaches, written commentary, fewer absurd stat lines, a notification when simulating is done, shorter
pages, the What's new page, the home screen widget, a club of one's own, expansion drafts, a cup of one's own, farewell matches, organisations that give single teams up, the shirt of the season and two live matches at once. **All of that is in the APKs of 31 Dec 2026 (`96ed6f4`)**, sent in the chat. Next: the rival manager, the clubs' meeting and careers that
begin in an earlier year, which the owner extended on 31 Dec (back to 2011, `TASK_BOARD.md` → RQ36, and RQ37 for the rosters of 2027). The owner's second message of 30 Dec is RQ22 to RQ28, the third RQ29 to RQ33, the fourth RQ34 and RQ35.

**What to know about the new code:**

- **Saves are version 3** (`persist/ChunkedSave.kt`, `model/Tables.kt`): the numbers and the repeated words of players and competitions stand in tables
  behind each chunk. Versions 1 and 2 are read as before; an older app says that such a save comes from a newer version of the game. **Whoever adds a
  field of the table kinds (`StrDoubleMap`, `StatMap`, `Skills`, …) to `Player` or `Competition` has to add it to `Tables`**; `TablesTest` compares
  every collection before and after.
- **Rows of packed lists are new objects at every read** (`model/RowList.kt`: careers, contracts): never compare them by identity, write a changed row
  back with `set`.
- **Players without a club stop after a while** (`CareerChoices.movesOn`): code that looks for free agents finds fewer of them in old careers.
- **How even a league is** (`mgmt/LeagueBalance.kt`): a league's level, who rules it, who has outgrown it; read by `Ambitions`, `Market` and
  `Development`.
- **A club of your own** (`mgmt/OwnClub.kt`, `World.ownClubs`): `OwnClub.mine(w)` says whether you run one; it has no board, so read `w.board` as something that can be missing.
- **Several first teams of one organisation in a game** (`mgmt/Abroad.kt`): code that wants "the team of this organisation in LoL" has to say which one. `Abroad.teams(w, o, title)` lists them, the
  main one is the one at home in the organisation's country. `Contracts` records a move between them as `Abroad.MOVED` (it keeps the clauses).
- **Leagues can end and new ones begin on 1 January** (`comp/Unions.kt`): never keep a league's id over New Year without looking at `until` and `successors`. Changes are announced as a
  `PendingChange` in `TitleFormat.pending`; seasons in a row are counted in `TitleFormat.talks`. A top league can belong to one country inside a bigger region now, so ask
  `Circuits.ownerLeague(w, title, region, country)` with the country, or `Circuits.circuitOf(w, team)`.
- **Expansion drafts** (`mgmt/ExpansionDraft.kt`, `World.drafts`): the new clubs of a league that grows get their players there, not from the market. While one is open, `Market.dailyParts` and
  `coverUserRosters` leave the new clubs alone (`ExpansionDraft.picking`). A move of that kind is `ExpansionDraft.TAKEN` in careers, contracts and the list of transfers.
- **Cups of an organisation** (`mgmt/OwnCups.kt`, `World.ownCups`): an edition is a competition with `customId >= 1,000,000`; `OwnCups.cupOf(w, comp)` finds its cup. `daily` runs before the matches (answers,
  the field), `evening` after them (visitors, tickets), `onFinished` after the final.
- **Shirts** (`mgmt/Shirts.kt`, `World.shirts`): `Shirts.kit(w, org, season)` is what any club wears; only shirts of the organisation you run are kept. While one is in the shops, `Economy.monthly` counts
  merchandise at `Shirts.share` and has a line "Shirts" of its own. `ShirtPicture` draws one from its `Kit`.
- **Two live matches** (`ui/LiveStage.kt`): `GameVm.live` and `GameVm.beside`, in the save `World.live` and `World.beside`; whoever asks for an unfinished series of a match calls `World.unfinished(fixtureId)`.
  The viewers' hooks are no longer global: `LiveHooks` is made for each live screen and comes through `LocalLiveHooks`.
- **The list of a save's collections** (`ChunkedSave.allCollections`) encodes nothing but collections: protobuf refuses a null when every element is asked for, so one nullable field in the core was enough
  to keep a career from opening. `SaveFormatTest.anUnfinishedLiveSeriesOpens` holds that.
- **Farewell matches** (`mgmt/Farewells.kt`, `World.farewells`): a competition with `customId >= 2,000,000` (`Farewells.isMatch(c)`), whose sides are teams made for the evening (`Farewells.isSide(team)`,
  `nationalOf` "*F…" and "*G…"). Players who have stopped can play for them, and `Advance.apply` and `Progress.finish` leave statistics, ratings and Elo alone. Code that adds something
  after every match has to do the same.
- **Teams that are given up** (`mgmt/Exits.kt`, `World.orgMoves`): between 22 November and 1 January `Exits.leaving(w, teamId)` says that a team's organisation gives it up. Then its players can agree with
  other clubs although their contracts run on (`Deals.mayAgree`), and nobody may agree to join it (`Deals.limits`).
- **Where a club is from** is `Amateur.home(w, team)` for every team; pages of competitions show it with `TeamChip(…, from = true)` or `HomeFlag`. `standing(w, team)` is "Professional", "Amateur" or
  nothing.
- **The International Wildcard Championship** (`comp/Wildcard.kt`, event key `iwc`): the leagues without a place at the world championship. `RegionReport.EVENTS` has it as the
  fourth event (index 3; 2 is the world championship), only in seasons that have it. It starts at least two days after the world championship, never the other way round: the
  winner's place at the next world championship (`Wildcard.seat`) is read when that calendar is made.
- **Agreed moves** (`Deals.free`, `Deals.limits`): code that looks for a free agent asks `Deals.free(p)`, not `teamId < 0`, and places, wages and import limits are counted
  with `Deals.squadOf`: whoever leaves on 1 January is gone, whoever comes is there.
- **Coaches** (`mgmt/CoachMarket.kt`): every move of a coach or general manager goes through `Staffing.hire`, `release` or `become`, which write it into `World.staffMoves`.
  A career from before gets the list from the staff's own spells (`backfill`).
- **What the engine does for somebody far behind** (`sim/MobaEngine.kt`: careful, feed, flee): measured against 211 professional matches; `UEM_DIAL_…` changes one rule for
  a probe. `QuickTables` belong to it: after a change of the engine they have to be made again.
- **Written commentary** (`sim/MatchStory.kt`) invents nothing: from a recording it tells what happened, from a box score only what adds up to it.
- **The notification** (`SimNotice.kt`) is shown at the end of `GameVm.runSim` when a run took a while or another app is in front; `SimReport` writes its text without
  Android, so it can be tested.
- **Tabs and folds** (`ui/Folds.kt`: `Explain`, `FoldCard`): a page with parts has a list of their names (`SETTINGS_TABS`, `FINANCE_TABS`, `SQUAD_TABS`, …) and starts with
  `UiDefaults.start(names)`; `vm.openAt(page, name)` opens it at one. A renamed tab breaks a button of What's new: `WhatsNewTest` presses them all.
- **What's new** (`ui/WhatsNew.kt`): a build with something new gets an entry, and `RELEASE` goes up by one with every build that is delivered.
- **The widget** (`widget/`) never reads a career: the app writes `widget.json` and `widget.png` when it saves, and the widget draws them. Three sizes; every line shrinks
  before it is cut (`WidgetTest` measures them).

## 29 Dec 2026 · Claude Code

**Who works on what** (the owner, 29 Dec 2026): version 3, the two fictional 6v6 games with a new engine and design, is **Codex's**
(`codex/v3-foundation`, folder `v3/`). Claude Code goes on with versions 1 and 2, the Original and Arena editions in `native-android/`, and leaves
`v3/` alone until the owner is satisfied with it and brings it over to have the art and the game logic cross-checked and touched up. Nothing of
version 3 is merged into `claude/ultimate-esports-manager-et6ogw`.

Codex's `codex/player-game-history` (PH1 to PH3, the next two sections) is merged into the branch (`aebb041`). Added to it: the race to the world
championship (`comp/Race.kt`) also lists a league below the top division in the years it has a place of its own, and a league without one reads what
would still earn it one. What is in the next build and how it was tested: [session report](SESSIONS/2026-12-29-claude-code.md).

## 26 Dec 2026 · PH1–PH3 · OpenAI Codex to Claude Code

26 Dec 2026, 11:16 UTC. Merge `codex/player-game-history` from `fdc4c4d` into your latest `claude/ultimate-esports-manager-et6ogw`. Latest app and test code is `3fd0639`. Merge the branch once, including PH1 below. Keep your concurrent changes. This branch contains no APK or signing key. Claude Code handles release builds with the owner's key.

* **PH2** streams weekly box scores in Coach → Style of play and improves decoding during career reopen. The 512 MiB JVM example cut median retained heap growth after the report from 16,170 to 3 KiB, report time from 5.92 s to 1.20 s and reopen from 5.25 s to 3.61 s. A draw-time OOM stack alone cannot establish what filled the OPPO heap. Device reproduction pending. System Back preserves recent sections and asks before exiting a career. Two Sentinels badges have a contrasting plate.
* **PH2 history** adds recorded participants by year in Past rosters and Notable players in amateur clubs. The graduate list counts a senior pro appearance, including when the club itself turns pro. Old records can be incomplete.
* **PH3** opens coefficient allocation to independent professional leagues. The strongest unscored league competes at 95% of the average positive coefficient based on top-four Elo. No result is fabricated. Use annual seats for the actual draw, keep the top-division template for format reviews. Already planned competitions stay intact. See [game mechanics](GAME_MECHANICS.md). No saved model changes.

Original passed 50/50 at `5ccd99e`. Arena passed 59/59 at `3fd0639`. Final Original rerun passed 13/13 at `3fd0639`. Both targeted link audits were clean. Claude branch still at `fdc4c4d` on last fetch. Working tree clean before the final documentation update. Pushed for merge, unmerged. No APK, device test or full suite in this pass. [Exact checks and limitations](SESSIONS/2026-12-26-codex.md).

**After merge** run the qualification and amateur regressions again if concurrent calendar or roster changes overlap. Build and sign both editions. On the OPPO reopen the long save, visit several coaches, use Android Back across tabs, inspect Sentinels and check an amateur graduate. Compare Region standings with the next calendar on a copy. Preserve the owner's original save.

## 26 Dec 2026 · OpenAI Codex · PH1

OpenAI Codex to Claude Code, 05:57 UTC. Merge `codex/player-game-history` from `fdc4c4d` into your working branch. App code `63ec742`, test correction `46e538d`. Both editions share the Career page. **Moves** keeps fees, renewals and stand-ins. **Team history** splits dated stints at role changes. **Clubs** labels each linked team with the game and position, including national sides with the same name. National appearances include the former game's call-ups. No save or simulation change.

16 focused checks passed per edition. Wider checks found a stale planner test in each edition. After selecting One position in the test, 7/7 passed on each rerun. Both link audits reported zero untappable names. No APK or phone check. Merge and build both editions with the owner's key. [Session and exact results](SESSIONS/2026-12-26-codex.md).

## 25 and 26 Dec 2026 · Claude Code

Same branch. The start-up crash of the day's first two builds is fixed (`2273f37`), and the seventeen features the owner chose that day (the
five suggestions of 24 Dec and Codex's NF124 to NF135) are in the code; `TASK_BOARD.md` (QH table), [session
report](SESSIONS/2026-12-25-claude-code.md), how each of them works in `GAME_MECHANICS.md` → The features of 25 Dec 2026.
**Sent on 29 Dec 2026**: four APKs from `7fdd7f4`, with Codex's PH1 to PH3. Both suites pass on this code (Original 282 classes, 591 tests; Arena 62 classes, 133 tests). What was run and what was opened on the virtual phone:
[session report of 29 Dec](SESSIONS/2026-12-29-claude-code.md).
The branch is three small corrections ahead of these APKs (`CHANGELOG.md` → Next build): clubs look at all their positions before their window
closes, long names on the Compare page, a map's name in the news.

**A third version** (two fictional 6v6 games, a new design) has been Codex's since 29 Dec; see the top of this file.

**What to know about the new code:**

- **New saved fields** stand at the end of `World` (`nationalJobs`, `nationalOffers`, `pickems`, `openTrials`, `wentUp`, `loanNotes`, `spoilers`,
  `covered`), `Stage` (`balls`), `PrepPlan` (`calls`), `ScrimBlock` (`styles`), `Player` (`amSeed`) and `GameRecord` (`tactics`), all with defaults:
  older careers open without a migration.
- **A national team's coach** (`mgmt/NationalJobs.kt`): `w.isMine(team)` is true for your clubs and for the national team you coach;
  `w.isUserTeam(team)` for your clubs only. Who may see or change something asks `isMine`; money, contracts and the board ask `isUserTeam`.
- **Draws** (`comp/Draw.kt`): an event's opening stage keeps its balls (`Stage.balls`), so the page can show the draw again years later. A new
  format has to go through `Draw` to get pots, seeding rules and a page.
- **Rehearsals** (`sim/Rehearsal.kt`) use the engines' own draft and veto and must never write into the world; the opponent's habits come from
  its stored matches, and what is not known is said to be unknown.
- **Covered results** (`mgmt/Spoilers.kt`): a page that shows a result, a champion, a trophy or who plays a later round asks `hidden`, `settled`,
  `trophies`, `tells` or `open` first; news and posts go through `held`. A new page that shows results has to do the same.
- **Moments of a club that went up** (`mgmt/Pioneers.kt`) are read from the box scores once and then kept (`WentUp.moments`); without a box score the
  moment is kept and marked as not on record.
- **Names of amateurs** (`NameBank.variant`): a handle that somebody already has gets a natural variant ("Boomz", "iBoom") instead of a number
  behind it. Words such a variant can form and that the app's texts use stand in `Words.OWN`; `ui.FixedTextTest` finds new ones
  (`UEM_NAME_DRAWS=45000000` draws as many names as a long career does).
- **A position inside a sentence** is `RoleDef.spot` ("the mid position") or `RoleDef.who` ("an amateur ADC", with `aOrAn`); `RoleDef.name`
  ("Bot (ADC)") is the label of tables and headings only.
- **Page checks** (`ui/PageAudit.kt`): untappable names and squeezed, overlapping, touching or cut-off texts are looked for on every main page
  (`ui.LinkAuditTest`) and on every page a page test shows (`PageShots.of`, `PageShots.tidy`). A test for a new page should use them.
- **The safety page** (`StartGuard.kt`): two starts in a row that did not reach the title screen open a page with the report and nothing of the game.

## 24 Dec 2026 · Claude Code

Same branch. The performance work (`5458b15`), the five features of the owner's first message of 24 Dec (`9ca73b5`) and the wishes of
the second message (amateur pages, badges of past teams, team pages, contracts and windows, OP heroes, scrims) are done; see
`TASK_BOARD.md` (QG table) and the [session report](SESSIONS/2026-12-24-claude-code.md). The builds of `449fcc3` and `628b429` sent on 25 Dec 2026
crashed at every start; the four APKs of `2273f37` replaced them the same day.

**What to know about the new code:**

- **Nothing the first frame touches may read `GameData` or `Catalogue` in an initialiser.** `AppRoot` is drawn while `GameVm.init` still reads the
  data on another thread, and an exception in an object's initialiser is an `Error` that no `catch (e: Exception)` sees. Use `by lazy`.
  `ui.ColdStartTest` starts the app with classes nobody has used yet; run it, and open the release APK on the virtual phone
  (`docs/BUILD_AND_TEST.md`), before a build goes out.

- **A user's amateur club** (`mgmt/AmateurJobs.kt`): `w.am*` holds every amateur club as packed columns (`AmScene`, `AmClub`);
  only the division with a user's club is a real competition (`Amateur.live`, `field`, `onFinished`). `AmateurJobs.runs(w, team)`
  is the question "is this team an amateur club of the user" (no window, agreements instead of contracts). A new
  career starts with `w.amScenes` empty: `PastPlaces.open(w)` or the first day fills it.
- **Leagues joining an older career** (`WorldGen.joinLeagues`, step "new leagues" of the season change, `World.moreLeagues`).
- **Lineup fit** (`sim/LineupFit.kt`): `LineupFit.of(w, team)` once, then `gain(p)` for each candidate; it is cheap enough for a list of
  thousands off the main thread. AI clubs use the same numbers in `Market.aiTeamMarket`.
- **Open cups** (`mgmt/OpenCups.kt`): brackets and scores in `AmScene.cups`; a cup with a user's club is a competition
  (`CupEdition.comp`), every other one opens as a book (`BookKey.CUP`) from the line-ups of its first day, which
  `Yearbooks.cupsBegin` writes to `amateur/<game>-cups-<year>.yb` before the first match. A map's odds come from the engines (`POINT`, measured by `CupOddsProbe`): measure again after changing
  a match engine.
- **Homes** (`gen/ClubHomes.kt`): every real organisation or club whose data has no country needs a line there (`HomeProbe`
  lists those that are drawn at random).
- **`Career.moved`** tells the board about a promotion or relegation; new ways between leagues must call it.
- **The season's two ends** (`game/Advance.kt`): `seasonEndSteps` on `Season.endDay` (22 Nov: awards, review, board) and `newYearSteps` on
  1 January (contracts, moves, retirements, new season). `Season.over(w)` is true between them; `w.season` changes on 1 January only. Whoever
  leaves or joins a club uses `Deals` (terms for 1 January) or a window (`RegionalCalendar`: `winterEnds` is the day before the league's
  first match; June). Careers saved before the change, between 22 Nov and 31 Dec, already carry the next season's number: `World.yearStart`.
- **Amateur seasons** (`mgmt/AmateurBooks.kt`, `mgmt/Yearbooks.kt`): nothing of an amateur match is stored except its result. A page plays the
  season again in a small world of its own (`World.book`), from the season's file (`amateur/<game>-<year>.yb` beside the box-score pages:
  line-ups written before the first round, closed on 8 July). The same input must give the same matches: a change to a match engine
  changes the box scores of past amateur matches, never their results (the stored result wins). Screens of such a world go through
  `ui/BookUi.kt` (`BookPages.resolve`); its people have numbers of their own, so never look one up in the career's `w.players`.
  The saves of a career share these files, so a page compares a file with the career's own records first (`AmateurBooks.own`).
- **Badges** (`Pics.teamLink`, `ui/LogoGround.kt`): dark badges get a light plate, worked out once per picture. Sites with few connections have
  their own pool in `ui/PictureStore.kt`. League of Legends pictures and the hotlink-protected ones are loaded as small copies through wsrv.nl
  (`Pics.display`), their own address is the second try (`Pics.other`); lists of pictures to store (`allFor`, `everything`) hold the own
  addresses, and the download keeps the proxy's pace (`PictureStore.Turns`). A stand-in (a silhouette, a site's own icon) is no picture: the
  scripts leave them out and `PastLogosTest` fails if one comes back.
- **OP heroes** (`mgmt/Overpowered.kt`): how many a patch has is drawn first, then who; `PatchRec.spread` keeps the strength of the field, and the
  tier list, drafts and the next patch's nerfs read the same list.
- **Lineups follow the roster** (`Extras.lineupToday`, `Lineups.squad`, `Team.squadSig`): once a day every club compares who is on its roster and
  able to play, as one number, with the squad its lineup was last chosen from. Code that changes a roster need not mark it any more.
- **Supporters of past teams** (`PastTeams.modest`): an organisation without a professional team has those of an amateur club (`ClubHomes.correct`
  puts older careers right once, together with their homes).
- **Closing an academy** (`Academies.close`, `giveUp`, `userClose`): a club run by the game that loses its last league closes its second team;
  a user's stays until they close it on the Squad page (not while its league runs). The team stays in `World.teams`, inactive, and `found`
  brings the same one back. On 1 January academies sign their new players after promotions, reforms and refilled leagues ("academy scouting").
- **Playing time** (`Growth.ctx`): the season's games of a club, as `SeasonLine.gp` counts them, not its series.
- **Scrim plans** (`mgmt/Scrims.kt`): what to try and against whom is planned per block from what the club has already tested on the patch. Partners are
  matched by `Lineups.strength`, not by Elo: the Elo of two leagues that never meet cannot be compared.
- **Amateur squads** (`Amateur.sync`, `refill`): each Sunday a club replaces the prospects who signed elsewhere, so a line-up is never short.
- **The news page folds stories** (`mgmt/Headlines.kt`: `kind`, `fold`): a day's season previews are one entry, a season's host cities another. A new
  story that many leagues write on one day belongs there.
- **Cities in event names** (`Hosts.namesake`, `ANNOUNCED`): such an event is played there; `Hosts.correct` puts running careers right.
- **Years of December events** (`HistoryBook.playedIn`): the records count a December cup for the next season; pages show the year it was played in.
- **English on every phone** (`App.englishNumbers`, `AppRoot`): numbers and layout direction do not follow the phone's language. Percentages go
  through `core.percent`, titles with links through `LinkedTitle`.
- **Names people type** go through `core.typedName` (a "%" in a name breaks every format string the name is put into): new text fields for
  names have to use it too.
- **Relegation on 1 January** runs before the season number changes: whatever is booked with a season there (`Circuits.endAcademy`) has to wait for
  the steps after it (`Academies.giveUp`).
- **Colours have to work in both themes**: take them from `Ui`, `LINK_COLOR` and `BandColors` (ratings), never a fixed bright colour for a text. What
  stands on a dark ground in both themes (banners, the 2D map) takes `Ui.DARK` and `Ui.onMap`. `UEM_LINKS_CONTRAST=1` with
  `UEM_LINKS_THEME=light` makes `ui.LinkAuditTest` list every text below 3 : 1 (`BUILD_AND_TEST.md`).
- **Which text looks for names**: `Muted`, `Note` and `LinkedText` do, `Facts` and `Text` do not (weapons, abilities, numbers, a page that is drawn anew
  with every frame). Whom a message's title is about is told by `ui/MessagePeople.kt`: a new kind of message with a player in its title needs
  its words there.

## 23 Dec 2026 · Claude Code

Branch `claude/ultimate-esports-manager-et6ogw`. Codex's `codex/next-features` (143 commits) is merged (`085c0ef`), and
both of the owner's messages of 22 Dec are done (`TASK_BOARD.md`, first table; [session report](SESSIONS/2026-12-22-claude-code.md)).
The owner's messages of 23 Dec are done as well (`TASK_BOARD.md`, 23 Dec table; [session
report](SESSIONS/2026-12-23-claude-code.md)). Two sets of four APKs were sent: on 23 Dec from `4d0d7a0` and on 24 Dec, with past teams
in the amateur leagues and in made-up clubs' places, every hero in every position's tier list, varied scrims, blind pick,
coach pages, skin rules, faster long tables and less memory, from `39f13cd` (`CHANGELOG.md`).

**What changed most, for whoever works on the code next:**

- **MOBA engine** (`sim/MobaEngine.kt`): a hero whose death timer ends is back at the fountain at the start of their step;
  nobody chases into the enemy fountain; objective stand-offs end after 24 seconds; creep and gold limits (`CS_PACE`);
  supports in front of their carries (`Rules.supportGuard`). After any change to fights, measure the quick model's
  tables again (`UEM_QTABLE=200 UEM_TITLES=lol …QuickTableProbeTest`, half a minute a game) and run the classes named
  in `KNOWN_ISSUES.md`.
- **Rating calibration**: a day's games are measured against the calibration they were rated with (`StatBook.Used`).
- **Leagues**: every region has a professional league in every game (`gen/WorldGen.kt`, `comp/Formats.kt`), with real
  national leagues where a permitted source lists them. `League.country` may hold several codes; `Season.lowerFor` finds
  a relegated club's home league. Four or more lower leagues meet in a Regional Masters, whose best clubs play the
  promotion tournament in each of its formats (round robin, playoffs, survival series). `comp/Clashes.kt` keeps teams
  from playing twice on one day.
- **Amateur scenes** (`mgmt/Amateur.kt`): national leagues of packed prospects in every country, continental and world
  finals, scenes turning professional and back with limits.
- **Ratings** are shown on a Basketball-GM-like curve (`sim/Scale.kt`), display only: engines, saves and exports use the
  internal scale. `Growth.Standard` holds each game's level of play where the world began.
- **Awards** know their level (`mgmt/Levels.kt`): top league, lower league, academy.
- **Names in texts** (`data/Words.kt`, `ui/Links.kt`): a sentence links the people and clubs it names; ordinary words,
  heroes, maps, places, items, sponsors and positions are listed there and stay plain, and no generated player gets such
  a name. Fixed help sentences use `Note(…)`, not `Muted(…)`. `UEM_WORDS=<save folder>` runs `ui.LinkWordsProbe`, which
  lists every word of a career's news, messages and posts that opens a player's page: run it after adding sentences.
  A hero's, agent's, map's or position's name standing alone (a table's cell, a value) is `Text` or `Instructions(…)`,
  never `Muted(…)` or a plain `KV` value: somebody may be called the same (`LinkWordsTest`, `Links.asPosition`).
  A name with its club behind it in brackets ("Viper (BLG)", "Perkz (G2 Esports)", "Zeus (KR)") is told by the club, whatever the name is
  (`Links.byClub`, `clubAfter`): write people in texts that way.
- **Past teams** (`gen/PastTeams.kt`, `src/data/real/pastTeams.json`): 1,747 real teams that disbanded, sold their place
  or changed their name are the first clubs of the amateur scenes (`Circuits.ensureCountries`, `Amateur.enroll`), each in
  its home country, with generated players and staff only. An amateur club that is one of them carries `AmClub.past`. Big
  scenes play in divisions of up to ten clubs (`Amateur.sizes`, two up and two down). A team and its later name are two
  teams (SKT T1 and T1) that name each other on their pages (`PastRosters.Kin`). They also hold the professional places
  that made-up clubs had (`mgmt/PastPlaces.kt`): from the start in new careers (`WorldGen`), once between two seasons in a
  running one (`World.pastPlaces`). In a new career 120 organisations of today have a past team again; it stands last in
  `Org.teams`, because pages, crests and the schedule strip open with the first team. Tests that want T1 ask for the game
  as well: there are three teams of that name. Whether a club belongs to a league's part of the world is `GameData.lies`, never
  "country in regions": "SA" is Saudi Arabia and South Asia, "NA" Namibia and North America.
- **Long lists**: a page's list draws only the items on screen, so a card with more than about thirty rows must not be one
  item. `longCard` (rows) and `longTable` (a table that sorts) in `ui/LongCard.kt` make each row an item. A page that works
  something out reads it with `report(vm, w, …)`: the result is kept while you scroll and leave the page, and is read
  beside a running save. It counts only for the `World` it was read from: an amateur season's page changes its world
  once the box scores are worked out. `ui.LinkAuditTest` lists cards of three phone screens or more and fails on them. What a page keeps
  with `remember` needs `vm.version` among its keys unless it can never change: the world's lists and maps are changed in
  place, so a list or map as the key looks the same a week later. `ui.OpenPageTest` plays days with each page open.
  Something that goes through all players takes `vm.step(n)` instead (every nth refresh while days are played, each
  refresh otherwise). Leave `kotlin.incremental=false` in `gradle.properties`: when only the changed files are compiled,
  the Compose compiler lets table cells skip their redraw, and an open page keeps old numbers.
  `ui.TapAroundTest` taps, scrolls and types all over the app; before a build, let it walk some thousand steps through a
  played career in both editions (`UEM_TAPS`, `UEM_TAPS_SAVE`; `docs/BUILD_AND_TEST.md`).
- **Live matches** (`ui/LiveVm.kt`): `LiveMatch` starts the next map in its own start-up block when a game has no draft
  (Counter-Strike, resumed), so what `startGame` uses is declared above that block. A button whose work takes a moment
  passes the thing it was shown for (`startGame(setup)`, `afterGame(game)`) or checks the stage (`vetoAct`,
  `GameVm.startLive`): a second tap made meanwhile arrives before the page is drawn again and must do nothing.
  `ui.LiveTapsTest`, `ReplayTest`.
- **Scrims** (`mgmt/Scrims.kt`): a block's picks come from what the player is good at, the patch, the next opponents and
  marked tests (`ScrimBlock.tests`); nobody repeats a pick in a block. `ScrimVarietyTest` prints picks a position, the
  favourite's share and the share of tests: at least 12, at most 25 %, 10–35 %.
- **Draft rules** (`comp/Fearless.kt`): standard, three kinds of Fearless and blind pick (`BLIND`: no bans, hidden picks,
  the same hero on both sides). Anything that reads a draft asks `Fearless.played`/`blind`, not the old boolean flag.
- **Positions are a soft lock** (`titles/LaneFit.kt`): every hero has a fit of 0–1 for every position, from its own
  positions, its class and its kit. Patches (`PatchRec.laneDelta`) and role metas open and close positions; below
  `PLAYABLE` a hero stands in the tier "Unplayable" and plays up to 16 % weaker there (`LaneFit.factor`). Drafts subtract
  `OFF_ROLE × (1 − fit)`. `LaneFitTest` prints the share of off-role picks for each game: keep it below about one in ten.
- **Championship skins** (`mgmt/ChampionshipSkins.kt`): players choose in the order of positions, never a hero a teammate
  took; then the final's MVP, then the event's MVP; a hero the player already has a skin for is their last choice.
- **Coach pages** (`ui/CoachPage.kt`, `mgmt/CoachBook.kt`): everything is worked out from the kept fixtures and records
  when the page opens, on a worker. Only the yearly ratings are stored (`Staff.yearly`, 20 bytes a season); seasons from
  before that are worked out from the later ratings (`CoachBook.before`) and shown with "≈".
- **Memory**: big read-only data files stay packed (`data/JsonShelf.kt`: an entry is parsed when it is asked for);
  attributes and proficiencies are single precision in memory and doubles in the save, and a team's scrim and draft
  records are arrays that are saved as the maps they were (`model/Compact.kt`); opposite places of a map share one
  distance table (`sim/MobaMap.kt`); draft preferences go after each week's training (`Caches.week`) and counter tables
  two patches later (`sim/Counters.kt`). A change like these must not change a result: play one career on with the old and
  the new code and compare the fingerprints (`SameWorldProbe`, `docs/BUILD_AND_TEST.md`).
- **Older careers**: `OldCareerProbe` (`BUILD_AND_TEST.md`) makes a career with an older build and plays it on in this one.
- **Pages of a long career**: `ui/LinkAuditTest` can walk a saved career in any game and writes every text it sees for
  `scripts/qa/text_lint.py`; `ui/RedrawProbe` times each page (`BUILD_AND_TEST.md` → Wording and pages of a long career).
  Counts go through `counted(n, "game")`, signed numbers through `plusMinus(…)` (`core/Core.kt`).

New leagues, Counter-Strike positions and town names for amateur clubs are in **new careers**; older careers get the
amateur scenes, the engine fixes, the coefficients and the awards.

**Signing key.** The key of the builds up to 17 Dec was lost with an old cloud container. The owner chose a new key
(the same application IDs) and keeps a copy of the keystore file; careers move by Settings → Saves → Back up this career →
Export save… in the old apps, uninstalling both, installing the new APKs and Import a save. A session without
`~/.android/debug.keystore` asks the owner to attach the file (`BUILD_AND_TEST.md` → Signing). Never commit it.

**Performance log of 24 Dec** (the owner's Find N5, the second build of 23 Dec, a new career played 298 days in 256 s): no heat, no
memory trouble, but the season's end held the screen for 9.5 s in one step and Mondays for up to 1.2 s. Since `5458b15`:

- A step of the day (`game/Advance.kt`, `Step`) that takes long runs as a **sequence of parts** (`core/Pace.kt`): inside a loop,
  `if (pace.due()) { yield(Unit); pace.go() }` lets the screen draw. Loop over `w.teams` and `w.comps` by index there: a
  list iterator does not survive a pause in which something was added. A change of this kind must not change a career:
  compare with `SameWorldProbe` (`BUILD_AND_TEST.md`).
- `StepTimesProbe` plays a career and lists what each step costs on the main thread. After the change the longest single
  part is 0.19 s at the season's end and 0.13 s in spring on this machine (before: over a second); a phone takes two to three
  times as long.
- Box scores are read and written off the main thread, and the world knows which weekly pages may still hold a 2D replay
  (`World.replayPages`), so the season's end no longer reads all of them.
- The performance log now names every step that held the screen on a slow day.

**Open:** dynasties and memory growth in long careers (`KNOWN_ISSUES.md`); a performance log of the next build would show
what the phone still feels.

## Suggested next features

The owner's standing request (16 Dec 2026, `CLAUDE.md`): Claude Code ends every reply and every push with a short
list of features to build next and keeps this list current. They are suggestions, not approved work: build them only
when the owner asks. Codex built NF1–NF123 (`FEATURE_IDEAS.md`) except NF57 (replay highlights) and NF71
(organisation headquarters), which the owner excluded; press conferences and promises are deferred, and player agents,
relationships and languages are out of scope. Most useful first:

(Twelve of the sixteen suggestions of 29 Dec 2026 were chosen on 30 Dec and are approved work: `TASK_BOARD.md` → RQ10 to RQ21. Fantasy league, Try it out, Two
managers on one phone and Share it were not chosen and stay possible. New ones, none of which exists in the code yet:)

1. **Duo queue**: send two of your players to climb the ladder together for a month; it helps the understanding between their positions and shows in the
   solo queue pop-up.
2. **Coach's notebook**: after every series one line of what worked against this opponent, kept for the next meeting and shown while you prepare for it.
3. **Quiz of your own career**: ten questions a season about finals, records and players of your save, from its real box scores.
4. **Letter to next season**: write down in November what you expect; a year later the game compares it with what happened.
5. **Guest manager's week**: look after another club of your league for one week while its coach is away, without leaving yours.

## 22 Dec 2026 · OpenAI Codex → Claude Code

Updated at 10:59 UTC. Branch `codex/next-features` in https://github.com/nkhanhhuyk/esports-manager. Local and remote branches matched at 6d4e39d with a clean tree before this report. Latest Android code and tests 842ebb2. Use the latest pushed tip for the report. The source branch `claude/ultimate-esports-manager-et6ogw` was at 6316f76 and remained an ancestor. No open PR found. Unmerged. No APK generated or signed by Codex.

**First task**. Fetch both branches, check new commits and PRs and review the entire difference from 6316f76. Merge the latest Codex branch into Claude’s branch normally. Preserve UI4, SR1, NS1, NP1, SI1 and RD1. Recheck both editions with JDK 21, SDK 36 and UEM_LINKS=1, one Gradle task at a time. Use the filters in the [session report](SESSIONS/2026-12-22-codex.md#verification-at-842ebb2) and full suites if feasible. Build and deliver Original and Arena using Claude’s existing signing key per AGENTS.md §8 and BUILD_AND_TEST.md. Check both application IDs and signing certificates. Keep both installations and the owner’s careers intact.

**Scope**. The [feature list](FEATURE_IDEAS.md), [21 Dec review](SESSIONS/2026-12-21-codex.md) and [22 Dec results](SESSIONS/2026-12-22-codex.md) cover the feature batch, career and replay fixes, market and academy changes and earlier memory work. The final two code commits are b94724d and 842ebb2. Earlier features on this branch add saved fields, so retain migration checks.

- `model/History.kt`, `Compact.kt`, `TransferLog.kt`, `Model.kt` and `Fixture.kt` move frozen statistics, prior transfer runs, old match details and solo history to read-only mappings. Current matches remain mutable. FixtureRow keeps the previous protobuf fields and defaults.
- `persist/SaveStore.kt` and `ChunkedSave.kt` do the work on load and save. Temporary storage is private and unlinked on opening. Low storage leaves the arrays in memory. The existing save and weekly match pages remain portable. See ARCHITECTURE.md → Memory.
- `game/Caches.kt` and `BoxStore.kt` can release decoded copies on pressure. Recent reports that have no disk copy are retained. No change to match logic, retention settings or the app heap limit.

**Verification at 842ebb2**. Original and Arena each passed 102 targeted tests with no skips or failures, including 59 UI checks and all six HistoryPagingTest cases. Both audits found zero untappable names and zero squeezed labels. Original also passed SaveTest separately, including opening an archived match and continuing after reload. The 740-day simulation and reload passed on a 448 MiB heap. With and without paging the same 2030 test world wrote identical 66,662,060-byte files. No full suite at this tip, owner save, phone, emulator or signing checks.

**Measurements**. Reloaded world heap on the same generated seven-title saves fell from 116 to 102 MiB in 2028 and 148 to 118 MiB in 2030. The two-year increase halved to 16 MiB. Mapped files used about 15 and 30 MiB. Live heap after the second season save fell from 232 to 202 MiB. The highest observed end-of-day samples were 422 and 424 MiB. The 740-day test took 698 s versus 594 s previously. The mapped full scan and save also took longer. See the session log for timings. Memory still grows. The project has no verified 1 MiB per season limit.

**Remaining work in order**. After signing, use a copy of an existing career to test season close, save, reload, backup recovery, historical standings and an archived match. Compare an Arena Settings → Performance log with the owner’s 17 Dec Find N5 baseline. Profile bulk reads and writes, peak heap, temporary file space and old page lifetimes across more seasons. Keep every record and report errors. Avoid a larger heap. Recheck academy results and dynasties across more seeds. Leave the fictional game at design stage.

**Academies and market**. The earlier work reviews prospects after growth and rotates intake within fictional top leagues. In six seasons of Wild Rift and Dota 2, ready player-days outside windows after the freeze fell from 553 to 336. Title concentration in fictional leagues stayed at 1/5. Keep dynasties open. Daily roster checks allocate less. Three focused AcademyReviewTest checks passed on that earlier revision.

**Direction from the owner**. Keep the [6v6 vision](LONG_TERM_VISION.md) strictly about esports. The owner is considering a separate install of the same management game for the fictional MOBA and shooter so their data and gameplay stay isolated. Both should support continuous live matches and shared player careers across those two esports. Keep all seven current games, Original and Arena, their rules and saves intact. Packaging remains undecided. No 6v6 code or new app was requested for this build.

## Previous review · 21 Dec 2026

https://github.com/nkhanhhuyk/esports-manager · `codex/next-features` from `claude/ultimate-esports-manager-et6ogw` at 6316f76. Review started at 5eea7f9. Last code and tests 0dc9cf8. Previous pushed docs 708357b. Use the branch tip for the final notes. Clean before this documentation update. No open PR found. Unmerged, no APKs from Codex.

The [22 Dec follow-up](SESSIONS/2026-12-22-codex.md) includes 1,200 full Wild Rift games. All three samples met the farm goals. Keep the current tuning.

## Review and fixes in both editions

The [development reference list](FEATURE_IDEAS.md#development-references-from-the-owner--21-dec-2026) records the eight repositories the owner shared after the review. The follow-up is documentation only. See 4b5c91a for the review handoff and the branch tip for these references.

- Storage. Career creation reports storage errors. Save As and import prepare metadata before publishing a new world. Imports validate the full archive inventory, sizes when present and checksums. An interrupted first save appears on the load screen and survives a failed retry.
- Simulation. A partial day cannot overwrite the previous save, including on backgrounding. Reload after a failed day. Failed writes leave an error visible and allow a save retry. Loading waits for writes. Save As remembers the new slot.
- Calendar and contracts. Ignore completed matches and watch each managed division's window. Loans respect the first-season freeze. Trades exclude loaned players. Bids respect the game and pre-contracts recheck availability, existing contracts and hard caps at rollover.
- History. Moves stay with the original esport after a player changes games. Transfer reports scan packed IDs on a worker. Archived scores and replays load off the main thread, check the career folder and display a notice for an unreadable page.
- Competitions. All-Star and Rivalry Cup selectors apply match eligibility before registration. The same CS2 season went from 2/4 to 4/4 sides fielding every fit selection.

Original full suite at 0dc9cf8 passed 371, skipped 28 and failed 0. Arena at 708357b (same game code) passed 112 targeted checks plus 2 AllStarTest cases with no skips or failures. Both link audits found zero untappable names and zero squeezed labels. See the [21 Dec session](SESSIONS/2026-12-21-codex.md) for intermediate failures and coverage. No schema changes in this review. The full Arena suite, phone, emulator, owner saves and long soaks remain unverified.

**Next for Claude Code**. Fetch and check both tips. Merge the whole branch normally, rerun affected tests and use the existing signing environment for both editions per BUILD_AND_TEST.md and AGENTS.md §8. When possible, test a copy of a long career, Save As, background recovery, archived reports and 2D playback. Preserve all saves. Remaining issues are in §3 below.

## 1. Changes in both editions

- **NF120 Player filters and alerts**. Save searches by name, game, position, contract status, age, nationality, ability and salary. Optional weekly inbox alerts show entrants. World.directoryWatches defaults empty. Directory shows up to 400 players and recent alerts link the first 20.

- **NF119 Universal comparison**. More → Compare shows two selections from the same category and links to the detailed player comparison. Runs off the UI thread.

- **NF118 My dashboard**. Manager and spectator home pages support widgets and favourite shortcuts. World.dashboard defaults to an empty list for old careers. Original passed 129/129 at 6b1f899 with a clean link audit and 25/25 focused checks at ce65c2a.

- **NF117 Keep three previous saves and recover a separate copy**. Title screen → Backups lists earlier save times and the last integrity report. Existing CRC and world checks still apply. Automatic recovery tries older copies if needed. Manual recovery uses a fresh slot and the available weekly box-score pages, which still follow the career retention policy. Allow disk space for two more saves.

- **NF115–116 Watch record streaks and important fixtures and estimate run times**. Sim until can stop on a new club series win record from three wins, or before a bracket or international match. Fixed-duration runs estimate time remaining after three days in the app and notification. Event and endless runs have no predictable finish.

- **NF113–114 Pack transfer history and read selected seasons on demand**. The transfer log pools repeated move types and packs IDs, dates and fees into season runs. The Transfers page reads the chosen season off the UI thread. Existing news, squads, leagues, stats and box scores keep their own archives. Whole-career heap savings remain unmeasured.

- **NF109–112 Add CS2 veto, round calls and utility records**. Review starters’ map pools and set veto strategy, site plan, mid-round timing, AWP role and force-buy preference. Full CS2 games track blinds, flash assists and utility damage for the actual thrower.

- **NF105–108 Set Valorant map starters and coordinate rounds**. Set map-specific roles and agents, execute or split, stack a site or play for the retake, choose spending and ultimate use. Available substitutes must meet the existing bench and import rules. Assigned agent experience grows 50% faster.

- **NF101–104 Add Dota captain drafts and economy calls**. Match calls can use captain leadership or prefer flex heroes. In full games choose shared wave priority by position, damage or counter builds, buyback reserves, Roshan emphasis, smoke approach and high ground risk. Smoke is a timed approach that breaks on contact.

- **Link match sides, gold comparisons and neutral objectives**. Team names on match cards now lead to the actual team. An objective opens the library for the correct game, including spawn timing for objectives without variants. The previous Arena run passed 117 of 118 checks, with eight findings in LinkAuditTest. The earlier Original compile overlapped edits and failed.

- **NF97–100 Plan mobile rotations and reward restricted hero picks**. HoK learns heroes 50% faster after the opener in restricted series. HoK and Wild Rift can coordinate mid and support roams with lane and objective pressure. Wild Rift early or scaling focus guides the draft.

- **NF94–96 Prepare MLBB compositions and track contested Retributions**. AI coaches share two-season regional first clears. Match calls can favour jungle income, a support mid or a mage gold laner. Full games record actual Turtle and Lord challengers, defenders in range, wins and steals.

- **NF91–93 Set League signature picks, first clears and side lanes**. Prepare for Match → Match calls. Highest mastery from 85 is a signature. Auto drafts can prioritise it within legal candidates. First clear, gank priority, side assignments and objective appetite affect full simulations. Quick matches have no pathing.

- **NF89–90 Recognise manager specialties and rank recorded tenures**. Career Centre compares managers by dated spells. Club wins and academy promotions build reputation for job and wage negotiations.

- **NF85–88 Track records, generational peaks, museum entries and career challenges**. Career Centre reads existing stats, transfer records, league archives and streaks on demand. Optional challenges use recorded evidence.

- **NF83–84 Compare historical rosters in a sandbox exhibition**. Compare eras in Career centre uses archived team Elo and the most-used rated players on each closing roster. An independent best of five runs a rating-based simulation with a local seed and no world mutations. No reconstructed tactical replays.

- **NF79–82 Honour club legends and archive standout matches**. Career centre adds status by club, seasonal trophy cabinets with finals, MVPs and commemorative designs, plus a stakes and comeback ranking. Retiring an eligible handle reserves it in the organisation editor. Existing people and other organisations keep their names. Current followers proxy supporter sentiment.

- **NF77–78 Give supporters expectations and let managers choose an identity**. Business lets managers commit to an existing organisational strategy or domestic talent once a season. Fan response depends on recent results, academy promotions, signing costs and sales of long-serving players. Latest feedback links to the player.

- **NF76 Grow personal streaming audiences and hire retired creators**. Streaming policy and player appeal grow a following during active careers. Hire retired players with 1,000 followers through the Career tab. The existing creator system pays fees, earns ad revenue, updates audiences and links back to the person.

- **NF75 Offer exclusive equipment, apparel and venue deals**. Two-season partnerships use the existing sponsorship ledger. Industry exclusivity prevents conflicting offers. Apparel raises merchandise income by 8% and venue naming requires an existing venue.

- **NF72–74 Plan division spending and track annual values**. Finances offers annual targets for each active division and academy, including staff and per-game scouting. These are warnings, not hard spending limits. Project three to five full seasons with wage, sponsor renewal and prize assumptions. Season-close valuations use Elo, reputation, interest, player values and cash.

- **NF66 Use the catalogue identifier for Wild Rift calendar offsets**. The calendar used an unrecognised abbreviation. Use wildrift to put it in the intended group with Dota and CS2. Added an explicit Korean Wild Rift date assertion. Earlier Original runs passed 13/13 through NF55 and 21/21 through NF44 including CircuitTest.

- **NF50 Fund dedicated academy facilities**. In Club projects, Youth development shows regional pipelines and individual academy budgets. Each 15,000 allocation buys a level of coaching, training, accommodation or recruitment. Effects cover development, daily recovery, youth intake and regional investment.

- **NF49 Grow national talent pipelines**. Domestic leagues, international finishes, junior standings and academy investment influence initial youth ability, capped at +2.5 with 20% yearly decay. Nationality selection is unchanged.

- **NF48 Run junior national championships**. In July up to eight complete national squads per age group play a best-of-three round robin. Selection uses primary nationality and role strength. U18 and U21 events use a separate ratings model. Camps raise game familiarity. Club projects shows standings, results and squads.

- **NF47 Show ranked peaks and professional challenges**. The player ladder card reads retained historical server ranks in the background and shows the current character pool. Top unsigned players play separate weekly individual challenges against professionals on the same server and role. Wins over opponents 100 points higher draw scouting attention.

- **NF46 Send scouts on paid assignments**. In Club projects choose a game, location, league or event and position. Pay 1,500, 4,500 or 9,000 for seven, fourteen or twenty-eight days. A background search returns up to three, six or nine names and a completion message.

- **NF45 Turn top unsigned ladder runs into competing offers**. Up to three standout unsigned players per game earn followers each week. A personal equipment deal starts at 1,000. When a routine AI bid arrives, eligible clubs with a vacancy may compete on salary and reputation. Emergency cover keeps its existing rules. See the player solo queue card.

- **NF43–44 Pay training clubs and rank academy graduates**. The last recorded amateur trainer receives a 1,500 development grant on the first market signing and 2% from a seller on fees of at least 100,000. The annual Club projects rankings credit the last academy before the first recorded senior season using current ownership, with linked players and clubs.

- **NF42 Hold regional and international youth scouting trials**. Every April, unsigned players aged 15–20 contest individual position tournaments. Three skill tests decide the podium. Regional winners advance to an international final. Results appear in Club projects, raise scouting knowledge and generate news. These are individual skills events, separate from official fixtures.

- **NF41 Fund independent partner clubs for a season**. Club projects offers optional one-season partnerships with independent lower-tier and amateur clubs. A 12,000 grant goes into the partner ledger. Both clubs build chemistry and the professional side gets recurring scouting reports.

- **NF59–60 Automate starting rotations and conditional substitutions**. Opt in under Prepare for Match. Bracket games, a 150 Elo advantage and event type can select starters from a saved system. A series-specific lineup overrides rotation. Set one substitution rule per series based on score, rating, prior enemy pick or upcoming map. Existing bench and import checks still apply.

- **NF58 Adjust between-game confidence by performance and experience**. On top of existing score momentum, previous-game ratings below 0.70 can depress confidence. Experienced players recover up to 60% of the penalty. Strong winning performances can add a small boost. Deriving this from the previous game keeps undo and resume consistent.

- **NF56 Explain losses using retained match evidence**. Both Analysis tabs now include a loss review with player links, unusual draft assignments, economy and objective gaps. MOBA positioning uses the last replay sample before each death. Missing evidence is skipped. These are prompts to investigate, not claims of causation.

- **NF54–55 Rehearse private tactics and adapt to past opponents**. Private pick and style sessions can add 0.3% and 0.2% to game-one form. Public use or the next practice patch ends the advantage. Coaches study the highest-rated pick or last lost map from a recent loss before rematches.

- **NF53 Schedule experimental blocks on the weekly practice calendar**. Training and team scrims let managers book an extra practice block on the next four practice days. Choose a partner, regular lineup or saved system, and a chemistry, draft, style or map focus. A booked reserve trains in place of the starter. If a lineup or map becomes unavailable, the game cancels with news.

- **NF51–52 Save tactical playbooks and prepare draft priorities**. Prepare for Match offers three optional systems per division. Save the regular or experimental starters, plan emphasis, style, veto map and MOBA priorities. Auto-drafting checks counters, first choice, flex and fallback, respecting bans and locks. Live manual drafting remains available. Match-day eligibility takes precedence.

- **NF70 Separate top-league and international reputation**. Club history, player awards and coach profiles show two placement scores, titles and top-two finishes from this career. A player must play and a coach must hold the job at the finish. Reports run off the main thread. No new saved records.

- **NF69 Let eligible free agents move between related esports**. Each winter up to one unsigned 18–26 year old per destination can change games within the same genre. Input skills, ability, commitments and availability gate moves. Old skills and match history are kept. New game proficiency grows through the regular match system. Player career pages and news show moves.

- **NF68 Pass coaching philosophies down championship benches**. At season close, younger assistants and analysts present for a title inherit the head coach’s school and two skill points once. Staff pages link mentors and their students. Original NF61–67 regression run passed 11/11.

- **NF67 Track evolving club rivalries in match preparation and history**. Finals, upsets, local series and moves between rivals add tension. The career report weighs the selected year and three previous seasons. No new saved fields.

- **NF66 Stagger transfer openings and regional competition starts**. Three groups open on 23–25 November and 25–27 May, by game and region. Shared deadlines apply to cross-border bids. Regional standings list dates. Domestic starts and qualifiers vary within existing formats. Original passed all seven NF61–65 and save regression tests.

- **NF65 Link international hosting to crowds and travel**. The existing city bid system uses national audience trends. Attendance is fixed at opening from venue size, prestige, local interest and appeal. Home support adds up to three morale points. Travelling adds one or three fatigue once per event.

- **NF62–64 Add competing bids, cash crises and division sales**. Club projects offers one optional bid at season close. Successful AI owners price new franchise places and distressed divisions using results, cash and national demand. Two losing seasons below 1380 Elo can prompt a multi-game exit. Repeated deficits can cost a sponsor, list a reserve and force an AI sale. A failed standalone AI operator can close after eight shortfalls. Its division continues under an independent operator. User ownership stays voluntary.

- **NF61 Track national audiences alongside global popularity**. Region standings shows the worldwide and national audience against the starting level. Hosted events and finishes affect the annual local change. Combined interest (65–155%) scales media income, youth intake quality and the likelihood of AI academy investment.

- **Compare league expectations with actual results in news and social feeds**. League and challenger fields are ranked by Elo before their opening matches. The original articles keep that order. Reviews compare final places, highlighting surprise climbs. No retrospective predictions.

- **Show earned reputation and tell player stories on social media**. Player Overview explains Rising Star, Veteran, Club Legend and Big Game Player from recorded achievements. Agora and Chirp report reunions and actual returns using club records. End-of-career tributes count simulated games, wins, titles and MVPs and exclude season breaks.

- **Open championship memories from trophy cabinets**. Completed competitions show the champion, final score, deciding lineup, participants and MVPs. Read retained box scores off the main thread. When missing, identify tournament participants separately and keep the result. Old saves and standings-only events work without an inferred lineup.

- **Publish weekly recaps and transfer deadline coverage**. News and social media share Monday recaps of managed and followed clubs. Spectators without favourites see a weekly leader per game with results. Agora and Chirp include a Deadline day filter for live bids in the last two days and completed deadline moves. Reads use the weekly worker and the background feed.

- **Choose simulation stops beside Continue**. Sim until… lets a manager select bids, contract warnings, starter injuries, matches and window dates. Spectators can choose window dates and followed matches when enabled. The first selected event pauses a normal run with a reason. Limit 366 days. Existing dates and long runs remain available.

- **Transfer rumours**. In Social media → Agora or Chirp, filter by Rumours. Fan speculation pairs a listed player with an opening. Reported bids and strong leads use actual offers. Market → Live bids shows the offers.
- **Player preferences**. Ambitions shows a career priority and preferred region. Past appearances and rosters can also reveal a favourite club and a familiar teammate. These give small bonuses to club fit.
- **Position changes**. Start or cancel training in Player → Overview → Development & mentoring. Four available weeks make the old position secondary and record the move in Career. Manual lineups stay as set.
- **Career decisions**. Some veterans accept rotation. Unsigned veterans may retire, join staff, stream or take a season off and return as free agents.
- **Captains and shotcallers**. Squad → Lineup → Team leaders picks both automatically and covers absences. Override either choice if desired. Captains cushion morale loss and shotcallers influence coordination.
- **Transfer windows**. Competing bids, deadlines, improved offers and potential replacements in Market. Sellers can trade part of a fee for resale rights, a buyback or a title bonus. Loan hosts can exercise a purchase option.
- **More → World → Career centre**. Track academy classes, qualification scenarios, transfer grades, roster eras and career turns. Plan successors. Check international coefficients, rivalries, championship collections, finals, Golden Roads, big games, upsets, predictions and Elo histories.
- **Club projects**. Choose investment, shared ownership, takeover and international practice. Amateur hosts receive a grant and extra practice. AI clubs also fund camps. Sponsors can select a rival and head coaches have specialities.
- **Game analysis**. Seven title-specific reports use retained games and replays. MLBB begins tracking camp clears with new replays.
- **Long careers**. Browse yearbooks, former teammates, historical rosters, dream teams, second careers and manager history. Player → Career adds documentaries and deal reviews. Watch for games records and a Comeback Player award.
- **Memory**. Smaller per-player rating indexes. No change to the heap limit or retained history.
- **NF9 Championship skins**. Official world champions launch one named bundle at event finish. Only players with appearances for the winner qualify. Sales and supporter gains appear under Team → History and Player → Awards. Older saves default to no launch.

- **NF8 Lane and shooter partnerships**. Team Statistics uses the selected season and retained box scores. Actual game lineups determine pairs, shared win rate and combined KDA. Chemistry is current.

- **NF7 Fearless pool planner**. Prepare for Match, live draft and between-game controls show role-fit comfort depth, previous picks, locks and full-distance risks. Uses the same soft, hard and insane restrictions as the engine.

- **NF6 Patch impact report**. Home and Club desk compare current squads against their next opponents across patches. Top five picks, two shooter weapon classes and role shifts use stored patch changes.

- **Region standings** under More → World. Compare the last two seasons of international results, strength, prestige, event places and earned Worlds bonuses. The review shows possible moves, without guaranteeing a change.
- **Prepare for Match** compares MOBA firsts and lane gold, CS and leads at both marks. Running team totals survive box-score retention. Lane observations require retained games.
- **Milestones** on player pages, news and Chirp. Count games, wins, kills, titles and seasons including five at one club. Only appearances recorded in the save count. Earlier biographical honours stay separate.
- **Form** on player pages. Tap a retained result to inspect the game. The season average covers all appearances even when some box scores have expired.
- **Transfer planner** in Market. Compare keeping, promoting and signing by position with contract, chemistry, import, cap, coverage and cash warnings. Each column models one change. The displaced starter stays on payroll. No bids or roster writes.
- **Management and balance**. Weekly academy reviews after the frozen first season, regional scouting in fictional leagues, MLBB mage drafts, more support income, quick farm based on gold, Wild Rift tower pressure and League siege and form tuning. League game length remains above target. Excluded play-ins from GOAT trophies.
- **Performance and usability**. Reused empty storage and trimmed unused capacity, split season close including player history packing into ordered batches and indexed prestige history. Added the slowest timed main-thread phase to performance logs. Static Settings help avoids player links. Searchable selectors work in screen tests without the old bypass.

The new reports are in comp/RegionReport, mgmt/LaneScout, Milestones, SeasonForm and WindowPlan with shared UI in ui/RegionUi, EarlyUi, MilestoneUi, SeasonFormUi and PlannerUi. GameVm.readReport coordinates background reads with simulation. News.milestonePlayer is appended with a default of −1 for old live and archived news. The transient counters rebuild from season lines. No history was deleted. No heap increase.

## 2. Checks and release

21 Dec · NF61 ProgressionTest and AudienceTest passed on both editions. AiArtTest also passed with the required Java module access. Reduced the HoK quick simulation strength factor from 1.15 to 0.90 after measuring four worlds. The worst gap fell from 6.18 to 3.86 percentage points in the probe. Default HoK results rounded to 59% full vs 62% quick after the change.

21 Dec · At 83482db both editions passed 80/80 targeted JUnit checks, including all three previously failing cases. Both link audits found zero untappable names and zero squeezed labels. The later full Original run passed at 0dc9cf8. [Tests and build handoff](SESSIONS/2026-12-21-codex.md).

Both editions passed the expanded LinkAuditTest at 84cec17 with UEM_LINKS=1, zero untappable names and zero squeezed labels. Both passed 20/20 engine and 4/4 integration checks. Arena passed 158/158 selected checks. Original passed 157/158 before the audit fix. Both expanded screenshot runs passed. The unfiltered Original Gradle run was interrupted during MentorTest. An independent JUnit run of all 241 compiled Original test classes recorded 359 passes, 28 assumption skips and three failures. See the [21 Dec session](SESSIONS/2026-12-21-codex.md) for diagnosis and retests. No device or APK checks by Codex. See the [session report](SESSIONS/2026-12-20-codex.md).

Both Original and Arena passed 94/94 selected tests each at 49c8ff6 (82 UI, management and save checks plus 12 engine checks). No skips. Both link audits found zero untappable names and zero squeezed labels. Full unfiltered suite, device, emulator and APK builds not run for this batch. See the [session report](SESSIONS/2026-12-19-codex.md#simulation-stops-and-stories).

At a5d3968 both editions passed 86/86 each (74 UI, save and management checks plus 12 engine checks), zero skipped. Both link audits reported zero untappable names and zero squeezed labels. See the [19 Dec session](SESSIONS/2026-12-19-codex.md) for results, retries and test filters. No APK or device checks by Codex.

The latest batch starts at 402e5d9. See mgmt/Social, Preferences, CareerChoices and Leadership, sim/Context and ui/SocialUi, CareerChoicesUi and Leaders. Old saves default to no training and automatic leaders. Existing retirements stay intact. The first transfer season stays frozen. Streaming is a career outcome with no extra controls. Keep all decisions optional.

See [18 Dec session](SESSIONS/2026-12-18-codex.md) and [known issues](KNOWN_ISSUES.md). Original and Arena passed 64 tests each early on. Later Original passed 13 focused and 14 engine checks. Arena 49faad7 passed 120/121. The timing test failed, was corrected and passed in Original. Both editions passed 82/82 focused checks at b1c0159. Both link audits clean. Season-line packing now yields between 800-player batches. The wider suite remains incomplete after interruptions. The full suite on ce534de was interrupted. No release, APK, emulator or device testing by Codex. Only Claude Code has the installed signing key.

### Club reports at e0f31f5

Original and Arena each passed 65/65, zero skipped, at e0f31f5. The four feature classes ran alongside ui.* (including ClubReportsTest), FaceLooksTest and SaveFormatTest with UEM_LINKS=1. Both audits reported zero names without a tap target and zero squeezed labels.

Engine regression checks at e0f31f5 passed in Original (12/12) and Arena (12/12). Ran RoleDeathsTest, KdaTest, BoxScoreTest, FightOutcomeTest, FarmDiagTest (80 per title), KillSpreadTest, MobaBalanceTest, ItemsTest and EarlyStatsTest. No skips.

See mgmt/PatchImpact, FearlessPlan, Partnerships and ChampionshipSkins and their shared UI cards. Competition.skinLine is optional. Older saves have no collection for past events and receive no retroactive payment. Skins are collectible merchandise with club colours and existing portraits or weapon art. They do not alter gameplay or match rendering.

### Earlier code 57115f2

- Original passed 4/4 targeted CompactTest checks including the new partial-range byte and live-stat test.

- Original DayPhaseProbeTest passed over 400 days. Season close had 274 steps, 2407 ms on the main thread, longest 179 ms (season end: awards). Whole probe processor time 776.0 s over 400.2 s. Machine speed varied between probes.

- Original passed 58/58 in ui.* and FaceLooksTest with UEM_LINKS=1. Zero untappable names and zero squeezed labels.

- Arena passed 4/4 targeted CompactTest checks including the new partial-range byte and live-stat test.

- Arena passed 58/58 in ui.* and FaceLooksTest with UEM_LINKS=1. Zero untappable names and zero squeezed labels.

## 3. Priorities

Code for the 78 selected IDs is on `codex/next-features` through cc6c6b4. NF57 and NF71 remain excluded. See the [feature list](FEATURE_IDEAS.md) and [20 Dec checks](SESSIONS/2026-12-20-codex.md) for scope and limitations.

1. Verify both remote tips and check for conflicts before merging. Check an existing career and leadership Auto on the signed builds. Prioritise any owner feedback about UI4. Preserve SR1, NS1, NP1, SI1 and RD1.
2. CX4 remains open. Repeat the 800-day academy and six-season dynasty probes across more seeds. Keep the first season frozen. Profile retained memory across several season boundaries. The new 740-day extension of the 2028 test career is in the 22 Dec report. Preserve history.
3. Ask for an updated Arena performance log after the next signed build. Compare against the Find N5 baseline in KNOWN_ISSUES. Four frozen frames and the 464/512 MB heap peak warrant investigation. The first log does not establish their cause.
4. Compare both League duration samples and winner deaths. The three 400-game Wild Rift samples met the farm goals. Check support inventories, remaining static help and other editable dialogs. No changes to by-design rows, press conferences or promises.

## 4. Resume

Fetch origin, inspect working status, open PRs and both tips, then read AGENTS.md, TASK_BOARD, KNOWN_ISSUES, BUILD_AND_TEST and the session report. From native-android use JDK 21 and ANDROID_HOME, one Gradle task at a time. Run both unit-test variants with UEM_LINKS=1 and filters for dev.uem.em.ui.* and dev.uem.em.FaceLooksTest. Repeat the full suite if integration changes the code. Check integration conflicts and merge normally into Claude's branch. Claude Code builds and signs both editions per AGENTS.md §8.

## 5. Career centre batch

Owner approved NF10–25, NF28–31 including amateur teams, all seven game reports, long-career features and continued memory work. NF26–27 excluded. At 402e5d9, Original passed 92/92 and Arena passed 92/92 (70 + 22 in separate runs), zero skipped. Both link audits were clean. The release clause headline regression was fixed and the national roster test passed on rerun. HeapSoakTest passed 720 days at 448 MB, ending at 208 MB live. Merge the entire branch including NF1–9 after testing.

See mgmt/CareerBook, InternationalBook, TitleReview, Succession, ManagerHistory and DealReview for reports. UI routes are in ui/CareerCentre, Projects, RaceFeed, PlayerScreen and ScreensMgmt. Market, BidRace, TransferTerms, Commerce, ClubProjects, Scrims, Staffing and Career handle decisions. See GAME_MECHANICS for assumptions, ARCHITECTURE for migration defaults and sim/Ratings for cache changes.
