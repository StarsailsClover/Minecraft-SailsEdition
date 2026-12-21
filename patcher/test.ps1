# Compiles and runs the SailsPatcher self-tests (requires JDK 17+).
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$work = Join-Path ([System.IO.Path]::GetTempPath()) ('sails-patcher-test-' + [guid]::NewGuid().ToString('N'))
$classes = Join-Path $work 'classes'

try {
    New-Item -ItemType Directory -Path $classes -Force | Out-Null
    $files = @(
        Get-ChildItem -LiteralPath (Join-Path $root 'src'), (Join-Path $root 'test') -Recurse -Filter *.java |
            ForEach-Object { $_.FullName }
    )
    & javac --release 17 -encoding UTF-8 -d $classes $files
    if ($LASTEXITCODE -ne 0) { throw 'javac failed' }
    & java -cp $classes dev.sails.patcher.SailsPatcherSelfTest
    if ($LASTEXITCODE -ne 0) { throw 'patcher self-tests failed' }
} finally {
    try { [System.IO.Directory]::Delete($work, $true) } catch { }
}