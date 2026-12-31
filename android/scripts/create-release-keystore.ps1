param(
  [string]$KeystorePath = "keystore/slingshot-release-key.jks",
  [string]$Alias = "slingshot-key",
  [int]$ValidityDays = 10000
)

$ErrorActionPreference = 'Stop'

if (-not (Test-Path "keystore")) {
  New-Item -ItemType Directory -Path "keystore" | Out-Null
}

$jdkKeytool = "C:\Program Files\Java\jdk-24\bin\keytool.exe"
if (-not (Test-Path $jdkKeytool)) {
  $jdkKeytool = "keytool"
}

Write-Host "Creating release keystore at: $KeystorePath" -ForegroundColor Cyan

$storePasswordSecure = Read-Host "Enter keystore password" -AsSecureString
$keyPasswordSecure = Read-Host "Enter key password (usually same)" -AsSecureString

function ConvertTo-PlainText([SecureString]$secure) {
  $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
  try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr) }
  finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
}

$storePassword = ConvertTo-PlainText $storePasswordSecure
$keyPassword = ConvertTo-PlainText $keyPasswordSecure

& $jdkKeytool -genkeypair -v `
  -keystore $KeystorePath `
  -alias $Alias `
  -keyalg RSA -keysize 2048 `
  -validity $ValidityDays `
  -storepass $storePassword `
  -keypass $keyPassword `
  -dname "CN=Slingshot, OU=Games, O=Siteliv, L=Unknown, S=Unknown, C=US"

Write-Host "Done. Keystore created: $KeystorePath" -ForegroundColor Green
