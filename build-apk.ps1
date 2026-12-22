# Compila y firma GoPet.apk sin Gradle: aapt2 + javac + d8 + zipalign + apksigner.
# Requisitos: JDK 17 y Android SDK (platforms;android-34, build-tools;34.0.0).
#   powershell -ExecutionPolicy Bypass -File build-apk.ps1         -> dist\GoPet.apk (API en internet)
#   powershell -ExecutionPolicy Bypass -File build-apk.ps1 -Dev    -> dist\GoPet-dev.apk (API de prueba, para el emulador)
param(
    [switch]$Dev,
    [string]$Api = $(if ($Dev) { 'http://10.0.2.2:8810/gopet' } else { 'https://api.prana-om.com/gopet' }),
    [string]$Sdk = $(if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:USERPROFILE\Android\sdk" }),
    [string]$Jdk = "$env:USERPROFILE\Android\jdk-17"
)
$ErrorActionPreference = 'Continue'   # los errores se detectan con $LASTEXITCODE
$here = $PSScriptRoot
$bt = Join-Path $Sdk 'build-tools\34.0.0'
$jar = Join-Path $Sdk 'platforms\android-34\android.jar'
$zxing = Join-Path $here 'libs\core-3.5.3.jar'
foreach ($p in $bt, $jar, "$Jdk\bin\javac.exe", $zxing) { if (-not (Test-Path $p)) { throw "No se encontro $p. Revisa -Sdk / -Jdk (ver README)." } }
$env:JAVA_HOME = $Jdk
$env:PATH = "$Jdk\bin;$env:PATH"
$utf8 = New-Object System.Text.UTF8Encoding $false

$out = Join-Path $here 'build'
if (Test-Path $out) { Remove-Item $out -Recurse -Force }
New-Item -ItemType Directory -Force "$out\gen\com\gothysoftware\gopet", "$out\classes", "$out\dex" | Out-Null

# Direccion de la API. Solo la version de prueba puede usar http sin cifrar.
[IO.File]::WriteAllText("$out\gen\com\gothysoftware\gopet\Config.java", "package com.gothysoftware.gopet;`n`n/** Lo genera build-apk.ps1. */`nfinal class Config {`n    static final String API = `"$Api`";`n}`n", $utf8)
$manifest = [IO.File]::ReadAllText("$here\AndroidManifest.xml", $utf8)
if ($Dev) { $manifest = $manifest.Replace('usesCleartextTraffic="false"', 'usesCleartextTraffic="true"') }
[IO.File]::WriteAllText("$out\AndroidManifest.xml", $manifest, $utf8)

Write-Host '1/6 Recursos (aapt2)'
& "$bt\aapt2.exe" compile --dir "$here\res" -o "$out\res.zip"
if ($LASTEXITCODE) { throw 'aapt2 compile fallo' }
& "$bt\aapt2.exe" link -o "$out\base.apk" -I $jar --manifest "$out\AndroidManifest.xml" --java "$out\gen" "$out\res.zip"
if ($LASTEXITCODE) { throw 'aapt2 link fallo' }

Write-Host '2/6 Java (javac)'
$src = @(Get-ChildItem "$here\src", "$out\gen" -Recurse -Filter *.java | ForEach-Object { $_.FullName })
& "$Jdk\bin\javac.exe" -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath $jar -classpath "$bt\core-lambda-stubs.jar;$zxing" -d "$out\classes" @src 2>&1 | ForEach-Object { "$_" } | Where-Object { $_ -notmatch '^Note:|warning' }
if ($LASTEXITCODE) { throw 'javac fallo' }

Write-Host '3/6 Dex (d8)'
$classes = @(Get-ChildItem "$out\classes" -Recurse -Filter *.class | ForEach-Object { $_.FullName })
& "$bt\d8.bat" --release --min-api 26 --lib $jar --output "$out\dex" $zxing @classes
if ($LASTEXITCODE) { throw 'd8 fallo' }

Write-Host '4/6 Empaquetado'
Copy-Item "$out\base.apk" "$out\unsigned.apk"
Push-Location "$out\dex"
& "$bt\aapt.exe" add "$out\unsigned.apk" classes.dex | Out-Null
Pop-Location
if ($LASTEXITCODE) { throw 'aapt add fallo' }
& "$bt\zipalign.exe" -p -f 4 "$out\unsigned.apk" "$out\aligned.apk"
if ($LASTEXITCODE) { throw 'zipalign fallo' }

Write-Host '5/6 Firma (apksigner)'
# La clave NO se sube al repo. Si no existe se crea; las actualizaciones tienen que firmarse siempre con la misma.
$ks = Join-Path $here 'signing\gopet.jks'
$props = Join-Path $here 'signing\keystore.properties'
if (-not (Test-Path $ks)) {
    New-Item -ItemType Directory -Force (Split-Path $ks) | Out-Null
    $bytes = New-Object byte[] 24
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    $pass = -join ($bytes | ForEach-Object { $_.ToString('x2') })
    & "$Jdk\bin\keytool.exe" -genkeypair -keystore $ks -alias gopet -keyalg RSA -keysize 2048 -validity 10000 -storepass $pass -keypass $pass -dname "CN=GoPet, O=Gothy Software, C=AR" 2>&1 | Out-Null
    "storePassword=$pass" | Set-Content $props -Encoding ASCII
    Write-Host "   Clave nueva en $ks (guardala: sin ella no se pueden publicar actualizaciones)."
}
$pass = ((Get-Content $props) -replace '^storePassword=', '')
$apk = Join-Path $here $(if ($Dev) { 'dist\GoPet-dev.apk' } else { 'dist\GoPet.apk' })
New-Item -ItemType Directory -Force (Split-Path $apk) | Out-Null
& "$bt\apksigner.bat" sign --v4-signing-enabled false --ks $ks --ks-key-alias gopet --ks-pass "pass:$pass" --key-pass "pass:$pass" --out $apk "$out\aligned.apk"
if ($LASTEXITCODE) { throw 'apksigner fallo' }

Write-Host '6/6 Verificacion'
$certs = & "$bt\apksigner.bat" verify --print-certs $apk
if ($LASTEXITCODE) { throw 'La firma no verifica' }
$certs | Select-Object -First 2
Write-Host ("APK listo: {0} ({1:N0} KB)" -f (Resolve-Path $apk).Path, ((Get-Item $apk).Length / 1KB))
