# V3 match studio · prototype

## Movement and player vision · 31 December 2026

Both games blend the shortest turn between samples using a monotone cubic. The slope follows consecutive turns and stops on reversals. Discontinuous jumps hold the previous pose. Body weight shifts over grounded feet, the head leads the shoulders and the first-person weapon follows turns. Replay time drives the poses and the wind across the river. Reeds, seed heads and ripples use the moving instance batch. Only visible chunks contribute and the whole-map background remains cached.

Breachwire records movement and fire before each end-of-tick vision snapshot. A player can enter sight and die inside one 250 ms interval. The old lens skipped that approach, then displayed a body for just the hit tick. The new lens checks a one-step movement into a confirmed sighting or the viewer's own recorded impact. Sight must clear physical cover and both smoke states. A shoulder can emerge at a corner. The player's own view still gates the chase camera. This interpolation supplies no live label, team vision bit or target. The exact path within a tick is an estimate.

Solid equipment stacks now match the sight-blocking tiles in the two player lenses. The overhead view keeps its cutaway, and directional shields stay low. The camera retracts on one shoulder with clearance for eaves and cargo. Departed clouds break up after their recorded end. The fall stays at the last witnessed impact for up to five ticks. These are presentation changes. No new resolver, save field, hit or sight rule.

## River cover and shot feedback · 30 December 2026

Each Sundertide cover tile gets an instanced clump with folded leaves, a shaded root area and pale tips. A full clump uses 19 blades, the smaller representation 10. Dense centres get seed heads. A separate cached pass draws dark banks and irregular leaves under the reeds. The same tile query includes temporary Grove reeds. BoardTexture repaints cover after lane surfaces on the secondary Android board.

For Breachwire, both camera lenses use the same final contact as the tracer and sparks. Gold indicates high contact, orange body damage and blue shield absorption. The camera and hit effect use representative heights within the recorded tile. Arms and legs use a small lateral offset. The simulator has no left/right limb distinction or mesh collision. A shooter can see their own immediate kill through the normal end-of-tick removal of a defeated target. Smoke and wall checks still apply. Body-finish ribbons stay in the shooter's lens while the shared overview highlights head finishes.

Street cameras show fixed eave lights, vines, a painted sky and handles on nearby equipment cases. Their collision and height are unchanged. Use [the screenshot guide](PREVIEW.md) to reproduce the views. The two marked v32 clips preserve previous camera benchmarks. Other Breachwire clips use 36.

## Jungle and headshots · 30 December 2026

Open **Moments** on the offline review page with spectator vision. **Mirrored jungle** starts with all four keepers alive. **Buff & smaller camps** starts a little later so you can see the pack sizes together. **Live wards** and **Ward sweep** jump to recorded positions. Use **Settings → Aim & ward range** for outlines, then return to team vision to check fog. The two pit shortcuts open on actual spawns. The older 6v6 chapter keeps its historical terrain.

**Arc · ONE TAP · Wrath** jumps to Keelwater just before the shot on Wisp. Select half speed to see the fall. In either player camera the confirmed impact is taken from the shooter's own firing event. The living vision mask may already exclude the victim. For a lethal shot, draw the victim's reaction for one tick at that impact, without adding a live contact. Check smoke and walls again. Centre head hits on the recorded contact, then ease back onto the held angle. Suppress an overlapping nameplate behind the hit. The kill ribbon identifies the shooter and the victim for longer than the reaction lasts. The viewer never requests another simulation roll.

## Match pose · 30 December 2026

Use **Model** to pause, then **Next action** to jump to a recorded move for this character. Use the speed selector and **Play** for motion. Scrubbing from the standing view also switches to **Match pose**. The Android **Stand** button or the offline camera menu restores the equipment inspection pose. **Rotate** and **Close up** (offline **+**) work in both modes. **Back to map** restores the field. An empty action list is normal for some players in short excerpts.

The model stays centred and faces the inspection camera at a chosen angle. The skeleton samples the current recording including travel, casting, weapon changes, reload, hit, death and bomb interactions. A channelled plant or defuse shows the terminal and progress bar. A staged cast has no target or world effects in this view. Check the attack direction, target and impact in the match. The two hosts use the same action timing offsets and wrap within the current chapter. Neither writes match data.

### Art pipeline

The close rig in atelier.js keeps painted vertex colours and adds a finish attribute for light on cloth, hair and polished trim. The distant rig reuses the cheaper material. The original face sheet in pigment.js carries 16 painted bases. For each face, likeness() selects a basis, registers landmarks against the skull and blends the edges over the existing skin texture. Check the front and profile with the atlas loaded and during fallback. Face, costume and animation families repeat across the roster. Body proportions, hair, equipment and combinations vary. See [asset sources](ASSET_MANIFEST.md).

relic() and aegis() build hand-held fantasy weapons and shields. figures.js drives the grip, casting focus, reload magazine and handheld terminal from the recorded motion. Edit the interaction track in v3/motion/bake.gd, rebake and run the checks below. Only the sampled clip data ships. Test a caster, shield user, rifle reload and both bomb actions in the near camera, followed by the whole map to check the distant versions.

## Inspecting the cast · 30 December 2026

Select **Model** on a 3D replay, then **Rotate**, **Next model**, and **Close up** on Android or **+** in the offline viewer. The offline focus selector also jumps to any allowed player. Both hosts pause on entry. The shot uses the selected tick’s equipment in a neutral inspection pose. A downed player stands for inspection. Return to the map for world-space aim, visibility and combat. The camera never writes to the tick or the simulation.

For a new design, start with the stable character ID in figures.js and choose a frame, colours, outfit, weapon and grooming in design(). Edit atelier.js for the sculpt. Local Y runs up from the joint and positive Z faces out. A cut is a set of section rings, a strand follows a curved centre line, and bead makes soft details. Colour and depth vary along a surface. Paint features in paintFace in the coordinates of skull, and inspect both profiles as well as the front. Keep the low-detail version readable without the buckles, finger segments or small embroidery.

The head, hair, torso, gloves, footwear and any long train attach to the moving skeleton in figure(). Boots reuse a single mesh on two ankle transforms. The hand transforms also place the weapon. The face sheet uses a slot per player, shared by the rotating view, the map badges and the live actor. The head mesh has its own UVs and a Phong material. Sculpted garment surfaces use vertex colour. clearCast disposes the sheet, inspection backdrop, mesh buffers and instances before another recording populates these slots. The renderer only builds the requested levels of detail for the current cast.

The common skeleton and clothing families are still shared. The hand contact is a pose approximation. Weapons, helmets, skirts and capes can intersect in some poses. This pass does not replace the optional 2D view. No changes to careers, databases, the simulation, saved games, Original or Arena.

## Current direction · 29 December 2026

The owner replaced the miniature brief with grounded, stylised 3D. Sundertide uses a painted fantasy battlefield. Breachwire uses angular equipment, readable uniforms and warm and cool architectural surfaces. See [the gallery](PREVIEW.md) and [source notes](ASSET_MANIFEST.md). Earlier render measurements and screenshots below describe their respective revisions.

The 3D action remains local to the watched chapter. In sculpt.js, specify cross sections along a mesh's local Y axis. Each row gives height, width, depth, forward and lateral offsets and a shading value. The builder creates indexed surfaces, vertex normals and baked colour variations. Paint, steel and crystal use shared materials. The small projection simplifies profiles and changes to diffuse lighting. Terrain grain, wall shade and lane stones are baked once into the active floor texture. The camera and masks consume the existing gameplay grid.

In figures.js, use form, class and stable ID for faces, hair, cloaks, crests, tools and tactical gear. Keep equipment origins on the hand joints. All three shooter views use the same gun function. The close view adds detail. Animate from movement(), never wall time or the simulation random stream. The model test exercises every ID against every class at two detail levels. That is a transform check. Many designs share pieces, poses and effects. There are no individual scanned actors or production character meshes here.

Front-line infantry, bow ranks, sentries, cores, wards, jungle creatures and major objectives use the same material system. combat.js adds tapered trails, forks, light falloff and glints to recorded events. The street smoke shader rolls over an opaque shell. CPU cover and smoke tests remain authoritative. First-person and third-person controls and the existing Android fallback are unchanged.

## Combat and player cameras · 29 December 2026

In a Breachwire replay on Android, open **3D** and select **First person** or **Third person** in the scrollable playback controls. **Next agent** cycles living subjects. **Whole map** and Android Back leave the player lens. The previous standalone **POV** remains available. In the offline review, choose **Breachwire**, open the **Whole map** camera selector and select a player lens. Use the second selector to switch Operatives and **Fit map** to return. To see the same play from both views, pause before switching.

The two lenses use the same 3D models and simulation feed as the overhead camera. perspective.js fits the view to the selected Operative's yaw and the available space. Its shoulder camera tests both sides of a corner and the swept path to the subject. The first-person camera adds a separate hand and weapon pass. The ground view draws full walls on the blocked tiles, keeps the scene depth buffer, restricts the cast to team visibility, and checks rays from the subject and camera through walls and smoke. A selected Operative stays selected after elimination until the viewer switches. Teams and the chosen subject cannot change replay decisions.

In Sundertide, nameplates track the hero centre. The fitted map has fixed vertical mounts by roster slot and no neighbour-dependent placement. At closer distances the name sits above the resting head height. Overlapping characters can still have overlapping labels. During a close shot, recent visible casts appear in a strip below the action. The name and health stay together. **Settings → Action cards** toggles the skill readout.

combat.js samples recording time for the walk cycle, torso rotation, weapon swing, recoil, recovery and hit reaction. The renderer uses a family of visual effects for each recorded action type. The skill's own name comes from the cast. Stroke radii and timing are presentation, never additional damage areas. There are no new collisions, projectiles, simulation ticks or saved fields. These are articulated low-poly models with shared geometry. Close views are still prototypes.

## Laning and names · 31 / 28

The review opens in **Sundertide → Laning** on the whole map. Press **↺** to watch the first waves leave both bases. Choose **Follow → Kelm** to inspect the mid wave. The camera leaves space for the target of the last swing. Five models follow the local road direction, with the two archers behind the front line. Each bar shows that member's life. A hit brightens the bar and gold sparks indicate a hero's last hit.

Whole map starts with action cards. The 3D action, free, objective, fight and follow cameras keep these details on visible subjects when you zoom in. Each live hero has a short name and health bar. A cast adds its skill and visible recipients. Each Operative carries their actual gun label. A compact card adds current utility or a bomb task. An arrow marks an opponent and a plus marks an ally. There are no enclosing unit markers or leader lines. Where there is room beside the map, portraits and detail move into the margins. Turn off **Settings → Action cards** in the review or **Show actions** in Android for names and health only.

**Breachwire → Cinnabar · Defuse** opens halfway through Krait's defuse at C. Restart to see Wisp carry and plant. A top-centre gold bar follows Wisp's plant. A mint bar tracks Krait's defuse. The white edge marks the current percentage and the centre notch marks halfway. The bar stays available when action cards are off. In Android split view it appears once over the first-person camera. Seek in either direction to check that the indicator follows the recorded task. In **Cinnabar · 3**, defenders are interrupted before they finish. **Lantern Row · 4** includes a drop and pickup. The carrier ID remains in the match record for scoring. BombStatus.kt separates that ID from the active task and StudioFeed exports the phase for the shared 3D renderer. Team vision masks hidden actors.

**Whole map** uses the same compass direction after a resize. In Sundertide, blue starts in the lower left and red in the upper right. In Breachwire, read the sites from left to right. On Keelwater in round two the blue spawn is below the red spawn. A round can change starting sides. **Rotate** still turns the terrain by 45° per step.

The orthographic camera looks down at 45° from horizontal. One unit of height and one of ground depth each project to about 0.707 screen units. Free drag uses the same angle, including during a pinch. The fit reserves vertical space for the raised silhouettes and the bomb banner before drawing. On a phone the two teams' cards go above and below the board in portrait or down the sides where the width allows. When that would require increasing the visible span by more than 15%, keep the closer fit and place the details on the field. Toggling action cards leaves the camera still.

Camera changes leave the character rigs and world positions intact. Models can overlap in a packed spawn or melee. Use tap or **Follow** to inspect a single player. The terrain texture respects the renderer's texture size limit and caps its longest edge at 4096 pixels.

**Open a recent replay → 3D.** The current view remains available for comparison. The Android controls still own time, seek, speed, panels and player inspection. POV retains the existing first-person camera. Both 3D prototypes use an orthographic lens and genuine 3D geometry. The current test host runs Android code via Robolectric, which does not execute a GPU-backed WebView.

## Earlier Winter Shoals and three tactical venues · 29 / 26

Use **Fit map** in the offline review or **Whole map** in Android. The lens fits the walkable terrain plus a wall lip. Tap the fitted map, pinch and drag in either 3D viewer. The offline page also supports scroll, a side-marked action log and selecting 2-, 3- or 4-site rounds. Select **Lineup** and use **Rotate** to inspect the same rigs and weapon poses. In Android, cycle Camera to lineup. Inspection does not move anyone or reroll a match.

In the original Keelwater recording, tick 76 had four blue shots at red seat 6, and red 6 fired at blue 2. Tick 77 was smoke. The earlier renderer used a projectile and hit sparks for shields and turned the gun twice when aiming. A shield now shows an aegis and healing a plus. Friendly effects never draw hostile tracers. Vision filtering is applied to both participants. In the current version, team colours appear on the health lines and name cards.

The prototype has twelve specific hero and twelve specific operative assemblies for these recordings. A stag's hooves, a crab's legs and floating mantles animate from the replay stride or idle clock. Other drafts use the shared library. Close-up 3D towers and guards keep the 64% scale. At overview distances they have a separate screen-space minimum. Collision and siege rules remain in Kotlin. The previous measurements below describe the prior fixtures.

## Boundary

Calendar and Vault know nothing about drawing. StudioFeed reads an existing recorded Scene, one chapter at a time. Kotlin packs grid changes, per-team visibility masks, events including origin and impact cells, headings, draft, cover, life and equipment on a worker. StudioView accepts an allowlist of bundled files on a synthetic HTTPS origin. It disables network, navigation, local file access and content providers. No native object is exposed. A frame is submitted only when the prior request has returned. Graphics settings and camera controls are local to playback and never written to the career.

## Art pipeline

The owner-supplied gallery supersedes earlier pixel direction. No art from it is bundled. Start with the 12 Winter Shoals heroes and 12 Keelwater Operatives in StudioTest. Original parametric mesh parts use shared rigid bone transforms for pelvis, torso, head, upper/lower limbs and hand equipment. Step phase uses distance, heading comes from Bearing, and casts, impacts, reloads and channels use recorded state. This is rigid joint animation without soft skin weights. Equipment still has shared firing rigs. Geometry and colour definitions live in v3/app/src/main/assets/studio. No full roster bake. Slot-independent profiles use stable draft IDs. Other picks can use shared class variants during evaluation.

* stage.js pools instanced shapes and materials, lights and orthographic projection.
* figures.js defines proportions, head and hand assemblies and pose logic.
* terrain.js paints one ground sheet for the active grid and places cover, lanes, foliage, structures and pit models on its cells.
* show.js samples the current and following poses, resolves camera selection, applies team visibility and projects labels and impact cues.

| Material | sRGB anchors |
| --- | --- |
| Forest, foliage, sage, path, river, slate | #344D3B #52654B #818773 #79705D #465D69 #393C46 |
| Steel, concrete, sand, olive, brown, charcoal | #434B50 #777B76 #9B8B72 #646C58 #695650 #30363E |
| Teams, objective, healing, magic, damage | #459CE5 #D95050 #D6B454 #5DBA83 #9D79CE #DE8B48 |

Three.js comes from the npm three 0.160.1 tarball, build/three.min.js and LICENSE. Verified SHA-512 against registry metadata before copying. SHA-512 base64 is Bgl2wPJypDOZ1stAxwfWAcJ0WQf7QzlptsxkjYiURPz+n5k4RBDLsq+6f9Y75TYxn6aHLcWz+JNmwTOXWrQTBQ==. No third-party game assets or runtime downloads.

## Reproducing the preview

Use JDK 21 and SDK 36. From v3/ run the steps below. The review generator uses the standard Python library. The optional benchmark additionally needs Playwright for Python and Chromium on the host. These tools do not ship in Android. The benchmark uses software WebGL and a synchronous pixel read to wait for each completed render. This includes overhead that ordinary playback avoids.

```sh
../native-android/gradlew -p . --max-workers=1 :app:testDebugUnitTest --tests dev.uem.v3.StudioTest --tests dev.uem.v3.StudioComparisonTest
python3 tools/studio-review.py
# Optional review that opens halfway through the plant in round five
python3 tools/studio-review.py --plant V3-Progress.html
python3 tools/studio-check.py V3-Match-Studio.html
python3 tools/studio-benchmark.py
```

Open V3-Match-Studio.html locally in a WebGL browser. It includes the licensed library, app stage and ten replay chapters. **↺** plays from the start. The Android app has its own Compose controls, loadout, history and inspector. On Winter Shoals the current clips are Laning (wave 1), First contest (2), Regroup (4) and 6v6 (4), drawn from separate fixtures on revision 33. Archive v27 preserves the earlier wave 3 encounter. Breachwire includes Keelwater rounds 9 and 15, Cinnabar 11 and 13 and Lantern Row 2. [Screenshots](PREVIEW.md).

## Prior host measurements · Glass Caldera and Keelwater

| Camera or renderer | Sundertide median / p95 ms | Breachwire median / p95 ms |
| --- | ---: | ---: |
| Prior Canvas reference in Robolectric | 10.56 / 48.75 | 5.67 / 37.30 |
| Initial 3D stage at 2262c00, software WebGL | 381.3 / 564.7 | 416.1 / 591.2 |
| Cached overview and distant meshes, software WebGL | 88.9 / 137.0 | 34.8 / 79.8 |

All rows draw the same 65 and 97 recorded ticks at 640×360 with a fixed whole-map view. Canvas runs through the API 35 native graphics test and draws into a bitmap. Its stage setup took 27 and 95 ms. It ran during shared host activity. These are different rendering and timing paths, so do not compare them as device FPS. An initial WebGL run during Gradle and concurrent captures had median times above one second. Both 3D rows in the table were measured separately without those competing tasks. The test parses a chapter, creates the selected figures, draws the opening action view and the overview, then reads one pixel before sampling all ticks. This setup in a running browser took 6.64 / 5.37 seconds before and 5.34 / 4.49 seconds after the change. The browser, device WebView and app cold launch are excluded.

The overview caches the stationary terrain on the GPU, refreshes when map state or camera changes, and uses simpler mesh geometry at distance. A second depth pass prevents trees and high foreground walls hiding the observed actors. Median submitted triangles fell from 163,770 to 28,542 and from 115,596 to 10,578. Cached rendering trades an extra colour and depth target for reduced geometry. Chromium reported 20 active geometries, two textures and a coarse JS heap reading of 14.3 MB after each chapter, up from 12 geometries, one texture and 11.9 MB before. This is neither GPU memory nor app RSS.

## Validation gate

Keep this opt-in. Neither software path in the final 3D row meets the 33.3 ms target consistently. No real Android GPU, thermal sensors, 30/60 FPS guarantees or sustained mobile power measurements are available here. Profile one cold start and a continuous 30-minute replay loop on the Find N5. Measure app and renderer RSS, temperatures, battery drain, frame p50/p95/p99, recording preparation, background simulation time and camera switches. Check activity rotation and WebView recovery on a second device. Compare matched inputs before considering another architecture.

The live Winter Shoals draft and three tactical review venues use twelve different forms per side-pair. Other drafts reuse this library and earlier profiles. Additional roster-wide models, custom weapon skins, unique monster animation, cast-specific VFX, item art, UI portraits, travel and turn blending, detailed hand-painted finishing and more weapon-specific hand poses remain open. Some headgear, neutral models and weapon rigs are shared. This is a single-floor spectator. Low walls, partially visible roof lines and cutaways represent the navigation grid. No invented shoot-through windows, extra floors or changes to collision. Visibility masks control character rendering. The soft fog is a visual approximation. No claim of fully independent recognition for all 192 characters. Get the owner's visual review and real hardware data before scaling up.

## Whole map identification · 29 December

The new overview.js sets a minimum on the projected size of a hero, Operative or turret. Close shots still use the smaller fortress models. Zoom, camera and character size affect presentation only. The positions used for attacks, collision and targeting stay on the original grid.

An orthographic portrait pass renders twelve heads from the current rigs into one cached 256 × 192 sheet. The viewer places the two lineups in spare space around the board when available. In closer fits, players get individual tags. Names have a team-coloured health line and no connector to the model. Alternate palette and nameplate settings apply to both layouts.

The latest visible action lasts up to four simulation ticks (one second). A hostile arrow names the target. A plus marks assistance. Group hits from the same cast share a row. The replay supplies each skill name, equipped weapon, weapon family and event. The overview reads neither future casts nor unseen opponents' attacks. Vision must allow both the source and recipient at the time of the event and the current frame. A shield expiring on its owner never becomes a hit.

## Motion authoring · 29 December 2026

The [Codex Game Studios](https://github.com/ScrabyQ/Codex-Game-Studios/tree/09bd819) toolkit supplied the Godot animation reference and the prototype and smoke-check criteria for this change. The question was whether a shared Godot motion library can change how both titles move without making the spectator feed depend on another Android runtime. This was an in-session evaluation in the existing project. No external hooks, workflow installation or independent sign-off.

Use Godot 4.7.2 from the repository root for motion edits. The first command regenerates the asset and the second fails on a stale file.

```sh
godot --headless --path v3/motion --script bake.gd
godot --headless --path v3/motion --script bake.gd -- --check
```

Godot's Animation tracks supply contact, push-off, balance, arm swing and separate bow, strike, spell, throw, recoil, reload and bomb interaction envelopes. The generated clips.js contains 11 tracks with 49 phase samples per track in units of 0.0001. Shipping these samples keeps new engine binaries, imports and native libraries out of Android. No Godot install is needed to build V3 or play a match. A runtime migration would also have to replace the local data bridge, WebGL controls, team vision and mobile camera code. That migration is outside this change.

The replay stays at four recorded ticks per second. motion.js eases the distance along each recorded segment, samples the tracks and solves knees and elbows from hand and foot targets. Near views sweep sleeve and leg surfaces through both bone frames into one reusable buffer. Far actors keep the cheaper joint meshes. Replays use the same seek clock in the HTML viewer and in StudioView. Keep lookahead inside team visibility. Do not change match results to make a pose look better.

## Painted courts and harbour streets

The December 30 art revision is in the 3D viewer. The Android tactical Canvas remains available. Terrain reads the sheet from pigment.js, reflects tiles at their joins and paints only the current grid. Follow the existing site, shore and wall data when authoring a new paint layer. Blocked cells expose full-height facades for first person and chase, and low roofs for spectator cameras. Three r160 injects the art lighting pass before output conversion. If upgrading Three, test both shader chunks (sculpt.js and terrain.js) under real WebGL and compare the replay at the same time, camera and player. The browser inspector can check shader failures. Android host tests only validate the asset allowlist.

The rig draws a first layer of continuous limbs, then shaped armour, hair, sashes and equipment attached to the spine and hand joints. The mantle and head depend on the existing outfit family. Preserve stable character IDs, colours and equipment across map, lineup and player lenses. Fold highlights use vertex colour. Metallic glints and the broad cool shadow boundary use the existing lighting pass. Near views get the extra detailing. Small views retain simplified meshes. Ground texture dimensions retain the earlier 20, 34, 44 and 54 texels per cell and the 4096 cap. The connected plaster UVs follow the world grid, so exposed sections of the same building share their paint. Watch the cast seal and bolt only during a recorded ARC or STORM. Marks on an opponent require the existing replay event and vision checks. The viewer never awards damage or creates a target.
