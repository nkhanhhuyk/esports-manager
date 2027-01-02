# Four-character studio lab

Work only on the V3 branch. See docs/V3/QUALITY_KIT for the approval boundary. The lab does not install an APK. The original WebP source atlases and their provenance are in [textures](textures/README.md). Packed .blend files, generated GLBs and the large review files stay in private scratch. The rebuild also uses ImageMagick convert, Pillow, Blender, Node, Chromium, Python Playwright, FFmpeg and ffprobe. Start from the repository root after running V3 StudioTest. Use an absolute path without spaces for LAB.

```sh
export LAB=/path/to/new/scratch
mkdir -p "$LAB"
(cd "$LAB" && npm install --ignore-scripts --no-audit --no-fund three@0.160.0 gltf-validator@2.0.0-dev.3.10 @gltf-transform/core@4.1.1 @gltf-transform/functions@4.1.1)
python3 -I v3/tools/studio-review.py "$LAB/base.html"
python3 -I v3/quality/atlas.py "$LAB/assets"
blender -b -t 1 --factory-startup --python-exit-code 1 --python v3/quality/sculpt.py -- "$LAB/assets"
cp v3/quality/check.mjs "$LAB/"
(cd "$LAB" && node check.mjs)
python3 -I v3/quality/inspect-rigs.py "$LAB"
python3 -I v3/quality/capture.py "$LAB/base.html" "$LAB/pre"
```

Each packed Blender source contains an armature with named NLA tracks, one painted 1024px colour atlas and a 256px PBR metal/roughness map, hand-defined costume panels, three skinned resolutions, wrist attachments and a back anchor. The authored profile curves and UV patterns are the rebuildable source for the candidates. Artist finishing, deformations and contact review remain open. Capture records the actual viewer, fixed quarter-tick times and unaltered HUD. The optional third argument takes a JSON list of [clip, camera, slot, tick, zoom, azimuth step, vision, width, height]. Use a clean output folder for every revision.

After validation, bundle an **isolated review** and render comparisons.

```sh
python3 -I v3/quality/build.py "$LAB"
python3 -I v3/quality/capture.py "$LAB/pilot.html" "$LAB/post"
python3 -I v3/quality/reel.py "$LAB"
for title in Breachwire Sundertide; do
  python3 -I v3/quality/capture.py "$LAB/pilot.html" "$LAB/$title" "$LAB/$title.json"
  ffmpeg -framerate 16 -i "$LAB/$title/%03d.jpg" -c:v libx264 -pix_fmt yuv420p -crf 16 -movflags +faststart "$LAB/$title.mp4"
done
```

The loader is Three.js r160 from npm (MIT, licence included at build), adapted for classic inline scripts, triangle lists only and embedded PNGs via data URLs. No runtime module/network requests. All payloads are pinned to validation output. Study shots are shortcuts within the existing review viewer, which still owns playback and team vision. Switch titles and play any recording. Only available candidates in that draft are decoded. The other participants and the existing first-person camera rig, event logic and environment use production studio code. Surfaces, equipment and spell accents extend it in the lab only. No external references or review models are part of the Android app.

## Reproducing the evidence

Keep the baseline and pilot alongside each other. Use the same Lab folder for glTF checks, the two HTML files and captures. After the commands above:

```sh
python3 -I v3/quality/gallery.py "$LAB"
python3 -I v3/quality/check-gallery.py "$LAB"
python3 -I v3/quality/check-tour.py "$LAB"
python3 -I v3/quality/report.py "$LAB"
```

Capture uses Chromium + SwiftShader without network access. It asks the game's WebGL renderer and HUD to draw, reads back those canvases and saves JPEGs. Study 3 samples four frames per tick (16 per second). With both endpoints included each movie lasts 15.0625 seconds. Studies 1 and 2 used eight frames per second. That sampling rate is independent of achievable playback FPS. The standalone studio header and playback controls are outside the game canvases. The audit deliberately reads back pixels, tests rewind and hidden actors, switches back to the legacy cast in the same scene and checks disposal. The timed legacy and candidate renders share the pilot landscape. By default the pairs compare the unmodified studio export and the complete pilot. For a subsequent review, put the immediately preceding pilot from the earlier review in `previous.html` and use its `post` folder as the new `pre` instead of capturing `base.html`. Check the prior lab hash against the original results. The gallery labels this comparison “Previous study” and supports side-by-side, sliding and full-width views. The report verifies all ten embedded chapters in order against StudioTest, plus each bundled GLB against validation.json. It also compares all 72 embedded gallery images byte for byte with the captures and decodes both H.264 streams with ffprobe to check the frame counts, timing and dimensions. These tests cannot establish phone performance. If interrupting a run, only resume with the same plan and same assets for already-captured shots. Use empty directories when an earlier frame could change.


## Opening the refinement study

`tour.html` uses the same renderer and data as `pilot.html` with extra study framing for visible exchanges. It opens the lane cast on High. The first Breachwire tap opens the approach behind Belt. The Study shots menu includes a first-person sight line. Fit map and the replay selectors remain available. Test both views before sharing the file. The offline harness uses the actual window size and controls, checks active model, both ends of the opening lane cast, GL errors and canvas aspect at the four phone and foldable layouts, then selects first person and returns to the map. Keep `pilot.html` for timed captures.

## Study 3

The front and back sheets live in [textures](textures/README.md). `atlas.py` packs each pair into one 768 × 1024 area plus a swatch strip on a square map. `shell` in `sculpt.py` converts the garment sections to shared seam vertices with separate UVs on each side. Move the front and rear landmarks together if editing a style. Preserve HandR and HandL skin groups for the first-person glove extracts. Check shoulder bridges at maximum reach and the slanted hat brim from above.

In the guided viewer choose a **portrait** under **Study shots**, then drag sideways to turn the model. Use **−** to step back to a full-body view. The lab capture and interactive tour have separate hashes. Keep the same pilot for the whole evidence run. The body projection review is recorded in [review3](../../docs/V3/QUALITY_KIT/evidence/review3).

### Hand contact and recordings

The trigger hand and support hand are separate targets in gun space. `supportRig` solves each elbow from the imported bone lengths and the target centre. During a reload the support target travels to the magazine. The solver restores the previous unsolved animation pose before sampling again so scrubbing cannot compound the correction. It leaves the original objective, ability, falling and hidden-unit logic alone. `audit.js` checks both grip points from the actual skinned bones in model view and compares a repeat frame after seeking to the reload.

The current reel uses four samples per 250 ms replay tick. Each of the two clips has 241 original renderer samples from tick 0 to 60 at 704 × 396 and plays at 16 frames per second. Capture rate is independent of the phone graphics settings. A frame's presence in these recordings does not establish live device performance.
