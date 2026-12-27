# V3 save boundary

Android package dev.uem.v3 owns uem_v3.sqlite at schema 1. Offline local saves only. There is no migration from the seven-title application.

* careers stores slot ID, club display name, year, week, revision and Kotlin JSON for Career. Slot listing reads metadata. A season snapshot holds two arrays of domestic wins and two active tournament draws.
* games stores career foreign key, year, week, sport ordinal, home, away and JSON for Score including both Orders. One game per home club per week and title. Home and away indexes support a club's season query.
* One transaction updates the career at its expected revision and writes all results. An exception rolls back the week. A stale session cannot replace a more recent revision. Opening a slot reconstructs identities and reads the two latest club scores.

Ship explicit, additive migrations and fixtures before changing version 1. Never drop tables on migration failure. This first schema has no independent export, restore, backup rotation or corruption repair. Do not use it as the only copy of an important long career.

## Match revision migration

The SQLite schema remains 1. Score JSON now carries a resolver revision. The serializer's missing-field default explicitly treats pre-upgrade scores as revision 1. No rewriting of old records is needed. Engine.replay routes those to Engine.legacy and revision 2 and 3 scores to Battle with the original revision. New games use revision 4 for Sundertide and revision 5 for Breachwire. Breachwire also replays revision 4 scores with their original timing and gadget rules. Beat, Scene, Frame, Pose and Strike are playback data and are never stored for the entire world.
