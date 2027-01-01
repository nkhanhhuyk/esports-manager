# Four-character studio lab

Work only on the V3 branch. See docs/V3/QUALITY_KIT for the approval boundary. No installation, APK, asset purchases or external art. Generated art stays in a private scratch directory. Start from the repository root after running V3 StudioTest. Use an absolute path without spaces for LAB.

```sh
export LAB=/path/to/new/scratch
mkdir -p "$LAB"
(cd "$LAB" && npm install --ignore-scripts --no-audit --no-fund three@0.160.0 gltf-validator@2.0.0-dev.3.10 @gltf-transform/core@4.1.1 @gltf-transform/functions@4.1.1)
python3 -I v3/tools/studio-review.py "$LAB/base.html"
python3 -I v3/quality/atlas.py "$LAB/assets"
blender -b -t 1 --factory-startup --python-exit-code 1 --python v3/quality/sculpt.py -- "$LAB/assets"
cp v3/quality/check.mjs "$LAB/"
(cd "$LAB" && node check.mjs)
python3 -I v3/quality/capture.py "$LAB/base.html" "$LAB/pre"
```

Each packed Blender source contains an armature with named NLA tracks, one painted 512px colour atlas and a 512px PBR metal/roughness map, hand-defined costume panels, three skinned resolutions, wrist attachments and a back anchor. The authored profile curves and UV patterns are the rebuildable source for the candidates. Artist finishing, deformations and contact review remain open. Capture records the actual viewer, fixed quarter-tick times and unaltered HUD. The optional third argument takes a JSON list of [clip, camera, slot, tick, zoom, azimuth step, vision, width, height]. Use a clean output folder for every revision.

After validation, bundle an **isolated review** and render comparisons.

```sh
python3 -I v3/quality/build.py "$LAB"
python3 -I v3/quality/capture.py "$LAB/pilot.html" "$LAB/post"
python3 -I v3/quality/reel.py "$LAB"
for title in Breachwire Sundertide; do
  python3 -I v3/quality/capture.py "$LAB/pilot.html" "$LAB/$title" "$LAB/$title.json"
  ffmpeg -framerate 8 -i "$LAB/$title/%03d.jpg" -c:v libx264 -pix_fmt yuv420p -crf 16 -movflags +faststart "$LAB/$title.mp4"
done
```

The loader is Three.js r160 from npm (MIT, licence included at build), adapted for classic inline scripts, triangle lists only and embedded PNGs via data URLs. No runtime module/network requests. All payloads are pinned to validation output. Study shots are shortcuts within the existing review viewer, which still owns playback and team vision. Switch titles and play any recording. Only available candidates in that draft are decoded. The other participants and the existing first-person camera rig, event logic and environment use production studio code. Surfaces, equipment and spell accents extend it in the lab only. No external references or review models are part of the Android app.

## Reproducing the evidence

Keep the baseline and pilot alongside each other. Use the same Lab folder for glTF checks, the two HTML files and captures. After the commands above:

```sh
python3 -I v3/quality/gallery.py "$LAB"
python3 -I v3/quality/check-gallery.py "$LAB"
python3 -I v3/quality/report.py "$LAB"
```

Capture uses Chromium + SwiftShader without network access. It asks the game's WebGL renderer and HUD to draw, reads back those canvases and saves JPEGs. A movie samples one frame per half tick (eight per second) and lasts 15.125 seconds. That sampling rate is independent of achievable playback FPS. The standalone studio header and playback controls are outside the game canvases. The audit deliberately reads back pixels, tests rewind and hidden actors, switches back to the legacy cast in the same scene and checks disposal. The timed legacy and candidate renders share the pilot landscape. Paired screenshots compare the unmodified studio export with the complete pilot, including environment changes. The report verifies all ten embedded chapters in order against StudioTest, plus each bundled GLB against validation.json. They cannot establish phone performance. If interrupting a run, only resume with the same plan and same assets for already-captured shots. Use empty directories when an earlier frame could change.
