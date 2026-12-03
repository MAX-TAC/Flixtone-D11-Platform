param([string]$AndroidSdk=$env:ANDROID_HOME,[string]$JavaHome=$env:JAVA_HOME,[string]$PlatformKey,[string]$PlatformCertificate)
$ErrorActionPreference='Stop'
$root=$PSScriptRoot
$bt=Join-Path $AndroidSdk 'build-tools\36.0.0'
$androidJar=Join-Path $AndroidSdk 'platforms\android-33\android.jar'
$out=Join-Path $root 'build\runtime-tests'
$env:JAVA_HOME=$JavaHome
$env:PATH="$JavaHome\bin;$env:PATH"
New-Item -ItemType Directory -Force -Path "$out\classes","$out\dex" | Out-Null
& "$bt\aapt2.exe" link -o "$out\resources.apk" -I $androidJar --manifest "$root\tests\android\AndroidManifest.xml"
if($LASTEXITCODE){throw 'Test resources failed'}
& "$JavaHome\bin\javac.exe" -encoding UTF-8 --release 11 -classpath $androidJar -d "$out\classes" "$root\tests\android\LauncherRuntimeTest.java"
if($LASTEXITCODE){throw 'Instrumentation compilation failed'}
& "$JavaHome\bin\jar.exe" cf "$out\classes.jar" -C "$out\classes" .
if($LASTEXITCODE){throw 'Test jar failed'}
& "$bt\d8.bat" --min-api 33 --lib $androidJar --output "$out\dex" "$out\classes.jar"
if($LASTEXITCODE){throw 'Test dex failed'}
Copy-Item -LiteralPath "$out\resources.apk" -Destination "$out\packed.apk" -Force
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip=[IO.Compression.ZipFile]::Open("$out\packed.apk",[IO.Compression.ZipArchiveMode]::Update)
try{[IO.Compression.ZipFileExtensions]::CreateEntryFromFile($zip,"$out\dex\classes.dex",'classes.dex') | Out-Null}finally{$zip.Dispose()}
& "$bt\zipalign.exe" -f 4 "$out\packed.apk" "$out\aligned.apk"
if($LASTEXITCODE){throw 'Test alignment failed'}
& "$bt\apksigner.bat" sign --key $PlatformKey --cert $PlatformCertificate --out "$root\build\launcher-runtime-tests.apk" "$out\aligned.apk"
if($LASTEXITCODE){throw 'Test signing failed'}
