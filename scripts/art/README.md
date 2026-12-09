# Bundled pictures for fictional content

The native app ships painted pictures (`native-android/app/src/main/assets/art`) for content the game makes up:

- champions, heroes and agents that patches add;
- items, runes and their equivalents, and spells;
- elemental drakes and guns;
- fictional players' portraits and fictional clubs' emblems.

`ui/ArtPool.kt` picks one per entity by a fixed rule. Real players, real clubs and real game content never use these pictures.

The pictures were drawn once with open Stable Diffusion 1.5 models on the [AI Horde](https://aihorde.net), a volunteer-run image service. The models used are Dreamshaper, Rev Animated, Deliberate 3.0, Realistic Vision, Photon, AbsoluteReality and Edge Of Realism, and Deliberate was allowed for portraits while the photo models' workers were offline during the run (none of the shipped portraits came from it). These scripts rebuild the set.

| Script | What it does |
| --- | --- |
| `make_jobs.py jobs.json` | Writes every picture's prompt (557 jobs): hero portraits by game and class, items by the object word of their names, runes, spells, drakes, guns, portraits by region and gender, and club mascots by the words clubs are named after. |
| `horde.py jobs.json OUT [--parallel N] [--resume LOG]` | Draws the jobs and writes `OUT/<key>.webp` (small) and `OUT/_orig/<key>.webp` (512 px). Club emblems are turned into grey with a black background, so the phone can colour them in each club's two colours. Wide guns are centred on a square, their backdrop continued above and below with a growing blur. `--resume` collects requests an earlier run submitted instead of sending them again. |
| `horde.py jobs.json OUT --forget LIST LOG` | Marks the keys in `LIST` for a fresh drawing: removes their pictures and index entries, cancels a request still queued for them, and writes `forget KEY` lines to `LOG` so a later `--resume LOG` does not collect their earlier requests. Run it while no batch is running. |
| `horde.py jobs.json OUT --reprocess [PREFIX]` | Rebuilds the small pictures from `OUT/_orig` (after a change to the grey emblems or the gun squares). |
| `import_art.py OUT ASSETS_DIR [--no-index] [--skip LIST]` | Copies the pictures into the app and writes `art/index.txt` (the app uses only what the index lists). `--no-index` copies only; `--skip` leaves out the keys in `LIST`, for example ones waiting for a redraw. |
| `import_art.py --sheet OUT sheet.png` | A labelled contact sheet of the pictures, for review. |
| `review_sheet.py OUT review.png` | The test sheet: one picture per kind, plus one emblem in five clubs' colours. |
| `sheet.py OUT KEYS sheet.png [--orig]` | A labelled contact sheet of the keys listed in `KEYS` (the small pictures, or the 512 px originals). |
| `corner_zoom.py OUT KEYS PREFIX` | The bottom corners of each listed original, enlarged, a few dozen to a sheet: made-up signatures, seal stamps and watermarks sit there and are too small to see on a contact sheet. |
| `merge_out.py FROM TO [KEY ...]` | Copies the pictures of a separate small run (drawn into its own folder, for example a redraw while the main batch was still running) into the main folder, with their index entries. |

Every picture was checked by eye before it shipped: on contact sheets, on enlarged chest crops of the portraits (for sportswear marks) and on enlarged bottom corners of the painted pictures (for made-up signatures), and by a scan for pictures with white corners. Pictures that showed a problem were listed and drawn again (with `--forget`, or in a separate small run merged with `merge_out.py`), some more than once:

- an armour icon with a person wearing the armour, or a person drawn instead of the object;
- women's portraits that came out as men, and a portrait of the wrong origin or seen from behind;
- shirts with real sportswear marks (portraits now wear plain t-shirts);
- club emblems with made-up lettering, banners, numbers or white corners, or with a person, the wrong animal or an abstract pattern instead of the named symbol;
- made-up signatures or seal stamps in a corner, and faint stock-photo watermarks;
- icons drawn as a grid of several objects or in an app-icon frame, and guns on a light card or before a white disc;
- round medallions drawn on white, whose corners showed white in the app's square frames.

The prompts were then changed so those problems do not come back (the comments in `make_jobs.py` say which change answers which problem).

Requests go in as the anonymous user (lowest priority, slow) unless the environment adds an AI Horde key as the `apikey` header for aihorde.net. Never write a key into these files.
