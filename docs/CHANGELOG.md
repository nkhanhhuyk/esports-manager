# Changelog

Builds delivered to the owner and the changes in each, newest first. Each entry names the commit the APKs were
built from. The detailed history with measurements is `native-android/docs/UPGRADE_REPORT.md` (one section a
"follow-up"); this file is the short version and also lists interim builds.

APK files: `esports-manager-native.apk` (release: optimised, not debuggable) and
`esports-manager-native-debug.apk`; application id `dev.uem.em`, version 0.2.0-native (code 2). Since the fourth build
of 16 Dec also the Arena edition: `esports-manager-arena.apk` and `esports-manager-arena-debug.apk`, application id
`dev.uem.em.arena`. The builds up to 17 Dec 2026 are signed with the first key, the builds from 22 Dec 2026 with a
new one (the first was lost; `docs/BUILD_AND_TEST.md` → Signing). None was tested on a phone by an agent.

## Build: 31 Dec 2026 (commit `96ed6f4`): the owner's requests of 30 Dec, first part

Four APKs sent in the chat. Same names, same key: they install over the last ones and keep the careers. Version 0.2.0-native, code 2:
`esports-manager-native.apk` (11.2 MB), `esports-manager-native-debug.apk` (26.2 MB), `esports-manager-arena.apk` (11.1 MB),
`esports-manager-arena-debug.apk` (25.4 MB). **A career saved by this build cannot be opened by an older one** (save version 3).

Checked on the files themselves: the certificate (`67:4C:13:9A:…:5E:EC:C1`), ids, version and alignment of all four, and that they ask nothing of Android that older versions do not have
(two new calls for the widget run on Android 12 and later only). Every rules-test class and every page-test class of both editions passed on this code or on the commits just before it, with the corrections in the
[session report](SESSIONS/2026-12-30-claude-code.md). The normal APK was installed over the one of 29 December on a virtual phone (Android 11, very slow here): the title page, the career saved by the old version, the What's
new card and its page opened, and the calendar went on from 27 December. The two debug APKs and the Arena edition were not opened there, and nothing was tried on a real phone.

Not in it yet: the rival manager, the clubs' meeting and careers that begin in an earlier year.

* **Two live matches at once** (`ui/LiveStage.kt`, `World.beside`). On an unfolded screen "Second match" in the live view opens another match of today or tomorrow in the other half: you play yours and
  watch the other, or watch two. Each has its own draft, map, speed and coach calls. When you fold the phone, tabs switch between the two and each goes on where it was. When you leave, both wait as
  they are: Home has "Resume both", and a day you simulate finishes them from the games already played. Nobody stands in in both.
* **Fixed: a career saved with an unfinished live match did not open any more** (`persist/ChunkedSave.kt`). Whoever left a live series after a game and closed the app before it was finished got "No readable
  copy" at the next start. The file itself was never damaged, so such a career opens again with this build. The fault came with the save format of 1 December.
* **Fixed: the social page could close the app** (`mgmt/Social.kt`). Somebody signed for a second team and called up on the same day (172 times in a career of two years) had two posts of one name in the feed for up to
  two weeks, and a page stops when two of its rows have one name. Such a day is one story now: from where they came to where they play. Tables that sort by a title give every row a name of its own as well.
* **Fixed: a change in the middle of a page's calculation could close the app** (`ui/GameVm.kt` `readReport`, `ui/Common.kt` `rememberOffMain`, `ui/MatchTabs.kt`). Long tables read the career on another thread while the
  page stays usable. Somebody signed on the page itself at that moment, or Statistics → Classes opened while days were being simulated, made the reader trip over a list that changed under it. A report interrupted that way is
  given up and read again; a table tries again up to six times.
* **The club chooser of a new career is one page** (`ui/StudioWorkspace.kt`: `ListWithHead`). In the Arena edition the introduction had an upper half of the screen to itself, which hid "Found your own
  club", "Amateur clubs" and the row of games; in the Original it left the clubs little room on a small screen. Now everything scrolls together and the row of games stays at the top.
* **Fixed: a country's new top league had a University League of one team.** Its universities and new community clubs came from the whole region and so counted for the league next door, and four more
  universities would have been founded every winter. Now they come from the league's own country.
* **This season's shirt** (`mgmt/Shirts.kt`, `ui/ShirtUi.kt`). Design what your club wears: twelve patterns, four collars, five kinds of sleeves, three colours, a company across the chest, small on the
  chest or on the sleeve. While you design you see front and back and what supporters will say about it: your colours, whether the name can be read, how the colours go together, whether it is new, and
  what is in fashion that year. Then you choose the cloth, the price and how many are made. Every Monday you see what was sold, with your results, titles and stars behind it, and whose names people want
  on the back. In February supporters of all clubs vote for the shirt of the season. Every other club has a shirt too, a new one each year. Business → Identity, or your organisation's page. If
  you do nothing, the staff bring one out on 15 January.
* **Farewell matches** (`mgmt/Farewells.kt`, `ui/FarewellUi.kt`). When somebody who meant a lot to your club has stopped, you can call them back for one evening: old teammates beside them, also ones who play
  elsewhere or stopped long ago, against your team of today or against old rivals. Your inbox says so on 1 January, and their page has the way to it all year. You choose one of three evenings, the
  hall, the price of a ticket, who plays in every position, and what happens with the money that is left: the club keeps it, it is a present, or it goes to a good cause. The match is played on the
  engine and has its box score, but it counts for nothing. For that evening everybody who has stopped plays nearly as in their best years, and both sides are evened out. Other clubs say goodbye to
  their greatest as well, one in each game a year at most.
* **Organisations come and go** (`mgmt/Exits.kt`, `ui/OrgMovesUi.kt`). Organisations run by the computer start teams in other games and countries by themselves (below). Now they also give up a
  single team and keep the others, five to eleven a winter over the seven games. Each has its own reasons, and the news tells them: no money left, an investor or the main sponsor gone, a team
  that costs more than it brings in, bad results, relegation, no way up from the amateur leagues, too few supporters, a game that fewer people follow at home, another game they would rather play,
  too many teams at once, owners with other plans, a second team too far from home. It is announced on 22 November. Until New Year the team is for sale and its players may agree with other clubs.
  On 1 January another organisation takes it over, a club of the past comes back for its place, or it closes and its players are free agents. World → Transfers → "Organisations" lists every winter,
  and an organisation's page has its own list. You can take over a team that others give up, and give up one of your own ("Give a team up" on your organisation's page; until New Year you can
  change your mind).
* **Fixed: retired players on a new professional club's list.** When a country's amateur league turned professional, a club could sign somebody who had stopped or gone to another game on the same day.
* **Whoever comes up from the academy and plays well stays up** (`Lineups.merit`, `Academies.keepsCallUp`). A club looked only at the ability of the two when the regular was back, so the MVP of an
  MSI went back to the academy. Now games, rating and MVP awards with the first team count as well, and the better somebody played, the further they may be behind the regular. The same comparison
  decides who starts when two players of a position have both played this season. Your own club asks you as before; when you say nothing, a player who has earned it stays.
* **A cup of your own** (`mgmt/OwnCups.kt`, `ui/OwnCupUi.kt`; Business, Venue and events). Your organisation invites clubs to a tournament on a free weekend: before the season, before the second or the
  last split, or in November. You choose the game, four or eight clubs, the hall (your own venue or a rented one), the price of a ticket and the prize money. Every club has its price and its own
  opinion of your cup, and answers within a few days; your staff can ask them for you, this year or every year. Three companies offer money, one of them for its name in front of the cup's.
  The matches are real ones that you can play or watch. Afterwards the page has the visitors and the accounts of every edition. A good cup is better known the next year, so bigger clubs come.
* **Expansion draft** (`mgmt/ExpansionDraft.kt`, `ui/ExpansionDraftUi.kt`). When a top league takes in two new clubs, they pick players from the clubs that are in it. Every club keeps four; of the
  others one at most can go, and the league pays 120 % of the market value for them. You name your four until 31 December. If your organisation has no team in that game, you can offer for one
  of the two places, and then you pick its first players yourself on 1 January. The page shows who could be picked, the picks in their order and, later, how the picked players did. A league with a
  good audience and room for more clubs grows now and then by itself (announced on 22 November, at most every three seasons in a game).
* **Found your own club** (`mgmt/OwnClub.kt`, `ui/OwnClubUi.kt`). In a new career it is a card in the club chooser; in a running one it is on the Board page and among the job
  offers. Three steps: the game, the country, the home town and the name; the crest, with the crest editor's choices; and the first five. Each of the five has a name, an age, a country and a
  gift: fast hands, the brain, the captain, the old hand, the rough diamond or a bit of everything, which decides what they are good at. You choose what the club starts with: pocket money,
  savings or a backer. It begins in the last division of the country's amateur league, or in the next season when this year's has begun, and plays its region's community cups. Winning the Amateur
  Championship makes it professional. There is no board, so nobody can dismiss you. The organisation's page keeps the first five and says where they are today.
* **Professional or amateur, at a glance.** A label under the name says it on every team's and organisation's page, with how many teams of each kind an organisation has. In the list of its
  divisions every team says it next to its number of players.
* **Where a club is from.** On the pages of competitions and leagues the flag of a club's country stands before its name: tables, brackets, matches, placements, past winners and draws. The list
  of teams has the country by name.
* **Seasons with a break in between.** Somebody who played for Bilibili Gaming in 2027 and again in 2030 reads "2027, 2030" there, and "2027, 2030–2031" a year later. It was "2027–2030". The same
  on a player's statistics by team and on a coach's page.
* **An organisation can have several teams in one game, each in another country** (`mgmt/Abroad.kt`). Strong or very popular organisations start them by themselves, and yours can on its page:
  "Start another team" → "In another country". The team is called after the organisation with the country's letters (ONIC PH), and the organisation stays at home where it was. Players can move
  between the teams while the transfer window is open: "Move to …" on the player's page.
* **Leagues split and join** (`comp/Unions.kt`). A country with enough clubs, stronger than the others and with an audience for the game, leaves the league it shares and starts its own. That one
  counts for the coefficient by itself. Two weak leagues with few viewers become one league, as the LCS and the CBLOL did, and part again under their old names when both sides have grown.
  There is talk of it after one season; after two it can be announced for 1 January. The Teams tab of a league has a card that shows where its clubs come from and how close a country is.
* **A winner of the World Amateur Finals joins the league its road said.** On New Year's Day that league could be one club short for a moment, and the club was sent to another one
  (`Circuits.nearest`, `RoadToProTest`).
* **The accounts name a cup's prize by place and team,** since an organisation can have two teams in one cup.
* **Good players find a club in January.** On one of the last three days of its transfer window a club goes through all its positions and signs up to
  two players without a club who would start for it. Until now it looked two to four times in the short window, at one position each time, and some of
  the best players of a game stayed without a club until June. The same January of a career of 2029 with the old and the new rule: 96 against 42 of
  317 good players still without a club on the 26th, and in June 35 against 18 (`Market.lastLook`, `LastLookTest`).
* **Compare shows long names whole:** leagues, teams and organisations take a second line when they need it.
* **A map's name in the news no longer opens a player:** "Map pool: … replacing Abyss" linked to a player called Abyss (`Links.find`).
* **Opening a career is faster.** The save is read by a decoder of its own (`persist/Wire.kt`) instead of the general library, and a few steps run beside each
  other. A career of 2029 (57 MB): 2.8 → 1.5 seconds of reading on a warm test machine, and 34 → 10 seconds in the test that imitates a phone on which the
  app's code is not compiled yet. Five old careers and their 43,000 box scores come out exactly as before. The game's own start: 3.4 → 1.9 seconds in the
  same test (`StartUp.kt`). The release APK now carries a list of the code that has to be fast, so that Android can compile it when the app is installed.
* **The performance log shows how long the start and the opening took**, step by step (`persist/LoadClock.kt`), and whether Android has compiled the app.
* **The missing pictures:** 67 links were dead (60 Counter-Strike players, two teams, five weapons). 48 photos and one logo have a new address; for twelve
  players, one team and five weapons there is none, so the game draws them. The Pictures card lists what the last download missed and why.
* **Who switches games is random now:** two to six players a winter whom no club of their own game wants, not the best free agent of every game; stars whom
  the old rule sent away go back (`mgmt/GameChanges.kt`).
* **The solo queue ladder opens a player's ranked matches.** A tap on somebody in the ladder (this week's or an older week's) brings up a pop-up instead of
  the player page: the last ten matches with both teams' heroes, the score, the player's own K/D/A and who won, teammates and opponents by name; a tap on a
  match shows its whole box score (everybody's K/D/A, gold and build). Below the matches the twenty most played heroes with games and win rate, and all
  positions from the most to the least played. A tap on anybody in a match opens the same pop-up for them, and the player page is one tap away. The player
  page's solo queue card has a button to it. Why somebody plays a hero is told as well: main pick, strong on this patch, practising for the stage, training
  mechanics, learning another position, or just for fun (`mgmt/SoloMatches.kt`, `ui/SoloMatchesUi.kt`).
* **Organisations start teams in games they are not in.** Every 1 January from the second season on, 9 to 16 organisations with money to spare go into another
  game. They take over the place of a small club with its players and staff, get a new place in a second league that is still small, or begin in the amateur
  league of their country. Whoever had a team in that game years ago comes back with its old history. Big names with a lot of money go first. The news tell
  who, how, for how much and why. Your own organisation can do the same: its page has "Start a team in another game", arranged at any time of the year for
  1 January and called off as easily (`mgmt/Expansion.kt`).
* **MOBA matches play more like professional ones** (`sim/MobaEngine.kt`, `sim/QuickSim.kt`):
  * nobody walks into a tower's fire without a wave or a healthy front line, and a tower shoots whoever attacks a hero under it. Deaths to towers without a
    killer: LoL 3.1 → 1.7 a game, Dota 2 3.8 → 2.2;
  * a gold lead is worth more in a fight than the items it buys. The winners of a match between two clubs of a top league now die about half as often as the
    losers: LoL 0.69 → 0.52, Honor of Kings 0.71 → 0.56, Mobile Legends 0.65 → 0.52, Dota 2 0.60 → 0.56, Wild Rift 0.51 as before;
  * the first ten minutes have more fighting. Dota 2's first blood falls after 1:20 (median; it was 9:12), Honor of Kings' after 1:30 (2:58), LoL's after 4:24
    (5:22), and five Dota 2 heroes have died by minute ten instead of one;
  * supports and everybody else finish more items. In the quick model, which plays the matches in the background, 88 % of Mobile Legends' roamers and 41 % of LoL's
    supports ended with two items or fewer; now 1 % and 10 %;
  * nobody has 780 creeps after 51 minutes any more.
* **Every league can earn a coefficient now: the International Wildcard Championship** (`comp/Wildcard.kt`). Until now only a league with a place at an international could win
  points, and only a league with points got places: in a career's fourth season 19 of League of Legends' 25 leagues stood at 0.0. (LFL's 1.2 came from the one exception:
  the strongest league that had never scored got a chance at one place, and its club won a game with it.) The leagues without a place at the world championship now play
  an event of their own in October, in all seven games. Every league sends at least its champion; it counts for the coefficient, and the winner's league has a place at the
  next world championship. A top league that plays badly for two years can lose its place and end up here. How strong and how well known a league's best clubs are count as
  well when the places are shared out. Region standings, the events' pages and a league's qualification race show it. In a career that is already running it starts with the
  next season's calendar.
* **Lines like 0/14/4 and 20/1/19 are rare now** (`sim/MobaEngine.kt`, `sim/QuickSim.kt`). A team that was behind walked out one by one and was hunted down in its own
  half, and the quick model gave most deaths to the same one or two players. Now a team far behind stays near its towers, somebody who keeps dying plays safer, killing
  them pays little, and a lead no longer decides a fight by itself. Measured against 211 professional League of Legends games of 2024 and 2025: somebody dies ten times
  or more in 1.6 % of the matches (4.8 % before; professionals 1.9 %), twenty kills lie between the teams in 5.3 % (14.5 %; professionals 7.6 %). In Dota 2 somebody
  died twelve times in 17 % of the matches played in full and in 35 % of the ones worked out in the background; now in 7 % and 6 %. Winners still die about half as
  often as losers, and the stronger team wins as often as before.
* **Every match is told in writing** (`sim/MatchStory.kt`, `ui/CommentaryUi.kt`). The match page has a tab "Commentary" beside Overview: the line-ups, first blood, every
  objective, the gold at the two marks, the kills and who set them up, the end, and what stood out afterwards; in the shooters every round with its buys, the opening
  kill, plants, defuses, clutches and match points. The Series tab has the big moments of all games. A match you watched is told from its recording, every other one
  from its box score, so old matches have it too, and the numbers always add up to the box score. While you watch a match live, the commentary runs in a tab below
  the map.
* **A notification when simulating is done** (`SimNotice.kt`). It drops down from the top when a longer run ends, also while you use another app: the date reached, why it
  stopped, your clubs' results, titles and world champions, and how many messages wait. Settings → Playing turns it off.
* **Coaches move like players, less often** (`mgmt/CoachMarket.kt`, `ui/CoachMarketUi.kt`). Clubs buy coaches out of their contracts, sack them during the season when the results
  are far below what the line-up promises, extend contracts, let them run out, and promote an assistant. The Transfers page has two new tabs: every move of coaches with
  the fee and the reason, and "Under pressure", the head coaches who have to fear for their job. A coach's page tells how secure the job is and what it would cost to
  buy them out; a club's page lists its coaches of each year. Clubs make offers for your coaches too. Older careers have their earlier moves in the list, without fees.
* **Shorter pages.** Settings has five tabs (Playing, Your job, Look, Saves, Tools) instead of eighteen cards under each other: the performance log is under Tools now, the
  back-up under Saves. Training is split into Plan, Scrims, Lessons and Players. The match overview shows the result, the picks, the box score and the comparison of the teams;
  the draft pick by pick, economy, objectives, early game and analysis are in their own tabs. The region standings show each league in one line that opens with a tap, and long
  explanations behind "How it works". Finances has the tabs Overview, Planning, Sponsors, Facilities and Accounts, Business has Partners, Identity, Creators, and Venue and
  events. A player's page starts with what you can do; where the data comes from is one line at the end. The development circuits begin with the prospects and show every
  region in one line that opens; an academy's intake in the career centre is one card with its players in lines instead of a card for each of them (`ui/SettingsUi.kt`,
  `ui/ScrimsUi.kt`, `ui/RegionUi.kt`, `ui/BusinessUi.kt`, `ui/CircuitsUi.kt`, `ui/CareerCentre.kt`, `ui/Folds.kt`).
* **What's new** (`ui/WhatsNew.kt`): after an update (not after a first installation) a card on Home leads to a list of the new things, each with a button that opens it in your career. It stays
  in More and in the side menu.
* **A widget for the home screen** (`widget/CareerWidget.kt`): your next match, your last result and the messages that wait. A tap opens the career at that match. Settings →
  Look → "Add it", or hold a free spot of the home screen and choose Widgets.
* **Solo queue is for trying things** (`mgmt/SoloMatches.kt`, `mgmt/SoloQueue.kt`). Players no longer follow the tier lists there: they play what the patch changed, learn the
  heroes that beat them, take their own hero to another position, experiment, and now and then pick at random, some people far more than others.
* **A player who agreed to join you on 1 January comes on 1 January** (`mgmt/Deals.kt`, `AgreedMovesTest`). An amateur club that was promoted could sign somebody who had already
  agreed to join you, and a hard wage cap the league decided for the new season could undo the agreement, because the wages of players who were leaving counted too.
* **Saves are a third smaller and open in about half the time** (`model/Tables.kt`, save version 3). The numbers of players and of finished competitions are saved as
  tables instead of row by row. A career of January 2029: 56 → 41 MB; one of January 2034: 136 → 93 MB. Opening the 2034 career, with everything around the reading,
  takes 12.4 instead of 25.0 seconds in the test that imitates a phone on which the app's code is not compiled yet. Older saves open as before and are written in
  the new way at the next save. **An older APK cannot open a career saved by this version**, nor a backup exported from it: it says that the save comes from a newer
  version of the game.
* **Long careers need less memory.** In January 2034 a career holds 207 MB instead of 227, and it grows by about 14 MB a season instead of 18. The skills, hero pools
  and past seasons of retired players are read from storage when somebody looks at them; nothing is deleted. And young people who never found a club stop after a few
  years, as in real life: they go back to studies, take a job outside esports or play for fun only (`mgmt/CareerChoices.kt`). In 2034 a career has 17,800 players
  without a club instead of 29,500. Nobody on your shortlist stops because of this rule.
* **Clubs of one brand are one organisation** (`gen/Brands.kt`). Impunity in Singapore, Impunity in Cambodia and Impunity's League of Legends team were three
  organisations. So were the parts of about 130 other brands: Bigetron, EVOS, RSG, ONIC, Talon, KT Rolster, Weibo, JD Gaming, BIG, SuperMassive and more. Each is one
  organisation now, with all its teams, staff, supporters, money and sponsors on one page, in new careers and in yours from the next time you open it. A career of
  January 2029: 178 organisations joined in a tenth of a second, with the same supporters, money, staff and teams in total. Clubs that changed their brand stay
  apart from what they became, as before (SK Telecom T1 and T1, Samsung Galaxy and Gen.G). The organisation you run keeps its books as they are; if it has a
  sister, the two are joined once you work somewhere else. An organisation's page shows a real logo of one of its teams when it has none of its own.
* **A coach's page says which position everybody played with that coach**, also for players who play another game now: Peyz had a dash there because their positions
  were looked up in the new game (`CoachBook.Mate.role`).
* **Titles are spread better in the smaller leagues** (`mgmt/LeagueBalance.kt`). Clubs of a higher league can always ask for a star of a lower one, a player who is far
  too good for their league wants to leave it, the rivals of a club that won three titles in a row look for better players more often, and a win everybody expected
  lifts a team less. The same five years (2029 to 2033, 15 titles a league) with the old and the new rules: one club won half the titles or more in 48 of 133 leagues
  before and in 22 now; in the seven games' real first leagues in 7 of 15 before and in 1 now.

Run on this code so far: 17 test classes of the market, rosters and the season's turn, `LinkWordsTest`, and the Compare page on an unfolded screen. The whole
suite runs before the build. `AmateurJobTest` counted on the winner of one amateur championship and no longer does (the game's rule is unchanged).

## Build: 29 Dec 2026 (commit `7fdd7f4`): seventeen new features, and career histories

Four APKs sent in the chat. Same names, same key: they install over the last ones and keep the careers. Version 0.2.0-native, code 2:
`esports-manager-native.apk` (10.7 MB), `esports-manager-native-debug.apk` (25.1 MB), `esports-manager-arena.apk` (10.6 MB),
`esports-manager-arena-debug.apk` (24.3 MB).

Checked: the whole suite on this code (282 test classes in the Original edition, 62 in the Arena), every page and tab of a 2029 career in both
editions, careers of the builds of 22 and 24 Dec played on, and the finished APKs (names, key, everything in them that Android 8 needs); the Original release loaded a career of the build of 25 Dec on a virtual phone, simulated a day and saved it, the Arena release was opened to its title screen. No real phone.

All of it is optional: nothing here stops Continue unless you ask for it, and the coach goes on doing whatever you leave alone. How each of them
works: `docs/GAME_MECHANICS.md` → The features of 25 Dec 2026.

**The five suggestions of 24 Dec**

- **Coach a national team** beside your club: a country's federation offers you its job. You name the squad, pick the line-up and the style, play
  the matches live if you like, and are measured by the places the federation asks for.
- **Live draws** of First Stand, the mid-season events, the world championships, the Esports World Cup and the Nations Cup: ball by ball from the pots,
  with the rules explained and your likely opponents before each one. "Sim until…" can stop there.
- **Practice room**: a mock draft against any club with its real habits; your win chance after every pick and what your coach would have taken.
- **Pick'em**: call every world championship before it starts. The fans, the experts and your staff call it too, and the points of every year stay.
- **Open trials** for amateur clubs: a Saturday with scrims for the country's unsigned players. Sign the ones you like on the spot.

**Codex's twelve ideas (NF124 to NF135)**

- **Your line-up on 1 January** (Transfer planner, or Contracts on the Squad page): what is certain beside what you are only guessing at, with strength, synergy, chemistry
  and wages for both.
- **Who made a cup upset**: each amateur beside the opponent of the position, their other matches, and whether they would help you.
- **Road to pro** on every amateur club's page: the next finish it needs, the matches left, and the league the way leads to.
- **Final-day scenarios** in the last three rounds of a table: tap scores and see who goes through and who goes down.
- **First professional season**: the squad that won the place beside a rebuild you can pay for.
- **Scrims against stage** (Squad → Training): how a pick, a map or a strategy does in practice and on stage, with the number of games behind it.
- **Map veto rehearsal** and **Fearless rehearsal** in the practice room: the likely answers and deciders; which position runs out of heroes by the
  deciding game.
- **Loan check-in** on the first of a month: starts, games, positions and progress of everybody you have out on loan, and other clubs where they would play.
- **Transfer chains** in the social feed: a big move and who filled the gaps after it.
- **Covered results** (Settings → Followed teams; since 30 Dec under Playing): followed teams' results stay hidden in lists, news and posts until you have gone through the
  match or ask for the score.
- **From amateurs to Worlds** (History on a club's page): the squad that won the place, and who of them was there for the first win, the first
  title and the first world championship.

**Careers, clubs and the internationals (built by Codex on 26 Dec)**

- **Career on a player's page** says which game and position every team was for, also for national teams of the same name. **Team history** lists the
  stints with dates and changes of position; the national call-ups include those of a game played before.
- **Amateur clubs** list everybody who played for them year by year (Past rosters), and who of them became a professional (**Notable players**).
- **Places at the internationals are open to every professional league**: one below the top division, or one that has just turned professional,
  earns its own coefficient and can take a place from a top league; a league can go without one. The race to Worlds lists such a league as well, and a league without a place
  reads what would still earn it one.
- **A coach's style of play** reads only the matches it needs from the disk (on a test career 3 KB instead of 16 MB stay in memory afterwards), and a career opens faster.
- **Android's Back** goes back through the sections you opened from the bar or the menu, and asks before it leaves a career.
- The Sentinels' badge stands on a light plate, so it is no longer a plain red square.

**Also**

- A **safety page**: when the app closed by itself twice while starting, it opens on a page that shows the report instead of trying again.
- An amateur whose name is taken gets a natural one ("Boomz", "iBoom", "Boom7") instead of a 2 behind it.
- Players only go on loan to teams that play in a league: a second team without one has no official matches.
- Posts and messages name a position the way people say it: "an amateur ADC", "the mid position" instead of "bot (adc)".
- **Blind pick**: teams no longer bring the same heroes to every game (one had Medusa in 51 of 51). They know that their usual heroes are expected, and
  they prepare for what the opponents have been playing. A team's favourite is now in 50 to 80 % of its games.
- **Round corners stay round**: tabs, cards and pictures could turn square when you went from one page to the next.
- **Clubs in careers before the save** go by their names ("LYON", "Evil Geniuses" instead of "LYON (2024 American Team)", "Evil Geniuses.NA") and open the
  club's page, also "LNG Esports" for Suzhou LNG Esports. Past teams such as KOI and VSG show their real rosters.
- **A heavy page makes room first**: when memory is tight, a page lets go of data it can read again before it works out a big report. If the game still runs
  out of memory, the report on the title screen says what filled it.
- **All-star squads**: a player who still waits for a visa stays at home, and an all-star squad can no longer fill a country's place at the Nations Cup.
- **Unfolded screen (Arena)**: a club's page and your Squad page list all five starters (the last one was out of sight), the play and stop buttons have their gap
  back, and buttons and pickers in the narrow column keep their words on one line. Region standings start with the coefficient, this season and next season.
- **Pick'em**: the review says who really won and who reached each round, not only whether the calls were right.
- Small things found on the way: in past rosters a player's real name no longer opens other players of that first or last name; the small text in the number
  tiles is shown whole; the league above a club's table on the home page opens that league; a match thread of a knockout no longer ends
  with "0–0 in Knockout"; fans no longer count a hero in "4 of 2 games"; long names of past clubs under the faces of the years are shown whole; in patch
  notes a hero, a spell or an ability called like a player ("Kayn", "Flash", "Flare") no longer opens that player's page, nor does the first word of a
  made-up club ("Summit Stags").

## Build: 25 Dec 2026, third (commit `2273f37`): the app opens again

Four APKs sent in the chat; they replace the two builds of the day before them, which could not be opened. Same names, same key, they install
over them and keep the careers. Version 0.2.0-native, code 2: `esports-manager-native.apk` (10.3 MB), `esports-manager-native-debug.apk`
(24.3 MB), `esports-manager-arena.apk` (10.2 MB), `esports-manager-arena-debug.apk` (23.5 MB).

Checked: the release APK was opened on a virtual phone (Android 11, Google's emulator in software mode, `docs/BUILD_AND_TEST.md`). The old
APK closed at once with the owner's crash; the new one, installed over it, showed the title screen with all seven games, built a new world,
took the Hanwha Life job and simulated a day, without a crash. The other three APKs hold the same fix (checked in their code) and were not
opened there. Nothing was tried on a real phone. Against `628b429`, whose whole test suite passes, one start-up line and one text in Settings changed.

- **The app opens again.** Both builds of 25 Dec crashed at every start on a phone, before the title screen: the object that links names in texts
  (`ui/Links.kt`) asked for the list of games as soon as the first screen was drawn, while the game data was still being read. The list is now made
  when a text needs it. No save was touched: the crash came before any career was opened. The start-up test had passed because an earlier test in the
  same process had already loaded the data; `ui.ColdStartTest` starts the app with classes nobody has used yet and fails on the old code.
- Settings names the public picture service (wsrv.nl) that large pictures come through as small copies; it said that every picture loads from its
  owner's server.

## Build: 25 Dec 2026, second (commit `628b429`): the search finds the amateur scene, a readable light theme, corrections

**This build crashes at every start; the third build of the day replaces it.**

Four APKs sent in the chat; they replace the first four of the day (same names, same key, they install over them). Version 0.2.0-native,
code 2: `esports-manager-native.apk` (10.3 MB), `esports-manager-native-debug.apk` (24.3 MB), `esports-manager-arena.apk`
(10.2 MB), `esports-manager-arena-debug.apk` (23.5 MB).

Tests: every one of the 256 test classes passes (the other 47 of the 303 are measuring tools that only run on request). 266 of the then 302 ran on `eeb7aae`, 25 on `449fcc3`, 32 of the 36 longest on `5d0fb6e`: two of those failed, `NationsTest` with a real fault (a player who waited for a visa was left out of the national line-up) and `ui.TapAroundTest` with a walk that stood still; both are fixed and pass. On the final commit `628b429` itself ran again: all page tests, the 168 quicker classes, the Arena classes and eight of the longest (SaveTest, CountryCircuitTest, SeasonTest, IntegrityTest, MgmtTest, SeasonTurnTest, LeagueRulesTest, SubsTest). The full link check of all pages finds no name that cannot be tapped, in a new career and in one of January 2029. None of this ran on a phone (`docs/SESSIONS/2026-12-24-claude-code.md` → Tests run).

- **The search finds the amateur scene**: the national amateur leagues, the continents' amateur finals, the national cups (KeSPA Cup, Demacia
  Cup, …) and every amateur club. They were only reached through Events → Amateur; a made-up club was found only after its page had been
  opened once.
- **An amateur league that turned professional keeps its past.** Its amateur seasons were listed under the professional league's name (in
  Events → Amateur of an earlier year without their champion). They are the "… Amateur League" again, with champion, table and box scores,
  and the search finds them.
- A club's page no longer says "plays the … Amateur League" after the club has left it.
- A league that grew out of a country's amateur scene has a way to its amateur seasons in its History tab.
- Amateur clubs whose page nobody has opened yet show their own crest in the list of clubs you can run (it was a plain letter badge).
- A player's composite skills (Laning phase, Teamfighting, …) follow match by match while the page stays open. They could stay a point behind
  until the page was opened again, because comfort picks change them without touching an attribute. The same for the guns on a map's page
  on the day of a patch.
- “Chemistry” is one number everywhere: the squad page and the comparison of teams showed the drilled cohesion under that name (99 for a
  lineup whose chemistry the team page gave as 92). They now show the lineup's chemistry, the number matches use; what scrims and a settled
  roster build is called cohesion on the training, scrim and growth pages.
- A number is rounded the same way on every page: reputation, prestige, a coach's quality, aggression, comfort on a hero or map and the
  chemistry of a pair were cut off on some pages and rounded on others (reputation 98 on Home, 99 on the club's page).
- An amateur season that was under way when the app was updated: the champions' card names who played for them as soon as the box scores
  are worked out (it kept what it had read a moment earlier until the page was opened again). While a season is still being worked out the
  card no longer says that the deciding line-up is unavailable.
- A knockout whose rounds are of different lengths says so: "Bo1–5" for a national open cup (its first round is a single game, its final
  best of five), "Bo3–5" where only the final is longer. The page said "Bo3".
- A player who waits for a work visa at a new club abroad plays for their country meanwhile. They were named in the national squad and left
  out of its lineup, so somebody else played out of position (Belarus in April 2027: a bot laner at support).
- **A page's own words no longer open the page of a generated player who is called like one of them** ("Role metas" on the patch page opened a
  player called Role). 251 words that a made-up in-game name can be (club, play, roster, over, will, …) are never read as a name, and nobody
  new gets one. Real players keep their names and links.
- **In news, messages and posts the club behind a name tells who it is.** "ADC Viper (BLG)", "SUP Career (DK)" and "AWP 910 (THEM)" open the player
  although the name alone is a hero, a word or a number; "ROM Buzz (GP)" opens the Buzz of that club, no longer a better known namesake in another
  game; after "Coach of the Split" the coach comes before the player they once were. The club, or the national team ("TOP Zeus (KR)"), opens as well,
  also by a short tag or one that clubs of several games share. "(BOOM)" and "against BOOM" are the club, not the player called BOOM.
- **"VCT China 2027 Split 1 awards" opens that split**, no longer the league's latest one, and the leagues whose tag has two letters (RL, AL, CD)
  are links in the news as well ("relegated to CD", "RL playoffs: 4 → 6 teams"). A support called ON is no longer read as the club SUP.
- The clubs under "Teams in this story" stand apart: a badge touched the name of the club before it.
- Names that were cut off with "…" are whole: long hero names under a picture (the draft, the bans, the tier lists, a player's picks:
  "Nunu & Willump", "Outworld Destroyer"), club names in the transfer list, the history and the national cups, the names of the long
  qualifiers in the list of all competitions, the prices of Counter-Strike loadouts and a venue's name in a tile. They are a little smaller
  or go on a second line. The lines of small captions stand closer together.
- The composite skills on a team's page no longer say "-0.0", and one player of old rosters is spelled right (krol9ash).
- An organisation's page lists its teams game by game, the first team before its academy, and names each of its games once.
- The most played heroes on the patch page have their picture and open their page. A national open cup of a hero game says "a single game" for
  its first round, not "a single map".
- Long league names are whole in the list of events ("Wild Rift SEA Icon Series — Philippines & Indonesia 2027" stopped after "Philippines &"),
  and so are the heroes under "Strongest" and "Weakest" on the patch page ("Nunu & Willump").
- An award at a cup of December stands under the year the cup was played in, like the cup's trophy (it was listed a year later).
- An academy's page writes the day of its data like every other date ("3 Dec 2026", not "2026-12-03").
- In a watched match the opening card lies above the players' markers in the Original edition too, and the help texts under the map keep
  their distance from the screen's edge.
- The light theme is easy to read: links, rating numbers, wins and losses had colours made for the dark theme and were pale on white (about
  2 : 1); they have deep tones of their own now. The games' labels are a shade darker, so their white text stands out in both themes. On the
  2D map, which is dark in both themes, the objective timers, the kill feed and the teams keep the dark theme's colours, and the first team
  of a match (its blue side) is blue in both themes; in the light Arena edition it was teal.
- The player a message's title names is a link also when the name is a word or somebody better known has it too ("na is back: keep Hope?").
- In a watched match weapons, abilities and numbers are plain text: the rifle "Phantom" and the ability "Boom Bot" opened players of that
  name. The rune under a champion is written out ("Grasp of the U…").
- Arena edition: the text on mint buttons is dark everywhere, and a tile's caption stays on one line ("Potential (scouted)").
- The size of a save is given in MB ("28 MB", not "29027 KB").
- A number and its word agree everywhere: about forty texts wrote "1 titles", "1 comments", "1 steals" or "1 timeouts". The places of a national
  team are written "2nd", not "2.".

## Build: 25 Dec 2026 (commit `449fcc3`): amateur competition pages, real badges of past teams, the calendar year, OP heroes, run an amateur club

**This build crashes at every start; the third build of the day replaces it.**

Four APKs sent in the chat, signed with the same key as the builds of 23 and 24 Dec; they install over them. Version 0.2.0-native, code 2:

* `esports-manager-native.apk` (release, 10.3 MB) and `esports-manager-native-debug.apk` (24.3 MB): `dev.uem.em`.
* `esports-manager-arena.apk` (release, 10.2 MB) and `esports-manager-arena-debug.apk` (23.4 MB): `dev.uem.em.arena`.

Tests: 266 of the 302 test classes ran on `eeb7aae` and passed, and so did 22 classes that cover the commits after it on `449fcc3`; the 36 longest and the Arena set were still running when the build was sent.

- **Amateur competitions have real pages.** Every national amateur league, continental final and the World Amateur Finals opens like a
  professional competition, for every year: table, all results, box scores with map by map lines, statistics, best players, All-Pro teams
  and MVPs, champions by year. Their players and clubs have pages too. The matches are played again on demand from the season's stored
  scores and line-ups, so a save hardly grows. In a career that is already running, the seasons played before this build show their
  table and scores that fit it; who played was not recorded then, so they have no box scores.
- **Real badges for past teams**: 1,093 of 1,747 (it was 196), League of Legends 726, VALORANT 122, Counter-Strike 76, Dota 2 73, Mobile
  Legends 51, Wild Rift 30, Honor of Kings 15, and about 50 current clubs that had none. They load like all other logos and are part of
  Settings → Pictures. Dark logos stand on a light plate, wide ones are no longer cut off.
- **The season follows the calendar year.** Competitions still end in November, but nobody joins or leaves a club before New Year:
  contracts end on 31 December, everything moves on 1 January. Transfer windows: 1 January to the day before the league's first match,
  and all of June. Terms for the new year can be agreed before.
- **OP heroes**: a tier above S for the few pick-or-ban heroes of a patch. About a third of the patches have none, most have one or two,
  a rare one has four or more. They often become the heart of the meta, and nine in ten are nerfed in the next bigger patch.
- **Scrims test more**: a club plays its own strategy in about 45 % of the games (it was 78 %) and tries every other one on a patch; about 30
  different partners in half a year (it was 19), and not the next opponent. Partners are of the line-up's own strength: they were chosen by
  Elo, so second teams with a good record in their own league met much better clubs (T1's Wild Rift academy lost 73 of 90 practice games).
- **The patch page names the overpowered heroes** with how often they were picked or banned (and says why even one that is always
  taken is missing from many games of a Fearless series), writes objective changes as what they are (respawn times in minutes,
  rewards), and a strategy's strength as "10 % stronger than usual" (it said "+1.1"). The abilities of a new hero no longer link to
  players who happen to have the same name.
- **League's best KDAs belong to mids and bot carries**: in some careers junglers and top laners took 15 of the first 20 places,
  because junglers died as rarely as the carries. They now die a little more, mid and bot carry a little less, as in pro seasons.
- **Deals signed in December start with the new season**: a sponsor or content creator for one season stays through the next year
  instead of leaving after three weeks.
- **Every club page shows the lineup of today**: coaches looked at a lineup again only before the next match. Until then a page could
  show an empty place, or a support as the mid laner ahead of the mid signed for it, and the club weaker than it is (161 of 376
  League of Legends clubs in one July). Now they do it on the day a roster changes or a player is fit again; yours at once. The roster
  itself is compared, so loans, trades and an amateur club's new players count too, and an older career is right as soon as it is opened.
- **The date stays readable in the top bar** when a match is due: on pages with a back button "MATCH TOMORROW" pushed it out. The
  label gets shorter where there is no room, and at last the date itself turns gold.
- **A call-up from the academy ends by itself**: when the regular is back and you do not decide within two weeks, the player goes back
  to the academy (unless the coach has them in the lineup). They used to stay for good, and a support ended up as the top laner.
- **An amateur club you run** gets what professional clubs get: notes on how the last defeat against an opponent came about, and a
  valuation every season.
- **A new career starts with an empty transfer list**: the second teams filled on its first day no longer count as about 1,000 moves.
- **1 January is shorter**: the calendar, the league rules and the contracts are worked through in small parts: they were the day's
  three longest pauses (0.24, 0.21 and 0.18 s on the test machine; a phone takes two to three times as long). So are the university
  clubs' new students on 2 January (0.16 s).
- **Playing time is measured in games**: a player's games were compared with the club's series ("30 of 12 games"), so a substitute who
  played one game in three developed like a regular, and hardly anybody counted as sitting on the bench.
- **A club that drops to the amateur leagues closes its academy.** Clubs run by the game went on paying a second team that played nowhere
  (28 after two seasons), and one signed the same player twice on 1 January. Your own academy stays, and you can now close it yourself on
  the Squad page: its players and staff leave, you pay half of what is left of their contracts, and it can be founded again later.
- **Small corrections on the match preview and the player page**: win chances add up to 100 %, recent form reads from the oldest to the
  newest match everywhere, an input proficiency is the same number on both tabs, followers have thousands separators, a contract's
  last season says "this season only", and texts between cards no longer touch the screen's edge.
- **Nothing cut off in match lists**: "Group A · roun" is "Group A, round 3" on two lines, and an organisation's trophy cabinet can show
  every trophy (it stopped at 30).
- **Tidier team pages**: tiles of one height in even rows, a national team without a squad says when it is named instead of showing a
  strength and wages of nobody, cup results read from the club's own side, and called-up players keep their label. The home page
  shows your clubs' open cups during the winter break, and the market says who can sign before 1 January. An all-star or select team
  says who would be named today (it said "an amateur would be called up" at every position). A club that drops to the amateur
  leagues pays its head coach and nobody else: its page went on showing the old payroll, and rival clubs kept a professional staff.
  A university's history shows its record of the year (it said 0-0).
- **An amateur club's page lists its matches** in every season it played, each with its box score (tab "Schedule & Results"; clubs
  without a full team had no such tab).
- **Your schedule knows the cup match from the draw on**, and a cup that has only been drawn says "starts 10 Dec" instead of
  "in progress". In January, a club's page shows last season's matches until the new season has begun (the list was empty).
- **Nations are links**: a flag or country on a player's, coach's or club's page opens the national team.
- **An amateur's page names the club they play for** (it only said "Free agent"), and an amateur club no longer lists its own players as
  former ones. A national team's staff tab shows the coaches named with its last squad.
- **League photos appear much faster**: each one was a file of about 400 KB, so a team page loaded several megabytes before it was complete.
  The app now asks for a small copy (about 10 KB) and takes the original only if that fails. All pictures together are a few hundred
  MB for the offline download instead of a few GB. The download takes about a quarter of an hour: the free picture service blocks a phone
  for an hour when it asks for more than 2,500 new pictures in ten minutes, so the app spaces them and says when some are left.
- **Pictures downloaded inside a career show without internet**: "My games" and "All seven games" (Settings → Pictures offline) stored
  VALORANT's pictures under an address no page looks for. They also bring the items, weapons and badges of past teams now.
- **A season played again from an older save keeps its own story**: the saves of a career share their files, so after going back and
  playing a season differently, the later save would have shown the other version's amateur results. A season's page now checks its
  file against the career's own records first; if they differ it shows the career's table, with scores that fit it.
- **Past rosters tell New Year's departures from the season's**: players whose contracts ended on 31 December stand under "Left before
  the season", not under "Left during the season".
- **An amateur league says when it cannot turn professional**: South Korea's page counted "seasons at 58+ · 0 of 2" although the LCK
  already is the country's league. It names that league now.
- **Small corrections**: a player whose contract ended is a "free agent" in the transfer history, not "released"; the development tab
  no longer rounds a player's age up; Settings → AI pictures shows "Draw all" once and points to the key field in the right direction.
- **Compare lists the best-known first** and says who each one is (game, position, club), so namesakes can be told apart; it listed the
  40 oldest records of the game by name only. Brazil's second division "CD" is a link on the competition pages too, and clubs with a tag
  of two letters ("AL") on every line of a match page.
- **Words are words again**: "Magic" items, "Flash assists", "Hall of Fame" (also a club of the past), "Moves in the save", an "Elite head
  coach", Dota 2's side "Dire" or the job "Scout" (now "Talent scout") opened the pages of people and clubs with those names. All fixed
  sentences of the app were read against the names of a new career, and a test repeats that with every change. The Rift Herald "spawns once, at 15:00, and leaves at 19:54" (it said "respawns every 99:00"), and respawn times are those of the
  current patch. A map's sites are listed A, B, C.
- **Amateur clubs always field a full line-up**: one that loses players to professional clubs during the year signs others within a week. It
  played on with four until December (3 to 16 clubs of 1,400 a game).
- **First blood comes at believable times.** In matches nobody watched, one game in ten (a quarter in Mobile Legends) had it at exactly 1:00,
  and in Dota 2 it came after seven minutes on average; professional matches have it after about two, and now these do, earlier the more
  kills a game has, and never so late that all of them would have to come at the very end.
- **The first objective is the one that comes first.** The same matches named any objective of the game: a Lord or a Baron could be the "first
  objective" minutes before it appears on the map, after the other team's Turtle or drake. Now it is the kind that is there first, never before
  its time, and the winner has it as often as in matches played in full.
- **Season previews no longer bury the news.** When the splits begin, dozens of leagues publish their "Season expectations" on the same day.
  Home shows them as one entry, your own league's ("and 38 other leagues"); the social feed has your leagues' and each game's leading one.
- **The top of the solo queue ladder is no tie**: the best four players of a game shared the ladder's last point (1215 LP). The last points are
  the hardest now, and a better player stands higher.
- **The KeSPA Cup and the Demacia Cup show their real winners** from before the save on their page: ten Korean and fifteen Chinese editions
  with the finalists, the line-ups and the MVP where the records name one. A career that began after the cups of its first December no
  longer has an empty card "2026 · none played".
- **Events named after a city are played there**: New York "won the bid" to host VALORANT Champions Austin 2027. Seoul, Valencia and Austin
  are set, also for such an event still to come in a running career. The host cities of a season (some fifteen on one day) are one entry of
  the news, your own game's biggest event first.
- **Real careers read right**: "At the club since" gives the month a real player came (T1's Keria: Nov 2020, it was a random day); a coach
  who was in charge only for a time is "Coaching staff, head coach in 2023 and 2026"; a cup of December stands among the titles of the year
  it was played in.
- **A new career's market shows line-up synergy from its first day**; it was empty until the next first of the month.
- **Phones in other languages** show the game as it is: numbers stay English beside the English words ("7.8", "1,250"; a German phone wrote "7,8"
  and "1.250"), and an Arabic or Hebrew phone no longer mirrors the pages, which put the "2" of a "2 – 1" beside the loser.
- **Win rates are rounded**, not cut off (14 of 18 is 78 %, it said 77), and small sums keep a decimal: the prizes of an amateur league were
  "$1K, $1K, $966", now "$1.4K, $1.2K, $966".
- **An event that has not begun** shows how many teams it will have (or had last time) instead of "Teams 0", and the prize of every place.
- **Match titles are never cut off** ("MOUZ vs F…" beside the Continue button takes a second line or a smaller size), and callout names on a map
  no longer lie on top of each other.
- **The board's page**: the events and clubs of its reactions open their pages, and it says how your contract is really renewed (two more
  seasons unless you are dismissed; it named a confidence of 40 that nobody asked for).
- **More small corrections**: "the Philippines" and other countries with their article inside sentences, "Heroes played" on an amateur's page,
  "1 final" and "1 club pays"; the positions "SUP" and "DRG" in tables opened clubs with those tags, and the names of heroes and maps the pages of players and clubs called so
  ("Anubis", "Map 1 — Summit"); fans are "1.71M" (it said "1712K"); the board's confidence differed by one between Home and its page; players released when their club dropped out on 1 January were booked under the season before.
- **Choose your organisation** lists every game of an organisation with its leagues and the number of its second teams (labels were cut off, and
  "development (academy)" stood there several times).
- **The start page** names the day of the real rosters (3 December 2026; it still said 20 November).
- **A national amateur league that is over** names its champion in the list of leagues (it said "leader … (round 18)"), an award or trophy of
  a December cup stands under the year it was won in, long competition names are no longer cut off in the news and among a player's national
  team appearances, and rule changes are written without their internal codes ("[wildrift-2028-L17]").
- **A name with a percent sign** ("100% Gaming", typed in the editor or imported from a sheet) could stop every page that says a number about
  the club, player or competition: it is stored with a wide "％" now, which looks the same and breaks nothing.
- **An amateur called "Bo5"** turned every "Bo5" (best of five) on their league's page into a link; a taken name no longer gets a number that
  makes a word of the game.
- **The history of an amateur league** links to each year's own page; the MVP of a year you have not opened yet is named there.
- **The playbook's reminder** says who was "strongest against you last time" (it said "Last loss to this opponent: Sett", as if Sett were the opponent).
- **Honours show the year a cup was played in**: the KeSPA Cup of December 2025 stood under 2026. The page of all open cups shows the
  season you opened, also before its draw.
- **205 League players had a dark silhouette for a photo** (some of them an invisible one). They have a drawn face now, like everybody without
  a photo. Five teams wore the League of Legends site's own icon: two have their real badge now, three a crest of the game.
- **A photo or logo that could not be loaded** (no signal for a moment, a busy server) is asked for again after 3, 12 and 40 seconds. It
  stayed away until the list was opened again, or until the player's page had loaded it.
- **Player pictures** in amateur lists are there at once and stay the same on the player's page; an amateur roster looks like a
  professional one, and the amateur club page's button, headings and empty cards are put right.
- **Run an amateur club.** A new career (and the job offers) has "Amateur clubs": SK Telecom T1, Moscow Five or a club of your
  home town. Its league is played for real every Monday from February to June, players join on agreements at any time of the year, and
  the way up goes through the country's league, the Amateur Championship and a promotion series to the top league and the
  world championship. Clubs that finish last go down again, yours too, and the board has an opinion about both.
- **Amateur clubs have the supporters and money of amateur clubs**: 117 real teams of the past kept those of a professional club (up to
  570,000 supporters and $2.9M), an easy start for whoever took one over. Running careers are put right once; clubs that played
  professionally in your career keep theirs. The Squad page no longer promises such a club's academy a place in a professional league.
- **Schedule → All teams of a game:** the calendar shows how many matches each day has (it said "WWW" on every day).
- **New leagues join running careers** once, at the next season change: the national and regional leagues of 23 Dec with their
  clubs and players.
- **Lineup fit.** The transfer list, scouting results, shortlists and planner can be sorted by what a player would do for your
  lineup's synergy, and say which missing skill they bring. A player's page shows it for your team.
- **Rival clubs sign for synergy**: they look for the skill nobody in their lineup covers, and the news says so.
- **National open cups** in December: every country with professional clubs has a knockout cup where its amateur clubs meet them
  (KeSPA Cup, Demacia Cup, 220 more), with prize money, upsets and past winners. If a club of yours takes part, you play it like any
  other event. Every cup has the page of any other competition for each year: bracket, matches with box scores, statistics, places,
  MVP and All-Pro teams.
- **Synergy counts for what it says**: a lineup is measured against what lineups usually have, about one real gap each.
- **Real clubs have their true home**: about 45 had a random country (Fnatic, G2, NAVI, Vitality, the Arabian League's clubs).
  Running careers are corrected once.
- **Clubs that only share a name are separate organisations**: Dota 2's Team Nemesis and Counter-Strike's Nemesis, Brazil's Legacy and
  Australia's Legacy Esports, two Echos, two Rebels, two Fox Gamings and others had one page together. Existing careers are corrected
  once (your own organisation stays as it is). In new careers the Dota 2 teams Team Resilience (China) and Team Nemesis (Philippines)
  play in the leagues of their own region instead of Europe's.
- **No more 800 creeps in a game**: a laner alone on the map in a very long game could reach 15 a minute; far above the best
  professional rate, last hits now get much rarer.
- **No more long freezes** (from the owner's performance log of 24 Dec): the season's end re-read every stored box score on the
  screen's own thread (9.5 seconds on the Find N5), and Mondays held the screen for up to 1.2 seconds. Long days now run in small
  parts that let the screen draw; the longest is 0.08 s on the build machine, where it was over a second. The spring months
  take 40 % less work on the main thread. Careers play on exactly as before (compared day by day on four careers). The
  performance log names every step that held the screen.

## Build: 24 Dec 2026 (commit `39f13cd`): teams of the past, varied scrims, blind pick, coach pages, new skin rules

Four APKs sent in the chat, signed with the same key as the build of 23 Dec; they install over it and over the interim
build of 22 Dec. Version 0.2.0-native, code 2:

* `esports-manager-native.apk` (release, 10.1 MB) and `esports-manager-native-debug.apk` (24.0 MB): `dev.uem.em`.
* `esports-manager-arena.apk` (release, 9.9 MB) and `esports-manager-arena-debug.apk` (23.1 MB): `dev.uem.em.arena`.

Tests: all 269 test classes (476 tests) pass. 254 of them ran on this commit (one screen test ran out of its 30 seconds while
four test processes shared the machine and passed twice when run again), the 15 longest season simulations on `2847930`, whose
code differs only in the live-match screens, a guard against signing a creator twice and one step in the creation of a new
career. The Arena edition's 38 screen-test classes, the timing tests, a career of 400 days with 448 MB of memory (at most
167 MB needed, at most 418 MB in use right after a day), careers of the builds of 17 and 22 Dec and of the first build
of 23 Dec played on for 400 days, and the link check of a career in all seven games passed. Nothing was run on a phone.
Details: `docs/SESSIONS/2026-12-23-claude-code.md`.

23 Dec 2026 · what the owner asked for:

- **Teams of the past play again.** 1,747 real teams that disbanded, sold their place or changed their name start in the
  amateur leagues of their home countries before any made-up club: League of Legends 1,324, VALORANT 128, Counter-Strike
  83, Dota 2 82, Mobile Legends 72, Wild Rift 30, Honor of Kings 28. A team and what it became are two teams (SKT T1 beside T1, Samsung Galaxy
  beside Gen.G) that name each other on their pages. Their players and staff are generated. Countries with many clubs play
  in divisions of up to ten clubs, two up and two down each season; when a scene turns professional its eight leading
  clubs go up. 500 names of the data stay out: second teams, spellings and sponsor names of a club that is there already,
  women's and national teams. Teams without a logo in the data show a generated crest. New careers start with them. A
  career that is already running gets them too: at once if it has no amateur leagues yet, else between two seasons. The
  best known of them start in the first division, made-up clubs play below them, and last season's champion keeps its place.
- **They take the made-up clubs' places in professional leagues, too.** Where a professional league had clubs that never
  existed, a real team of the past from that part of the world plays there instead: in a new career 59 of Dota 2's 100
  league places, 31 of Mobile Legends' 77, 26 of Wild Rift's 73, 22 of Honor of Kings' 74, 21 each in League of Legends and
  VALORANT, 5 in Counter-Strike. In a running career the made-up clubs hand their places over once, between two seasons
  (best at the season change on 22 November): players, staff, second team and finances stay with the place, the old club
  keeps its page, trophies and results, and the news lists every hand-over. Your own club and clubs you follow are left
  alone (after "Follow all" they sell as well, and you follow the new ones). In a new career a club of today can have an old
  team again: T1 its Wild Rift team of 2022, behind its League and VALORANT teams. Made-up clubs remain where no real team is known (Honor of Kings outside China and Korea, parts of Mobile Legends).
- **Every hero stands in every position's tier list**, most of them in the new tier **Unplayable**. A hero's own positions
  stay on its page, but they no longer lock it: a patch or a new role meta can open another position for a while (about
  five are open at a time in each game) and close it again, and the patch notes and the hero's sheet say so. Teams pick
  what is playable: measured over 960 picks a game, 8.6 % of the picks in Mobile Legends, 10 % in Honor of Kings, 6 % in
  League of Legends, 4 % in Wild Rift and 0.8 % in Dota 2 (whose heroes already fit several positions) were off their
  usual position, 0.3 % in VALORANT. A hero in a position it cannot play is up to 16 % weaker; you can still pick it.
- **Scrims try things out.** The favourite was picked in three of four scrim games and a position saw six or seven
  different champions in 36 games; now it is one game in five and about 17 champions (VALORANT: 7 agents instead of 4).
  Nobody plays a champion twice in a block, coaches prepare the next opponents and the strong picks of the patch, and
  about a quarter of the picks are tests: something outside the player's usual pool or a new playing style. Tests have a
  gold frame, and a table shows what each position practised. Results are as close as in
  official games now (top teams won 31 of 36 practice games). A week of scrims takes no longer to simulate.
- **Blind pick is a draft rule** in all five MOBAs: no bans, both teams choose without seeing the other's picks, and the
  same champion can play on both sides. Choose it as the draft rule of a custom competition, or for a kind of event in
  Tier lists → Draft rules (events that have started keep their rule). A big patch can bring it in, too, like Fearless.
- **The amateur page opens at once and scrolls without jumping.** Its table of 243 countries was one block that was built
  in full before anything showed, and lost its content while you scrolled. Now only the rows on screen are drawn, national
  leagues and cups have a tab each, and pages load while the game saves. The other long tables got the same treatment:
  Statistics, the player statistics of a competition, World rankings (whose "Show all" built hundreds of clubs at once), the
  Teams directory, World (countries, global rankings, organisations), the GOAT lists, the Halls of Fame, retired players,
  transfer history and the ledger. They show every row now instead of the first 150 or 300 and keep your sorting.
- **Home, the schedule, team pages and Development circuits no longer read every series of the save each time they are
  drawn.** Development circuits stood still for half a second in a career of six seasons, and Home did more work for every
  club you follow. "Following" on Home lists the dozen clubs that play next, with a link to all their matches. A club's
  History, Past rosters and Training & scrims tabs were one block each, too; they show their first cards at once now, and
  Past rosters lists every real year instead of the last six.
- **Championship skins are never the same twice**: no two players of a champion choose one hero, and nobody takes a hero
  they already have a skin for while another they play is free. kt Rolster's two Smolder skins of 2034 become two
  different ones; the better player keeps theirs.
- **MVP skins follow the same rules**: the final's MVP skin is none of the champions' skins; the event's MVP may share one
  only when they play for another team. A hero a player already has a skin for is their last choice here, too. Skins a
  career already has are corrected when it is opened: a Worlds MVP among the champions who had a teammate's hero (Shanks
  with Tarzan's Ekko at Worlds 2028) gets another one, and the names and sales stay.
- **Coach pages like player pages.** Every job shows its years. New tabs: Career (jobs before and during the save), Record
  (win rate by season, by club, by kind of event and series length, best and worst runs, opponents), Style of play (what
  their teams draft and how they play, from the statistics of their matches), Ratings by year, Honours, and Playing career for
  former players. Win rates count the series of this save. Ratings of earlier seasons are worked out from
  the changes since ("≈", off by less than one point on average); from now on every season's are recorded.
- **Less memory.** The game's big tables (hero abilities, rosters of the past) stay packed until a page needs an entry, and
  players' attributes take half the room: a career with all seven games needs 181 MB instead of 219 MB after two seasons
  and 238 MB instead of 290 MB after six (18 % less). Nothing of a career's history is deleted.

Found while testing:

- **Squad → Tactics and Squad → Training show all their settings again.** Since 21 November the playstyle and aggression
  settings lay under the champion pools, and the training focus, intensity, scrims a week and solo queue practice under
  the players' table: your own team's settings could be neither seen nor changed there. The page check now also fails when
  texts lie over each other, and found one more: "Club at a glance" on Home was printed over its first row of tiles.
- **An unfinished Counter-Strike series can be resumed.** "Resume" closed the app: without a draft the next map starts as
  soon as the series opens, before the live match was ready for it. Another live match could not be started either until
  the day had been played. The builds before this one have the fault; there, simulate the day and the coaches finish it.
- **Back in a live match asks before it leaves.** From a match started on Home it closed the whole app. "Leave" goes back to
  the page you came from, and the series waits on Home.
- **A hurried second tap in a live match does no harm.** Playing a game keeps the app busy for a moment; a second tap on
  "Start game", "Next game", "Resume" or the last map of the veto made meanwhile could play a game nobody saw or pass
  over a map. The same tactical timeout or coach call twice at once counts once now, and a double tap on a contract offer
  no longer extends the new contract.
- The buttons for tactical timeouts and coach calls no longer show up in old replays after a match you coached live.
- Rosters and statistics of earlier seasons show the position a player had in that game: someone who had moved to another
  game since stood there as a top laner.
- **Play-ins and qualifiers are no titles**: Score's page counted "LCK 2026 Season Play-In" as one. They stay in the list of
  honours, but not among a player's, a coach's or a club's titles.
- **Positions of the past are right**: rosters before the save showed Score as a bot laner at kt Rolster, Perkz as a second
  mid laner in G2's 2019 team and Uzi as a jungler in 2018, and named no position for about 420 players. Corrected in the
  data, so it holds for careers that are already running.
- With clubs level on points at the end of an amateur season, the wrong one could go up.
- A club's Past rosters tab, left open while days are played, counts the season's latest games as soon as they stop; it
  could stay a few games behind. A new check plays days with every page and tab open and compares it with the same page
  opened again. For this to hold, every build compiles all files again (`kotlin.incremental=false`): when only the changed
  files are compiled, tables on an open page can keep old numbers.
- Mobile Legends, Honor of Kings and Dota 2 have heroes in the draft rules, not champions; "1 day(s)" and its like are gone.
- Long event names fit the top bar: "League of Legends World Championship 2028" ended in "…" there and is now shortened to
  "LoL World Championship 2028"; the page's heading keeps the whole name.
- World rankings has a club's points beside its name (they were off the screen on a phone), and "Most trophies" in the
  records counts titles of top leagues and internationals, not amateur, academy and second-division cups.
  Community cups count a fifth in the ranking: clubs that had won a few of them stood above clubs of the LPL. A followed
  team's last result on Home gives its own score first ("L 1-3", not "L 3-1").
- Home names as a team's next event, and on its road, only events the team can still reach: T1's VALORANT team was told of
  VCT China's open qualifier, and an event whose places had gone to others still said "Can qualify".
- History → Champions by season showed an empty card in a career's first weeks, when only lower competitions were over.
- **A new professional scene has its community cups and University League from its first season.** They were planned but
  called off, because the new league had no community clubs or universities until a year later.
- Made-up players are no longer called like a word the game itself uses ("Live", "Plan"), which made sentences link to them.
- **Saudi clubs counted as South Asian** (both are "SA" in the data) when leagues were filled and seeds given out; Namibia
  and North America shared "NA" the same way.
- More names can be tapped: headlines of the news, teams in a player's season tables, event names over the seed tables,
  legends of the rating charts, former clubs in records under the name they had then, club tags such as "DK" or "HLE" in
  the coach rankings, on staff, prospect and match pages. And fewer words open a player by
  mistake: "Score", "Drop", "MVP" and other ordinary words are words again.

## Build: 23 Dec 2026 (commit `4d0d7a0`): the impossible scores fixed, more professional leagues, amateur leagues, new rating scale, two editions

Four APKs sent in the chat, signed with the same key as the interim build (certificate SHA-256 `67:4C:13:9A:…:EC:C1`, checked
on all four). They install over the interim build of 22 Dec; over the builds up to 17 Dec only after export and
uninstall (see the interim build below). Version 0.2.0-native, code 2:

* `esports-manager-native.apk` (release, 9.9 MB) and `esports-manager-native-debug.apk` (23.3 MB): `dev.uem.em`.
* `esports-manager-arena.apk` (release, 9.8 MB) and `esports-manager-arena-debug.apk` (22.5 MB): `dev.uem.em.arena`.

Tests on this code: all 259 test classes (436 tests); three failed for reasons in the tests and pass alone. The Arena
edition's 33 screen-test classes, the timing tests, a career of 400 days with 448 MB of memory (at most 210 MB needed, at
most 421 MB in use right after a day) and careers of the builds of 17 and 22 Dec played on for 400 days passed. Nothing
was run on a phone. Details: `docs/SESSIONS/2026-12-22-claude-code.md`.

23 Dec 2026 · the first of the owner's new requests (the rest follows in the next build):

- **Champions with their rosters after the save started, too.** The History tab of every league and competition lists each
  season's (and split's) champion with the players and coaches who won, the runner-up and both MVPs, in the layout of
  the years before the save.
- **A tap on the Events page opens the split**, not the club.
- **Merged leagues leave the Events page** of the years after the merger; search, the directory ("Former leagues") and
  the years they played still have them. The University League that stopped after a few seasons belonged to such a merged
  league. Every top league of all seven games now has a University League, no longer only two regions.
- **Championship skins stand in the order of positions**, and the MVP of the world final and the MVP of the whole event
  get skins of their own category.
- **Massu's lost picture was a bug**: a real player who changed games was looked up under the new game and lost the photo.
  Every real player keeps their photo now, also in careers where it had gone.
- The social feed of a long career opens in about a tenth of a second (before 1–2.6 s): it had searched the whole
  transfer archive for every post. A real coach the data places nowhere starts as a free agent, not at a club they never
  coached.

22 Dec 2026 · what the owner reported in the evening:

- **46 deaths, 42 kills and 70-minute games fixed.** Three causes: a hero whose death timer ran out counted as alive where
  they had died, with no health, until their own turn, so an enemy standing there killed them again and again; the winning
  team chased into the enemy fountain instead of hitting the core; two even LoL teams could wait at Baron until the time
  cap. In 28,740 games after the fix nobody was killed again on respawn (before 8–13 % of all deaths), no game reached the
  cap, and the most deaths of a player were 14 in LoL and 19 in Dota 2. Box scores already saved keep their numbers.
- **Creep scores within reach.** The quick simulation could give a player 856 creeps in 39 minutes (22 a minute); now at
  most about 13 a minute in LoL, 1,168-creep supports are gone (at most 4 a minute).
- **Supports die like in real games.** League and Wild Rift supports now stand in front of their carries; they were
  covered like a carry, died least of all and filled 18 of the first 20 places by KDA. Over a League season the first
  twenty are now mixed (support 4, jungle 7, mid 5, bot 3, top 1).
- **Every award shows the player's club** at the time: Finals MVP, stage MVPs, Play of the event, All-Pro teams, split
  and season awards, series MVPs.
- **Three All-Pro teams for every competition**, like the league split awards. Competitions of an existing career that
  were awarded with one team get their second and third from the stored statistics.
- **More professional leagues.** Every region of the world has a professional league in every game. Real national
  leagues with their real rosters: LoL's LFL, Liga Española, Prime League, Rift Legends, TCL, Arabian League, NACL, Liga
  Regional Norte, Circuito Desafiante and Liga Regional Sur; fifteen VALORANT Challengers leagues; ten regional
  Counter-Strike leagues from Valve's standings. Generated leagues, labelled fictional, where no permitted source lists
  one (Africa, Southeast and South Asia, Oceania and others). They feed the top leagues by promotion, a Regional Masters
  decides who goes up where a top league has four or more leagues below it, and LoL's EMEA leagues meet in the EMEA
  Masters. These leagues exist in **new careers**; an existing career gets new ones when its amateur scenes turn
  professional.
- **No team plays twice on one day**: a match that clashes with a more important one moves, and its manager is told.
- **A relegated club goes to its home region's league**, not to whichever lower league came first.

Found while checking these pages:

- **Real Counter-Strike positions**: the roster source lists none, so s1mple was a support and ZywOo a lurker. 168
  well-known players now have their own position (every leading club's AWPer); their data card says the position is
  commonly known, not verified. New careers only.
- **Awards by level of play**: with the new national leagues a second-division player could win a game's Season MVP.
  Season awards count games for top-league clubs and national teams; lower leagues' and academies' own awards count
  0.35 and 0.2 of a top league's in the GOAT and Hall of Fame points.
- **Stats hub: a Level choice** (Top leagues, Second tier, Academies, All levels), so the leaderboards are not filled by
  weaker leagues.
- **Amateur clubs are named after their towns** ("Busan Falcons" instead of "KR Falcons"), and no two clubs of a game
  share a name.
- Region standings use each game's own event names (Major I, Masters, KIC …), and the events page and Region standings
  show the same number of world championship places.
- Texts that were cut off are whole: titles in the top bar, tile labels, long league names. Dates no longer link to
  players called Mar, May or Jun, "Harbour Falcons" no longer links to the Falcons, and "1 season" is not "1 seasons".
- **Ordinary words are no longer links.** "They", "Career", "Watch", "beat", heroes ("on Viktor"), maps ("(Mirage)"),
  places and sponsors opened the page of a player who happened to have that name; in one career's news 7,200 times.
  Coaches and staff named in a text now open their page, and new generated players are never called like a word of the game.
- **Every club has its own name**: the Philippine clubs of ONIC and Team Liquid are ONIC PH and Team Liquid PH (also in
  existing careers), and generated clubs no longer share a word ("Ghost Gaming" beside "Team Ghost"). Team Spire's short
  name is SPIRE, not TEAM.
- An academy no longer shows its first team's old titles; drawn league crests read LCK, not LCKS; the Divisions tile counts
  first teams ("LoL, Valorant + 2 second teams").
- Careers made with the builds of 17 and 22 Dec were loaded and played on for up to 400 days in this version: every
  recorded result, award and trophy stayed as it was.
- A scouted potential range never starts below the ability already shown; the unread count no longer hides the More icon.
- **Promotion playoffs and survival series are played** where a rule change announced them and the top league has four
  or more leagues below it (the round robin was played instead).
- In a long career every page of every game was opened and read: the player names on the Tactics page, the leagues in
  award titles ("VCT Pacific Player of the Year"), a team's past leagues and events, the event of a past squad selection
  and the leagues in rule changes are links now; "Swiss Stage" no longer opens a coach called Swiss.
- **Less stutter while the game simulates**: the list of names behind the links was rebuilt from scratch on about one
  simulated day in four (0.1–0.4 s each time in a long career); it is now built once while the career loads and only
  follows new players.
- Texts read right with a single item ("1 win", "1 title as head coach", "+1 place", no longer "1 wins"), record news
  names the game instead of its internal id, the season review says so when a team played no event, and the tactics page
  of an academy without players no longer shows "NaN".

22 Dec 2026 · the rest of the owner's requests of that day:

- **Amateur leagues** in every nation and game (five or more clubs each), with six continental finals and a World Amateur
  Finals; Events has a Pro / Amateur choice for each game. Scenes grow, fold, turn professional and turn amateur again
  by following, money, prestige and results, with news and social posts.
- **Ratings on a Basketball-GM-like scale** (85+ generational, 75–84 MVP, 65–74 All-Star, 55–64 starter, 45–54 role
  player), for ability, potential and attributes, and no more inflation: players rated 90+ on the internal scale went
  from 11 to 91 in three seasons before, now 11 to 14.
- **Lineup synergy**: composite skills (laning, teamfighting, objectives, macro …) lift lineups that cover them all and
  hold back lineups with holes, by at most 3 %.
- **Every new career generates different people**: no generated player is the same in two careers.
- The rating and MVP calibration no longer overshoots with many games a day (LoL supports had 28 % of the series MVPs,
  now 19–21 % for every position).
- Made-up worlds start with star players too.

## Interim build: 22 Dec 2026 (commit `79d4e1d`): Codex's 22 Dec work merged, the first of the owner's 22 Dec requests, two editions, new signing key

Four APKs sent in the chat, signed with the **new key** (certificate SHA-256 `67:4C:13:9A:…:EC:C1`, `docs/BUILD_AND_TEST.md` →
Signing), checked on all four. The key of the earlier builds was lost with an old cloud container, so these builds do not
install over the earlier ones: the owner exports every career (Settings → Back up this career → Export save…),
uninstalls both apps, installs these and imports the careers (title screen → Import a save). The owner keeps a copy of the
new keystore file, sent once in the chat. Version 0.2.0-native, code 2:

* `esports-manager-native.apk` (release, 9.7 MB) and `esports-manager-native-debug.apk` (23.0 MB): `dev.uem.em`.
* `esports-manager-arena.apk` (release, 9.6 MB) and `esports-manager-arena-debug.apk` (22.2 MB): `dev.uem.em.arena`.

Tests: the full unit suite on the merge of `codex/next-features` (`085c0ef`, original edition, `UEM_LINKS=1`): 245
classes, 410 tests, 28 skipped (opt-in probes), **no failures** (86 min). The batch below on top of it: 16 targeted test
classes on the same app code (25 tests, `UEM_LINKS=1`) all passed: SeasonTest, FormatsTest, SplitAwardsTest,
WorldPlayInTest, NationsTest, FormatTimingTest, CoefficientsTest, SeatsTest, PlayoffSeedingTest, PlaysTest,
NationalHistoryTest, SmallNationSquadTest, RegionReportTest and the screen tests LinkAuditTest (0 names that cannot be
tapped, 0 squeezed labels), ScreenshotTest and NationalPagesTest. PlaysTest needed a fix to the test itself and was
re-run with PlayoffSeedingTest on `79d4e1d`. The Arena edition was built but not tested on its own for this interim
build (it has the same game code). No GitHub release (this session type may not create one; `docs/BUILD_AND_TEST.md` →
Releases).

22 Dec 2026 · the owner's requests, first part:

- **Playoff seeding after groups.** Knockouts drawn from groups pair each group winner with a runner-up of another group:
  no first-round match between teams of the same group, and no two group winners in the first round (First Stand's
  semi-finals were KC v FURIA and T1 v BLG from the same groups). Every game and format with groups.
- **Two-year league coefficients** (UEFA style) share out every international event's places before each season —
  First Stand, MSI, the world championship and the other games' equivalents. Points per team sent: series and games
  won, play-ins survived, stages reached and final placings, weighted by the event; the coefficient is the last two
  seasons'. Places go by D'Hondt within the event's size and caps, every league at least one where there are enough,
  the most and the fewest at most three apart, so similar leagues get the same number (for example the top three on
  three each, or four, four, two, two, two, one). News, social media and the Rule changes tab announce changes. Region
  standings show each league's coefficient and its places at every event (this season and as next season stands);
  Events shows the places for the chosen game and season.
- **Play of the Split** with the other individual split awards, and an **All-Pro team** for every competition.
- **Long names fit their tiles** (the text shrinks instead of being cut, e.g. "ShowMaker" in the Play-In MVP tile).
- **Champions by season** has a Year dropdown instead of one long list.
- A competition's **Teams** page lists teams by league or region and by their qualifying place or final position.
- **Small nations' past squad selections** are kept (Singapore's League of Legends team showed only one 2027 entry and
  no Year dropdown; the past rosters were right).
- **Specialities** on the player page's Attributes tab: composite skills built from the attributes (MOBAs: laning
  phase, teamfighting, objective control, late-game macro, skirmishing, enabling; shooters: firepower, entry, utility,
  clutch, shot-calling, discipline) against what players of the same position usually have.
- Generated fill-in players now differ from career to career (they used the team's name as their only seed).
- Dota 2: wild cards come after each region's direct places.
- Leftover temporary history files from a crash are removed when a career loads.
- Reference notes for a Teamfight-Manager-style 2D engine from GridAutoBattler and the uploaded repositories
  (`docs/LONG_TERM_VISION.md`); no engine change yet.
- Fixed in testing: the new playoff seeding searched every arrangement of a big knockout drawn from many groups (a
  format review that made one froze the season, found by `FormatTimingTest`); it now improves the draw by swaps and
  takes milliseconds (`PlayoffSeedingTest.bigKnockoutsAreDrawnQuickly`). A recorded season's coefficient points are used
  even while that season is the current one.

The 22 Dec requests not in this build yet (amateur leagues, the rating spread, lineup synergy) follow in the next one.

Also in this build, Codex's work from 20 to 22 Dec (`codex/next-features`, 143 commits, merged by Claude Code as `085c0ef`; Codex's notes as they were written):

### 22 Dec · Memory and career performance

- Finished matches older than a week and individual solo-queue history can also move to temporary storage. The calendar, report links and edits still use the same fixtures.
- The generated 2030 career retained about 30 MiB less JVM heap after reopening. Long simulations still reached similar memory peaks. Saving and reading a full career took longer in the desktop comparison.

- Finished competition stats, past player seasons and older transfer runs can now use temporary storage. Saves and exports still contain the records. Low storage keeps them in memory.
- Memory warnings release decoded match pages, archived news, ladders and national squads. Unsaved matches stay in memory.

- AI clubs review newly ready prospects after monthly development. The first season stays frozen. Fictional top leagues take turns choosing prospects first.
- Daily market checks now stop looking for gaps as soon as they find one and look up academies once per day.
- The game shares repeated player proficiency keys and team practice and draft IDs. Ratings, results and history stay separate.

### 21 Dec · Career reliability and competition eligibility

- Storage. Career creation reports storage errors. Save As and import prepare metadata before publishing a new world. Imports validate the full archive inventory, sizes when present and checksums. An interrupted first save appears on the load screen and survives a failed retry.
- Simulation. A partial day cannot overwrite the previous save, including on backgrounding. Reload after a failed day. Failed writes leave an error visible and allow a save retry. Loading waits for writes. Save As remembers the new slot.
- Calendar and contracts. Ignore completed matches and watch each managed division's window. Loans respect the first-season freeze. Trades exclude loaned players. Bids respect the game and pre-contracts recheck availability, existing contracts and hard caps at rollover.
- History. Moves stay with the original esport after a player changes games. Transfer reports scan packed IDs on a worker. Archived scores and replays load off the main thread, check the career folder and display a notice for an unreadable page.
- Competitions. All-Star and Rivalry Cup selectors apply match eligibility before registration. The same CS2 season went from 2/4 to 4/4 sides fielding every fit selection.

Original full suite at 0dc9cf8 passed 371, skipped 28 and failed 0. Arena at 708357b (same game code) passed 112 targeted checks plus 2 AllStarTest cases with no skips or failures. Both link audits found zero untappable names and zero squeezed labels.

Code for the 78 selected IDs is on `codex/next-features` through cc6c6b4. NF57 and NF71 remain excluded. See the [feature list](FEATURE_IDEAS.md) and [20 Dec checks](SESSIONS/2026-12-20-codex.md) for scope and limitations.

21 Dec · NF61 ProgressionTest and AudienceTest passed on both editions. AiArtTest also passed with the required Java module access. Reduced the HoK quick simulation strength factor from 1.15 to 0.90 after measuring four worlds. The worst gap fell from 6.18 to 3.86 percentage points in the probe. Default HoK results rounded to 59% full vs 62% quick after the change.

21 Dec · At 83482db both editions passed 80/80 targeted JUnit checks, including all three previously failing cases. Both link audits found zero untappable names and zero squeezed labels. The later full Original run passed at 0dc9cf8. [Tests and build handoff](SESSIONS/2026-12-21-codex.md).

Both editions passed the expanded LinkAuditTest at 84cec17 with UEM_LINKS=1, zero untappable names and zero squeezed labels. Both passed 20/20 engine and 4/4 integration checks. Arena passed 158/158 selected checks. Original passed 157/158 before the audit fix. Both expanded screenshot runs passed. The unfiltered Original Gradle run was interrupted during MentorTest. An independent JUnit run of all 241 compiled Original test classes recorded 359 passes, 28 assumption skips and three failures. See the [21 Dec session](SESSIONS/2026-12-21-codex.md) for diagnosis and retests. No device or APK checks by Codex. See the [session report](SESSIONS/2026-12-20-codex.md).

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

## Build: 17 Dec 2026, evening (commit `5354b7c`): UI4 and the evening fixes, two editions

Four APKs sent in the chat, all signed with the usual key. The certificate SHA-256 and the v2 signature were checked on
all four. The release APKs are not debuggable and the debug APKs are. Version 0.2.0-native, code 2:

* `esports-manager-native.apk` (release, 9.3 MB) and `esports-manager-native-debug.apk` (25.1 MB): application id
  `dev.uem.em`, "Esports Manager", the original UI. Installs over the current app and keeps its saves.
* `esports-manager-arena.apk` (release, 9.2 MB) and `esports-manager-arena-debug.apk` (24.3 MB): application id
  `dev.uem.em.arena`, "Esports Manager Arena", now with Codex's UI4 interface. Installs over the earlier Arena build
  and keeps its saves. It is a separate app next to the original, with its own saves.

Tests: the full unit suite on `5354b7c` (original edition, `UEM_LINKS=1`): 168 classes, 295 tests, 28 skipped (opt-in probes),
**no failures** (79 min). That includes the screen tests (23 classes, 51 tests) with the link audit: 0 names that cannot
be tapped, 0 squeezed labels. It also includes the pooled `RoleDeathsTest` (bot carry against mid: Dota 2 9.36 against 9.28 kills a game (1.01), Honor of Kings 3.30 against 3.01 (1.10), MLBB 4.00 against 3.67 (1.09), LoL 3.65 against 3.29 (1.11), Wild Rift 4.02 against 3.24 (1.24))
and `FeaturesTest`, whose timing check passed this time. The Arena edition's screen tests after the merge (`ui.*` and
`FaceLooksTest`, `UEM_LINKS=1`) ran 55 tests with one failure: a new test of this batch, `ui.NationalPagesTest`, clicked
a tab by its text, and Arena's tabs take the click on the tab itself. It now clicks the tab's tag, and it and
`ui.SearchTest` then passed in Arena. Arena's link audit found 0 names that cannot be tapped and 0 squeezed labels. No
GitHub release: this session type may not create one; the owner can add it by hand (`docs/BUILD_AND_TEST.md` →
Releases).

17 Dec 2026 · **UI4, the Arena interface rebuilt** by OpenAI Codex (`codex/ui4-studio`, code `129fac7`, tip `255a0c7`,
merged by Claude Code as `8475be3`; the owner: "rebuild the ui from scratch and keep everything in the code and
gameplay, dont hide anything"). A career library opens on a club desk: the next fixture, lineups, results and the
club's business. On the inner display, filters and results scroll separately. Arena also has a skill chart, player
pinning and comparison, side-by-side editing, tables with a fixed first column where there is room, and profiles that
open during a match without leaving it. It is laid out for the Find N5's cover and inner screens in both orientations.
The original edition keeps its look. No gameplay, simulation or save-format change.
[Screenshots](SESSIONS/2026-12-17-codex.md#screenshots).

17 Dec 2026 · **Search no longer freezes or crashes** (SR1; the owner: "when using the search button, the game freezes
and crashes"). Two results with the same kind, name and description (two free agents sharing a handle, name and
nationality) crashed the list. Every keystroke also scanned the whole world on the main thread. The names are now
copied once per visit and ranked on a worker, and rows are keyed by the record's id. The results are the same as
before.

17 Dec 2026 · **National teams: every season's squads, and everyone called up** (NS1, NP1; the owner: "the national team
selections page only shows this season and season before? can u keep for all seasons. also past roster in national
team pages put all the players that were called up for each yr, not just the final roster"). Squads older than two
years used to be deleted. Now they are packed and kept: about 100 bytes a squad, 1.2 MB over 20 years. The Year
list offers every season. Past rosters of national teams, and of all-star and select squads, list every player called
up that year, with how often they were named and how many events they played. Squads that an old save had already
deleted cannot come back.

17 Dec 2026 · **Academy cover signings; no under-age starters** (SI1; "the stand in failure"). An AI academy now signs
a young player of the position, registered at once, when nobody on its roster can take the seat for four weeks.
Before that, the same unsigned stand-in played for most of a season. The academy registers its own unregistered
player first, and fills an empty position with someone old enough to play. A player under the game's minimum age no
longer starts (a 15-year-old had started LoL league matches). Over 200 days of a LoL world: 77 academy stand-ins
before, 58 after, all of them for absences of a few days.

17 Dec 2026 · **`RoleDeathsTest` pools three worlds** (RD1; "the dota 2 failure"). The 17 Dec suite's one failure was
the noise of one test world, not a change to the game. The test now reads three worlds with the same limits.

## Build: 17 Dec 2026 (commit `8bd7986`): the 17 Dec batch, two editions

Four APKs sent in the chat, all signed with the usual key (certificate SHA-256 and the v2 signature checked on all four;
the release APKs are not debuggable, the debug APKs are; version 0.2.0-native, code 2):

* `esports-manager-native.apk` (release, 9.3 MB) and `esports-manager-native-debug.apk` (24.9 MB): application id
  `dev.uem.em`, "Esports Manager", the original UI. Installs over the current app and keeps its saves.
* `esports-manager-arena.apk` (release, 9.2 MB) and `esports-manager-arena-debug.apk` (24.2 MB): application id
  `dev.uem.em.arena`, "Esports Manager Arena", the Arena UI. A separate app next to the original, with its own saves.

Tests: the full unit suite on `ab36b93` (the app code of this build; the build commit adds two tests): 160 classes, 281
tests, 26 skipped (opt-in probes), 280 passed, 1 failed (53 min). The failure is `RoleDeathsTest`: Dota 2's bot carry
must average at least 0.95 × the mid's kills a game, and the test's one world had 9.21 against 9.77 (0.94). Nothing in
this batch changed Dota 2's fights; on five worlds of this code the ratio is 0.94, 1.12, 1.07, 1.22 and 0.94 (pooled
1.05, `RoleSeedsProbeTest`), so one world is too small a sample (`docs/KNOWN_ISSUES.md`; the limit was not changed).
The link audit (`ui.LinkAuditTest` with `UEM_LINKS=1`) passed on both editions with no name that cannot be tapped,
the new `ui.NameLinksTest` passed on both, and the Arena edition's screen tests (`ui.*`, `FaceLooksTest`) passed 48 of
48. No GitHub release (this session type may not create one; the owner can add it by hand, `docs/BUILD_AND_TEST.md` →
Releases).

17 Dec 2026 · **Worlds places for the international winners' regions** (the owner: "one extra spot for the region of
the winners of first stand and one extra spot for the region of the winners of msi"): the region (top league) of the
First Stand winner and the region of the MSI winner each get one extra Worlds place, filled from that region's own
standings; a region that wins both gets both, and the MSI winner still does not qualify directly. This replaces MSI's
two best-performing regions. It applies to every season planned from now on; a season already drawn up keeps the rule
it was planned with. The format reviews at major patches can still switch either place off and on again (they now
name the First Stand winner's region and the MSI winner's region). Region places at those reviews now follow a region
standing: its teams' results at the last two seasons' internationals (most of it), the strength of its four best teams
now, and its titles and finals at the internationals over the last six seasons (prestige); the same standing decides
which regions an enlarged event's new places go to.

17 Dec 2026 · **Career timeline shows every club played for** (the owner: "academy teams dont show up for some … senior
teams also and amateur teams also"): an unsigned player who fills a seat for a match (a day stand-in) recorded no move,
so those teams were in the player's Clubs table but not on the timeline. The timeline now adds a "stand-in" row with the
games played for every club, academy or amateur side the player played for without joining it (saves from before too,
from the season statistics), and moves made in the database spreadsheet are recorded. Day stand-ins now come from
around the team (an amateur country side's own nationals first, then players of its region or who last played there),
not the best free agent anywhere in the world.

17 Dec 2026 · **Names in lists are links again** (the owner: "sometimes the names are greyed out and not links"): lists
of players that were written as text (a team's squads that played, academy call-ups, released, imports, visa waits,
left during the season, stand-ins, the match-preparation fatigue warning, academy prospects) linked a name only when the
text scanner recognised it, which it does not for short or common handles ("ON", "13", "Viper", "Hope"). They now link
every player by id.

17 Dec 2026 · **Honor of Kings and Wild Rift farm** (CX5): in close games the losers no longer out-farm the winners.
Each lane tower a team has lost more than the enemy now counts as being behind for map control, so the team farms
nearer its base. Winners' creep score against the losers' in the closest third of 200 games: Honor of Kings +1 % (was
−10 %), Wild Rift −4 % (was −10 %); the middle and most one-sided thirds stay about +10 % and +30 %; the other three
games unchanged (`FarmDiagTest`).

17 Dec 2026 · **Early-game and objective statistics** (CF2) for the five MOBAs: every player's gold, creep score and
level at 10 and 15 minutes (5 and 10 in the mobile games), first blood (killer, victim, time), first tower and first
objective, recorded for every game, the quick simulation too (its rate of firsts matched to the full engines'). Shown on
the match page (a line of firsts and an Early game tab), on the team page (an early-game card for the season) and as
columns in the stats pages with the usual filters (gold, creep score and experience difference at both marks, first
blood and first death rates). Saved in packed form with the box score; box score retention applies.

17 Dec 2026 · **League awards per split** (CF1): every professional league names All-Pro first, second and third teams
(one player per position), the Rookie of the Split, the Most Improved Player and the Coach of the Split when a split
ends. A league's Awards tab shows them by split; they are on the player's Awards tab and the coach's page, in the news,
and count a little toward the GOAT and Hall of Fame.

17 Dec 2026 · **Crest maker** (CF4): a Crest button on the team page of a club without a real logo opens an editor:
shape, two-colour field, pattern, emblem (a drawn motif or up to three letters), border and colours, a random crest or
the game's logo. A saved crest replaces the drawn logo on all the organisation's teams; real logos stay. Generated clubs
get a crest made from their name by default.

17 Dec 2026 · **Faces through the years** (CF5): player and coach pages show the drawn face at each season of the
career (that age, that season's club colours), and the Hall of Fame shows each player at their peak. Only for people
with a drawn face; real photos stay. Nothing extra is saved.

17 Dec 2026 · **Contract clauses** (CF3): contracts can have a signing bonus (negotiable; it was a flat 5 % of the
salary), a performance bonus paid for each trophy and individual award while the contract runs, and a release clause
that any club can pay in a window without the selling club's agreement (the player still agrees terms, and not in
their first season at the club). Players weigh the clauses (a low release clause buys a little salary), AI clubs use
them, and the Market list has a Clause column (a player with a clause shows a "Pay release clause" button). Old
contracts have no clauses.

17 Dec 2026 · **Real names for everyone real** (the owner: "some players dont have a real name? like its just their
ign"): the rosters of past seasons and most MLBB, Dota 2 and VALORANT rosters list only handles, so those players and
coaches showed their in-game name alone. Each now gets a name of their country made by the game, the same in every
save (seeded by game and handle); the player's page says so (Data provenance: "Real name — not in the data: made by the
game") and so does a coach's Honours card. A real name in the data always wins, a name you type in the database
spreadsheet is yours, and faces stay as they were. Saves from before get the same names once, with an inbox note.

## Build: 16 Dec 2026, fourth (commit `35efa83`): two editions

The UI rebuild (UI3, by Codex) merged without rewriting its history (a fast-forward from `6ec44e4`) and built as two
apps. Four APKs sent in the chat, all signed with the usual key (certificate SHA-256 checked on all four; the release
APKs are not debuggable, the debug APKs are):

* `esports-manager-native.apk` (release, 9.2 MB) and `esports-manager-native-debug.apk` (24.8 MB): application id
  `dev.uem.em`, "Esports Manager", the original UI. Installs over the current app and keeps its saves.
* `esports-manager-arena.apk` (release, 9.1 MB) and `esports-manager-arena-debug.apk` (21.1 MB): application id
  `dev.uem.em.arena`, "Esports Manager Arena", the new UI. A separate app next to the original, with its own saves.

Tests on `35efa83`: the screen tests (`ui.*` and `FaceLooksTest`, link checks on): original edition 42 of 42 passed;
Arena 41 of 42. The one failure was the link audit's word list, not the app: the Arena home tip starts with "Tap", and a
generated player in the test world is called "Tap". After the build "Tap" joined the audit's ordinary words, and so did
weapon names and weapon classes ("Desert Eagle", "SSG 08", "SMG" on the Arena tier lists, which the next test world's
handles and team names happened to match); the Arena link audit then passed. The full suite was not run for this build
(a screen-only change); it runs before the next one. No GitHub release (this session type may not create one; the owner
can add it by hand, `docs/BUILD_AND_TEST.md` → Releases).

UI3 · Arena package and launcher identity added alongside the original. Arena adds a new navigation layout, career launcher, home dashboard, split detail pages, dark and light themes, controls and tables. Extended responsive layouts to player, staff and team directories, market, transfers, calendar, finances and live matches. Arena uses plain text for Settings help to avoid links to unrelated players. Adjusted the cover date, stat labels and live opening card after screenshot review. Fixed a JDK 17 face coordinate mismatch and scoped link checks for tournament formats and tier labels. Both editions passed 38 UI tests with link checks on `183901f`. Matched Arena’s Continue button and tip to the autosave and menu wording. All five Arena screenshot cases passed again on `2712402`. Pending Claude Code builds.

## Build: 16 Dec 2026, third (commit `e827e0f`)

Sent in the chat (release 9.2 MB, debug 24.8 MB), both signed with the usual key (certificate checked on both; the
release is not debuggable; both contain the new code). Tests: full unit suite on `285a5ae` (the farm change), 262
tests, 26 skipped (opt-in probes), one failure: `FeaturesTest`'s wall-clock comparison of the quick model with the
full engines, which took as long on the previous build's code when timed back to back on the same machine (a slower
machine, not slower code; `docs/KNOWN_ISSUES.md`). On `e827e0f`, which only adds the Settings → Faces text, the screen
tests that show Settings and faces and `FeaturesTest` passed. No GitHub release (this session type may not create one;
the owner can add it by hand, `docs/BUILD_AND_TEST.md` → Releases).

16 Dec 2026 · **Everyone has their own face** (FC2): no two players, and no two staff members, share a face. Faces now
follow where a person comes from for all 250 countries and territories and the name pools of their peoples (46 looks,
mixed for each country), and they are made as people join the game, not picked from a ready-made list. Faces change with
age: hairstyles change over the years, beards come and go, hair greys or thins and some people start wearing glasses.
Real players and coaches keep their real photos: drawn faces and the face editor are only for generated people and
people without a photo. Faces you made in the editor stay as they are. Club logos are still the generated ones in the
club's colours (facesjs, the face library, has no logo maker).

16 Dec 2026 · **Farm follows the game** (CX2): the losers were often level with the winners in creep score, even in
one-sided games. After the laning phase a team that falls behind now loses control of the map and gives up part of its
waves, so a stomp shows a clear creep score gap (the winners 22–40 % ahead in the most one-sided third of games) while
close games stay close (within a few per cent; in Honor of Kings and Wild Rift the losers of close games still have about
10 % more). Leagues simulated with the quick model (challenger and academy leagues, and leagues of games you do not
manage) follow the same pattern, a little less sharply, and their kill shares now match the full engines (the carry
takes the most kills).

16 Dec 2026 · Settings → Faces explains the new rules: faces change with age, and real players and coaches keep
their photos (the editor is only for people without one).

## Build: 16 Dec 2026, second (commit `06e682f`)

Sent in the chat (release 9.2 MB, debug 24.8 MB), both signed with the usual key (certificate checked on both; the
release is not debuggable). Tests: every screen test (`ui.*`) and the save tests on this commit, 49 tests, 2 skipped
(opt-in probes), no failures; CX1's round of 15 engine and screen test classes on `a964c56` (19 tests, all passed).
The full suite was not run since `fad1ab5`. No GitHub release (this session type may not create one; the owner can
add it by hand, `docs/BUILD_AND_TEST.md` → Releases).

16 Dec 2026 · **Faces for players and staff** (FC1): everyone has a cartoon face made on the phone with facesjs, the
library of the zengm face editor, without internet. A face never changes, follows where the person's names come from
(a Korean name gets an East Asian face), wears the club's shirt in the club's colours, and older staff may go grey or
bald. Tap the picture (or **Face**) on a player's or staff member's page to change the face part by part, draw a random
one, open it in the zengm editor, or paste a face made there. Settings → Faces: photos where the game has them and faces
for everyone else (default), faces for everyone, or the painted portraits of earlier versions.

16 Dec 2026 · **Club colours**: every club had the same blue and yellow. Each organisation now has its own colours (the
real ones for 20 well-known clubs such as T1, Gen.G, G2 and Fnatic, a scheme of its own for the others, or the colours
set in the database editor), used for drawn badges, shirts, the team page's header and social media pictures.

16 Dec 2026 · **Mobile Legends and Honor of Kings heroes buy items anywhere** (CX1, OpenAI Codex; verified by Claude Code):
they buy in lane once they can afford their next item instead of going home, as in the real games. LoL and Wild Rift heroes still
buy in base, and Dota 2's courier still delivers. MLBB back lines are protected a little more so the EXP laner does not out-KDA
the carries. The 2D view and the Economy tab show the items in the order they were bought.

16 Dec 2026 · From now on only Claude Code signs and sends APKs, so every build installs over the last one (owner's rule,
`AGENTS.md` §8).

## Build: 16 Dec 2026 (commit `fad1ab5`)

Sent in the chat (release 9.0 MB, debug 24.7 MB), signed with the usual key. Full unit suite on this commit: 248 tests,
26 skipped (opt-in probes), no failures. No GitHub release (this session type may not create one; the owner can add it
by hand, `docs/BUILD_AND_TEST.md` → Releases).

* **Kills by position**: no position takes more than 38 % of its team's kills any more (the carry took 39 % in Honor
  of Kings and Dota 2). Marksmen still take the last hit more readily than mages, a little less than in the previous
  build, and the meta's carry starts leaving kills to teammates at the same share as everyone else.
* **Heroes buy their items**: a hero who has been away from base for three minutes and can afford their next item now
  goes home to buy it when nothing is happening around them. Before, a support who never died or dropped low could end
  a game with no item (a Wild Rift support finished a 17-minute game with 7,000 gold and an empty inventory).
* **Senna and Seraphine in the bot lane** count as the team's marksman or mage. They were treated as supports there
  (by their first class) and passed their kills to teammates.

## Build: 16 Dec 2026 (commit `d764b79`)

Sent in the chat (release 9.0 MB, debug 24.7 MB). No GitHub release (this session type may not create one; the owner
can add it by hand, `docs/BUILD_AND_TEST.md` → Releases).

* **Kills by position**: in LoL and Dota 2 the bot carry again takes about as many kills as the mid laner or more.
  Once drafts followed the patch metas, mid laners were mostly mages and out-killed the carries. Now marksmen take
  the last hit more readily than mages, mid laners leave more kills to the carry, and the meta's carry may take up to
  half of the team's kills.
* **Fewer reverse sweeps**: a 2-0 lead carries a little more momentum (2 % a game of lead instead of 1 %). Over four
  simulated seasons, 6.7 % of 2-0 leads were thrown (7.8 % before; pro play about 5–7 %).
* **VALORANT, fast-simulated maps**: flex duelists out-kill flex controllers again.

## Build: 16 Dec 2026 (commit `37a31f6`)

Sent in the chat (release 9.0 MB, debug 24.7 MB). No GitHub release.

* **Academies** (BC8): prospects the academy scouts find on the ladder stay under the level of the region's senior
  players, so players already good enough for a senior team no longer sign for academies (69 such signings in two
  simulated seasons before, none after). From the second season, AI clubs also promote an academy player who is
  clearly better than the starter in their position (4 points or more) between transfer windows, once a month, instead
  of waiting for the next window.
* Checked and written up, no further change to the game: winners' deaths and the farm gap (BC1), ratings and MVP
  awards by position (BC4), academy players in national squads (BC7, the call-ups were deserved). Numbers in
  `native-android/docs/UPGRADE_REPORT.md`, forty-sixth follow-up.

## Interim build: 15 Dec 2026 (commit `643b40c`)

Sent in the chat (release 9.0 MB, debug 24.7 MB). No GitHub release (this session type may not create one; the owner
can add it by hand, `docs/BUILD_AND_TEST.md` → Releases).

* **No blocking pages** (BD2): the days when national teams name their squads and the season's close (awards,
  contracts, promotions) run in small steps like every other day; the game stays usable and the sim strip shows
  what is happening. Same results as before.
* **Men only** (BD4): new players and staff get men's names and fictional players men's portraits; the VALORANT
  Game Changers circuit is no longer created. An older career is converted once when it loads: fictional players
  and staff with women's names get men's names of the same country (in-game names, careers, stats and honours
  stay; coaches who were players keep the same name as their player), Game Changers events that had not started
  are cancelled and its clubs fold after their last event; the inbox explains it. Real players and coaches keep
  their real names; older news items keep their text.
* **GOAT and Hall of Fame filter** (BE2): a Filter button on the players' GOAT rankings and Hall of Fame and on
  the coaches' GOAT and Hall of Fame (History & awards). Three dropdowns, League, Nation and Competition, each
  starting at None (not used); long lists open with a search box. A league or competition counts only what was won
  and played there (trophies, awards, games, win rate, rating, seasons and the legacy score); a nation shows players
  from that country with their whole careers; they combine (e.g. Vietnamese players in the LCK; LCK players at
  Worlds = Worlds played for LCK clubs). Real titles before the save count where the records name the event (world
  championships, MSI, First Stand, Masters, EWC and league titles); Samsung White and Samsung Blue now count as
  today's Gen.G in club histories. The Hall of Fame keeps its members; the filter narrows and re-ranks them.
* Repository only (not in the app): the owner's *awesome-gamedev-agent-skills* library (82 skills and a router,
  Apache-2.0) is in `.agents/skills/` for every coding agent, linked for Claude Code at `.claude/skills`; source,
  licence and review in `third_party/awesome-gamedev-agent-skills/`, rules in `AGENTS.md` §9 (BF1). `GEMINI.md`
  points Gemini's agents to `AGENTS.md`.
* Tests run for these changes, each on the code of its commit: `LegacyFilterTest`, `ui.LegacyFilterShotTest`,
  `HistoryTest`, `StaffTest`, `ui.LinkAuditTest`, `MaleOnlyTest`, `ui.ArtPoolTest`, `NamesTest`, `NationsTest`,
  `CircuitTest`, `CountryCircuitTest`, `MgmtTest`, `SeatsTest`, `SeasonTest`, `ui.SimLoopTest`,
  `ui.SaveBindingTest`, `ImportRulesTest` and the probes `StepsEquivalenceProbeTest` and `DayPhaseProbeTest`
  (passed). The full suite was **not** run on this build.

## Interim build: 15 Dec 2026 (commit `671a339`)

Sent in the chat (release 9.3 MB, debug 24.7 MB). No GitHub release: this session type may not create releases
(HTTP 403); the owner can add one by hand (`docs/BUILD_AND_TEST.md` → Releases).

* **Nationalities**: each club has its own country (an academy is based with its club; an organisation's clubs in
  other regions count their own region's country). Five seasons at clubs in a country earn its nationality. Old
  saves are recounted once from every player's clubs, nationalities earned in countries a player never played in
  are removed, and an inbox message lists them. Heritage nationalities are four times rarer.
* **Drafts and tier lists follow the patch**: the role metas announced in the patch notes count in picks and in each
  player's list of characters; the patch's strongest characters are picked and banned first; late picks counter;
  teams deny opponents their comfort picks. In a mage APC meta, 81 % of League bot laners play a mage (2 % in a
  marksman meta), 90 % in Wild Rift (17 %), 92 % in Honor of Kings (0 %), 33 % in Mobile Legends (0 %)
  (`MetaTest` → `app/build/bot-meta.txt`). The tier lists follow the current patch.
* From the 10 Dec work-in-progress commit `33d3f5d`, first shipped in this build: More → World → **Transfers** (Year /
  Split / League dropdowns, game tabs; transfers, contracts ending and free-agent signings); drawn pictures while
  the painted pictures load; MVP awards measured against each player's own position; ratings calibrated per engine
  and position; national teams call up academy players only when clearly better; academies list players good enough
  for senior teams; engine changes for winners' deaths and farm (not re-measured).
* Tests run for this build: `ClubCountryTest`, `NationsTest`, `MetaTest`, `DraftAdaptTest`, `DraftVarietyTest`,
  `PickVarietyTest` (passed), and earlier in the session `BatchFixesTest`, `ImportRulesTest`, `StaffTest`. The full
  suite was **not** run on this build.

## 9 Dec 2026: painted pictures for fictional content (commits up to `9e84ea9`)

Forty-fifth follow-up in `UPGRADE_REPORT.md`: 557 bundled pictures (heroes, items, runes, spells, drakes, guns,
portraits, club emblems). Release APK 8.8 MB, debug 20.8 MB. Full suite: 235 tests, 21 skipped, no failures.

## 9 Dec 2026 and earlier

Forty-fourth follow-up (death timers by level and game time) and everything before: see `UPGRADE_REPORT.md`, which
lists every follow-up from the native rewrite on, with its tests and APKs.
