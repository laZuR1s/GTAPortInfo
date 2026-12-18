# Run from the repository root after building the web client and Maven JAR.
param([string]$Destination = "target/windows")
$ErrorActionPreference = "Stop"
$jar = "gtaportinfo-1.0.0.jar"
$stage = "target/jpackage-input"
if (-not (Test-Path -LiteralPath "target/$jar")) { throw "Build the JAR first." }
if (Test-Path -LiteralPath "$Destination/GTAPortInfo") { throw "Choose a new destination." }
New-Item -ItemType Directory -Path $stage, $Destination -Force | Out-Null
Copy-Item -LiteralPath "target/$jar" -Destination $stage
$jpackage = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin/jpackage.exe" } else { "jpackage.exe" }
& $jpackage --type app-image --name GTAPortInfo --app-version 1.0.0 --input $stage --main-jar $jar `
    --main-class org.springframework.boot.loader.launch.JarLauncher --icon .github/GTAPortInfo.ico `
    --win-console --dest $Destination --java-options "-Dapp.open=true" --java-options "-Djava.awt.headless=false" `
    --add-modules java.se,jdk.crypto.ec,jdk.unsupported,jdk.naming.dns,jdk.zipfs,jdk.localedata,jdk.management
if ($LASTEXITCODE) { throw "jpackage failed." }
Copy-Item -LiteralPath README.md -Destination "$Destination/GTAPortInfo/"
New-Item -ItemType Directory -Path "$Destination/GTAPortInfo/.github" -Force | Out-Null
Copy-Item -LiteralPath .github/cover.svg,.github/dashboard.webp -Destination "$Destination/GTAPortInfo/.github/"
Write-Output "Ready: $Destination/GTAPortInfo/GTAPortInfo.exe"
