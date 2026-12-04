# Restores poc\backend to the frozen base (tag base-r1b) before a measured run.
# Usage (from poc\): .\tools\reset-backend.ps1
# Run outputs must be committed and tagged first (for example r1b-1-output); everything not committed in backend\ is discarded.
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot -Parent)
if (git status --porcelain -- backend) { throw 'backend has uncommitted changes: commit and tag the run output first.' }
git rm -r -q --ignore-unmatch backend
git clean -fdxq backend
git checkout base-r1b -- backend
git status --short -- backend
Write-Output 'backend restored to base-r1b (not committed). Start the run, then commit the output on top.'
