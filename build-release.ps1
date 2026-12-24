param(
    [string]$Version = "1.0.0",
    [string]$JdkHome = "C:\Program Files\Java\jdk-21"
)

$ErrorActionPreference = "Stop"

$javac = Join-Path $JdkHome "bin\javac.exe"
$jar = Join-Path $JdkHome "bin\jar.exe"
$jpackage = Join-Path $JdkHome "bin\jpackage.exe"

if (-not (Test-Path $jpackage)) {
    throw "JDK tidak ditemukan di $JdkHome. Jalankan dengan -JdkHome <path-jdk-21>."
}

$buildDir = "build"
$classesDir = Join-Path $buildDir "classes"
$inputDir = Join-Path $buildDir "input"
$releaseDir = "release"
$appDir = Join-Path $releaseDir "Werewolf"
$zipPath = Join-Path $releaseDir "Werewolf-$Version-win64.zip"

Write-Host "1. Membersihkan folder build dan release..."
Remove-Item -Recurse -Force $buildDir, $releaseDir -ErrorAction SilentlyContinue
if (Test-Path $appDir) {
    throw "Folder $appDir tidak bisa dihapus karena masih dipakai. Tutup Werewolf.exe terlebih dahulu lalu jalankan ulang."
}
New-Item -ItemType Directory -Force -Path $classesDir, $inputDir, $releaseDir | Out-Null

Write-Host "2. Meng-compile seluruh kode Java..."
$sources = Get-ChildItem -Path src -Recurse -Filter *.java | ForEach-Object { $_.FullName }
& $javac -encoding UTF-8 -cp "lib/*" -d $classesDir $sources
if ($LASTEXITCODE -ne 0) {
    throw "Kompilasi gagal."
}

Write-Host "3. Menyalin resource (tanpa db.properties, audio duplikat, dan spritesheets)..."
$resourceRoot = (Resolve-Path "resources").Path
Get-ChildItem -Path $resourceRoot -Recurse -File | ForEach-Object {
    $relative = $_.FullName.Substring($resourceRoot.Length + 1)
    if ($_.Name -eq "db.properties" -or $_.Name -eq "config.properties" -or $_.Extension -eq ".mp3" -or $_.Extension -eq ".wav" -or $relative -like "avatars\spritesheets\*") {
        return
    }
    $dest = Join-Path $classesDir $relative
    New-Item -ItemType Directory -Force -Path (Split-Path $dest -Parent) | Out-Null
    Copy-Item $_.FullName $dest
}

Write-Host "4. Membuat werewolf.jar..."
$jarPath = Join-Path $inputDir "werewolf.jar"
& $jar --create --file $jarPath --main-class Main -C $classesDir .
if ($LASTEXITCODE -ne 0) {
    throw "Gagal membuat werewolf.jar."
}

Get-ChildItem -Path lib -Filter *.jar -ErrorAction SilentlyContinue | ForEach-Object {
    Copy-Item $_.FullName $inputDir
}

$iconArgs = @()
if ((Test-Path "resources\icon.png") -and (Get-Command ffmpeg -ErrorAction SilentlyContinue)) {
    Write-Host "5. Mengonversi resources\icon.png ke build\icon.ico..."
    $icoPath = Join-Path $buildDir "icon.ico"
    & ffmpeg -y -hide_banner -loglevel error -i "resources\icon.png" -vf "scale=256:256" $icoPath
    if ($LASTEXITCODE -eq 0 -and (Test-Path $icoPath)) {
        $iconArgs = @("--icon", $icoPath)
    }
}

$runtimeModules = "java.base,java.desktop,java.management,java.naming,java.security.sasl,java.sql,jdk.crypto.ec,jdk.charsets"

Write-Host "6. Membuat Werewolf.exe portable dengan jpackage..."
& $jpackage `
    --type app-image `
    --name "Werewolf" `
    --app-version $Version `
    --description "Werewolf: Hollow Night" `
    --input $inputDir `
    --main-jar "werewolf.jar" `
    --main-class Main `
    --dest $releaseDir `
    --add-modules $runtimeModules `
    --jlink-options "--strip-native-commands --strip-debug --no-man-pages --no-header-files --compress=zip-9" `
    --java-options "-Dfile.encoding=UTF-8" `
    @iconArgs
if ($LASTEXITCODE -ne 0) {
    throw "jpackage gagal."
}

Write-Host "7. Mengemas release ke $zipPath..."
Compress-Archive -Path $appDir -DestinationPath $zipPath -CompressionLevel Optimal -Force

Write-Host "8. Membersihkan folder sementara build..."
Remove-Item -Recurse -Force $buildDir

Write-Host "Selesai! Output:"
Write-Host "  Folder : $appDir"
Write-Host "  ZIP    : $zipPath"
