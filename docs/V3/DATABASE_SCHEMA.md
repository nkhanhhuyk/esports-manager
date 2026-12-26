# V3 save boundary

Android package dev.uem.v3 owns uem_v3.sqlite at schema 1. Offline local saves only. There is no migration from the seven-title application.

* careers stores slot ID, club display name, year, week, revision and Kotlin JSON for Career. Slot listing reads metadata. A season snapshot holds two arrays of domestic wins and two active tournament draws.
* games stores career foreign key, year, week, sport ordinal, home, away and JSON for Score including both Orders. One game per home club per week and title. Home and away indexes support a club's season query.
* One transaction updates the career at its expected revision and writes all results. An exception rolls back the week. A stale session cannot replace a more recent revision. Opening a slot reconstructs identities and reads the two latest club scores.

Ship explicit, additive migrations and fixtures before changing version 1. Never drop tables on migration failure. This first schema has no independent export, restore, backup rotation or corruption repair. Do not use it as the only copy of an important long career.
