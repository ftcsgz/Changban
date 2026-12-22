. (Join-Path $PSScriptRoot 'local.ps1')
$lock = Enter-LocalMaintenance
$started = $false
try {
    $wasRunning = Test-LocalPort $LocalDb.Port
    Start-LocalDatabase $LocalDb
    $started = !$wasRunning
    $folder = Join-Path $Runtime ('backups\changban-' + (New-RunTag))
    New-LocalFolder $folder
    $file = Join-Path $folder 'original.sql'
    $before = @(Get-LocalTableCounts $LocalDb)
    Invoke-LocalMysql $LocalDb -Client mysqldump -Options @(
        '--single-transaction','--quick','--no-tablespaces','--set-gtid-purged=OFF',
        '--skip-add-drop-table','--skip-add-locks','--skip-lock-tables','--hex-blob',
        '--order-by-primary','--default-character-set=utf8mb4',"--result-file=$file",$LocalDb.Schema
    ) | Out-Null
    if (!(Test-Path -LiteralPath $file -PathType Leaf) -or !(Get-Item -LiteralPath $file).Length) {
        throw 'Empty SQL backup. Check database availability and free space.'
    }
    $after = @(Get-LocalTableCounts $LocalDb)
    if (Compare-Object -ReferenceObject $before -DifferenceObject $after) {
        throw 'Table counts changed during export. Stop writers and retry. This folder is not verified.'
    }
    [IO.File]::WriteAllLines((Join-Path $folder 'rows.txt'), [string[]]$after, [Text.UTF8Encoding]::new($false))
    $hashes = foreach ($name in 'original.sql','rows.txt') {
        $hash = (Get-FileHash -Algorithm SHA256 -LiteralPath (Join-Path $folder $name)).Hash
        [pscustomobject]@{ Name = $name; Hash = $hash }
    }
    $hashes | Export-Csv -NoTypeInformation -Encoding ASCII -LiteralPath (Join-Path $folder 'SHA256.csv')
    Write-Host "Verified $($after.Count) table counts, SQL SHA-256 $($hashes[0].Hash)"
    Write-Output $folder
} finally {
    try { if ($started) { Stop-LocalDatabase $LocalDb } } finally { $lock.Dispose() }
}
