# Decisions

The detailed record of design decisions, formulas and constants is in `DESIGN_DECISIONS.md` (repository root,
written for the web version and still valid for the shared rules) and in each follow-up of
`native-android/docs/UPGRADE_REPORT.md` (native app, newest at the end). This file lists the decisions every agent
must respect, and the owner's stated preferences. Add new decisions at the end of the right list with a date.

## Owner's preferences (stated by the owner; follow them)

* **The native Android app is the product.** Changes go into `native-android/`; the web version is not developed.
* **Never delete or reset save data.** Old saves must keep loading and playing; changes to the saved model come
  with a migration. *"Do not delete or reset my save data."*
* **No workarounds for memory or crashes:** *"Do not simply delete historical data, increase the heap limit, or
  suppress the error as a workaround."* Packing data is fine; dropping history is not.
* **Every finished build: both APKs** (release and debug), sent in the chat and attached to a GitHub release
  (15 Dec 2026). Claude Code makes every build (see the next point).
* **APKs come from Claude Code only** (16 Dec 2026): Codex and other agents do not send APKs. They push their work
  and leave a build request (branch, commit, changes, tests run; `AGENTS.md` §8); Claude Code merges it, builds both
  APKs with the owner's signing key and sends them, so every build installs over the owner's app without exporting
  saves.
* **Male-only** players and staff (15 Dec 2026; implemented in BD4: generated people are men, older saves are
  converted once; real people keep their real names and game heroes are not people).
* **Long days run in the background**: national squad selection and the season's close must not show a page that
  stops the owner from browsing the game (15 Dec 2026; task BD2).
* **MVP awards spread evenly by position**: each of the five positions wins about 20 % of MVP awards.
* **Future games** (22 Dec 2026). The [owner’s vision](LONG_TERM_VISION.md) covers two fictional 6v6 esports with continuous live matches and cross-game careers. The owner is considering a separately installed app using the same management game to isolate data and rules. Keep Original and Arena and all existing careers intact. Await an explicit development brief.
* **Realism first for the current seven titles**: real leagues, teams, players, coaches, histories and formats where data exists; fictional
  content only where none does, and marked as such. Drafts should follow the patch (power picks, the role metas
  the patch notes announce, counters and denial), not only comfort.
* **National teams** pick by recent form and level (tier-1 players first; academy players only when clearly
  better); a player's nationalities come from birth, heritage, or five seasons at clubs in a country.
* **Academies** develop young players; good players should move up to senior teams, not stay or sign there.
* **Transparency**: when something cannot be done or was only partly done, say so plainly; never claim a test,
  build or device check that did not happen.
* **Collaboration**: several AI agents may continue the work (AGENTS.md). Hand over before running out of usage,
  with the work pushed (the APK comes from Claude Code).
* **Mobile Legends and Honor of Kings: heroes buy items anywhere on the map**, as in the real games; LoL and Wild Rift
  buy in base; Dota 2 keeps its courier (16 Dec 2026; task CX1).
* **Farm follows the game**: the losing team should not farm about as much as the winners unless the game was close;
  in one-sided games the winners are clearly ahead in creep score (16 Dec 2026; task CX2).
* **Pictures of people** (16 Dec 2026; tasks FC1, FC2): real players and coaches keep their real photos; the drawn
  faces (facesjs, the zengm face editor's library) and the face editor are only for generated people and people
  without a photo. Every drawn face is the person's own (no two people alike), looks like where the person comes from
  (every country, territory and name pool of the game), is made as the person enters the game and changes as they
  age, rather than drawn in advance and handed out at random. The facesjs faces stay the basis.
* **Suggested next features** (16 Dec 2026, asked of Claude Code): every reply to the owner and every push ends with
  a short list of features worth building next (`CLAUDE.md`). Suggestions are not approved work.
* **Logos**: facesjs has no logo maker; the game's own generated club and competition logos stay (16 Dec 2026).
* **Real names for real people** (17 Dec 2026): a real player or coach whose data gives only a handle gets a first
  and last name of their country made by the game, marked as made by the game on their page; real names in the data
  and names typed in the database spreadsheet are never replaced.
* **Worlds extra places** (17 Dec 2026; replaces the 13 Dec rule of MSI's two best-performing regions): one extra
  Worlds place for the region of the First Stand winner and one for the region of the MSI winner; a region that wins
  both gets both; the MSI winner does not qualify directly. Region places, event sizes and play-ins keep evolving at
  the format reviews, from each region's results, strength and prestige.
* **Career timelines show every team a player played for**, academies and amateur sides included (17 Dec 2026).
* **Every name of a person or team is a link** (an earlier request, task AV2; restated 17 Dec 2026 for all-star and
  select squads).

## Technical decisions (selected; see the files above for the full list)

| Date | Decision | Why |
| --- | --- | --- |
| Nov 2026 | Native Kotlin + Jetpack Compose app replaces the WebView / Capacitor APK | speed (every CPU core), compact saves, no WebView |
| Nov 2026 | Saves: protobuf + gzip, chunked streaming format, written to a temporary file and renamed; previous save kept as backup; box scores in weekly page files | large careers crashed the old format (out of memory) |
| Nov 2026 | Determinism: seeded RNG (sfc32 / cyrb128), series simulated in parallel from a frozen world and applied in fixture order | results do not depend on threads |
| Nov–Dec 2026 | Simulate while browsing: the day's world changes run on the main thread in small steps with pauses; series run on simulation threads | screens stay usable while simulating (Basketball GM style) |
| Dec 2026 | Release APK: not debuggable, R8 on libraries (the game's own code kept), signed with the same key as the debug APK | speed on phones; either build installs over the other |
| Dec 2026 | Old statistics are packed in memory (varints, packed season lines), never deleted | memory over long careers without losing history |
| Dec 2026 | Naturalisation: five seasons at clubs in a country (pauses when away, never restarts); up to five nationalities; no cap-tying | owner's rules |
| 15 Dec 2026 | A club's country is its own (`Team.country`), not its organisation's | organisations with teams in several regions gave players nationalities of countries they never played in |
| 15 Dec 2026 | Role metas weigh in draft picks and lists (`Draft.ROLE_META` 1.5, `Draft.ROLE_PREF` 1.3); bot-lane class metas pull at half strength (`RoleMeta.BOT_SWITCH` 0.5) and count hybrids less | the drafts did not follow the announced metas; measured in `MetaTest` |
| Dec 2026 | Probes are opt-in tests (environment variables) writing to `app/build/` | measurements stay out of the normal suite's time |
| 15 Dec 2026 | GOAT filter: League + Competition means the competition while playing for a club of that league that season (e.g. LCK players at Worlds); Nation means born there or by family (naturalised nationalities left out), whole careers; a Hall of Fame keeps its members and the filter only narrows and re-ranks them | the owner's examples ("best Vietnamese in the LCK", "best LCK player at Worlds"); a filtered score must not change who is inducted |
| 16 Dec 2026 | Kill credit: marksmen take the last hit more readily than mages (`RoleMeta.classKill` 1.3 / 0.9), mid's kill priority ×0.85, kills pass to a higher-priority teammate at 0.75 (`MobaEngine.CREDIT`), the meta's carry keeps last hits up to half the team's kills (`HOG_CARRY` 0.5); series momentum 2 % a game of lead (`TeamContexts.MOMENTUM`) | drafts that follow the metas put mages in mid and mid out-killed the bot carry (`RoleDeathsTest`); 2-0 leads were reversed a little more often than in pro play (`ComebackProbeTest`) |
| 16 Dec 2026 (later) | Replaces part of the row above: marksmen take the last hit at 1.2 and mages at 0.8 (`RoleMeta.CK_MM`, `CK_MAGE`), and the meta's carry passes last hits above 38 % of the team's kills like everyone else (`MobaEngine.HOG_CARRY` 0.38). Heroes away from base for 180 s who can afford their next item go home to buy it when it is safe (`MobaEngine.SHOP_AWAY`; not with a courier). In the bot-side carry lane, a hero listed first as an enchanter, tank or fighter who also has a damage dealer's class plays that class (`RoleMeta.playFamily`), in the full engine and the quick model | the carry took 39 % of the team's kills in HoK and Dota 2 (`KillSpreadTest` allows 38 %); a support who never died or dropped low could end a game with no item (`ObjTallyTest`); Senna and Seraphine at bot were treated as supports. Values from `RoleDeathsTest`, `KillSpreadTest` and `ItemProbeTest` runs (`UPGRADE_REPORT.md`, BC10 second part) |
| 16 Dec 2026 | Faces: facesjs's drawn parts (Apache-2.0, bundled with its licence and `third_party/facesjs/NOTICE.md`) drawn by a Kotlin port of facesjs's `generate()` and `display()` and the app's own small SVG renderer; no WebView, JavaScript engine or new library. Faces come from seeds (real people by game and name, others by id and birthday); only faces set in the editor are saved (`World.faces`, the last field of `World`). The palette follows the pool the person's names come from, else the country. Each organisation gets kit colours (`ui/TeamColors.kt`) | the owner asked for zengm-style faces made offline; a browser engine would add size and start-up time; seeds keep saves small and give a real player the same face in every career |
| 16 Dec 2026 | The face editor is a page (`Screen.Face`), not a dialog | in the screen tests (Robolectric) a dialog with a text field never lets Compose go idle (`docs/BUILD_AND_TEST.md`), and the editor needs one (the zengm editor link), so the dialog could not be tested; a page settles (`ui.FaceShotTest`) and gives the editor the whole screen |
| 16 Dec 2026 (later) | Faces, second version (FC2): a face's build (head, eyes, nose, mouth and eyebrows) comes from the person's id by a one-to-one shuffle in layers of 98,838 builds (`FaceGen.structure`; players fill the layers from the bottom, staff from the top), so no two people share a build and two people of a layer differ in at least two features. Skin tone, hair colour and texture, beards, baldness, early grey, freckles and dyed hair come from 46 look profiles, mixed for each of the 250 countries and territories and each of the 107 name pools, the pool first (`faces/Looks.kt`). Everything else is worked out from the age (`FaceGen.person`: hairstyles every two to four years, beards that come and go, grey hair, thinning, lines, weight, glasses). Nothing new is saved (faces set in the editor stay in `World.faces`); no save change, no migration. A person with a photo gets no drawn face and no editor (`FaceArt.editable`); a coach who played keeps the player's face | the owner's requests (above). A face computed from the id and the age changes "as the game goes on" without storing anything (memory over long careers) and is the same on every device and in every save |
| 16 Dec 2026 (later) | Map control (CX2): after laning, a team behind in gold gives up part of its last hits, 1 − 0.55 · min(lead, 0.6)^0.5 of them (`MobaEngine.MAP_PRESSURE`, `MAP_CAP`, `MAP_EXP`; the lead is the enemy's gold over the team's, less one). The quick model tilts creep score and gold by how one-sided the game was, centred on the winners' usual kill share 0.656 and keeping both sides' total (`QuickSim.farmRate`, `FARM_SHARE`); its tables for the five MOBAs were measured again after the change | the owner: the losers should not farm close to the winners unless the game was close. Measured by thirds of the games by the winners' gold lead at the end (`FarmDiagTest`, `FightOutcomeTest`, `QuickBoxScoreTest`); without it the losers out-farmed the winners in close games and nearly matched them in one-sided ones |
| 16 Dec 2026 (later) | `BoxScoreTest` measures 1,500 games a game (was 600) and `ItemsTest` 40 (was 12); the limits are unchanged | at the old sizes the same code passed or failed by chance: LoL top-carry top laners with many deaths in 11–16 % of losing games against a 14 % limit; Wild Rift items per player 3.0–3.5 against a 3.0 floor |
| 17 Dec 2026 | Real people without a name in the data get one from the name pool of their country, seeded by game and handle (`mgmt/RealNames.kt`); `Player.nameGen` / `Staff.nameGen` mark it, a typed name clears the mark, older saves get the same names once (`World.nameFix`, inbox note), a coach who played takes the player's name, and drawn faces ignore made-up names so no face changes | the owner: "some players dont have a real name? like its just their ign"; the same seed gives the same name in every save and on every device |
| 17 Dec 2026 | Worlds extra places use a new entrant rule `winregion:<event id>` (the tier-1 league of that event's winner gets one place, filled from its own standings). Seasons already planned keep the rule they were planned with (`msiregion`, `msiseed` and `msiwin` still resolve), so no save is changed. The format reviews' `winner` flag now switches the MSI winner's region's place and `runner` the First Stand winner's region's place | the owner's 17 Dec rule; a planned season's entrants are already fixed in the save, and changing them mid-season would move teams' places after the fact |
| 17 Dec 2026 | Format reviews rank regions by a standing: the mean finish at the last two seasons' internationals (0.35 without two results) + 0.2 × strength (the league's four best teams' rating, 0–1 between the weakest and strongest top league) + 0.15 × prestige (titles at the internationals over six seasons: Worlds 3, MSI 2, First Stand 1, finals 40 %, 0–1), plus the game's following in the region / 700 as before (`Formats.standing`). A region takes a seed from another at a review when its standing is more than 0.15 higher (was 0.12 on results alone, whose range is smaller) | the owner asked that places follow region performance, strength and prestige; results stay the largest part so a region cannot keep places on its name alone |
| 17 Dec 2026 | Career timeline rows for teams played for without joining (`mgmt/CareerRows.kt`) are made when the page is drawn, from the season statistics, not saved | old saves get them too, nothing is added to the save, and a day stand-in still does not count as a move (no fee, no contract, no one-season rule) |
| 17 Dec 2026 | Day stand-ins (step 4 of `Subs.standIns`) for clubs, academies and amateur sides come from around the team (`Subs.standInFor`): for a country side its nationals, then players with a nationality of the region or who last played for a club there, then anyone; national teams keep their own rules | the best free agent in the world flew in for one match (a Vietnamese player standing in for Guatemalan and Indonesian amateur sides) |
| 17 Dec 2026 | Lists of players whose ids are known are drawn as explicit links (`ui/Links.kt` `PlayerNames`), never through the free-text scanner | the scanner skips short, all-digit and common-word handles on purpose (to avoid linking ordinary words), so such players could not be linked from text |
| 17 Dec 2026 | Lane towers count for map control in Honor of Kings (0.16) and Wild Rift (0.2): each tower lost beyond the enemy's count is that much gold behind (`MobaEngine.TOWER_BY_TITLE`; off in the other games) | close games' losers had about 10 % more creep score; the other three games were already right and were left alone |

## 16 Dec 2026 · Comparing interfaces

The owner wants two apps installed together. Use Android build types for Arena and Arena Debug with an ID
suffix and a compile-time interface switch. This keeps the original Gradle tasks stable and avoids duplicating
the simulation or migrating saves. Claude Code signs and delivers the two playable editions.

## 18 Dec · Ease of play

Owner wants quick decisions with automatic defaults. Keep rumours in social media. No player agents, relationship system or language mechanic. NF34 was not requested. Personal preferences should be useful at a glance. The coach picks leaders unless the user chooses to intervene. Training and veteran decisions require no blocking pages.
