# Invoke from any directory after mvn -f desktop/pom.xml package.
param([string]$Destination = "$PSScriptRoot/target/portable")
$ErrorActionPreference = "Stop"
$jar = "gtaportinfo-desktop-1.1.0.jar"
$stage = Join-Path $PSScriptRoot 'target/app-input'
if (Test-Path -LiteralPath "$Destination/GTAPortInfo") { throw "Choose a new destination." }
New-Item -ItemType Directory -Path $stage, $Destination -Force | Out-Null
Copy-Item -LiteralPath "$PSScriptRoot/target/$jar" -Destination $stage
$jpackage = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin/jpackage.exe" } else { "jpackage.exe" }
& $jpackage --type app-image --name GTAPortInfo --app-version 1.1.0 --input $stage --main-jar $jar `
    --main-class org.springframework.boot.loader.launch.JarLauncher --icon "$PSScriptRoot/../.github/GTAPortInfo.ico" `
    --dest $Destination --java-options "-Djava.awt.headless=false" --java-options "-Dfile.encoding=UTF-8" `
    --java-options "-Dawt.useSystemAAFontSettings=on" `
    --add-modules java.se,jdk.crypto.ec,jdk.unsupported,jdk.naming.dns,jdk.zipfs,jdk.localedata,jdk.management
if ($LASTEXITCODE) { throw "jpackage failed." }
Copy-Item -LiteralPath "$PSScriptRoot/README.md" -Destination "$Destination/GTAPortInfo/"
Write-Output "Ready: $Destination/GTAPortInfo/GTAPortInfo.exe"
