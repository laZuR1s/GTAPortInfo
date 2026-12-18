# Invoke from any directory after mvn package.
param([string]$Destination = "$PSScriptRoot/target/portable", [switch]$Installer)
$ErrorActionPreference = "Stop"
$version = ([xml](Get-Content -LiteralPath "$PSScriptRoot/pom.xml" -Raw)).project.version
$jar = "gtaportinfo-$version.jar"
$stage = Join-Path $PSScriptRoot "target/gtaportinfo-input-$version"
if (Test-Path -LiteralPath "$Destination/GTAPortInfo") { throw "Choose a new destination." }
New-Item -ItemType Directory -Path $stage, $Destination -Force | Out-Null
Copy-Item -LiteralPath "$PSScriptRoot/target/$jar" -Destination $stage
$jpackage = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin/jpackage.exe" } else { "jpackage.exe" }
& $jpackage --type app-image --name GTAPortInfo --app-version $version --input $stage --main-jar $jar `
    --main-class org.springframework.boot.loader.launch.JarLauncher --icon "$PSScriptRoot/.github/GTAPortInfo.ico" `
    --dest $Destination --java-options "-Djava.awt.headless=false" --java-options "-Dfile.encoding=UTF-8" `
    --java-options "-Dawt.useSystemAAFontSettings=on" `
    --jlink-options "--strip-debug --no-man-pages --no-header-files" `
    --add-modules java.se,jdk.crypto.ec,jdk.unsupported,jdk.naming.dns,jdk.zipfs,jdk.localedata,jdk.management
if ($LASTEXITCODE) { throw "jpackage failed." }
Copy-Item -LiteralPath "$PSScriptRoot/README.md" -Destination "$Destination/GTAPortInfo/"
Write-Output "Ready: $Destination/GTAPortInfo/GTAPortInfo.exe"
if ($Installer) {
    # Extend the current JDK's WiX template so its upgrade and per-user rules stay intact.
    $jmod = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin/jmod.exe" } else { (Get-Command jmod.exe).Source }
    $jdk = Split-Path (Split-Path $jmod)
    $resources = Join-Path $Destination "installer-resources"
    & $jmod extract --dir "$resources/jdk" "$jdk/jmods/jdk.jpackage.jmod"
    if ($LASTEXITCODE) { throw "Cannot extract jpackage installer template." }
    $template = Get-Content -LiteralPath "$resources/jdk/classes/jdk/jpackage/internal/resources/main.wxs" -Raw -Encoding UTF8
    $start = @'
    <CustomAction Id="LaunchGTAPortInfo" Directory="INSTALLDIR"
        ExeCommand="&quot;[INSTALLDIR]GTAPortInfo.exe&quot;" Execute="immediate"
        Return="asyncNoWait" Impersonate="yes" />
    <InstallExecuteSequence>
      <Custom Action="LaunchGTAPortInfo" After="InstallFinalize">NOT Installed AND NOT REMOVE AND UILevel &gt;= 3</Custom>
'@
    if (!$template.Contains("<InstallExecuteSequence>")) { throw "Unexpected WiX template. Use JDK 21." }
    $template.Replace("<InstallExecuteSequence>", $start) | Set-Content -LiteralPath "$resources/main.wxs" -Encoding UTF8
    & $jpackage --type exe --name GTAPortInfo --app-version $version --vendor GTAPortInfo `
        --resource-dir $resources `
        --app-image "$Destination/GTAPortInfo" --dest $Destination --icon "$PSScriptRoot/.github/GTAPortInfo.ico" `
        --win-menu --win-shortcut --win-per-user-install --win-menu-group GTAPortInfo `
        --win-upgrade-uuid 66e636c7-2229-4719-ac0f-3b5e77c04796
    if ($LASTEXITCODE) { throw "Installer build failed." }
    Write-Output "Ready: $Destination/GTAPortInfo-$version.exe"
}
