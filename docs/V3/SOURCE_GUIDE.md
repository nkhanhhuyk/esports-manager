# Reading the V3 source

V3 lives in [v3/](../../v3/). Its Android package is dev.uem.v3. The other two apps have a separate project. This guide covers the two fictional six-player games.

## Where to start

| Question | Read first | Then look at |
| --- | --- | --- |
| What happens when a week advances? | [Calendar](../../v3/app/src/main/java/dev/uem/v3/Calendar.kt) | [Match resolution and replay selection](../../v3/app/src/main/java/dev/uem/v3/Match.kt) |
| How do bots see, move, aim and take damage? | [Shared simulation](../../v3/app/src/main/java/dev/uem/v3/Spatial.kt) | [Sight lines and paths](../../v3/app/src/main/java/dev/uem/v3/Battlefield.kt) |
| How do I read the MOBA? | [Rules](MOBA_RULEBOOK.md) | [Sundertide](../../v3/app/src/main/java/dev/uem/v3/Sundertide.kt) · [terrain](../../v3/app/src/main/java/dev/uem/v3/Reach.kt) · [builds](../../v3/app/src/main/java/dev/uem/v3/TideKit.kt) |
| How do I read the shooter? | [Rules](FPS_RULEBOOK.md) | [Breachwire](../../v3/app/src/main/java/dev/uem/v3/Breachwire.kt) · [loadouts](../../v3/app/src/main/java/dev/uem/v3/WireKit.kt) · [cover](../../v3/app/src/main/java/dev/uem/v3/Cover.kt) |
| Where are the character designs? | [Roster](../../v3/app/src/main/java/dev/uem/v3/Cast.kt) | [Projected character models](../../v3/app/src/main/java/dev/uem/v3/Diorama.kt) |
| What draws the match? | [Replay controls](../../v3/app/src/main/java/dev/uem/v3/Broadcast.kt) | [Map](../../v3/app/src/main/java/dev/uem/v3/PixelStage.kt) · [POV](../../v3/app/src/main/java/dev/uem/v3/Visor.kt) |
| Where does my career go? | [Save format](DATABASE_SCHEMA.md) | [World](../../v3/app/src/main/java/dev/uem/v3/Universe.kt) · [SQLite storage](../../v3/app/src/main/java/dev/uem/v3/Vault.kt) |
| What verifies the results? | [Test instructions](TESTING.md) | [Test classes](../../v3/app/src/test/java/dev/uem/v3/) · [balance measurements](MATCH_BENCHMARKS.md) |

## 3D stage

Edit [the Godot tracks](../../v3/motion/bake.gd) and rebake [clips.js](../../v3/app/src/main/assets/studio/clips.js) together. [motion.js](../../v3/app/src/main/assets/studio/motion.js) samples each track, follows the recorded path and blends sleeves and legs around joints. The Android WebView and offline spectator share these files. [studio-motion.js](../../v3/tools/studio-motion.js) tests the paths and deformation buffers.

Start with [StudioFeed](../../v3/app/src/main/java/dev/uem/v3/StudioFeed.kt) for the recorded chapter and [StudioView](../../v3/app/src/main/java/dev/uem/v3/StudioView.kt) for the Android host. [Surface geometry](../../v3/app/src/main/assets/studio/sculpt.js), [actor rigs](../../v3/app/src/main/assets/studio/figures.js), [terrain](../../v3/app/src/main/assets/studio/terrain.js), [graphics batches](../../v3/app/src/main/assets/studio/stage.js) and [combat effects](../../v3/app/src/main/assets/studio/combat.js), [first-person and shoulder cameras](../../v3/app/src/main/assets/studio/perspective.js) and [scene assembly](../../v3/app/src/main/assets/studio/show.js) consume those records. See [studio notes](STUDIO.md) to reproduce the interactive preview.

## Following a single exchange

In Sundertide, search for calls, join and assignment for team rotations, then reinforce, wave and retire to follow a formation. Look at pitAttacks and dodge to see when a warning becomes damage. Search for sweep and stalk to follow a ward play.

In Breachwire, start with advance. Look at sound and respond for a corner check, kill and requestCover for the reaction to a casualty or a vulnerable teammate, and coordinate for linked abilities. Follow contact to check why an opponent was an eligible target. Inspect the recorded Field in PixelStage or Visor to see the spectator's version of the same moment.

## Graphics and testing

Kotlin code resolves each match. The Android app shows a recording of the resulting events and positions. Jetpack Compose and Android Canvas display the map, and Visor uses a ray-cast camera. Robolectric is used by the tests to exercise Android code on the host. Changing the test host cannot add detail that the renderer has never drawn.

StudioFeed passes a scene to the bundled WebGL renderer. See [Studio](STUDIO.md), [figures.js](../../v3/app/src/main/assets/studio/figures.js), [Island](../../v3/app/src/main/java/dev/uem/v3/Island.kt) and [Annex](../../v3/app/src/main/java/dev/uem/v3/Annex.kt). Keep winner, events, timings and positions fixed. Check team recognition at full-map scale, silhouettes in a crowd, visibility through cover, readability during effects, frame pacing, heat and memory. No renderer migration has been approved.
