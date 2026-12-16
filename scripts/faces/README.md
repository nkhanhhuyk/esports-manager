# Face parts (facesjs)

The Android app draws player and staff faces with the parts and rules of **facesjs** (the zengm face editor's
library, Apache-2.0; see `third_party/facesjs/NOTICE.md`). Everything runs on the phone; this folder only builds the
part bundle the app reads, `native-android/app/src/main/assets/faces/parts.json`.

## Rebuild the bundle

Needed only when the facesjs parts change (a new facesjs version, or parts added to the owner's fork).

```bash
git clone https://github.com/nkhanhhuyk/facesjs /path/to/facesjs      # or the upstream zengm-games/facesjs
cd scripts/faces
npm ci                                                             # svgo 4.1.0 and svg-path-bbox 2.1.0
node build-face-parts.mjs /path/to/facesjs ../../native-android/app/src/main/assets/faces/parts.json \
  "github.com/nkhanhhuyk/facesjs@$(git -C /path/to/facesjs rev-parse HEAD) (facesjs <version>, Apache-2.0)"
```

The script processes every `svgs/<feature>/<id>.svg` exactly as facesjs's `tools/lib/process-svgs.js` does, keeps
facesjs's gender table and adds each part's bounding box (the method of facesjs's `faceToSvgString`). Then run
`FacesTest` (`./gradlew testDebugUnitTest --tests dev.uem.em.ui.FacesTest`): it draws every part a man can have.

**Faces stay the same for a seed only while the part lists stay the same.** Adding or removing parts of a feature
changes which part a seed picks, so most generated faces would change. Faces the owner set from the editor are
stored in full and do not change.

## Compare with facesjs itself (optional)

`FacesTest.sampleSheet` writes `app/build/faces/samples.json` (face configs) and `kt-<n>.png` (the app's drawing,
400 × 600). To check them against facesjs in a real browser, in a scratch folder (not in the repository):

1. Copy facesjs's `src/*.ts` (not the tests), write `svgs.ts` / `svgs-index.ts` from `parts.json` and bundle
   `display` with esbuild into an IIFE (`globalName: "facesjs"`; facesjs needs `dlv`, `dset` and `svg-path-bbox`).
2. In headless Chromium (Playwright), call `facesjs.display(div, face)` on a 400 × 600 `div` for each config and
   screenshot it.
3. Compare the pictures pixel by pixel.

On 16 Dec 2026 the owner's example face and 23 generated faces were compared this way; the results are in
`native-android/docs/UPGRADE_REPORT.md` (forty-seventh follow-up).
