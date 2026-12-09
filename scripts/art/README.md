# Bundled pictures for fictional content

The native app ships painted pictures (`native-android/app/src/main/assets/art`) for content the game makes up:

- champions, heroes and agents that patches add;
- items, runes and their equivalents, and spells;
- elemental drakes and guns;
- fictional players' portraits and fictional clubs' emblems.

`ui/ArtPool.kt` picks one per entity by a fixed rule. Real players, real clubs and real game content never use these pictures.

The pictures were drawn once with open Stable Diffusion 1.5 models on the [AI Horde](https://aihorde.net), a volunteer-run image service. The models used are Dreamshaper, Rev Animated, Deliberate, Realistic Vision, Photon, AbsoluteReality and Edge Of Realism. These scripts rebuild the set.

| Script | What it does |
| --- | --- |
| `make_jobs.py jobs.json` | Writes every picture's prompt (557 jobs): hero portraits by game and class, items by the object word of their names, runes, spells, drakes, guns, portraits by region and gender, and club mascots by the words clubs are named after. |
| `horde.py jobs.json OUT [--parallel N] [--resume LOG]` | Draws the jobs and writes `OUT/<key>.webp` (small) and `OUT/_orig/<key>.webp` (512 px). Club emblems are turned into grey with a black background, so the phone can colour them in each club's two colours. Wide guns are centred on a square. `--resume` collects requests an earlier run submitted instead of sending them again. |
| `import_art.py OUT ASSETS_DIR` | Copies the pictures into the app and writes `art/index.txt` (the app uses only what the index lists). |
| `import_art.py --sheet OUT sheet.png` | A labelled contact sheet of the pictures, for review. |
| `review_sheet.py OUT review.png` | The test sheet: one picture per kind, plus one emblem in five clubs' colours. |

Requests go in as the anonymous user (lowest priority, slow) unless the environment adds an AI Horde key as the `apikey` header for aihorde.net. Never write a key into these files.
