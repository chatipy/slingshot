param(
  [string]$PropertiesPath = "keystore.properties",
  [string]$StoreFile = "keystore/slingshot-release-key.jks",
  [string]$KeyAlias = "slingshot-key"
)

$ErrorActionPreference = 'Stop'

Write-Host "Writing $PropertiesPath (gitignored)" -ForegroundColor Cyan

$storePasswordSecure = Read-Host "Enter storePassword" -AsSecureString
$keyPasswordSecure = Read-Host "Enter keyPassword" -AsSecureString

function ConvertTo-PlainText([SecureString]$secure) {
  $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
  try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr) }
  finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
}

$storePassword = ConvertTo-PlainText $storePasswordSecure
$keyPassword = ConvertTo-PlainText $keyPasswordSecure

$content = @(
  "storeFile=$StoreFile",
  "keyAlias=$KeyAlias",
  "storePassword=$storePassword",
  "keyPassword=$keyPassword"
) -join "`n"

Set-Content -Path $PropertiesPath -Value $content -Encoding ASCII

Write-Host "Done." -ForegroundColor Green
