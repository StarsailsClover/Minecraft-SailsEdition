# Builds the Sails Edition Drop 1 content module against Minecraft 26.4.1.
# Requires JDK 25 (class-file major 69); uses the cached official jars by default.
param(
    [string]$ClientJar = '',
    [string]$ServerJar = ''
)
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$repo = Split-Path -Parent $root
if (-not $ClientJar) { $ClientJar = Join-Path $repo '.devlogs\cache\upstream\26.4.1-client.jar' }
if (-not $ServerJar) { $ServerJar = Join-Path $repo '.devlogs\cache\upstream\26.4.1-server.jar' }
if (-not (Test-Path -LiteralPath $ClientJar)) { throw "Missing Minecraft client jar: $ClientJar" }
if (-not (Test-Path -LiteralPath $ServerJar)) { throw "Missing Minecraft server jar: $ServerJar" }

$javac = $env:SAILS_JAVAC
if (-not $javac) {
    $candidates = @()
    $mdlJava = Join-Path $env:LOCALAPPDATA 'mdl\java\aprism-jdk'
    if (Test-Path -LiteralPath $mdlJava) {
        $candidates = @(Get-ChildItem -LiteralPath $mdlJava -Depth 4 -Filter 'javac.exe' -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName })
    }
    if ($candidates.Count -gt 0) { $javac = $candidates | Sort-Object -Descending | Select-Object -First 1 }
    if (-not $javac) {
        $cmd = Get-Command javac -ErrorAction SilentlyContinue
        if ($cmd) { $javac = $cmd.Source }
    }
}
if (-not $javac) { throw 'JDK 25 javac not found; set SAILS_JAVAC to javac.exe' }

$work = Join-Path ([System.IO.Path]::GetTempPath()) ('sails-content-build-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $work -Force | Out-Null
$out = Join-Path $root 'classes'
try {
    # Extract the bundled libraries from the official server bundler jar for compilation only.
    $deps = Join-Path $work 'deps'
    New-Item -ItemType Directory -Path $deps -Force | Out-Null
    Push-Location $deps
    try { & jar xf $ServerJar 'META-INF/libraries' } finally { Pop-Location }
    if ($LASTEXITCODE -ne 0) { throw 'failed to extract server libraries' }
    $libJars = @(Get-ChildItem -LiteralPath (Join-Path $deps 'META-INF\libraries') -Recurse -Filter '*.jar' | ForEach-Object { $_.FullName })
    if ($libJars.Count -eq 0) { throw 'no server libraries extracted' }
    $classpath = ((@((Resolve-Path -LiteralPath $ClientJar).Path) + $libJars) -join ';')

    $classesWork = Join-Path $work 'classes'
    New-Item -ItemType Directory -Path $classesWork -Force | Out-Null
    $files = @(Get-ChildItem -LiteralPath (Join-Path $root 'src') -Recurse -Filter '*.java' | ForEach-Object { $_.FullName })
    if ($files.Count -eq 0) { throw 'no content sources found' }
    & $javac -encoding UTF-8 -cp $classpath -d $classesWork $files
    if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

    if (Test-Path -LiteralPath $out) { Remove-Item -LiteralPath $out -Recurse -Force }
    Copy-Item -LiteralPath $classesWork -Destination $out -Recurse -Force
    Write-Host ("Built {0} class files into {1}" -f @(Get-ChildItem -LiteralPath $out -Recurse -Filter '*.class').Count, $out)
} finally {
    try { Remove-Item -LiteralPath $work -Recurse -Force } catch { }
}