# Shared Windows helpers. Dot-source from one of the task scripts.
$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest
$Project = Split-Path -Parent $PSScriptRoot
$Runtime = Join-Path $Project 'runtime'
$MysqlBin = 'C:\Program Files\MySQL\MySQL Server 9.6\bin'
$AppJar = Join-Path $Runtime 'app\changban.jar'
$AppPid = Join-Path $Runtime 'app.pid'
$AppPort = 8080
$BaseUrl = "http://127.0.0.1:$AppPort"

function New-LocalFolder([string]$Path) {
    [void][IO.Directory]::CreateDirectory($Path)
}
function New-RunTag {
    (Get-Date -Format 'yyyyMMdd-HHmmss') + '-' + ([guid]::NewGuid().ToString('N').Substring(0, 8))
}
function Enter-LocalMaintenance {
    New-LocalFolder $Runtime
    try {
        return [IO.File]::Open((Join-Path $Runtime 'maintenance.lock'), 'OpenOrCreate', 'ReadWrite', 'None')
    } catch { throw 'Another local maintenance task is active or runtime is not writable.' }
}
function New-LocalDatabase([string]$HomePath, [int]$Port, [string]$Schema) {
    if ($Schema -notmatch '^[a-z][a-z0-9_]{1,62}$') { throw 'Invalid local database name.' }
    [pscustomobject]@{
        Directory = $HomePath
        Data = Join-Path $HomePath 'mysql'
        Secrets = Join-Path $HomePath 'secrets'
        Logs = Join-Path $HomePath 'logs'
        PidFile = Join-Path $HomePath 'database.pid'
        Port = $Port
        Schema = $Schema
    }
}
$LocalDb = New-LocalDatabase $Runtime 34672 'changban_demo'

function New-LocalSecret {
    $bytes = New-Object byte[] 48
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    [Convert]::ToBase64String($bytes)
}
function Get-LocalSecret([string]$Directory, [string]$Name, [switch]$Create) {
    $file = Join-Path $Directory ($Name + '.key')
    if (!(Test-Path -LiteralPath $file -PathType Leaf)) {
        if (!$Create) { throw "Missing $Name.key for this database. Restore the matching encrypted key." }
        New-LocalFolder $Directory
        $cipher = New-LocalSecret | ConvertTo-SecureString -AsPlainText -Force | ConvertFrom-SecureString
        $bytes = [Text.Encoding]::ASCII.GetBytes($cipher)
        $handle = [IO.File]::Open($file, 'CreateNew', 'Write', 'None')
        try { $handle.Write($bytes, 0, $bytes.Length) } finally { $handle.Dispose() }
    }
    try {
        $secure = [IO.File]::ReadAllText($file).Trim() | ConvertTo-SecureString
        $key = [Net.NetworkCredential]::new('', $secure).Password
        if ($key -notmatch '^[A-Za-z0-9+/=]{32,}$') { throw 'Invalid key' }
        return $key
    } catch { throw "Cannot use $Name.key. Use the Windows account and computer that created it." }
}

function Test-LocalPort([int]$Port) {
    $listeners = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    foreach ($listener in $listeners) { if ($listener.Port -eq $Port) { return $true } }
    return $false
}
function Assert-LocalListener([int]$Port, [int]$ProcessId) {
    $listeners = @(Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue)
    if ($listeners.Count -ne 1 -or $listeners[0].LocalAddress -ne '127.0.0.1' -or
            $listeners[0].OwningProcess -ne $ProcessId) {
        throw "Unexpected process or address on port $Port. Nothing was changed."
    }
}
function Get-LocalProcess([string]$File, [string]$Name, [string]$Needle) {
    if (!(Test-Path -LiteralPath $File -PathType Leaf)) { return }
    $number = [IO.File]::ReadAllText($File).Trim()
    if ($number -notmatch '^[1-9][0-9]{0,9}$') { throw "Invalid process file $File" }
    $process = Get-Process -Id ([int]$number) -ErrorAction SilentlyContinue
    if (!$process) { return }
    $info = Get-CimInstance Win32_Process -Filter "ProcessId = $number"
    if ($process.ProcessName -ne $Name -or !$info -or !$info.CommandLine -or
            $info.CommandLine.Replace('/', '\').IndexOf($Needle, [StringComparison]::OrdinalIgnoreCase) -lt 0) {
        throw "PID $number does not belong to this Changban instance. Left untouched."
    }
    return $process
}
function Get-LocalApp {
    Get-LocalProcess $AppPid 'java' $AppJar
}
function Get-LocalMysql($Db) {
    $process = Get-LocalProcess $Db.PidFile 'mysqld' $Db.Data
    if (!$process -or $process.Path -ne (Join-Path $MysqlBin 'mysqld.exe')) {
        throw "Unrecognized MySQL on port $($Db.Port). Check the PID and executable."
    }
    Assert-LocalListener $Db.Port $process.Id
    return $process
}
function Test-LocalHealth {
    try {
        $app = Invoke-RestMethod -Uri "$BaseUrl/api/public/health" -TimeoutSec 3 -MaximumRedirection 0
        $health = Invoke-RestMethod -Uri "$BaseUrl/actuator/health" -TimeoutSec 3 -MaximumRedirection 0
        return $app.application -eq 'changban' -and $app.status -eq 'UP' -and $health.status -eq 'UP'
    } catch { return $false }
}

# Paths cannot contain quotes on Windows. Pass one quoted argument per item, including paths with spaces.
function Join-LocalArguments([string[]]$Values) {
    ($Values | ForEach-Object {
        if ($_ -match '["\r\n]' -or $_.EndsWith('\')) { throw 'Unsupported local process argument.' }
        '"' + $_ + '"'
    }) -join ' '
}

# Pass credentials only to the client child. Send SQL over stdin, including byte-for-byte imports.
function Invoke-LocalMysql {
    param($Db, [ValidateSet('mysql','mysqldump','mysqladmin')][string]$Client='mysql',
          [string]$Sql, [string]$ImportFile, [string[]]$Options=@())
    $control = $Client -eq 'mysqladmin'
    $user = if ($control) { 'cb_local_stop' } else { 'cb_demo' }
    $keyName = if ($control) { 'control' } else { 'db' }
    $parameters = @('--no-defaults','--no-login-paths','--protocol=TCP','--host=127.0.0.1',
        "--port=$($Db.Port)","--user=$user")
    if ($Client -ne 'mysqldump') { $parameters += '--connect-timeout=5' }
    $parameters += $Options
    if ($Client -eq 'mysql') {
        $parameters += @('--default-character-set=utf8mb4','--batch','--raw','--skip-column-names','--binary-mode',$Db.Schema)
    }
    $psi = [Diagnostics.ProcessStartInfo]::new()
    $psi.FileName = Join-Path $MysqlBin ($Client + '.exe')
    $psi.Arguments = Join-LocalArguments $parameters
    $psi.UseShellExecute = $false
    $psi.CreateNoWindow = $true
    $psi.RedirectStandardOutput = $true
    $psi.RedirectStandardError = $true
    $psi.RedirectStandardInput = $true
    $psi.StandardOutputEncoding = [Text.Encoding]::UTF8
    $psi.EnvironmentVariables['MYSQL_PWD'] = Get-LocalSecret $Db.Secrets $keyName
    $clientProcess = [Diagnostics.Process]::Start($psi)
    try {
        $outTask = $clientProcess.StandardOutput.ReadToEndAsync()
        $errTask = $clientProcess.StandardError.ReadToEndAsync()
        try {
            if ($ImportFile) {
                $stream = [IO.File]::OpenRead($ImportFile)
                try { $stream.CopyTo($clientProcess.StandardInput.BaseStream) } finally { $stream.Dispose() }
            } elseif ($Sql) {
                $bytes = [Text.Encoding]::UTF8.GetBytes($Sql + [Environment]::NewLine)
                $clientProcess.StandardInput.BaseStream.Write($bytes, 0, $bytes.Length)
            }
        } finally { $clientProcess.StandardInput.Close() }
        $clientProcess.WaitForExit()
        $output = $outTask.GetAwaiter().GetResult()
        $stderr = $errTask.GetAwaiter().GetResult()
        if ($clientProcess.ExitCode -ne 0) {
            $code = [regex]::Match($stderr, '(?i)error\s+\d+').Value
            throw "$Client failed ($code, exit $($clientProcess.ExitCode)) on port $($Db.Port). Check credentials and database logs."
        }
        if ($output.Trim()) { $output.TrimEnd([char[]]"`r`n") -split '\r?\n' }
    } finally { $clientProcess.Dispose() }
}

function Assert-LocalDatabase($Db) {
    $process = Get-LocalMysql $Db
    $result = Invoke-LocalMysql $Db -Sql 'SELECT @@datadir, @@port, @@pid_file, DATABASE();'
    $fields = $result -split '\t'
    if ($fields.Count -ne 4 -or $fields[0].Replace('/', '\').TrimEnd('\') -ne $Db.Data -or
        [int]$fields[1] -ne $Db.Port -or $fields[2].Replace('/', '\') -ne $Db.PidFile -or
        $fields[3] -ne $Db.Schema -or $process.HasExited) {
        throw 'Unexpected local database identity. Refusing to continue.'
    }
}
function Stop-LocalDatabase($Db) {
    if (!(Test-LocalPort $Db.Port)) {
        if (Get-LocalProcess $Db.PidFile 'mysqld' $Db.Data) {
            throw 'MySQL is not listening. Wait for startup or shutdown before retrying.'
        }
        return
    }
    $process = Get-LocalMysql $Db
    Assert-LocalDatabase $Db
    Invoke-LocalMysql $Db -Client mysqladmin -Options @('shutdown') | Out-Null
    if (!$process.WaitForExit(30000)) { throw 'Waiting for MySQL shutdown timed out. Check mysql.log.' }
    Write-Host "Stopped MySQL on port $($Db.Port)."
}

function Start-LocalDatabase($Db, [switch]$Initialize) {
    if (Test-LocalPort $Db.Port) {
        Assert-LocalDatabase $Db
        return
    }
    if (Get-LocalProcess $Db.PidFile 'mysqld' $Db.Data) { throw 'Local MySQL is already starting or stopping.' }
    $server = Join-Path $MysqlBin 'mysqld.exe'
    if (!(Test-Path -LiteralPath $server -PathType Leaf)) { throw "Install MySQL Server 9.6 in $MysqlBin" }
    $fresh = !(Test-Path -LiteralPath (Join-Path $Db.Data 'auto.cnf') -PathType Leaf)
    if ($fresh -and (!$Initialize -or
        ((Test-Path -LiteralPath $Db.Data) -and @(Get-ChildItem -Force -LiteralPath $Db.Data).Count -gt 0) -or
        (Test-Path -LiteralPath (Join-Path $Db.Secrets 'db.key')) -or
        (Test-Path -LiteralPath (Join-Path $Db.Secrets 'control.key')))) {
        throw 'Missing or incomplete local database. Refusing to initialize over existing files or keys.'
    }
    New-LocalFolder $Db.Logs
    $dbPass = Get-LocalSecret $Db.Secrets 'db' -Create:$fresh
    $controlPass = Get-LocalSecret $Db.Secrets 'control' -Create:$fresh
    $dataDir = $Db.Data.Replace('\','/')
    $errorLog = (Join-Path $Db.Logs 'mysql.log').Replace('\','/')
    $pidPath = $Db.PidFile.Replace('\','/')
    $common = @('--no-defaults',"--datadir=$dataDir","--log-error=$errorLog")
    $options = $common + @('--bind-address=127.0.0.1',"--port=$($Db.Port)",'--mysqlx=OFF',
        '--skip-name-resolve',"--pid-file=$pidPath")
    $once = $null
    try {
        if ($fresh) {
            New-LocalFolder $Db.Data
            $initArgs = Join-LocalArguments ($common + @('--initialize-insecure'))
            $initializer = Start-Process -FilePath $server -WindowStyle Hidden -WorkingDirectory $Db.Directory -ArgumentList $initArgs -PassThru -Wait
            if ($initializer.ExitCode -ne 0) { throw "MySQL initialization failed. See $errorLog" }
            # These commands run only against a brand-new data directory, before accepting connections.
            $once = Join-Path $Db.Secrets ('bootstrap-' + (New-RunTag) + '.sql')
            $sql = @(
                "ALTER USER 'root'@'localhost' IDENTIFIED BY '$(New-LocalSecret)' ACCOUNT LOCK;",
                "CREATE DATABASE $($Db.Schema) CHARACTER SET utf8mb4;",
                "CREATE USER 'cb_demo'@'127.0.0.1' IDENTIFIED BY '$dbPass';",
                "GRANT ALL PRIVILEGES ON $($Db.Schema).* TO 'cb_demo'@'127.0.0.1';",
                "CREATE USER 'cb_local_stop'@'127.0.0.1' IDENTIFIED BY '$controlPass';",
                "GRANT SHUTDOWN ON *.* TO 'cb_local_stop'@'127.0.0.1';"
            )
            [IO.File]::WriteAllText($once, '')
            $acl = Get-Acl -LiteralPath $once
            $acl.SetAccessRuleProtection($true, $false)
            $owner = [Security.Principal.WindowsIdentity]::GetCurrent().User
            $acl.SetAccessRule([Security.AccessControl.FileSystemAccessRule]::new($owner,'FullControl','Allow'))
            Set-Acl -LiteralPath $once -AclObject $acl
            [IO.File]::WriteAllLines($once, $sql, [Text.Encoding]::ASCII)
            $options += "--init-file=$($once.Replace('\','/'))"
        }
        $mysql = Start-Process -FilePath $server -WindowStyle Hidden -WorkingDirectory $Db.Directory -ArgumentList (Join-LocalArguments $options) -PassThru
        for ($attempt = 0; $attempt -lt 120; $attempt++) {
            if ($mysql.HasExited) { throw "MySQL exited. See $errorLog" }
            if ((Test-LocalPort $Db.Port) -and (Test-Path -LiteralPath $Db.PidFile)) {
                # The Windows launcher can spawn a child mysqld which owns the socket and PID file.
                $listener = Get-LocalMysql $Db
                if ($listener.Id -ne $mysql.Id) {
                    $child = Get-CimInstance Win32_Process -Filter "ProcessId = $($listener.Id)"
                    if (!$child -or $child.ParentProcessId -ne $mysql.Id -or
                        $listener.StartTime -lt $mysql.StartTime) {
                        throw 'MySQL PID belongs to neither the launcher nor its direct child.'
                    }
                }
                Assert-LocalDatabase $Db
                Write-Host "Verified $($Db.Schema) on port $($Db.Port)."
                return
            }
            Start-Sleep -Milliseconds 500
        }
        throw "Database did not become ready. See $errorLog"
    } finally {
        if ($once -and (Test-Path -LiteralPath $once)) {
            [IO.File]::WriteAllText($once, '')
            Remove-Item -LiteralPath $once
        }
    }
}

function Get-LocalTableCounts($Db) {
    $tables = @(Invoke-LocalMysql $Db -Sql "SELECT TABLE_NAME FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_TYPE = 'BASE TABLE' ORDER BY TABLE_NAME;")
    if (!$tables.Count) { throw 'Database has no application tables.' }
    $quote = [char]96
    $queries = foreach ($table in $tables) {
        if ($table -notmatch '^[A-Za-z0-9_]+$') { throw 'Unexpected local table name.' }
        "SELECT '$table', COUNT(*) FROM $quote$table$quote"
    }
    $rows = @(Invoke-LocalMysql $Db -Sql (($queries -join ' UNION ALL ') + ';'))
    if ($rows.Count -ne $tables.Count) { throw 'Could not verify all table row counts.' }
    return $rows
}
