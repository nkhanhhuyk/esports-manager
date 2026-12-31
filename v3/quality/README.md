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
