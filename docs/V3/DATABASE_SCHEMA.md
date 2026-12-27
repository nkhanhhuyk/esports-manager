# V3 save boundary

Android package dev.uem.v3 owns uem_v3.sqlite at schema 1. Offline local saves only. There is no migration from the seven-title application.

* careers stores slot ID, club display name, year, week, revision and Kotlin JSON for Career. Slot listing reads metadata. A season snapshot holds two arrays of domestic wins and two active tournament draws.
* games stores career foreign key, year, week, sport ordinal, home, away and JSON for Score including both Orders. One game per home club per week and title. Home and away indexes support a club's season query.
* One transaction updates the career at its expected revision and writes all results. An exception rolls back the week. A stale session cannot replace a more recent revision. Opening a slot reconstructs identities and reads the two latest club scores.

Ship explicit, additive migrations and fixtures before changing version 1. Never drop tables on migration failure. This first schema has no independent export, restore, backup rotation or corruption repair. Do not use it as the only copy of an important long career.

## Match revision migration

The SQLite schema remains 1. Score JSON now carries a resolver revision. The serializer's missing-field default explicitly treats pre-upgrade scores as revision 1. No rewriting of old records is needed. Engine.replay routes those to Engine.legacy and revision 2 and 3 scores to Battle with the original revision. New games use revision 13 for Sundertide and revision 14 for Breachwire. Sundertide preserves 4, 6, 8, 9 and 11. Breachwire preserves 4, 5, 7, 10 and 12. Orders.focus is an optional integer in both Career and Score JSON. The read-time default for absent values is -1 (Auto). Indices 0–2 denote Top/Mid/Bot and 0–3 denote sites A–D. Out-of-map preferences act as Auto until an eligible map returns. No old rows are rewritten. District.legacy is part of revision 7 and derives the venue from fixture year and week. Breachwire also replays revision 4 scores with their original timing and gadget rules. Beat, Scene, Frame, Pose and Strike are playback data and are never stored for the entire world.

Orders.spells defaults to an empty list for automatic selection. A configured list stores two indices per position in starter order, with -1 for automatic. Keep Spell indices append-only. Orders.preference and Orders.veto default to -1. Values 0–7 refer to the revision 10 active map order. Fixture.practice defaults to the empty string. A practice replay uses a stable District enum name and never enters the career database. These defaults migrate older JSON when read. Builds, quantities, remaining cooldowns and the camera are transient.

Breachwire 14 accepts venue IDs 0–15 in preference and veto, retaining -1 for auto. Existing indices are unchanged. Only currently active venues are candidates in official matches. Revisions 10 and 12 always use the original eight.

## Roster revisions 15 and 16

The optional Orders fields draft and sigil default to an empty list and -1. Missing fields take those defaults on JSON load, leaving old career orders automatic. A nonempty draft stores six stable preferred IDs with -1 for Auto. Each sport uses its own list. A Sigil preference is a path index. Replays through 14 keep the fixed original cast, shop and maps. The match engine resolves actual lineups and equipment again from the same seed, fixture, rules and orders. Do not reorder existing IDs. Existing editions never share this storage.
