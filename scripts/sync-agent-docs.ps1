$ErrorActionPreference = 'Stop'
$repoRoot = Split-Path -Parent $PSScriptRoot
$source = Join-Path $repoRoot '.claude/docs'
$destination = Join-Path $repoRoot '.agents/docs'

Get-ChildItem -LiteralPath $source -Filter '*.md' -File | ForEach-Object {
    Copy-Item -LiteralPath $_.FullName -Destination $destination -Force
}

Write-Host "Synced Markdown docs from .claude/docs to .agents/docs."
