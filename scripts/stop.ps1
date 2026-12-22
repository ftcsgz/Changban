. (Join-Path $PSScriptRoot 'local.ps1')
$lock = Enter-LocalMaintenance
try {
    $app = Get-LocalApp
    if ($app) {
        if (Test-LocalPort $AppPort) { Assert-LocalListener $AppPort $app.Id }
        Stop-Process -InputObject $app -ErrorAction Stop
        if (!$app.WaitForExit(15000)) { throw 'Changban has not stopped. MySQL was left running.' }
        Write-Output 'Stopped local Changban.'
    } elseif (Test-LocalPort $AppPort) {
        throw "Port $AppPort is occupied by an unrecognized process. Left all services untouched."
    }
    if (Test-Path -LiteralPath $AppPid) { Remove-Item -LiteralPath $AppPid }
    Stop-LocalDatabase $LocalDb
    Write-Output 'Local Changban and database are stopped.'
} finally { $lock.Dispose() }
