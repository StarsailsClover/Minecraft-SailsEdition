# Builds patcher/SailsPatcher.jar from source plus the vendored ASM jars.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$src = Join-Path $root 'src'
$libs = Join-Path $root 'libs'
$out = Join-Path $root 'SailsPatcher.jar'
$work = Join-Path ([System.IO.Path]::GetTempPath()) ('sails-patcher-build-' + [guid]::NewGuid().ToString('N'))
$classes = Join-Path $work 'classes'

New-Item -ItemType Directory -Path $classes -Force | Out-Null
try {
    $files = @(Get-ChildItem -LiteralPath $src -Recurse -Filter *.java | ForEach-Object { $_.FullName })
    if ($files.Count -eq 0) { throw "No Java sources found under $src" }
    $libJars = @(Get-ChildItem -LiteralPath $libs -Filter *.jar | Sort-Object Name)
    if ($libJars.Count -eq 0) { throw "No dependency jars found under $libs" }
    $classpath = ($libJars | ForEach-Object { $_.FullName }) -join ';'

    & javac --release 17 -encoding UTF-8 -cp $classpath -d $classes $files
    if ($LASTEXITCODE -ne 0) { throw 'javac failed' }

    # Shade ASM into the patcher jar so java -jar SailsPatcher.jar stays self-contained.
    foreach ($lib in $libJars) {
        $zip = [System.IO.Compression.ZipFile]::OpenRead($lib.FullName)
        try {
            foreach ($entry in $zip.Entries) {
                $name = $entry.FullName
                if ($name.EndsWith('/')) { continue }
                if ($name -match '^META-INF/' -or $name -eq 'module-info.class' -or $name -match '(^|/)module-info\.class$') { continue }
                $dest = Join-Path $classes ($name -replace '/', [System.IO.Path]::DirectorySeparatorChar)
                $parent = Split-Path -Parent $dest
                if ($parent) { [System.IO.Directory]::CreateDirectory($parent) | Out-Null }
                [System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $dest, $true)
            }
        } finally {
            $zip.Dispose()
        }
    }

    $tmpJar = Join-Path $work 'SailsPatcher.jar'
    $licenseSrc = Join-Path $libs 'ASM-LICENSE.txt'
    if (Test-Path -LiteralPath $licenseSrc) {
        $meta = Join-Path $classes 'META-INF'
        [System.IO.Directory]::CreateDirectory($meta) | Out-Null
        Copy-Item -LiteralPath $licenseSrc -Destination (Join-Path $meta 'ASM-LICENSE.txt') -Force
    }
    & jar --create --file $tmpJar --main-class dev.sails.patcher.SailsPatcher -C $classes .
    if ($LASTEXITCODE -ne 0) { throw 'jar failed' }

    # Overwrite in place so the build works even when unlink is restricted.
    [System.IO.File]::WriteAllBytes($out, [System.IO.File]::ReadAllBytes($tmpJar))
    Write-Host "Built $out"
} finally {
    try { [System.IO.Directory]::Delete($work, $true) } catch { }
}