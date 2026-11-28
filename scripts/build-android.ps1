$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $PSScriptRoot
$env:JAVA_HOME = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { "C:\Program Files\Java\jdk-21" }
$env:ANDROID_HOME = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
Set-Location "$Root\android"
.\gradlew.bat assembleDebug test lint
New-Item -ItemType Directory -Force "$Root\releases" | Out-Null
Copy-Item "app\build\outputs\apk\debug\app-debug.apk" "$Root\releases\DDA-Live-Transit-v1.0.0-debug.apk" -Force
Get-FileHash "$Root\releases\DDA-Live-Transit-v1.0.0-debug.apk" -Algorithm SHA256 | Out-File "$Root\releases\DDA-Live-Transit-v1.0.0-debug.apk.sha256"
