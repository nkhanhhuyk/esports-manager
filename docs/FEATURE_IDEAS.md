# Shared feature list

See [the owner’s long-term vision](LONG_TERM_VISION.md) for fictional 6v6 games and live matches beyond the numbered batch.

## Development references from the owner · 21 Dec 2026

Use these links when reviewing existing features. They do not add feature IDs or change the approved scope. No new dependencies, credentials, installations or third-party code in this update.

| Repository | Useful application to this game |
| --- | --- |
| [Oil UI](https://github.com/oil-oil/oil-ui/blob/main/references/layout-and-viewport.md) | Check the four Find N5 sizes in both themes. Open the keyboard in an editable dialog, reach the primary action, rotate, return and check selection and scroll state. Verify 2D pan and tap coordinates on a phone. |
| [Codex Game Studio](https://github.com/merlinhu1/codex-game-studio/tree/main/.agents/skills/cgs-soak-test) | For the open long-career issue, compare the same seed, retention settings and season boundaries before and after a save and reload. Record memory, save size, simulation rate and slow days. Keep the existing project instructions. |
| [Ares Tileforge](https://github.com/dirty1234dirty-dev/ares-tileforge/blob/main/references/quality-gates.md) | Use a short acceptance walkthrough on a copy of a career. Record expected and observed outcomes for loading, continuing to a fixture, opening an old report, watching a replay, backgrounding and resuming. |
| [Game development agent skills](https://github.com/gamedev-skills/awesome-gamedev-agent-skills) | Already available locally as 82 skills plus the router. See [source and version](../third_party/awesome-gamedev-agent-skills/README.md). Preserve the shared copy. |
| [Teamfight Simulator](https://github.com/tacticians-academy/teamfight-simulator/blob/main/test/utils.ts) | Its small combat fixtures suggest isolating one mechanic with deterministic teammates and opponents before a full-season test. No TFT content or code imported. |
| [GridAutoBattler](https://github.com/Talha-Dogan/GridAutoBattler) | Unity 2D combat presentation reference. Keep the existing native replay system and Kotlin simulation. |
| [eSports Manager](https://github.com/esports-manager/esports-manager) | Separate Python game, GPL-3.0-or-later. Its feature list includes planned ideas. Generic esports remain outside this project's current scope. |
| [AI Game Developer plugin](https://github.com/IvanMurzak/ai-game-dev-plugin) | Its editor integrations target Unity, Unreal and Godot. This app uses Kotlin, Compose and Android Gradle. |

Only documentation and repository metadata were reviewed. No external setup or scripts were run. GitHub did not show a repository licence for GridAutoBattler or Teamfight Simulator at review time. Do not assume permission to copy code or assets.

This is the shared list for Codex and Claude Code. Add future suggestions here with a stable ID, scope and status. A suggestion needs owner approval before implementation. Check the code and [task board](TASK_BOARD.md) for overlap. Mark partial work explicitly. Record tests and commits in the session report. Keep daily play simple with automatic defaults.

## Owner selection · 19 Dec 2026

78 requested IDs in order, with NF57 and NF71 excluded. Existing features are starting points. Keep unchanged mechanics and historical saves.

“In branch” means code is present, with scope and verification in the [handover](HANDOVER.md) and [session report](SESSIONS/2026-12-20-codex.md). Claude Code handles integration and signed builds.

| ID | Feature | Approved scope | Status |
| --- | --- | --- | --- |
| NF61 | Dynamic game popularity | Global and national growth or decline affects revenue, talent and investment. | In branch |
| NF62 | Organisation expansion AI | Successful organisations enter esports and establish academies. Withdraw from struggling divisions. | In branch |
| NF63 | Financial crises | Overspending, sponsor loss, emergency investment, forced sales and possible collapse. | In branch |
| NF64 | Competitive bidding for league slots | Organisations compete for available franchise places or acquire struggling divisions. | In branch |
| NF65 | International tournament hosting | Host country bidding, attendance, travel, local interest and home support. | In branch |
| NF66 | Regional calendars | Transfer windows, qualifiers, schedules and competition structures vary by title and region. | In branch |
| NF67 | Dynamic rivalries | Repeated finals, controversial transfers, regional competition and dramatic upsets build rivalries. | In branch |
| NF68 | Coaching trees | Successful coaches produce future coaches who inherit their philosophy. | In branch |
| NF69 | Cross-game player transitions | Suitable players switch esports, retaining transferable skills while learning the new game. | In branch |
| NF70 | International reputation | Separate domestic dominance and international achievement for clubs, players and coaches. | In branch |
| NF51 | Tactical playbooks | Multiple saved systems with lineups, priorities and compositions. | In branch |
| NF52 | Draft preparation board | Preferred picks, bans, counters, flex picks and contingencies before a series. | In branch |
| NF53 | Advanced scrim scheduling | Arrange opponents, dates, practice objectives and experimental lineups. | In branch |
| NF54 | Hidden strategies | Develop surprise picks and tactics privately. Public appearances teach opponents to counter them. | In branch |
| NF55 | Opponent adaptation | AI coaches remember successful opposing strategies and adjust preparation. | In branch |
| NF56 | Post-match analysis | Explain draft weaknesses, positioning, economy, objectives and individual mistakes. | In branch |
| NF58 | Match momentum | Between-game confidence responds to mistakes and wins, with faster recovery for experienced players. | In branch |
| NF59 | Starting lineup rotation | Different lineups for weaker opponents, domestic matches, international events and decisive series. | In branch |
| NF60 | Tactical substitutions | Plan substitutions by score, opponent composition, map or player performance. | In branch |
| NF41 | Affiliated clubs | Professional organisations partner with independent amateur and lower-tier teams. | In branch |
| NF42 | Youth scouting tournaments | Regional and international events where scouts identify unsigned prospects. | In branch |
| NF43 | Development compensation | Payments to amateur clubs when former players turn professional or complete major transfers. | In branch |
| NF44 | Academy graduation rankings | Annual rankings of organisations producing successful professionals. | In branch |
| NF45 | Amateur superstars | Unsigned stars attract followers, sponsorships and competing professional offers. | In branch |
| NF46 | Scouting assignments | Send scouts to countries, leagues, tournaments or positions with budgets and deadlines. | In branch |
| NF47 | Ranked ladder scouting | Season peaks, leaderboard history, character pools and standout games against professionals. | In branch |
| NF48 | International youth championships | U18 and U21 national competitions, youth rankings and national development programmes. | In branch |
| NF49 | Regional development | International success, investment and competition affect national talent pipelines. | In branch |
| NF50 | Academy facilities | Separate budgets, coaching quality, accommodation, training facilities and recruitment networks. | In branch |
| NF72 | Division budgets | Allocate funds by game, academy, scouting department and staff team. | In branch |
| NF73 | Financial projections | Interactive three-to-five-year projections for salaries, contracts, sponsorships and competition income. | In branch |
| NF74 | Organisation valuation history | Season-by-season organisation and division values. | In branch |
| NF75 | Brand partnerships | Equipment, apparel, naming rights and exclusive commercial agreements. | In branch |
| NF76 | Streaming personalities | Individual audiences and creator careers after retirement. | In branch |
| NF77 | Fan expectations | Distinct reactions to promotions, expensive signings, selling legends and poor results. | In branch |
| NF78 | Organisation identity | Youth, domestic talent, global stars or financial sustainability as long-term philosophies. | In branch |
| NF79 | Club legends | Icons, legends and favoured personnel based on loyalty, appearances, trophies and fan sentiment. | In branch |
| NF80 | Retired handles | Honour legends by retiring their handles within the organisation. | In branch |
| NF81 | Trophy cabinet | Visual collection with championship lineups, MVPs, finals results and commemorative items. | In branch |
| NF82 | Greatest matches | Rank matches by stakes, closeness, comebacks, upsets and historical significance. | In branch |
| NF83 | Historical comparison | Compare players, teams and lineups from different generations at their peaks. | In branch |
| NF84 | Alternate-history simulator | Hypothetical matches between historical lineups without changing the save. | In branch |
| NF85 | Record-breaking tracker | Approaching records in kills, assists, titles, appearances, fees and win streaks. | In branch |
| NF86 | Generational rankings | Leading players and teams by decade, era, generation and competitive peak. | In branch |
| NF87 | Esports museum | Unified archive of legendary rosters, major transfers, iconic patches and competitions. | In branch |
| NF88 | Career challenges | Optional achievements such as winning Worlds with five graduates or reviving a struggling club. | In branch |
| NF89 | Manager reputation | By region, game and specialty with effects on offers and negotiations. | In branch |
| NF90 | Manager Hall of Fame | Compare player-controlled and AI managerial achievements. | In branch |
| NF91 | LoL champion mastery | Champion-specific mastery and signature picks. | In branch |
| NF92 | LoL jungle preparation | Jungle paths, invades and lane priority. | In branch |
| NF93 | LoL map play | Side lanes, split pushing and objective setups. | In branch |
| NF94 | MLBB compositions | Funnel, double support and unusual compositions. | In branch |
| NF95 | MLBB specialists | Retribution contests and Turtle and Lord specialist stats. | In branch |
| NF96 | MLBB regional tactics | Evolving regional tactical identities. | In branch |
| NF97 | HoK hero proficiency | Development under tournament pick restrictions. | In branch |
| NF98 | HoK pressure | Rotation routes and coordinated lane pressure. | In branch |
| NF99 | Wild Rift rotations | Early rotations and coordinated objective preparation. | In branch |
| NF100 | Wild Rift compositions | Short-game and late-game specialists. | In branch |
| NF101 | Dota 2 drafting | Captain-led draft and hero flexibility. | In branch |
| NF102 | Dota 2 farm priority | Manage farm across positions one to five. | In branch |
| NF103 | Dota 2 items | Build preferences, counter-itemisation and buyback discipline. | In branch |
| NF104 | Dota 2 map play | Roshan, smoke rotations and high-ground strategies. | In branch |
| NF105 | Valorant lineups | Map-specific starters and agent assignments. | In branch |
| NF106 | Valorant site plans | Site executes, retakes and defensive setups. | In branch |
| NF107 | Valorant economy | Team economy policies and ultimate coordination. | In branch |
| NF108 | Valorant mastery | Agent mastery and specialist development. | In branch |
| NF109 | CS2 map pools | Individual map pools and team veto strategies. | In branch |
| NF110 | CS2 IGL playbooks | Site executes, defaults and mid-round calls. | In branch |
| NF111 | CS2 utility | Utility efficiency, flash assists and grenade impact. | In branch |
| NF112 | CS2 purchases | AWP allocation, weapon preferences and economy. | In branch |
| NF113 | Memory optimisation | Compact historical storage and shared data structures. Preserve every record and heap limits. | In branch |
| NF114 | On-demand history | Load historical seasons on demand while preserving every record. | In branch |
| NF115 | Custom simulation stops | Offers, injuries, records and important matches. | In branch · series streak records |
| NF116 | Background simulation | Progress with estimated time remaining. | In branch · ETA for fixed durations |
| NF117 | Save integrity | Integrity checks and recoverable automatic backup history. | In branch |
| NF118 | Dashboard | Custom widgets and favourite pages. | In branch |
| NF119 | Universal comparison | Compare players, staff, teams, leagues and organisations. | In branch |
| NF120 | Database | Advanced filters, saved searches and notification alerts. | In branch |

## Outside the requested ranges

| ID | Feature | Original suggestion | Status |
| --- | --- | --- | --- |
| NF57 | Replay highlights | Decisive fights, steals, clutches, comebacks and turning points in retained replays. | Excluded |
| NF71 | Organisation headquarters | Permanent headquarters and training centres in other countries. | Excluded |

## Optional suggestions · 21 Dec 2026

Ideas only. Await owner selection before implementing any of them.

| ID | Feature | Use |
| --- | --- | --- |
| NF121 | Resume card | When reopening a career, see the next match, deadlines and last three decisions together. |
| NF122 | Undo lineup edit | Restore the previous starting five with one tap before kickoff if the players are still eligible. |
| NF123 | Accessible match colours | Choose high-contrast team colours and distinguish sides by shape on the live map. |
