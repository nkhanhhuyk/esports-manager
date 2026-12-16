// Builds the offline face-part bundle used by the Android app (ui/Faces.kt).
//
// It runs the same SVG processing as facesjs (tools/lib/process-svgs.js, svgo 4 with the same plugins)
// and also stores each part's bounding box, computed the way facesjs's faceToSvgString does
// (getShapesBBox). The app then needs no browser, no network and no JavaScript to draw a face.
//
// Usage (from this folder, after `npm ci`):
//   node build-face-parts.mjs <facesjs checkout> <output json> [source label]
// Example:
//   node build-face-parts.mjs ~/facesjs ../../native-android/app/src/main/assets/faces/parts.json \
//     "github.com/nkhanhhuyk/facesjs@<commit>"

import fs from "node:fs";
import path from "node:path";
import { pathToFileURL } from "node:url";
import { optimize } from "svgo";
import { svgPathBbox } from "svg-path-bbox";

const [facesDir, outFile, sourceLabel] = process.argv.slice(2);
if (!facesDir || !outFile) {
  console.error("usage: node build-face-parts.mjs <facesjs dir> <output json> [source label]");
  process.exit(2);
}

const svgFolder = path.join(facesDir, "svgs");
const { genders } = await import(pathToFileURL(path.join(facesDir, "tools", "lib", "genders.js")).href);
const pkg = JSON.parse(fs.readFileSync(path.join(facesDir, "package.json"), "utf8"));

// The same options as facesjs tools/lib/process-svgs.js.
const svgoOptions = {
  multipass: true,
  plugins: [
    { name: "preset-default", params: { overrides: { convertColors: { convertCase: false } } } },
    "removeTitle",
    "removeViewBox",
    { name: "inlineStyles", params: { onlyMatchedOnce: false } },
    { name: "removeAttrs", params: { attrs: "(class)" } },
  ],
};

// ---- Bounding boxes: a copy of facesjs src/faceToSvgString.ts getShapesBBox ----
const identity = [1, 0, 0, 1, 0, 0];
const multiply = (m, n) => [
  m[0] * n[0] + m[2] * n[1],
  m[1] * n[0] + m[3] * n[1],
  m[0] * n[2] + m[2] * n[3],
  m[1] * n[2] + m[3] * n[3],
  m[0] * n[4] + m[2] * n[5] + m[4],
  m[1] * n[4] + m[3] * n[5] + m[5],
];
const parseTransform = (transform) => {
  let matrix = identity;
  if (!transform) return matrix;
  for (const [, type, args] of transform.matchAll(/(\w+)\s*\(([^)]*)\)/g)) {
    const nums = (args.match(/[-+]?(?:\d+\.?\d*|\.\d+)(?:e[-+]?\d+)?/gi) ?? []).map(Number);
    const [n0 = 0, n1, n2 = 0] = nums;
    let m;
    if (type === "matrix" && nums.length === 6) m = nums;
    else if (type === "translate") m = [1, 0, 0, 1, n0, n1 ?? 0];
    else if (type === "scale") m = [n0, 0, 0, n1 ?? n0, 0, 0];
    else if (type === "rotate") {
      const rad = (n0 * Math.PI) / 180, cos = Math.cos(rad), sin = Math.sin(rad);
      const cx = n1 ?? 0, cy = n2;
      m = [cos, sin, -sin, cos, cx - cos * cx + sin * cy, cy - sin * cx - cos * cy];
    } else if (type === "skewX") m = [1, 0, Math.tan((n0 * Math.PI) / 180), 1, 0, 0];
    else if (type === "skewY") m = [1, Math.tan((n0 * Math.PI) / 180), 0, 1, 0, 0];
    else continue;
    matrix = multiply(matrix, m);
  }
  return matrix;
};
const getAttributes = (s) => {
  const attributes = {};
  for (const [, name, value] of s.matchAll(/([\w:-]+)="([^"]*)"/g)) attributes[name] = value;
  return attributes;
};
const getShapesBBox = (xml) => {
  let bbox;
  for (const [, tag, attributesString] of xml.matchAll(/<(path|circle|ellipse)\b([^>]*)>/g)) {
    const attributes = getAttributes(attributesString);
    const [a, b, c, d, e, f] = parseTransform(attributes["transform"]);
    let x0, y0, x1, y1;
    if (tag === "path") {
      if (!attributes["d"]) continue;
      [x0, y0, x1, y1] = svgPathBbox(attributes["d"]);
    } else {
      const cx = parseFloat(attributes["cx"] ?? "0");
      const cy = parseFloat(attributes["cy"] ?? "0");
      const rx = parseFloat((tag === "circle" ? attributes["r"] : attributes["rx"]) ?? "0");
      const ry = parseFloat((tag === "circle" ? attributes["r"] : attributes["ry"]) ?? "0");
      [x0, y0, x1, y1] = [cx - rx, cy - ry, cx + rx, cy + ry];
    }
    const corners = [[x0, y0], [x1, y0], [x0, y1], [x1, y1]].map(([x, y]) => [a * x + c * y + e, b * x + d * y + f]);
    const xs = corners.map((p) => p[0]);
    const ys = corners.map((p) => p[1]);
    const s = [Math.min(...xs), Math.min(...ys), Math.max(...xs), Math.max(...ys)];
    bbox = bbox ? [Math.min(bbox[0], s[0]), Math.min(bbox[1], s[1]), Math.max(bbox[2], s[2]), Math.max(bbox[3], s[3])] : s;
  }
  return bbox;
};

const round = (x) => Math.round(x * 10000) / 10000;

const features = {};
let parts = 0;
for (const folder of fs.readdirSync(svgFolder).sort()) {
  const subfolder = path.join(svgFolder, folder);
  if (!fs.statSync(subfolder).isDirectory()) continue;
  const out = {};
  for (const file of fs.readdirSync(subfolder).sort()) {
    if (!file.endsWith(".svg")) continue;
    const id = path.basename(file, ".svg");
    const result = optimize(fs.readFileSync(path.join(subfolder, file), "utf8"), svgoOptions);
    const svg = result.data.replace(/.*<svg.*?>/, "").replace("</svg>", "");
    const bbox = getShapesBBox(`<g>${svg}</g>`);
    let gender = genders[folder]?.[id];
    if (gender === undefined) {
      console.warn(`Unknown gender for ${folder}/${id}`);
      gender = "female"; // as facesjs does
    }
    out[id] = { g: gender, b: bbox ? bbox.map(round) : null, s: svg };
    parts++;
  }
  features[folder] = out;
}

const bundle = {
  source: sourceLabel ?? `facesjs ${pkg.version}`,
  version: pkg.version,
  license: pkg.license,
  features,
};
fs.mkdirSync(path.dirname(outFile), { recursive: true });
fs.writeFileSync(outFile, JSON.stringify(bundle));
console.log(`Wrote ${parts} parts in ${Object.keys(features).length} features to ${outFile} (${fs.statSync(outFile).size} bytes)`);
