# Invoke from any directory after mvn package.
param([string]$Destination = "$PSScriptRoot/target/portable", [switch]$Installer)
$ErrorActionPreference = "Stop"
$version = ([xml](Get-Content -LiteralPath "$PSScriptRoot/pom.xml" -Raw)).project.version
$jar = "gtaportinfo-desktop-$version.jar"
$stage = Join-Path $PSScriptRoot "target/app-input-$version"
if (Test-Path -LiteralPath "$Destination/GTAPortInfo") { throw "Choose a new destination." }
New-Item -ItemType Directory -Path $stage, $Destination -Force | Out-Null
Copy-Item -LiteralPath "$PSScriptRoot/target/$jar" -Destination $stage
$jpackage = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin/jpackage.exe" } else { "jpackage.exe" }
& $jpackage --type app-image --name GTAPortInfo --app-version $version --input $stage --main-jar $jar `
    --main-class org.springframework.boot.loader.launch.JarLauncher --icon "$PSScriptRoot/.github/GTAPortInfo.ico" `
    --dest $Destination --java-options "-Djava.awt.headless=false" --java-options "-Dfile.encoding=UTF-8" `
    --java-options "-Dawt.useSystemAAFontSettings=on" `
    --add-modules java.se,jdk.crypto.ec,jdk.unsupported,jdk.naming.dns,jdk.zipfs,jdk.localedata,jdk.management
if ($LASTEXITCODE) { throw "jpackage failed." }
Copy-Item -LiteralPath "$PSScriptRoot/README.md" -Destination "$Destination/GTAPortInfo/"
Write-Output "Ready: $Destination/GTAPortInfo/GTAPortInfo.exe"
if ($Installer) {
    & $jpackage --type exe --name GTAPortInfo --app-version $version --vendor GTAPortInfo `
        --app-image "$Destination/GTAPortInfo" --dest $Destination --icon "$PSScriptRoot/.github/GTAPortInfo.ico" `
        --win-menu --win-shortcut --win-per-user-install --win-menu-group GTAPortInfo `
        --win-upgrade-uuid 66e636c7-2229-4719-ac0f-3b5e77c04796
    if ($LASTEXITCODE) { throw "Installer build failed." }
    Write-Output "Ready: $Destination/GTAPortInfo-$version.exe"
}
