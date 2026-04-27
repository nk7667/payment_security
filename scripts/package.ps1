$ErrorActionPreference = "Stop"

Set-Location "d:\ns_tool\code\code\payment_security"

$zip = "payment_security.zip"
if (Test-Path $zip) { Remove-Item $zip -Force }

# Keep directory structure; exclude heavy build artifacts / deps.
# This PowerShell may not support Compress-Archive -Exclude, so we stage files first.
$stageRoot = Join-Path (Get-Location).Path ".package-staging"
$stageDir = Join-Path $stageRoot "payment_security"
if (Test-Path $stageRoot) { Remove-Item $stageRoot -Recurse -Force }
New-Item -ItemType Directory -Path $stageDir | Out-Null

function Copy-Dir([string]$src, [string]$dst, [string[]]$excludeDirs) {
  if (-not (Test-Path $src)) { return }
  New-Item -ItemType Directory -Path $dst -Force | Out-Null
  $xd = @()
  foreach ($d in $excludeDirs) { $xd += @("/XD", $d) }
  # /E: include subdirs; /NFL /NDL: reduce noise; /R:0 /W:0: no retries
  robocopy $src $dst /E /R:0 /W:0 /NFL /NDL @xd | Out-Null
}

Copy-Dir "backend" (Join-Path $stageDir "backend") @("target")
Copy-Dir "frontend" (Join-Path $stageDir "frontend") @("node_modules", "dist")
Copy-Dir "docs" (Join-Path $stageDir "docs") @()
Copy-Dir "scripts" (Join-Path $stageDir "scripts") @()
Copy-Dir "tools" (Join-Path $stageDir "tools") @()
if (Test-Path "README.md") { Copy-Item "README.md" (Join-Path $stageDir "README.md") -Force }

Compress-Archive -Path $stageDir -DestinationPath $zip -Force
$null = Remove-Item $stageRoot -Recurse -Force -ErrorAction SilentlyContinue
$root = (Get-Location).Path
Write-Output ("Created " + (Join-Path $root $zip))

