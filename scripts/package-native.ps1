param(
    [string]$AppVersion = "1.0.0",
    [string]$PackageType = "msi"
)

$ErrorActionPreference = "Stop"
$ProjectRoot = Split-Path -Parent $PSScriptRoot
Set-Location $ProjectRoot

$CleanVersion = ($AppVersion -replace '^v', '') -replace '-.*$', ''
if ($CleanVersion -notmatch '^\d+\.\d+\.\d+$') {
    $CleanVersion = "$CleanVersion.0"
}

Write-Host "==> [1/3] Building modular JAR & staging runtime modules (version $CleanVersion)..."
mvn -B clean package -Pjpackage-prep -DskipTests

$ModsDir = Join-Path $ProjectRoot "target\jpackage-mods"
$DistDir = Join-Path $ProjectRoot "target\dist"
if (Test-Path $DistDir) {
    Remove-Item -Recurse -Force $DistDir
}
New-Item -ItemType Directory -Path $DistDir | Out-Null

# Remove empty (<2 KB) classifier-less OpenJFX parent stub JARs so jlink sees only Windows native modules
Get-ChildItem -Path $ModsDir -Filter "javafx-*.jar" | Where-Object { $_.Length -lt 2048 } | Remove-Item -Force

# Copy compiled modular application JAR into module path
Get-ChildItem -Path (Join-Path $ProjectRoot "target") -Filter "Tanks_Dendi-*.jar" | Copy-Item -Destination $ModsDir -Force

$JPackageBin = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME "bin\jpackage.exe" } else { "jpackage" }

$ExtraArgs = @()
if ($PackageType -in @("msi", "exe")) {
    $ExtraArgs += @("--win-dir-chooser", "--win-menu", "--win-shortcut")
}

Write-Host "==> [2/3] Running jpackage (--type $PackageType)..."
& $JPackageBin `
    --type $PackageType `
    --name "Tanks Dendy" `
    --app-version $CleanVersion `
    --vendor "Tanks Dendy" `
    --description "Retro 8-bit Battle City / Tanks 1990 Arcade Game" `
    --dest $DistDir `
    --module-path $ModsDir `
    --module "com.dkostin.dendy/com.dkostin.dendy.TanksApplication" `
    --add-modules "ch.qos.logback.classic" `
    --java-options "--enable-native-access=javafx.graphics" `
    @ExtraArgs

Write-Host "==> [3/3] Native Windows installer created in ${DistDir}:"
Get-ChildItem -Path $DistDir
