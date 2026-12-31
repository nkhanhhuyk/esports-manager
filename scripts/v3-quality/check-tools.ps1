# Read-only environment inventory. Does not start emulators or change config.
$ErrorActionPreference = 'Continue'
$commands = @('git','java','adb','node','npm','python','blender','ffmpeg','uvx','claude','codex')
foreach ($name in $commands) {
    $c = Get-Command $name -ErrorAction SilentlyContinue
    if ($c) { Write-Host "[FOUND] $name : $($c.Source)" } else { Write-Host "[MISSING/PATH] $name" }
}
if ($env:ANDROID_HOME) { Write-Host 'ANDROID_HOME is set' } else { Write-Host 'ANDROID_HOME not set' }
if ($env:JAVA_HOME) { Write-Host 'JAVA_HOME is set' } else { Write-Host 'JAVA_HOME not set' }
Write-Host 'Tool discovery only. Run relevant version and actual smoke checks in TOOLS.md. Local devices/MCP availability not proved.'
