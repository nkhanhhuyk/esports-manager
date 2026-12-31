# Tool installation and verification

This repo is a standalone Android Compose app with a WebGL renderer; install tools on the SAME machine/container where the coding agent will run. Cloud Claude Code / Codex sessions cannot automatically reach a Blender instance, device, or files on your laptop. Do not open a public network port or tunnel a local MCP to a cloud session. If cloud-only, use offline viewer and headless Blender (if available) plus a separate local art-preparation step. No paid API is necessary to begin.

## 1. Core
- Git: https://git-scm.com/downloads
- JDK 21 (the documented V3 build environment), SDK 36 and Android SDK platform-tools: https://developer.android.com/studio ; set ANDROID_HOME per machine. ADB is in platform-tools.
- Python 3.10+ and virtual env: https://www.python.org/downloads/
- Node.js LTS (for external tools only): https://nodejs.org/
- Blender (stable version): https://www.blender.org/download/ ; verify `blender --version`.
- FFmpeg (optional local frames/recordings): https://ffmpeg.org/download.html
- uv (for MCP for Blender): https://docs.astral.sh/uv/getting-started/installation/
- Keep licensed asset binaries out of Git by default; if owner approves storage and repo limits, Git LFS: https://git-lfs.com/. Never save API keys/credentials, SDK or signing keys to repo.
- Local Claude Code / Codex CLI: https://code.claude.com/docs/en/overview and https://developers.openai.com/codex/cli/ (follow tool's official installation docs).
- Run PowerShell `./scripts/v3-quality/check-tools.ps1` from the repository root; it does not install software or change settings. In Linux use `command -v git java adb node npm python3 blender ffmpeg uvx claude codex`; verify versions.

## 2. Playwright and offline screenshot tools (first priority)
Existing Python V3 review scripts are primary. Read them first and install Playwright in an isolated environment if missing:
```powershell
python -m venv .venv-v3-quality
.venv-v3-quality\Scripts\python.exe -m pip install playwright
.venv-v3-quality\Scripts\python.exe -m playwright install chromium
```
Use that Python executable, or Linux `.venv-v3-quality/bin/python`, below. Avoid overwriting packages or committing the virtual environment. Use the repo's normal offline instructions in TESTING.md.
Optional browser MCP for agent interactive inspection: https://github.com/microsoft/playwright-mcp
```sh
claude mcp add playwright -- npx @playwright/mcp@latest
codex mcp add playwright -- npx @playwright/mcp@latest
claude mcp list
codex mcp list
```
Review the release and pin a reviewed version instead of latest for reproducibility. On Windows, if npm launcher fails, use cmd /c npx with the same arguments. Check for existing server names before adding (do not overwrite). Restart agent and test by opening the offline review page and requesting a real screenshot. If MCP is unavailable, use direct Python Playwright as documented.

## 3. Blender and asset pipeline (highest art priority)
Current upstream name is MCP for Blender, formerly blender-mcp. https://github.com/ahujasid/mcp-for-blender — review upstream README/security and licence. Install Blender + uv, then review:
```sh
uvx mcp-for-blender setup --help
```
Upstream supports automatic setup `uvx mcp-for-blender setup`, which can modify BOTH local clients and install Blender addon. Only run after reviewing the changes, or use manual setup:
```sh
uvx mcp-for-blender install-addon
claude mcp add blender -- uvx mcp-for-blender
codex mcp add blender -- uvx mcp-for-blender
```
Do not duplicate an existing server; keep it local. Open Blender, connect addon per upstream instructions. Ask each agent to inspect a blank local scene, create a test object, apply a material and capture a viewport image. A server appearing in list isn't proof. Never send private project details or credentials to third-party tools. Do not enable optional remote model services by default. In cloud fallback use Blender's documented CLI:
```sh
blender --background --factory-startup --python-expr "import bpy; print(bpy.app.version_string)"
```
For actual export work, use small reviewed bpy scripts, a standard rig and glTF 2.0. Check exported models in a test viewer. Asset optimization: glTF Transform and Khronos Validator (see REPOSITORIES.md). Use audited pinned tool versions, validate asset licences and benchmark decoder support.

## 4. Android / replay verification
From Git checkout root:
```powershell
# One Gradle process only; ANDROID_HOME must be set.
cd v3
..\native-android\gradlew.bat -p . :app:testDebugUnitTest --tests dev.uem.v3.StudioTest --tests dev.uem.v3.StudioHostTest --tests dev.uem.v3.MotionTest --tests dev.uem.v3.VisorTest
cd ..
# after StudioTest exports app/build/studio recordings
python v3/tools/studio-review.py review.html
python v3/tools/studio-check.py review.html
python v3/tools/studio-moments.py review.html
```
Linux equivalent run `../native-android/gradlew -p . ...` inside v3, then from root `python3 ...`. Read existing TESTING.md, scripts and latest branch first; use documented timeouts and exact available recordings. Run normal full suite before integration and regression classes for changed areas. Do not treat historical passes as current results. Generated review files in scratch only; do not commit large recordings. Match replay correctness first.
For a device/emulator, run `adb devices -l`. If authorized test device exists, use `adb shell dumpsys gfxinfo dev.uem.v3`, Android Studio Profiler and Perfetto (https://developer.android.com/tools/perfetto); supported Android CLI capture: `adb shell screencap -p /sdcard/v3-test.png`, `adb pull /sdcard/v3-test.png`, then remove the temporary device file. Do not install over owner saves or sign with another key. Do not expose unrelated phone contents. Browser screenshots are not device screenshots.
For hardware GPU tests capture warm and cold load times, 12-unit combat, sustained 10-minute match, p50/p95/p99 frame times, memory and temperature; label desktop software, emulator and physical device separately.

## 5. Asset providers (optional)
- Free/licensed sources: https://quaternius.com/ (pack-level licence and rigs), https://kenney.nl/assets , https://polyhaven.com/ (materials), https://kaylousberg.itch.io/ (packs), Khronos glTF sample assets (each asset licence). Choose high-quality fantasy and tactical models that are not copies of commercial games; don't assume all packs fit final direction.
- Mixamo https://www.mixamo.com/ for animation/rigging; review Adobe terms, don't redistribute standalone animation files unless allowed.
- https://sketchfab.com/ and https://www.fab.com/ only with verified individual licence; check redistribution and engine-specific restrictions. Never download ripped game assets.
- Optional commercial services Meshy https://www.meshy.ai/ or Tripo https://www.tripo3d.ai/; charges and terms require explicit owner approval. Use original concepts, no commercial game screenshot-to-model generation.

## 6. Agent tool acceptance
Run an actual screenshot with Playwright; inspect pixel content, not just DOM. Test Blender connection on a sample; export a rigged GLB, validate it, load it offline and animate. Verify existing Kotlin replay tests; Android device detection only if present. Record exact versions, command/output and blocked permissions. Don't install arbitrary MCPs or duplicate existing architecture.
Optional cross-platform reference downloader: `python3 -I scripts/v3-quality/download_reference_repos.py --group Core` dry-run; add `--execute` after reviewing repos. On Windows use the PowerShell script or Python. If sibling directories aren't accessible in your agent's sandbox, open them only with appropriate permission or use upstream docs; do not disable sandbox protections.
