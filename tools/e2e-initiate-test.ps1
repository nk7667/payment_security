$ErrorActionPreference = 'Stop'

$base = $env:BASE_URL
if ([string]::IsNullOrWhiteSpace($base)) { $base = 'https://localhost:8444' }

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

  $args = @("-k", "-sS", "-X", $method, $url)
  foreach ($h in ($headers | Where-Object { $_ -and $_.Trim().Length -gt 0 })) {
    $args += @("-H", $h)
  }
  if ($bodyArg) { $args += @($bodyArg, $bodyVal) }

  $out = & curl.exe @args
  Remove-Item -Force -ErrorAction SilentlyContinue $tmp
  return $out
}

Write-Host ("BASE_URL=" + $base)

# 1) Register -> get access token + tx signing context
$username = "u" + (Get-Random -Maximum 1000000)
$regBody = @{ username = $username; password = "Password123!"; deviceInfo = "win-test-device-001" } | ConvertTo-Json -Compress
$regJson = CurlJson "POST" "$base/api/auth/register" @("content-type: application/json") $regBody
$reg = $regJson | ConvertFrom-Json

Write-Host ("REGISTER_OK username=" + $username)

$access = $reg.accessToken
$txKid = $reg.txKid
$txKeyB64Url = $reg.txHmacKeyB64Url

# 2) Get RSA public key
$keysJson = CurlJson "GET" "$base/api/keys/rsa-public" @() $null
$keys = $keysJson | ConvertFrom-Json
$pubDerB64 = $keys.publicKey

# 3) Build initiate JSON with Node (RSA-OAEP-SHA256 unwrap compatible + AES-256-GCM)
$js = @'
const crypto = require("crypto");
function b64urlToBuf(s){ s=s.replace(/-/g,'+').replace(/_/g,'/'); const pad='==='.slice((s.length+3)%4); return Buffer.from(s+pad,'base64'); }
function urlEncode(s){ return encodeURIComponent(s).replace(/[!'()*]/g, c => '%' + c.charCodeAt(0).toString(16).toUpperCase()); }
const access=process.env.ACCESS;
const txKid=process.env.TX_KID;
const txKeyB64Url=process.env.TX_KEY;
const pubDerB64=process.env.PUB_DER_B64;
const orderId=process.env.ORDER_ID;
const amountCents=parseInt(process.env.AMOUNT,10);
const payee=process.env.PAYEE;
const timestamp=parseInt(process.env.TS,10);
const nonce=process.env.NONCE;
const payload=JSON.parse(b64urlToBuf(access.split('.')[1]).toString('utf8'));
const userId=payload.sub;
const params={amount:String(amountCents),kid:txKid,nonce,orderId,payee,timestamp:String(timestamp),userId};
const canonical=Object.keys(params).sort().map(k=>urlEncode(k)+'='+urlEncode(params[k])).join('&');
const hmacKey=b64urlToBuf(txKeyB64Url);
const signature=crypto.createHmac('sha256',hmacKey).update(canonical,'utf8').digest('base64url');
const aesKey=crypto.randomBytes(32);
const iv=crypto.randomBytes(12);
const aad=`orderId=${orderId}&userId=${userId}&timestamp=${timestamp}`;
const cipher=crypto.createCipheriv('aes-256-gcm',aesKey,iv);
cipher.setAAD(Buffer.from(aad,'utf8'));
const pt=Buffer.from(JSON.stringify({cardNumber:'4111111111111111',cvv:'123'}),'utf8');
const c1=cipher.update(pt); const c2=cipher.final(); const tag=cipher.getAuthTag();
const ciphertext=Buffer.concat([c1,c2,tag]);
const pubDer=Buffer.from(pubDerB64,'base64');
const pubKey=crypto.createPublicKey({key:pubDer,format:'der',type:'spki'});
const encryptedKey=crypto.publicEncrypt({key:pubKey,padding:crypto.constants.RSA_PKCS1_OAEP_PADDING,oaepHash:'sha256'},aesKey);
const body={orderId,amountCents,payee,timestamp,nonce,kid:txKid,signature,encryptedFields:{encryptedKeyB64:encryptedKey.toString('base64url'),ivB64:iv.toString('base64url'),ciphertextB64:ciphertext.toString('base64url'),aad}};
process.stdout.write(JSON.stringify(body));
'@

$jsFile = Join-Path $env:TEMP ("paysec-build-" + [guid]::NewGuid().ToString("N") + ".js")
Set-Content -NoNewline -Encoding UTF8 -Path $jsFile -Value $js

$env:ACCESS = $access
$env:TX_KID = $txKid
$env:TX_KEY = $txKeyB64Url
$env:PUB_DER_B64 = $pubDerB64
$env:ORDER_ID = [guid]::NewGuid().ToString()
$env:AMOUNT = "100"
$env:PAYEE = "merchant-001"
$env:NONCE = ([guid]::NewGuid().ToString("N"))
$env:TS = [string]([DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds())

$initBody = & node $jsFile
Remove-Item -Force -ErrorAction SilentlyContinue $jsFile

# 4) POST initiate
$resp = CurlJson "POST" "$base/api/payments/initiate" @("content-type: application/json", ("authorization: Bearer " + $access)) $initBody
Write-Host "INITIATE_RESPONSE_JSON="
Write-Host $resp

