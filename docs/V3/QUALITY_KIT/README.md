# V3 match quality development kit
Prepared 1 January 2027 for **Sundertide** (original 6v6 MOBA) and **Breachwire** (original 6v6 tactical hero shooter).

**Start here:** [START_HERE.md](START_HERE.md), [MASTER_PROMPT.md](MASTER_PROMPT.md), [QUALITY_GATES.md](QUALITY_GATES.md). The owner's revised reference direction is MLBB + Wild Rift for Sundertide and VALORANT for Breachwire; the earlier cartoon/chibi direction is superseded for V3 only. Reference quality, not a recreation of those games. All V3 maps, names, ability kits, character designs, HUD, music and artwork must remain original or appropriately licensed. Keep all 6v6 and content requirements in [CONTENT_REQUIREMENTS.md](../CONTENT_REQUIREMENTS.md), including 120 MOBA heroes and distinct Support/Roamer roles. Preserve rules and existing signed app identity.

## What to open
| File | Purpose |
|---|---|
| [START_HERE.md](START_HERE.md) | Baseline findings, proposed migration path and exact tool order |
| [TOOLS.md](TOOLS.md) | Windows/local vs cloud, MCP configuration, testing commands |
| [REPOSITORIES.md](REPOSITORIES.md) | Verified repository metadata, scope, licence and selection |
| [reference gallery](../../../references/v3/index.html) | Original concept boards, existing V3 captures and source links (not copied commercial artwork) |
| [ART_DIRECTION.md](ART_DIRECTION.md) | Original visual standards, scene/character/animation/VFX targets |
| [ASSET_PIPELINE.md](ASSET_PIPELINE.md) | Rigged GLB workflow, secure offline WebView, inventory and asset manifest |
| [QUALITY_GATES.md](QUALITY_GATES.md) | Evidence-first tests and quality scorecard |
| [MASTER_PROMPT.md](MASTER_PROMPT.md) | One prompt for either agent |
| [PHASE_PROMPTS.md](PHASE_PROMPTS.md) | Specific tasks for each phase |
| [HANDOFF.md](HANDOFF.md) | Initial status and continuation template |
| [asset_manifest.csv](asset_manifest.csv) | Starting asset backlog, not generated game assets |
| [download-reference-repos.ps1](../../../scripts/v3-quality/download-reference-repos.ps1) | Optional reviewed reference clones, outside project |
| [download_reference_repos.py](../../../scripts/v3-quality/download_reference_repos.py) | Cross-platform alternative, dry run by default |
| [check-tools.ps1](../../../scripts/v3-quality/check-tools.ps1) | Read-only local environment inventory |

Existing project guidance in root AGENTS.md, CLAUDE.md and docs/V3 remains authoritative. Do not skip the existing replay test infrastructure. This kit is documentation and reference material; no live renderer or simulation edits were made.