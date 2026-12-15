# Project overview

**Ultimate Esports Manager** is a single-player esports management simulation in the spirit of Football Manager
and Basketball GM, for seven 5v5 games:

| Id | Game | Genre |
| --- | --- | --- |
| `lol` | League of Legends | MOBA |
| `mlbb` | Mobile Legends: Bang Bang | MOBA |
| `hok` | Honor of Kings | MOBA |
| `wildrift` | League of Legends: Wild Rift | MOBA |
| `dota2` | Dota 2 | MOBA |
| `valorant` | Valorant | tactical shooter |
| `cs2` | Counter-Strike 2 | tactical shooter |

One career holds all seven games at once: their real leagues, clubs, players and coaches (from a data snapshot of
November 2026 plus historical careers), fictional leagues where no real data exists, international events
(First Stand, MSI, Worlds, EWC, Nations Cup / ENC…), and a world that keeps going for as many seasons as the owner
plays.

## The product

* **Native Android app** (`native-android/`, Kotlin + Jetpack Compose, application id `dev.uem.em`): the version
  the owner plays and the only one developed. Delivered as two APKs (release and debug) every time a build is
  finished (`docs/BUILD_AND_TEST.md`).
* The older web / Capacitor version at the repository root (`src/`, application id `dev.uem.esportsmanager`) is
  kept for reference; its data folder `src/data/real/` is the native app's asset folder.

## What the owner can do

Start a career as Head Coach & GM, Head Coach, General Manager, Sporting Director, Owner, or Commissioner
(sandbox), or as a spectator following teams; in a real or a fully generated world. Then: manage lineups,
tactics, drafts and vetoes; play matches live on 2D maps or simulate them; sign, sell, loan and develop players;
hire staff; run finances, sponsors and fans; follow news, social media, rankings, history (GOAT rankings, Hall of
Fame), patch notes and tier lists; simulate days, weeks, seasons or years while browsing every screen.

The full feature list is in `native-android/README.md`; how each system works is in `docs/GAME_MECHANICS.md`.

## Owner

A single owner plays on Android phones (a Find N5 foldable among them) and gives requests in batches. Their
standing preferences are in `docs/DECISIONS.md` → "Owner's preferences". Several AI agents may work on the code
(AGENTS.md).

## Status in one paragraph (15 Dec 2026)

The game is feature-rich and stable in long tests (24-season runs of all seven games); the current batch fixes
realism issues reported by the owner (nationalities, draft metas, academy and national-team selection, award
balance, MOBA fight and farm statistics) and usability (long days running in the background), and adds a
transfers history page and, next, filters for the GOAT / Hall of Fame lists. See `docs/DEVELOPMENT_STATUS.md` and
`docs/TASK_BOARD.md`.
