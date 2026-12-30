# Staged alongside the tested jar by ./dev launch. No source mirror or installed-client changes.
param(
    [Parameter(Mandatory=$true)][guid]$Run,
    [Parameter(Mandatory=$true)][ValidatePattern('^[a-f0-9]{64}$')][string]$Digest
)
$ErrorActionPreference = 'Stop'
$root = Join-Path $env:USERPROFILE 'character-export-dev-1.0'
$build = Join-Path $root "builds\$Digest"
$work = Join-Path $root "logs\$Run"
$userHome = Join-Path $root 'home'
$jar = Join-Path $build 'client.jar'
if ((Get-FileHash -Algorithm SHA256 -LiteralPath $jar).Hash -ne $Digest) {
    throw 'Staged jar does not match tested jar'
}
New-Item -ItemType Directory -Force -Path $userHome | Out-Null
if (Get-Process java,javaw -ErrorAction SilentlyContinue | Where-Object {
    $_.Id -eq (Get-Content -ErrorAction SilentlyContinue (Join-Path $root 'client.pid') | Select-Object -First 1)
}) {
    throw 'A development client is already running. Close it first or use ./dev watch.'
}
# Never pass launcher-specific account values on to the separate developer login.
foreach ($name in 'JX_ACCESS_TOKEN','JX_REFRESH_TOKEN','JX_SESSION_ID','JX_CHARACTER_ID','JX_DISPLAY_NAME','JX_ACCOUNT_ID') {
    [Environment]::SetEnvironmentVariable($name, $null, 'Process')
}
$java = (Get-Command javaw.exe -CommandType Application | Select-Object -First 1).Source
$arguments = @('-ea', ('"-Duser.home=' + $userHome + '"'), "-Dcharacter.export.run=$Run", '-jar', ('"' + $jar + '"'), '--developer-mode', '--disable-telemetry')
$process = Start-Process -FilePath $java -WorkingDirectory $work -ArgumentList ($arguments -join ' ') -PassThru -RedirectStandardOutput (Join-Path $work 'stdout.log') -RedirectStandardError (Join-Path $work 'stderr.log')
Set-Content -LiteralPath (Join-Path $root 'client.pid') -Value $process.Id -Encoding Ascii
Set-Content -LiteralPath (Join-Path $work 'client.pid') -Value $process.Id -Encoding Ascii
