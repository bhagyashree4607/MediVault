$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..\frontend")
npm.cmd ci
if ($LASTEXITCODE -ne 0) { throw "npm ci failed" }
npm.cmd run dev
if ($LASTEXITCODE -ne 0) { throw "Vite exited with code $LASTEXITCODE" }
