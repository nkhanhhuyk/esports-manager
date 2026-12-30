# Match recording and playback

## Breachwire 36 · Cinnabar

District.relayTicks adds four ticks on Cinnabar from revision 36. New matches select 36. Keep both the 32 and 34 playback paths. BattleTest replays the older revisions and GunProfileTest checks the timer across all districts.

## Breachwire 34 · 30 December 2026

Match and Spatial dispatch the saved revision, including v32. Gunplay selects an affordable weapon family and transforms the existing placement roll into a contact zone, independent of recording. Depot resolves the actual model and remaining loadout. BallisticReport carries the last unblocked contact for a recorded volley. StudioFeed appends the zone at event index 15, empty for old recordings, misses or fully blocked fire. Existing field indices, career schema and MOBA v33 are unchanged.

## Breachwire 32 and Sundertide 33 · 30 December 2026

Engine.replay dispatches from the saved Score.version. Older scores still select their old rules, weapon rolls and terrain. No save schema or career data changed. The new versions use different outcomes for new fixtures. Combat and navigation run identically with or without recording. Strike.volley, TideState.expiresIn and Field.riverlands are replay data computed during playback or recording. A BallisticReport counts ammunition, landed hits and confirmed head hits. A shotgun counts one shell and individual pellets. Cover consumes impacts before player damage. Keep weapon placement inside Breachwire, independent of visibility and camera choice.

Island.kt defines one bank in final grid coordinates. Riverlands mirrors it to prevent rounding differences from upscaling the old maps. The original Island remains in use by older recordings. Banks caches the normal and broken grids by basin. Field.terrain selects the same grid as Spatial. StudioFeed exports unique ward footprints by terrain, cell and range once per chapter, then uses four indices per tick. A negative index is inactive. Sweeps expose a disabled marker to the enemy. A selected side never receives the opposite ward's sight overlay. The two viewer implementations read the same underlying state.

Calendar.advance takes an immutable snapshot, selects each club's saved orders or seeded AI approach, and resolves the fixture once. Record=false omits the visual log. Selecting Watch week advances both divisions once and opens the selected game from the committed score. Results → Replay never advances time. Decisions during playback do not influence the result. Sundertide runs continuously. Breachwire skips inter-round setup.

## Rules and stored compatibility

* Score.version defaults to 1. Older JSON without a version continues to decode as 1. This is a read-time migration, with no change to the SQLite tables or stored rows. Engine.legacy and the original tactical diagram are preserved.
* Version 2 added Battle.kt, Arsenal.kt, combat frames and actual damage, shielding, healing, ammo and effects. Battle keeps its original positions and damage order when given version 2.
* Version 3 separates firing lanes and cover, improves retakes and records the primary grenade impact before splash hits. Engine.replay selects the correct resolver, then checks that the replayed score equals the stored score. Unknown revisions report an error.
* Revision 4 uses Spatial.kt, Sundertide.kt and Breachwire.kt. Battlefield.kt holds the map tiles, precomputed next steps and sight rays. Changing tile geometry also changes match results. Freeze these grids with the resolver and version future rule changes.
* Revision 5 applies only to Breachwire. It changes relay duration and Riot plate coverage. Revision 4 shooter scores retain their original rules and seed stream.
* Sundertide revision 6 introduced five health slots in each formation, rotating pits and eight camps. Revision 8 uses sixteen camps and context-dependent lane, river, jungle and invasion decisions. Each revision retains its own positions, objectives and random stream.
* Breachwire revision 7 selects a District from year and week. Keep the three layouts, sites, connectors, fuses and rotation pinned. Grid uses byte offsets for next steps and one visibility bit per ordered pair for sight, indexed by walkable tiles. Each district builds its shared grid on demand. Only the selected replay loads its terrain bitmap.
* Never reuse a revision after changing its results. Before adding growth or transfers, persist a compact versioned match-input snapshot with exact player IDs, skills, roster slots and rules. Currently they reproduce from the fixed generation model. Preserve a reader for each older revision.

## What drives the picture

Initial identity is the roster slot specified by Orders. Positions 0–5 belong to the first team and 6–11 to the second. A Scene is a 64-tick chapter of the continuous MOBA match or one shooter round. Frames record each participant every quarter second including coordinates, health, shield, mana or ammo, status timers, score and objective progress. Strike records impact time, source, target, effect, move name, damage, absorbed amount, ultimate and elimination. The same fight loop runs with recording disabled. Only the selected match materialises the full log.

PixelStage interpolates positions at display cadence. Weapon direction and cast paths point toward the recorded target. Tracers, projectiles and wind-ups illustrate the attack leading into its resolution. Spatial hits use combat targeting, range and probability. They do not perform per-pixel projectile collision. Revision 4 Field records map objects, incoming volleys, team sight masks and relay state. Shots use the firing cells at the instant of impact. Camera, vision overlay and replay controls are presentation only. Source images are original, deterministic sprite and terrain drawings. See ASSET_MANIFEST.md.

Broadcast.kt runs its playback clock with the resumed lifecycle and suspends it under player and team dialogs. It can step between engagements, scrub within one, change speed, follow a unit, show aim, hide labels, expand or jump to the final result. Unit cards show attributes, kits, state and profile links. Viewers can see the difference between the kill count and the final Heart winner.

Director.kt creates a camera track for one viewed scene on request. It ranks events over ten-tick windows, favours objectives and kills, tracks the relay during a cut and eases nearby camera changes. Auto cam uses the all-vision feed. Selecting a team, following a player or taking manual control exits that mode. The camera consumes the same immutable frames as normal playback.

## Revisions 9 and 10

Sundertide 9 links the shop in TideKit.kt to the individual combatant. It records inventory and Spell snapshots only for a watched match. Wave pushes follow a structural dependency chain. The lane must open through its inhibitor before attacking the shared base. A broken inhibitor strengthens the next minions along that lane. Wins still require the Heart.

Breachwire 10 uses the same District and VenueTiles for movement, smoke intersection, collision, shooting and drawing. The art compiler builds the world texture and grid from the same authored routes. Keep the venue order, tiles, marker positions, spawn offsets and timers stable for these scores. The active pool is the first eight venues. The preference and veto are in the orders stored with each result.

Visor.kt casts 400 columns from an interpolated recorded position through the grid. Floor samples come from the venue texture. Depth, line of sight and smoke mask sprites. Bearing.kt shares the recorded target (including misses), movement and last held heading between both cameras. Each actor uses a view relative to the lens. It does not affect simulation or reveal targets to the AI. The camera has no separate time base or scoring code. Seeking uses the same recorded inputs in either direction.

### Sundertide 11

Sundertide tracks phase and respawns on the continuous match clock. Each section of 64 ticks is only a replay seek point. Opening movement uses followWave and clearRoute. Lane attacks choose between a trade and siege damage. A Formation front index change credits exactly one CS on a hero last hit, including the last minion in a wave. Rendering reads CS from the current TideBuild snapshot. The counter is rebuilt on replay and has no database column. Revision 9 builds carry -1 to omit unavailable CS.

### Movement, drafts, equipment and cover

Sundertide 13 uses LaneRoad for mirrored formations and applies tower protection at impact. Revision 15 adds three Basin layouts, automatic draft selection, conditional effects, recipe progression and Sigil pages. The first mover alternates. The camera projects the central lane onto the line between Hearts. Basin rotation uses floor modulus so a season before 2027 is valid.

Breachwire 12 introduced return fire. Revision 14 chooses visible adjacent targets before considering the last shooter, moves in alternating order and switches the pool of eight venues by season. Revision 16 introduced draft preferences, a broader economy, special charge, grenades and persistent hazards. Fire can earn a posthumous elimination. A new season retains historical scores.

Revision 18 moves guard durability into CoverLine. Each round has fresh panels. Snapshot lists contain immutable Cover entries. Shots record the amount intercepted separately from absorption by a player's armour. A single burst breaks at most one panel and excess damage continues to body armour and HP. Breach can destroy several panels. The health accounting test is unchanged. The two spectator cameras read the same world state. Versions up to 16 retain their armour calculation. No new save column is needed. The order fields that select content default to automatic choices for old JSON.

Keep versioned IDs stable. Future edits to live Cast, Sigil, Depot or terrain definitions need frozen historical content or new versions before releasing a patch that changes stored replay results.

### Breachwire 20

The pair holding the relay responds to allied survival and visible angles. Protecting the relay never reads hidden enemy locations. Activation and disarm check physical reach in addition to distance. District.relayTicks holds the two venue timing adjustments for both the inspector and the engine. Preserve revision 18 in Spatial, Match and the legacy replay test. Revision 20 uses the same score and order schema.

## Larger basins and historical playback

Revision 21 uses Reach.kt to expand the three Sundertide grids and to compute new lane steps. Each basin lazily shares two navigation tables across all fixtures. Only the open passages differ. Cinders can switch to the second table while all units remain on valid cells. Each replay frame carries its own river, light, weather, ward and lane state, so rewinding also restores that frame’s sight rules. Scores up to revision 15 use the original tiles, clock and resolver options. Weather uses the world seed and fixture on a dedicated stream. No SQLite migration or saved roster change.

Breachwire revision 22 adds timed entry calls, lateral spacing, visible corner angles, crossfire and withdrawal. Field holds transient move and angle lists only when recording. The off-screen engine uses the same local decisions. Version 20 remains replayable. Impact and Diorama read recorded information. They cannot change the shot or its damage.

## Shared visibility cache · 28 December

The grid still traces every walkable pair once. Battlefield.Grid retains 64 results per Long and computes the squared range from cached cell coordinates only on a clear ray. A blocked ray returns Short.MAX_VALUE. The movement table is separate. SightTest checks word boundaries and contact with the corners of a wall using a line segment test. This storage change preserves the resolver versions and needs no save migration. [Compatibility and memory results](PERFORMANCE_BENCHMARKS.md)

## Formations and calls · 23 and 24

Sundertide keeps one ordered queue per side and lane. The oldest active formation guides the lane AI. A rendering slot remains attached to the same pack until its death, with a gap before reuse. New reserve slots append after the original pieces. Consumers should filter by piece kind and HP. Older resolvers keep their original order. Pit damage contributions clear on a full reset or capture. A warning holds the attack shape, locked centre and time remaining, so seeking cannot move an attack to follow the target.

Breachwire keeps sound bearings and trade reports for a few ticks. The actor's own line of sight always gates gunfire. Radio requests and the shared utility sequence are round-local state. Entry labels and angles are copied into watched frames. Off-screen and recorded fixtures use the same decisions. Versions 23 and 24 reuse Score.version. Changes to future resolver behaviour need a fresh version and playback check. There is no SQLite schema or asset migration in these revisions.

### Sundertide 25 and the 3D spectator

New Sundertide fixtures use coordinated gank and rally decisions. Version 23 and earlier stay on the old assignment code. Breachwire stays on 24. Calendar can notify the UI after groups of resolved matches. The transaction still publishes one complete week. StudioFeed projects already recorded chapters for the on-demand viewer. The WebView has no reference to the career, database or random streams. See [the rendering boundary](STUDIO.md).

### Playable footprints · versions 26 and 27

Breachwire 26 uses District.annex26 for routes, site centres, barrier anchors and spawn cells. Each district adds one or two laterally offset loops. Sundertide 27 uses Island27 for home cells, the three lane polylines and their tower, inhibitor and guard positions. Basin.island27 provides the grid and breached variant. Field.extended is an in-memory replay flag. Observers read Field.terrain and Field.sites to follow the correct simulation version. Scores still store a resolver number. No new saved fields or career migration. Prior scores use the original grids.

### Sundertide 29

Keep revision 27 as a replay target. The new resolver reopens river calls after 28 ticks rather than 48. The two objectives can return 40 and 44 ticks after capture. The team now has time to travel before a respawn on a larger island. This changes decisions in both headless and watched matches without touching the save schema. The stage camera's displacement is a fraction of the fitted viewport, independent of density and presentation rate. Kotlin owns the gesture state in Android. The offline HTML uses pointer events.

### Sundertide 31 and Breachwire 28

WiderGrid inserts walkable space and widens obstacles between existing control points. Island uses the enlarged road, interpolating missing steps and mirroring its second half. Annex expands each venue after carving the outer wings. WiderGrid runs at map creation. Historical results use their previous geometry and timers through Engine.replay. The existing Score.version is sufficient. Field.expanded and the extra Volley data live in the watched replay only.

A volley identifies its attacker or firing rank and its target formation slot and member before HP changes. This preserves the final blow even when the front pack disappears. Damage stays in Sundertide. A cohort still shares one navigation cell and a front-to-back damage order. The five displayed offsets are positions in that formation, without independent routes, range checks or collisions.
