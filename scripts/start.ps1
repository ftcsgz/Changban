. (Join-Path $PSScriptRoot 'local.ps1')
$lock = Enter-LocalMaintenance
try {
    $existing = Get-LocalApp
    if ($existing) {
        Assert-LocalListener $AppPort $existing.Id
        Assert-LocalDatabase $LocalDb
        if (!(Test-LocalHealth)) { throw 'Changban is still starting or unhealthy. Check runtime\logs.' }
        Write-Output "Changban is already running at $BaseUrl/login"
        return
    }
    if (Test-LocalPort $AppPort) { throw "Port $AppPort is already in use. No service was started." }
    if (!(Test-Path -LiteralPath $AppJar -PathType Leaf)) { throw 'Build the application first with scripts\build.ps1.' }
    $java = (Get-Command java.exe -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source
    $jwt = Get-LocalSecret $LocalDb.Secrets 'jwt' -Create
    Start-LocalDatabase $LocalDb -Initialize
    New-LocalFolder $LocalDb.Logs
    $url = "jdbc:mysql://127.0.0.1:$($LocalDb.Port)/$($LocalDb.Schema)?serverTimezone=Asia/Shanghai&characterEncoding=utf8&sslMode=DISABLED&allowPublicKeyRetrieval=true"
    $dbPass = Get-LocalSecret $LocalDb.Secrets 'db'
    $values = @{
        DB_URL = $url; DB_USERNAME = 'cb_demo'; DB_PASSWORD = $dbPass; JWT_SECRET = $jwt
        PORT = [string]$AppPort; SERVER_ADDRESS = '127.0.0.1'
        SPRING_DATASOURCE_URL = $url; SPRING_DATASOURCE_USERNAME = 'cb_demo'; SPRING_DATASOURCE_PASSWORD = $dbPass
        SPRING_FLYWAY_URL = $null; SPRING_FLYWAY_USER = $null; SPRING_FLYWAY_PASSWORD = $null
        SPRING_APPLICATION_JSON = $null; SPRING_CONFIG_IMPORT = $null; SPRING_CONFIG_ADDITIONAL_LOCATION = $null
    }
    $previous = @{}
    $options = @('-Duser.timezone=Asia/Shanghai','-jar',$AppJar,'--spring.profiles.active=prod',
        '--spring.config.location=classpath:/','--server.address=127.0.0.1',"--server.port=$AppPort",
        '--spring.flyway.enabled=true','--spring.jpa.hibernate.ddl-auto=none')
    try {
        foreach ($key in $values.Keys) {
            $previous[$key] = [Environment]::GetEnvironmentVariable($key, 'Process')
            if ($null -eq $values[$key]) {
                Remove-Item -LiteralPath "Env:$key" -ErrorAction SilentlyContinue
            } else {
                [Environment]::SetEnvironmentVariable($key, $values[$key], 'Process')
            }
        }
        $app = Start-Process -FilePath $java -WindowStyle Hidden -WorkingDirectory $Runtime -PassThru `
            -ArgumentList (Join-LocalArguments $options) -RedirectStandardOutput (Join-Path $LocalDb.Logs 'app.log') `
            -RedirectStandardError (Join-Path $LocalDb.Logs 'error.log')
    } finally {
        foreach ($key in $previous.Keys) {
            if ($null -eq $previous[$key]) {
                Remove-Item -LiteralPath "Env:$key" -ErrorAction SilentlyContinue
            } else {
                [Environment]::SetEnvironmentVariable($key, $previous[$key], 'Process')
            }
        }
    }
    [IO.File]::WriteAllText($AppPid, [string]$app.Id, [Text.Encoding]::ASCII)
    for ($attempt = 0; $attempt -lt 90; $attempt++) {
        if ($app.HasExited) { throw 'Changban exited. See runtime\logs\app.log and error.log.' }
        if ((Test-LocalPort $AppPort) -and (Test-LocalHealth)) {
            Assert-LocalListener $AppPort $app.Id
            Write-Output "Changban UP at $BaseUrl/login (PID $($app.Id))"
            return
        }
        Start-Sleep -Seconds 1
    }
    throw 'Startup timed out. Check runtime\logs before retrying. Use scripts\stop.ps1 to stop this instance.'
} finally { $lock.Dispose() }
