# Independent release track

The [initial content requirements](CONTENT_REQUIREMENTS.md) set the launch targets. Deliver playable, tested increments. The current slice has 12 heroes, 48 active skills with position passives, 22 items, 16 Spells and 11 neutral types on Estuary. The remaining item trees, Sigils, roster diversity, additional neutral ecosystems and maps, full Operative kits, equipment, encyclopedia, balance analytics and configurable content releases remain on this development track.

## Launch content status

| System | Running in this slice | Launch target |
| --- | --- | --- |
| Sundertide characters | 12 heroes, 48 active abilities, role passives | 120 heroes and 600 abilities including passives |
| Equipment | 6 components and 16 upgrades, shop, counters and effects | 180 items and 60 Sigils |
| Universal Spells | 16, including one Subjugate with three stages | 16 |
| Jungle and map | 11 creature types across 16 camps and two objective pits, Estuary | 28 types and 3 maps |
| Breachwire characters | 12 Operatives with one ability each | 72 Operatives and 288 abilities |
| Weapons | Five firearms and weapon-specific first-person art | 60 firearms and 4 melee weapons |
| Utility | Purchasable shield and ability effects including fragmentation, flash and smoke | Separate systems for 12 universal grenades, 6 shields, 4 armour configurations and 24 gadgets |
| Venues | 16 practice maps including the eight active league venues | 16, with rotations and further tactical depth |

### Recommended development order

1. Preserve versioned match inputs and content IDs before changing old squads or introducing patches. Keep regression fixtures for old results.
2. Expand the active shooter kit and economy. Separate universal utility from character abilities. Give bots alternative equipment and map calls, track why they choose them and test wall, smoke, shield and counter interactions.
3. Add the first Sigil paths, build alternatives, AI selection and the draft. Make each option discoverable with its effects and usage in the database. Use the same content definitions in matches, UI and benchmarks.
4. Grow rosters and objectives in tested groups with distinct mechanics and art. Audit statistics across maps and roles, then add configurable releases and rotations. Keep existing replay versions independent.

## Broader management roadmap

**Checkpoint 27 Dec 2026.** Phase 1 is in place. The season, interaction and replay work is an initial slice of the later phases. [Start here](HANDOVER.md#next-work-in-order).

1. Audit and isolate. Keep the native Kotlin and Compose baseline. Extract sfc32, names and geography. Establish a reliable first playable season and test save boundaries.
2. Grow the world. Add staff, academies, amateur and university pyramids, continental and national-team routes, promotion, contracts, development and AI finance. Keep every territory active.
3. Expand the first twelve heroes and twelve Operatives into larger character catalogues, role flexibility, ability interactions, drafts, equipment and map pools.
4. Track the same results and statistics for watched, replayed and background games. Benchmark long careers.
5. Expand shared management pages and editors against the screen index. Add navigation, search, bookmarks, filters and accessible touch equivalents.
6. Continuous spatial matches, camera controls, team vision, lane and site priorities and 16 Breachwire maps, vetoes and a first-person camera are in place. Measure handheld readability, timing and gestures on the actual device. Continue improving AI, ability interactions and formation spacing.
7. Implement patch evolution, history, advanced career starts and customisation. Resolve owner decisions on previously deferred systems before enabling them.
8. Run repeated seasons, upgrades, failure injection, performance and real-device checks. Claude signs and delivers the three apps after the owner's additions.
