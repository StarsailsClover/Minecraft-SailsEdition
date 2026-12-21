# Builds patcher/SailsPatcher.jar from source (requires JDK 17+).
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$src = Join-Path $root 'src'
$out = Join-Path $root 'SailsPatcher.jar'
$work = Join-Path ([System.IO.Path]::GetTempPath()) ('sails-patcher-build-' + [guid]::NewGuid().ToString('N'))
$classes = Join-Path $work 'classes'

New-Item -ItemType Directory -Path $classes -Force | Out-Null
try {
    $files = @(Get-ChildItem -LiteralPath $src -Recurse -Filter *.java | ForEach-Object { $_.FullName })
    if ($files.Count -eq 0) { throw "No Java sources found under $src" }

    & javac --release 17 -encoding UTF-8 -d $classes $files
    if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

    $tmpJar = Join-Path $work 'SailsPatcher.jar'
    & jar --create --file $tmpJar --main-class dev.sails.patcher.SailsPatcher -C $classes .
    if ($LASTEXITCODE -ne 0) { throw 'jar failed' }

    # Overwrite in place so the build works even when unlink is restricted.
    [System.IO.File]::WriteAllBytes($out, [System.IO.File]::ReadAllBytes($tmpJar))
    Write-Host "Built $out"
} finally {
    try { [System.IO.Directory]::Delete($work, $true) } catch { }
}