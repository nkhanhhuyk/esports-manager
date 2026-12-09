# Bundled pictures for fictional content

The native app ships painted pictures (`native-android/app/src/main/assets/art`) for content the game makes up:

- champions, heroes and agents that patches add;
- items, runes and their equivalents, and spells;
- elemental drakes and guns;
- fictional players' portraits and fictional clubs' emblems.

`ui/ArtPool.kt` picks one per entity by a fixed rule. Real players, real clubs and real game content never use these pictures.

The pictures were drawn once with open Stable Diffusion 1.5 models on the [AI Horde](https://aihorde.net), a volunteer-run image service. The models used are Dreamshaper, Rev Animated, Deliberate 3.0, Realistic Vision, Photon, AbsoluteReality and Edge Of Realism, plus Deliberate for the last portraits (the photo models' workers went offline during the run). These scripts rebuild the set.

| Script | What it does |
| --- | --- |
| `make_jobs.py jobs.json` | Writes every picture's prompt (557 jobs): hero portraits by game and class, items by the object word of their names, runes, spells, drakes, guns, portraits by region and gender, and club mascots by the words clubs are named after. |
| `horde.py jobs.json OUT [--parallel N] [--resume LOG]` | Draws the jobs and writes `OUT/<key>.webp` (small) and `OUT/_orig/<key>.webp` (512 px). Club emblems are turned into grey with a black background, so the phone can colour them in each club's two colours. Wide guns are centred on a square. `--resume` collects requests an earlier run submitted instead of sending them again. |
| `horde.py jobs.json OUT --forget LIST LOG` | Marks the keys in `LIST` for a fresh drawing: removes their pictures and index entries, cancels a request still queued for them, and writes `forget KEY` lines to `LOG` so a later `--resume LOG` does not collect their earlier requests. Run it while no batch is running. |
| `horde.py jobs.json OUT --reprocess [PREFIX]` | Rebuilds the small pictures from `OUT/_orig` (after a change to the grey emblems or the gun squares). |
| `import_art.py OUT ASSETS_DIR [--no-index] [--skip LIST]` | Copies the pictures into the app and writes `art/index.txt` (the app uses only what the index lists). `--no-index` copies only; `--skip` leaves out the keys in `LIST`, for example ones waiting for a redraw. |
| `import_art.py --sheet OUT sheet.png` | A labelled contact sheet of the pictures, for review. |
| `review_sheet.py OUT review.png` | The test sheet: one picture per kind, plus one emblem in five clubs' colours. |

Every picture was checked by eye on contact sheets before it shipped. Pictures that showed a problem were listed and drawn again with `--forget`: armour icons with a person wearing them, women's portraits that came out as men, jerseys with real sportswear marks, and club emblems with made-up lettering, banners or white corners. The prompts were then changed so those problems do not come back.

Requests go in as the anonymous user (lowest priority, slow) unless the environment adds an AI Horde key as the `apikey` header for aihorde.net. Never write a key into these files.
