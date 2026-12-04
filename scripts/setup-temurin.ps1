#Requires -RunAsAdministrator
<#
.SYNOPSIS
  Replace Oracle JDK with Eclipse Temurin 21 (OpenJDK) and fix JAVA_HOME and PATH.

.DESCRIPTION
  1. Lists Oracle JDK installs and asks before changing anything.
  2. Backs up the current PATH and JAVA_HOME values to your user folder.
  3. Uninstalls the Oracle JDKs.
  4. Installs Eclipse Temurin 21 with winget (skipped if already installed).
  5. Removes Oracle Java and older Temurin entries from the machine and user PATH,
     and puts Temurin 21's bin folder first in the machine PATH.
  6. Sets machine JAVA_HOME to Temurin 21 and removes any user-level JAVA_HOME
     that would override it.

  Safe to re-run. Re-run it after a Temurin update moves the install folder.

.EXAMPLE
  # From an elevated PowerShell (Run as administrator) in this folder:
  powershell -ExecutionPolicy Bypass -File .\setup-temurin.ps1
#>
param(
    [switch]$Yes   # skip the confirmation prompt
)

$ErrorActionPreference = 'Stop'

function Step($msg) { Write-Host "`n==> $msg" -ForegroundColor Cyan }
function Info($msg) { Write-Host "    $msg" }
function Warn($msg) { Write-Host "    $msg" -ForegroundColor Yellow }

# PATH entries to strip: Oracle's javapath shims and anything under Oracle's
# default install root, plus existing Temurin entries (re-added below for 21).
$OraclePathPattern  = '(?i)\\Oracle\\Java\\java8?path|\\Program Files( \(x86\))?\\Java\\'
$TemurinPathPattern = '(?i)\\Eclipse Adoptium\\jdk-'

$MachineEnvKeyPath = 'SYSTEM\CurrentControlSet\Control\Session Manager\Environment'

function Find-Temurin21 {
    $roots = @("$env:ProgramFiles\Eclipse Adoptium", "$env:LOCALAPPDATA\Programs\Eclipse Adoptium")
    $dirs = foreach ($r in $roots) {
        if (Test-Path $r) { Get-ChildItem $r -Directory -Filter 'jdk-21*' }
    }
    $dirs |
        Where-Object { Test-Path (Join-Path $_.FullName 'bin\java.exe') } |
        Sort-Object -Descending {
            try { [version](($_.Name -replace '^jdk-', '') -replace '-hotspot$', '') } catch { [version]'0.0' }
        } |
        Select-Object -First 1
}

function Update-PathValue([Microsoft.Win32.RegistryKey]$key, [string]$prepend) {
    # Read the raw value so %SystemRoot%-style references are preserved.
    $raw = [string]$key.GetValue('Path', '', 'DoNotExpandEnvironmentNames')
    $entries = @($raw -split ';' | Where-Object { $_.Trim() })
    $removed = @($entries | Where-Object { $_ -match $OraclePathPattern -or $_ -match $TemurinPathPattern })
    $kept    = @($entries | Where-Object { $_ -notmatch $OraclePathPattern -and $_ -notmatch $TemurinPathPattern })
    if ($prepend) { $kept = @($prepend) + $kept }
    $new = $kept -join ';'
    if ($new -ne $raw) {
        $key.SetValue('Path', $new, [Microsoft.Win32.RegistryValueKind]::ExpandString)
    }
    foreach ($r in $removed) { Info "Removed: $r" }
    if ($prepend) { Info "First entry: $prepend" }
    if (-not $removed -and -not $prepend) { Info 'No Java entries found.' }
}

# ---------------------------------------------------------------------------
# 1. Inventory
# ---------------------------------------------------------------------------
Step 'Looking for Oracle Java installs'
$uninstallRoots = @(
    'HKLM:\SOFTWARE\Microsoft\Windows\CurrentVersion\Uninstall\*',
    'HKLM:\SOFTWARE\WOW6432Node\Microsoft\Windows\CurrentVersion\Uninstall\*'
)
$oracleJava = @(Get-ItemProperty $uninstallRoots -ErrorAction SilentlyContinue |
    Where-Object { $_.DisplayName -and $_.Publisher -like 'Oracle*' -and $_.DisplayName -like '*Java*' })
$oracleJdks  = @($oracleJava | Where-Object { $_.DisplayName -like '*Development Kit*' })
$otherOracle = @($oracleJava | Where-Object { $_.DisplayName -notlike '*Development Kit*' })

if ($oracleJdks.Count -eq 0) { Info 'No Oracle JDK found.' }
foreach ($j in $oracleJdks)  { Info "Will uninstall: $($j.DisplayName)" }
foreach ($j in $otherOracle) { Warn "Leaving alone (not a JDK): $($j.DisplayName). Remove it in Settings > Apps if you don't need it." }

Info "Current JAVA_HOME (machine): $([Environment]::GetEnvironmentVariable('JAVA_HOME', 'Machine'))"
Info "Current JAVA_HOME (user):    $([Environment]::GetEnvironmentVariable('JAVA_HOME', 'User'))"
Info 'Will install Eclipse Temurin 21 and point JAVA_HOME and PATH at it.'

if (-not $Yes) {
    $answer = Read-Host "`nProceed? (y/n)"
    if ($answer -notmatch '^(y|yes)$') { Write-Host 'Cancelled. Nothing changed.'; exit 1 }
}

# ---------------------------------------------------------------------------
# 2. Backup
# ---------------------------------------------------------------------------
Step 'Backing up current PATH and JAVA_HOME'
$backup = Join-Path $env:USERPROFILE ("java-env-backup-{0}.txt" -f (Get-Date -Format 'yyyyMMdd-HHmmss'))
$mk = [Microsoft.Win32.Registry]::LocalMachine.OpenSubKey($MachineEnvKeyPath)
$uk = [Microsoft.Win32.Registry]::CurrentUser.OpenSubKey('Environment')
@(
    "Machine Path:      $($mk.GetValue('Path', '', 'DoNotExpandEnvironmentNames'))"
    "Machine JAVA_HOME: $($mk.GetValue('JAVA_HOME', ''))"
    "User Path:         $($uk.GetValue('Path', '', 'DoNotExpandEnvironmentNames'))"
    "User JAVA_HOME:    $($uk.GetValue('JAVA_HOME', ''))"
) | Set-Content -Path $backup -Encoding UTF8
$mk.Close(); $uk.Close()
Info "Saved to $backup"

# ---------------------------------------------------------------------------
# 3. Uninstall Oracle JDKs
# ---------------------------------------------------------------------------
foreach ($j in $oracleJdks) {
    Step "Uninstalling $($j.DisplayName)"
    if ($j.PSChildName -match '^\{[0-9A-Fa-f-]{36}\}$') {
        $p = Start-Process msiexec.exe -ArgumentList "/x $($j.PSChildName) /qn /norestart" -Wait -PassThru
        if ($p.ExitCode -notin 0, 1605, 3010) {
            throw "msiexec exit code $($p.ExitCode) uninstalling $($j.DisplayName). Remove it in Settings > Apps, then re-run."
        }
        if ($p.ExitCode -eq 3010) { Warn 'Uninstalled. Windows wants a restart to finish cleanup.' } else { Info 'Uninstalled.' }
    } elseif ($j.UninstallString) {
        Warn 'Not an MSI install. Running its own uninstaller; follow any prompts.'
        Start-Process cmd.exe -ArgumentList "/c `"$($j.UninstallString)`"" -Wait
    } else {
        Warn 'No uninstaller registered. Remove it in Settings > Apps.'
    }
}

# ---------------------------------------------------------------------------
# 4. Install Temurin 21
# ---------------------------------------------------------------------------
Step 'Installing Eclipse Temurin 21 (OpenJDK)'
$temurin = Find-Temurin21
if ($temurin) {
    Info "Already installed: $($temurin.FullName)"
} else {
    if (-not (Get-Command winget -ErrorAction SilentlyContinue)) {
        throw 'winget not found. Install Temurin 21 from https://adoptium.net, then re-run this script.'
    }
    winget install --id EclipseAdoptium.Temurin.21.JDK --exact --silent --accept-package-agreements --accept-source-agreements
    $temurin = Find-Temurin21
    if (-not $temurin) { throw "Temurin 21 not found after install (winget exit code $LASTEXITCODE)." }
    Info "Installed: $($temurin.FullName)"
}
$javaHome = $temurin.FullName
$javaBin  = Join-Path $javaHome 'bin'

# ---------------------------------------------------------------------------
# 5. PATH
# ---------------------------------------------------------------------------
Step 'Updating PATH'
$machineEnv = [Microsoft.Win32.Registry]::LocalMachine.OpenSubKey($MachineEnvKeyPath, $true)
$userEnv    = [Microsoft.Win32.Registry]::CurrentUser.OpenSubKey('Environment', $true)
Info 'Machine PATH:'
Update-PathValue $machineEnv $javaBin
Info 'User PATH:'
Update-PathValue $userEnv $null

# ---------------------------------------------------------------------------
# 6. JAVA_HOME
# ---------------------------------------------------------------------------
Step 'Setting JAVA_HOME'
$userJavaHome = $userEnv.GetValue('JAVA_HOME', $null)
if ($null -ne $userJavaHome) {
    $userEnv.DeleteValue('JAVA_HOME')
    Info "Removed user JAVA_HOME (was: $userJavaHome)"
}
$machineEnv.Close(); $userEnv.Close()

# Set last: this call also tells Windows the environment changed, so new
# terminals pick up the PATH edits above without a sign-out.
[Environment]::SetEnvironmentVariable('JAVA_HOME', $javaHome, 'Machine')
Info "Machine JAVA_HOME = $javaHome"

# ---------------------------------------------------------------------------
# 7. Verify
# ---------------------------------------------------------------------------
Step 'Verifying'
$ErrorActionPreference = 'Continue'
$env:JAVA_HOME = $javaHome
$env:Path = [Environment]::GetEnvironmentVariable('Path', 'Machine') + ';' + [Environment]::GetEnvironmentVariable('Path', 'User')

$found = @(where.exe java 2>$null)
foreach ($f in $found) { Info "where java: $f" }
if (-not $found -or $found[0] -notlike "$javaBin*") {
    Warn "The first java on PATH is not Temurin 21. Check the PATH entries listed above."
}
Write-Host ''
& "$javaBin\java.exe" -version
Write-Host ''
if (Get-Command mvn -ErrorAction SilentlyContinue) { & mvn -v } else { Warn 'mvn is not on PATH.' }

Step 'Done'
Info 'Close and reopen every terminal and your IDE so they pick up the new environment.'
Info 'IntelliJ: File > Project Structure > SDK, pick the Temurin 21 folder above.'
Info "To undo PATH or JAVA_HOME changes, see $backup"
