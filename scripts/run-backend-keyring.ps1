$ErrorActionPreference = "Stop"

# 1) Kill anything listening on 8443
$conn = Get-NetTCPConnection -LocalPort 8443 -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
if ($conn) {
  Stop-Process -Id $conn.OwningProcess -Force -ErrorAction SilentlyContinue
  Start-Sleep -Seconds 2
}

# 2) Enable tx keyring mode
$env:APP_TX_KEYRING_ENABLED = "true"
$env:APP_TX_KEYRING_BOOTSTRAP_IF_MISSING = "true"
$env:APP_TX_KEYRING_ROTATE_ENABLED = "false" # set "true" to enable auto-rotation job

Set-Location "d:\ns_tool\code\code\payment_security\backend"
mvn -q spring-boot:run

