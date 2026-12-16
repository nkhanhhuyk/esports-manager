# facesjs in Ultimate Esports Manager

The cartoon faces of players and staff in the Android app come from **facesjs**, "a JavaScript library for
generating vector-based cartoon faces" by Jeremy Scheff (https://github.com/zengm-games/facesjs), the library behind
the zengm face editor (https://zengm.com/facesjs/editor/). It is licensed under the Apache License, Version 2.0; the
full text is in `LICENSE` next to this file.

Source used: the owner's fork https://github.com/nkhanhhuyk/facesjs, commit
`651b80320dcda3ed4d44cf0b3a45ecf0d80f4a5c` (25 Oct 2026), package version 5.0.4.

What the app contains, and what was changed:

* `native-android/app/src/main/assets/faces/parts.json`: the face parts from facesjs's `svgs/` folder, processed
  exactly as facesjs's own `tools/lib/process-svgs.js` does (svgo 4 with the same plugins), with facesjs's gender
  table (`tools/lib/genders.js`) and each part's bounding box added. Built by `scripts/faces/build-face-parts.mjs`.
  The drawings themselves are not modified.
* `native-android/app/src/main/java/dev/uem/em/faces/`: a Kotlin port of facesjs's `generate()` (src/generate.ts) and
  `display()` (src/display.ts, with the bounding-box method of src/faceToSvgString.ts), so faces are made and drawn
  on the phone without a browser, JavaScript or network. Changes from facesjs: men's faces only (the game is
  male-only); a seeded random generator instead of `Math.random()` so a person keeps one face; the colour palette
  (facesjs's four "races") chosen from the pool the person's names come from, else their nationality; shirts
  limited to facesjs's sleeved jerseys, the team's own style for everyone in a team, in the club's colours (the
  game's own table, `ui/TeamColors.kt`, not from facesjs); glasses a little more common (15 % instead of 10 %) and
  without the sports face mask; accessories less common (10 % instead of 20 %) and without eye black and the Santa
  hat; older staff may go grey or bald. The drawing itself follows facesjs's `display()` exactly, including how a
  browser shrinks stroke widths.
* Faces are kept in facesjs's JSON format, so the game's face editor (`ui/FaceEditor.kt`) reads and makes links of
  the zengm face editor (`https://zengm.com/facesjs/editor/#` followed by the face as base64 JSON, the editor's own
  link format). Opening that page needs a connection; nothing else does.
* A small SVG renderer of its own (`MiniSvg.kt`, `PathData.kt`), not from facesjs.

This game is not affiliated with or endorsed by facesjs or zengm.
