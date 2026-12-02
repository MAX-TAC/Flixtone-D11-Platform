param(
    [string]$AndroidSdk = $env:ANDROID_HOME,
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$BuildTools = '36.0.0',
    [string]$Platform = 'android-33',
    [string]$PlatformKey,
    [string]$PlatformCertificate,
    [switch]$Unsigned
)
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
if (!$AndroidSdk) { $AndroidSdk = $env:ANDROID_SDK_ROOT }
if (!$AndroidSdk) { throw 'Pass -AndroidSdk pointing to a readable Android SDK.' }
if (!$JavaHome) { throw 'Pass -JavaHome pointing to JDK 21.' }
if (!$Unsigned -and (!$PlatformKey -or !$PlatformCertificate)) {
    throw 'Signing requires -PlatformKey and -PlatformCertificate; use -Unsigned for compile-only validation.'
}
if ($Unsigned -and ($PlatformKey -or $PlatformCertificate)) { throw 'Choose signing or -Unsigned, not both.' }
$androidJar = Join-Path $AndroidSdk "platforms\$Platform\android.jar"
$bt = Join-Path $AndroidSdk "build-tools\$BuildTools"
$javac = Join-Path $JavaHome 'bin\javac.exe'
$jar = Join-Path $JavaHome 'bin\jar.exe'
foreach ($required in @($androidJar,$javac,$jar,"$bt\aapt2.exe","$bt\d8.bat","$bt\zipalign.exe")) {
    if (!(Test-Path -LiteralPath $required -PathType Leaf)) { throw "Missing build dependency: $required" }
}
$env:JAVA_HOME = $JavaHome
$env:PATH = "$JavaHome\bin;$env:PATH"
$root = [IO.Path]::GetFullPath($PSScriptRoot)
$build = [IO.Path]::GetFullPath((Join-Path $root 'build'))
# Only delete this script's own build directory. Never follow a caller-supplied output path.
if ($build -ne "$root\build") { throw 'Unsafe build directory.' }
if (Test-Path -LiteralPath $build) {
    $item = Get-Item -LiteralPath $build -Force
    if ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Build directory must not be a junction or symlink.' }
    Remove-Item -LiteralPath $build -Recurse -Force
}
New-Item -ItemType Directory -Path "$build\gen","$build\classes","$build\dex" -Force | Out-Null
Push-Location $root
try {
    & "$bt\aapt2.exe" compile --dir res -o "$build\res.zip"
    if ($LASTEXITCODE) { throw 'aapt2 compile failed' }
    & "$bt\aapt2.exe" link -o "$build\resources.apk" -I $androidJar --manifest AndroidManifest.xml --java "$build\gen" "$build\res.zip"
    if ($LASTEXITCODE) { throw 'aapt2 link failed' }
    $sources = Get-ChildItem -LiteralPath "$root\src","$build\gen" -Recurse -Filter *.java -File
    # javac argfiles must quote paths and use forward slashes (spaces and Cyrillic are supported).
    $sourceArgs = $sources | ForEach-Object { '"' + $_.FullName.Replace('\','/') + '"' }
    [IO.File]::WriteAllLines("$build\sources.txt",$sourceArgs,[Text.UTF8Encoding]::new($false))
    & $javac '-J-Dfile.encoding=UTF-8' -encoding UTF-8 --release 11 -classpath $androidJar -d "$build\classes" "@$build\sources.txt"
    if ($LASTEXITCODE) { throw 'javac failed' }
    & $jar cf "$build\classes.jar" -C "$build\classes" .
    if ($LASTEXITCODE) { throw 'jar failed' }
    & "$bt\d8.bat" --release --min-api 33 --lib $androidJar --output "$build\dex" "$build\classes.jar"
    if ($LASTEXITCODE) { throw 'd8 failed' }
    Copy-Item -LiteralPath "$build\resources.apk" -Destination "$build\packed.apk"
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::Open("$build\packed.apk",[IO.Compression.ZipArchiveMode]::Update)
    try {
        foreach ($dex in Get-ChildItem -LiteralPath "$build\dex" -Filter *.dex -File) {
            [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip,$dex.FullName,$dex.Name,[IO.Compression.CompressionLevel]::Optimal) | Out-Null
        }
        foreach ($asset in Get-ChildItem -LiteralPath "$root\assets" -Recurse -File) {
            $relative = $asset.FullName.Substring(("$root\assets").Length+1).Replace('\','/')
            [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip,$asset.FullName,"assets/$relative",[IO.Compression.CompressionLevel]::Optimal) | Out-Null
        }
    } finally { $zip.Dispose() }
    $output = "$build\flixtone-home-8054-unsigned.apk"
    & "$bt\zipalign.exe" -f 4 "$build\packed.apk" $output
    if ($LASTEXITCODE) { throw 'zipalign failed' }
    $signer = 'UNSIGNED — not installable'
    if (!$Unsigned) {
        $pem = [IO.File]::ReadAllText((Resolve-Path -LiteralPath $PlatformCertificate).Path)
        $certBytes = [Convert]::FromBase64String(($pem -replace '-----BEGIN CERTIFICATE-----|-----END CERTIFICATE-----|\s',''))
        $cert = [Security.Cryptography.X509Certificates.X509Certificate2]::new($certBytes)
        try { $fingerprint = $cert.GetCertHashString([Security.Cryptography.HashAlgorithmName]::SHA256).ToLowerInvariant() } finally { $cert.Dispose() }
        if ($fingerprint -ne 'c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8') { throw 'Certificate does not match the 8054 platform key.' }
        $output = "$build\flixtone-home-8054.apk"
        & "$bt\apksigner.bat" sign --key $PlatformKey --cert $PlatformCertificate --out $output "$build\flixtone-home-8054-unsigned.apk"
        if ($LASTEXITCODE) { throw 'apksigner failed' }
        $verification = & "$bt\apksigner.bat" verify --verbose --print-certs $output
        if ($LASTEXITCODE) { throw 'Signature verification failed' }
        $verification | Set-Content -LiteralPath "$build\signature.txt" -Encoding utf8
        if (!($verification -match 'c8a2e9bccf597c2fb6dc66bee293fc13f2fc47ec77bc6b2b0d52c11f51192ab8')) { throw 'APK signer mismatch' }
        $signer = $fingerprint
    }
    & "$bt\zipalign.exe" -c 4 $output
    if ($LASTEXITCODE) { throw 'APK alignment check failed' }
    $length = (Get-Item -LiteralPath $output).Length
    if ($length -ge 5MB) { throw "APK exceeds 5 MiB: $length bytes" }
    [ordered]@{file=[IO.Path]::GetFileName($output);bytes=$length;sha256=(Get-FileHash -LiteralPath $output -Algorithm SHA256).Hash.ToLowerInvariant();signer=$signer;evidence='BUILD_TESTED';device_tested=$false;sdk=$Platform;target_sdk=33;native_libraries=$false} |
        ConvertTo-Json | Set-Content -LiteralPath "$build\build-report.json" -Encoding utf8
    Get-Content -LiteralPath "$build\build-report.json"
} finally { Pop-Location }
