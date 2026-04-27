$ErrorActionPreference = 'Stop'

function CurlJson($method, $url, $json) {
  $tmp = New-TemporaryFile
  Set-Content -Path $tmp -Value $json -Encoding utf8
  try {
    curl.exe -k -sS -X $method $url -H "Content-Type: application/json" --data-binary "@$tmp"
  } finally {
    Remove-Item $tmp -Force
  }
}

Write-Host "1) 你需要先用前端页面成功发起一笔交易。"
Write-Host "2) 把那次 /api/payments/initiate 的 JSON 请求体粘贴到下面。"
$req = Read-Host "Paste initiate JSON"

Write-Host "`n=== 第一次重放（预期 nonce_replay）==="
$resp1 = CurlJson "POST" "https://localhost:8443/api/payments/initiate" $req
Write-Host $resp1

Write-Host "`n=== 第二次重放（仍预期 nonce_replay）==="
$resp2 = CurlJson "POST" "https://localhost:8443/api/payments/initiate" $req
Write-Host $resp2

