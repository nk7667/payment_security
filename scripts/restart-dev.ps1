$ErrorActionPreference = "Stop"

function Stop-PortListener([int]$Port) {
  try {
    $conn = Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($null -ne $conn) {
      Stop-Process -Id $conn.OwningProcess -Force -ErrorAction SilentlyContinue
      Start-Sleep -Milliseconds 800
    }
  } catch {
    # ignore
  }
}

# Stop backend/frontend if running
Stop-PortListener 8443
Stop-PortListener 5173

# Start backend (keyring mode script)
Start-Process -FilePath "powershell" -ArgumentList @(
  "-NoProfile",
  "-ExecutionPolicy", "Bypass",
  "-File", "scripts\\run-backend-keyring.ps1"
) -WorkingDirectory "d:\\ns_tool\\code\\code\\payment_security"

# Start frontend dev server
Start-Process -FilePath "powershell" -ArgumentList @(
  "-NoProfile",
  "-Command",
  "Set-Location 'd:\ns_tool\code\code\payment_security\frontend'; npm run dev -- --host"
) -WorkingDirectory "d:\\ns_tool\\code\\code\\payment_security"

Write-Output "Restarted backend (8443) and frontend (5173)."

