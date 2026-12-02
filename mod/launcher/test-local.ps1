param([string]$JavaHome=$env:JAVA_HOME)
$ErrorActionPreference='Stop'
if (!$JavaHome) { throw 'Pass -JavaHome pointing to JDK 21.' }
$root=$PSScriptRoot
$output=Join-Path $root 'build\tests'
New-Item -ItemType Directory -Force -Path $output | Out-Null
$src=Join-Path $root 'src\com\techgenius\tvoslauncher'
& "$JavaHome\bin\javac.exe" -encoding UTF-8 --release 11 -d $output "$src\MenuTapDetector.java" "$src\ProjectorPlacement.java" "$root\tests\com\techgenius\tvoslauncher\LauncherPolicyTest.java"
if ($LASTEXITCODE) { throw 'Policy test compilation failed' }
& "$JavaHome\bin\java.exe" -cp $output com.techgenius.tvoslauncher.LauncherPolicyTest
if ($LASTEXITCODE) { throw 'Policy tests failed' }
