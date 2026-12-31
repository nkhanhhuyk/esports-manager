# Optional reference-only clones. Run from any directory. No build, install or execution.
[CmdletBinding(SupportsShouldProcess)]
param(
    [ValidateSet('Core','Tools','Alternative','AI','Web','Profiling')]
    [string[]]$Groups = @('Core'),
    [string]$Destination = '',
    [switch]$Execute
)
$ErrorActionPreference = 'Stop'
$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
if (-not $Destination) { $Destination = Join-Path (Split-Path $repoRoot -Parent) 'game-dev-references' }
$Destination = [System.IO.Path]::GetFullPath($Destination)
$comparison = [System.StringComparison]::OrdinalIgnoreCase
$prefix = $repoRoot.TrimEnd([System.IO.Path]::DirectorySeparatorChar, [System.IO.Path]::AltDirectorySeparatorChar) + [System.IO.Path]::DirectorySeparatorChar
if ($Destination.Equals($repoRoot, $comparison) -or $Destination.StartsWith($prefix, $comparison)) { throw 'Reference clones must be outside the repository.' }
$catalog = @{
    Core = @('mrdoob/three.js', 'KhronosGroup/glTF-Sample-Assets', 'KhronosGroup/glTF-Validator', 'donmccurdy/glTF-Transform', 'zeux/meshoptimizer')
    Tools = @('microsoft/playwright-mcp', 'ahujasid/mcp-for-blender')
    Alternative = @('google/filament', 'godotengine/godot-demo-projects', 'godotengine/tps-demo')
    AI = @('Mugen87/yuka', 'isaac-mason/recast-navigation-js')
    Web = @('gkjohnson/three-mesh-bvh', 'dimforge/rapier')
    Profiling = @('wolfpld/tracy', 'baldurk/renderdoc')
}
$selected = @($Groups | ForEach-Object { $catalog[$_] } | Sort-Object -Unique)
Write-Host "Destination: $Destination"
foreach ($repo in $selected) {
    $dir = Join-Path $Destination ($repo.Replace('/','--'))
    Write-Host "  https://github.com/$repo -> $dir"
}
if (-not $Execute) { Write-Host 'Dry run. Review repositories and licences, then rerun with -Execute if desired.'; return }
if (-not (Get-Command git -ErrorAction SilentlyContinue)) { throw 'Git not found.' }
if (-not $PSCmdlet.ShouldProcess($Destination, 'Clone reviewed reference repositories and record commits')) { return }
New-Item -ItemType Directory -Path $Destination -Force | Out-Null
$records = @()
foreach ($repo in $selected) {
    $dir = Join-Path $Destination ($repo.Replace('/','--'))
    if (Test-Path $dir) {
        Write-Warning "Already present, not updating: $dir"
        if (-not (Test-Path (Join-Path $dir '.git'))) { continue }
    } else {
        & git -c protocol.file.allow=never -c protocol.ext.allow=never clone --depth 1 --no-recurse-submodules "https://github.com/$repo.git" $dir
        if ($LASTEXITCODE -ne 0) { Write-Warning "Clone failed: $repo"; continue }
    }
    $remote = & git -C $dir remote get-url origin
    if ($LASTEXITCODE -ne 0 -or $remote -ne "https://github.com/$repo.git") {
        Write-Warning "Unexpected existing origin; skipping record: $dir"; continue
    }
    $sha = & git -C $dir rev-parse HEAD
    if ($LASTEXITCODE -eq 0) {
        $records += [pscustomobject]@{ repository=$repo; commit=($sha -join ''); folder=$dir; inspected=$false }
    }
}
$stamp = Get-Date -Format 'yyyyMMdd-HHmmss'
$records | Export-Csv -NoTypeInformation (Join-Path $Destination "reference-commits-$stamp.csv")
Write-Host 'Done. Review source, actual licence files and commits before using. No dependencies installed or integrated.'
