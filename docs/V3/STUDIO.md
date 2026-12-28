# V3 match studio · prototype

**Open a recent replay → 3D.** The current view remains available for comparison. The Android controls still own time, seek, speed, panels and player inspection. POV retains the existing first-person camera. Both 3D prototypes use an orthographic lens and genuine 3D geometry. The current test host runs Android code via Robolectric, which does not execute a GPU-backed WebView.

## Boundary

Calendar and Vault know nothing about drawing. StudioFeed reads an existing recorded Scene, one chapter at a time. Kotlin packs grid changes, per-team visibility masks, events including origin and impact cells, headings, draft, cover, life and equipment on a worker. StudioView accepts an allowlist of bundled files on a synthetic HTTPS origin. It disables network, navigation, local file access and content providers. No native object is exposed. A frame is submitted only when the prior request has returned. Graphics settings and camera controls are local to playback and never written to the career.

## Art pipeline

The owner-supplied gallery supersedes earlier pixel direction. No art from it is bundled. Start with the 12 Glass Caldera heroes and 12 Keelwater Operatives in StudioTest. Original parametric mesh parts use shared rigid bone transforms for pelvis, torso, head, upper/lower limbs and hand equipment. Step phase uses distance, heading comes from Bearing, and casts, impacts, reloads and channels use recorded state. This is rigid joint animation without soft skin weights. Equipment still has shared firing rigs. Geometry and colour definitions live in v3/app/src/main/assets/studio. No full roster bake. Slot-independent profiles use stable draft IDs. Other picks can use shared class variants during evaluation.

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
