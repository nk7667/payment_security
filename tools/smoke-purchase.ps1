param(
  [string]$BaseUrl = 'https://localhost:8444'
)

$ErrorActionPreference = 'Stop'

function CurlJson([string]$method, [string]$url, [string[]]$headers, [string]$bodyJson) {
  $tmp = Join-Path $env:TEMP ("paysec-" + [guid]::NewGuid().ToString("N") + ".json")
  if ($null -ne $bodyJson) {
    Set-Content -NoNewline -Encoding UTF8 -Path $tmp -Value $bodyJson
    $bodyArg = "--data-binary"
    $bodyVal = "@$tmp"
  } else {
    $bodyArg = $null
    $bodyVal = $null
  }

  $curlArgs = @("-k", "-sS", "-X", $method, $url)
  foreach ($h in ($headers | Where-Object { $_ -and $_.Trim().Length -gt 0 })) {
    $curlArgs += @("-H", $h)
  }
  if ($bodyArg) { $curlArgs += @($bodyArg, $bodyVal) }

  $out = & curl.exe @curlArgs
  Remove-Item -Force -ErrorAction SilentlyContinue $tmp
  return $out
}

Write-Host ("BASE_URL=" + $BaseUrl)

$regBody = @{
  username   = "u" + (Get-Random -Maximum 1000000)
  password   = "Password123!"
  deviceInfo = "win-test-device-001"
} | ConvertTo-Json -Compress

$regJson = CurlJson "POST" "$BaseUrl/api/auth/register" @("content-type: application/json") $regBody
$reg = $regJson | ConvertFrom-Json
$access = $reg.accessToken
$authHdr = "authorization: Bearer " + $access

# One shopping wallet: initial 100.00 CNY
$accBody = @{ name = "Wallet"; initialAmount = "100.00" } | ConvertTo-Json -Compress
$accJson = CurlJson "POST" "$BaseUrl/api/accounts" @("content-type: application/json", $authHdr) $accBody
$acc = $accJson | ConvertFrom-Json
Write-Host ("ACCOUNT id=" + $acc.id + " balanceCents=" + $acc.balanceCents)

$idemp = [guid]::NewGuid().ToString("N")
$purBody = @{
  accountId        = $acc.id
  payee            = "merchant-001"
  amount           = "12.34"
  idempotencyKey   = $idemp
  productId        = "sku-demo-1"
} | ConvertTo-Json -Compress

$purResp = CurlJson "POST" "$BaseUrl/api/purchases" @("content-type: application/json", $authHdr) $purBody
Write-Host ("PURCHASE=" + $purResp)

$bal = (CurlJson "GET" "$BaseUrl/api/accounts/$($acc.id)" @($authHdr) $null) | ConvertFrom-Json
Write-Host ("BALANCE_AFTER_CENTS=" + $bal.balanceCents)

if ($bal.balanceCents -ne 8766) {
  throw "unexpected balance after 12.34 purchase from 100.00"
}
Write-Host "SMOKE_OK"
