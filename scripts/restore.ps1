param(
    [Parameter(Mandatory)][string]$BackupPath,
    [ValidateRange(1024,65535)][int]$Port = 34674
)
. (Join-Path $PSScriptRoot 'local.ps1')
$lock = Enter-LocalMaintenance
$started = $false
try {
    if ($Port -in @($LocalDb.Port, $AppPort, 3306) -or (Test-LocalPort $Port)) {
        throw "Restore requires an unused temporary port. $Port is unavailable."
    }
    $folder = (Get-Item -LiteralPath $BackupPath -ErrorAction Stop).FullName
    if (!(Test-Path -LiteralPath $folder -PathType Container)) { throw 'Pass the backup directory, not a SQL file.' }
    $manifest = @(Import-Csv -LiteralPath (Join-Path $folder 'SHA256.csv'))
    foreach ($name in 'original.sql','rows.txt') {
        $record = @($manifest | Where-Object { $_.Name -eq $name })
        if ($record.Count -ne 1 -or $record[0].Hash -notmatch '^[a-f0-9]{64}$' -or
                $record[0].Hash -ne (Get-FileHash -Algorithm SHA256 -LiteralPath (Join-Path $folder $name)).Hash) {
            throw "Invalid hash for $name. No local database was started."
        }
    }
    $counts = @(Get-Content -LiteralPath (Join-Path $folder 'rows.txt') -Encoding UTF8)
    if (!$counts.Count -or @($counts | Where-Object { $_ -notmatch '^[a-zA-Z0-9_]+\t[0-9]+$' }).Count) {
        throw 'Invalid backup count file.'
    }
    $tag = New-RunTag
    $destination = Join-Path $Runtime ('restores\' + $tag)
    if (Test-Path -LiteralPath $destination) { throw 'Restore folder already exists.' }
    $isolated = New-LocalDatabase $destination $Port ('changban_restore_' + $tag.Replace('-','_'))
    New-LocalFolder $destination
    Start-LocalDatabase $isolated -Initialize
    $started = $true
    Assert-LocalDatabase $isolated
    if (@(Invoke-LocalMysql $isolated -Sql 'SHOW TABLES;').Count) { throw 'Restore database must be empty.' }
    Invoke-LocalMysql $isolated -ImportFile (Join-Path $folder 'original.sql') | Out-Null
    $actual = @(Get-LocalTableCounts $isolated)
    if (Compare-Object -ReferenceObject $counts -DifferenceObject $actual) {
        throw "Restored row counts differ. Isolated database retained in $destination"
    }
    [IO.File]::WriteAllLines((Join-Path $destination 'restored.txt'), [string[]]$actual, [Text.UTF8Encoding]::new($false))
    Write-Host "PASS: restored $($actual.Count) tables in $($isolated.Schema). Source database untouched."
    Write-Output $destination
} finally {
    try { if ($started) { Stop-LocalDatabase $isolated } } finally { $lock.Dispose() }
}
