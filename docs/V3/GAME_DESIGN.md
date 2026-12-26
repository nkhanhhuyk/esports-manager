# A club in two sports

Both divisions advance in the same week. Pick one club, choose either squad's lineup and approach, then continue once. Sensible starting orders make every tactical step optional. A manager eliminated in one title can still follow the other and the rest of both tournaments. The first slice supports a club career. Spectator, amateur, unemployed, custom and historical starts remain on the roadmap.

## Audit and reuse

| Existing implementation under native-android | V3 decision |
| --- | --- |
| Kotlin, Compose, Android assets, seeded core/Core.kt, scripts/names | Keep the toolchain, copy the small deterministic RNG, bring across name components and geography with their provenance. |
| Original and Arena share screens under BuildConfig.ARENA, real rosters, player photos, brands and seven game rules | Independent Gradle root and Android sandbox. Use the gallery for visual hierarchy. Generate fresh people, badges and teams. Avoid a runtime dependency on either edition. |
| sim/MobaEngine.kt and shooter match code, five-player indexing and title-specific QuickTables | Six distinct positions per side. The current seeded combat resolver can emit scene frames or omit them. The legacy resolver still handles the first saves. Do not extrapolate the legacy balance tables. |
| comp/Formats.kt, seeds and real league calendars | Begin with a complete global draw from generated leagues. Preserve the idea of qualification by performance. Future regional strengths need V3 results. |
| Long careers, box-score retention, historical pages and save migrations | Record scores transactionally with the current week. Load one club-season on demand. Keep the inputs and original engine needed to reproduce each match. |
| Management, transfers, development and UI links | Retain the workflows in the screen inventory. Avoid moving assumptions about real players or hardcoded role counts. Careers, contracts and AI beyond match selection need fresh persistence before expansion. |

Long-save heap pressure and search freezes in the older game inform this design. V3 has no global graph of every player or match. Profile growing database size on real devices. Do not reduce the history or raise Android's heap ceiling.

See the [brief](OWNER_BRIEF.md), [MOBA](MOBA_RULEBOOK.md), [FPS](FPS_RULEBOOK.md), [world](WORLD_GENERATION.md), [competitions](COMPETITION_SYSTEM.md), [simulation](SIMULATION_ARCHITECTURE.md), [storage](DATABASE_SCHEMA.md) and [roadmap](DEVELOPMENT_ROADMAP.md).
