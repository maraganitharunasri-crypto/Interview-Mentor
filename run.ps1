# Compiles and runs Interview Mentor using pure Java 21 (no Maven required).
# Automatically includes any JDBC driver JAR placed in .\lib\ (e.g., mysql-connector-j-8.4.0.jar).
$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $projectRoot

$outDir = Join-Path $projectRoot "out"
if (-not (Test-Path $outDir)) {
    New-Item -ItemType Directory -Path $outDir | Out-Null
}

$javaFiles = Get-ChildItem -Path (Join-Path $projectRoot "src\main\java") -Recurse -Filter "*.java" | ForEach-Object { $_.FullName }
if ($javaFiles.Count -eq 0) {
    Write-Error "No Java source files found under src\main\java"
    exit 1
}

$libJars = @()
$libDir = Join-Path $projectRoot "lib"
if (Test-Path $libDir) {
    $libJars = Get-ChildItem -Path $libDir -Filter "*.jar" | ForEach-Object { $_.FullName }
}

$classpath = ($outDir, ($libJars -join ";")) -join ";"
if ($libJars.Count -eq 0) {
    $classpath = $outDir
}

Write-Host "[Interview Mentor] Compiling $($javaFiles.Count) Java files..." -ForegroundColor Cyan
$argFile = Join-Path $projectRoot "out\sources.txt"
$javaFiles | ForEach-Object { "`"$_`"" } | Set-Content -Path $argFile -Encoding ASCII

if ($libJars.Count -gt 0) {
    & javac -encoding UTF-8 -d $outDir -cp ($libJars -join ";") "@$argFile"
} else {
    & javac -encoding UTF-8 -d $outDir "@$argFile"
}
if ($LASTEXITCODE -ne 0) {
    exit $LASTEXITCODE
}

Write-Host "[Interview Mentor] Starting server..." -ForegroundColor Green
& java -Dfile.encoding=UTF-8 -cp $classpath com.interviewmentor.Main
