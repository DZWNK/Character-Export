# Run offline after ./gradlew shadowJar. Only fictional accounts, no game launch.
param([string]$JarPath)
$ErrorActionPreference = 'Stop'
if ($JarPath) {
    $jar = Convert-Path (Join-Path $PSScriptRoot $JarPath)
} else {
    $project = Split-Path -Parent $PSScriptRoot
    $version = (Get-Content -Raw (Join-Path $project 'runelite-plugin.properties') | ConvertFrom-StringData).version
    $jar = Convert-Path (Join-Path $project "build\libs\character-export-$version-all.jar")
}
$work = Join-Path $env:TEMP ("CharacterExportCheck-" + [guid]::NewGuid())
New-Item -ItemType Directory -Path $work | Out-Null
Write-Host "Private test folder $work"

function Invoke-HoldingsPreview {
    & java "-Duser.home=$work" "-Djava.io.tmpdir=$work" "-Djava.awt.headless=true" -cp $jar com.dzwnk.exporter.HoldingsPreview @args
}

Push-Location -LiteralPath $work
try {
    & java "-Duser.home=$work" "-Djava.io.tmpdir=$work" "-Djava.awt.headless=true" -cp $jar org.junit.runner.JUnitCore com.dzwnk.exporter.PlannerTest com.dzwnk.exporter.ExportPresetsTest com.dzwnk.exporter.HoldingsIntegrationTest com.dzwnk.exporter.HoldingsApiTest com.dzwnk.exporter.CharacterExportRegressionTest com.dzwnk.exporter.SlayerTaskSnapshotTest
    if ($LASTEXITCODE) { throw 'JUnit failed' }
    Invoke-HoldingsPreview benchmark
    if ($LASTEXITCODE) { throw 'Preview failed' }
    $dir = Join-Path $work 'build\holdings-preview\observed'
    $path = Join-Path $dir 'holdings.json'
    $original = [IO.File]::ReadAllText($path)
    $reader = [IO.File]::Open($path, 'Open', 'Read', 'Read')
    try {
        $ErrorActionPreference = 'Continue'
        $failure = Invoke-HoldingsPreview 2>&1
        $ErrorActionPreference = 'Stop'
        if (!$LASTEXITCODE) { throw 'Locked destination unexpectedly replaced' }
        if (($failure | Out-String) -notmatch 'holdings.json') { throw ($failure | Out-String) }
        if ([IO.File]::ReadAllText($path) -ne $original) { throw 'Reader lost previous contents' }
        if (Get-ChildItem -LiteralPath $dir -Filter '*.tmp' -Force) { throw 'Temporary file left behind' }
    } finally { $reader.Dispose() }
    Invoke-HoldingsPreview
    if ($LASTEXITCODE) { throw 'Recovery failed' }
    $data = ConvertFrom-Json ([IO.File]::ReadAllText($path))
    $index = ConvertFrom-Json ([IO.File]::ReadAllText((Join-Path $dir 'manifest.json')))
    if ($data.capture_id -ne $index.capture_id -or $data.capture_id -eq ($original | ConvertFrom-Json).capture_id) {
        throw 'Recovery produced stale data'
    }
    Write-Host 'Locked destination preserved old data, cleaned temporary file and recovered on retry.'
} finally { Pop-Location }
