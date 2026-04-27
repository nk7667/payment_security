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

# 粗暴篡改 amountCents：把第一个出现的 amountCents 数字替换成 999999
$tampered = $req -replace '"amountCents"\s*:\s*\d+', '"amountCents":999999'

Write-Host "`n=== 发送篡改后的请求（预期 signature_invalid）==="
$resp = CurlJson "POST" "https://localhost:8443/api/payments/initiate" $tampered
Write-Host $resp

