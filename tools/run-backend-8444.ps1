$ErrorActionPreference = 'Stop'
$env:SERVER_PORT = '8444'
Set-Location (Join-Path $PSScriptRoot '..\backend')
& .\mvnw.cmd -DskipTests spring-boot:run
