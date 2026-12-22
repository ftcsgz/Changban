param([switch]$InstallDependencies, [switch]$Offline)
. (Join-Path $PSScriptRoot 'local.ps1')
$lock = Enter-LocalMaintenance
Push-Location -LiteralPath $Project
try {
    if ($InstallDependencies -or !(Test-Path -LiteralPath (Join-Path $Project 'frontend\node_modules\.bin\vite.cmd'))) {
        $npmArgs = @('--prefix', 'frontend', 'ci')
        if ($Offline) { $npmArgs += '--offline' }
        & npm.cmd @npmArgs
        if ($LASTEXITCODE -ne 0) { throw 'Frontend dependency installation failed.' }
    }
    $gradleArgs = @('-PwithFrontend', 'localBootJar', '--console=plain')
    if ($Offline) { $gradleArgs += '--offline' }
    & (Join-Path $Project 'gradlew.bat') @gradleArgs
    if ($LASTEXITCODE -ne 0) { throw 'Build or tests failed. Runtime JAR unchanged.' }
    $jarName = [IO.File]::ReadAllText((Join-Path $Project 'build/local-jar-name.txt')).Trim()
    if ($jarName -notmatch '^Changban-[A-Za-z0-9_.+-]+\.jar$' -or $jarName -like '*-plain.jar') {
        throw 'Gradle returned an invalid executable JAR name. Runtime JAR unchanged.'
    }
    $source = Join-Path $Project "build/libs/$jarName"
    $hash = (Get-FileHash -LiteralPath $source -Algorithm SHA256).Hash
    Write-Output "Built $source (SHA-256 $hash)"
    if ((Test-Path -LiteralPath $AppJar -PathType Leaf) -and
        (Get-FileHash -LiteralPath $AppJar -Algorithm SHA256).Hash -eq $hash) {
        Write-Output 'This JAR is already installed. No replacement or backup needed.'
        return
    }
    if ((Test-LocalPort $AppPort) -or (Get-LocalApp)) {
        Write-Output 'Application is active. The running JAR was left unchanged. Stop it and rebuild to install.'
        return
    }
    New-LocalFolder (Split-Path -Parent $AppJar)
    $tag = New-RunTag
    $staged = Join-Path $Runtime "app\staged-$tag.jar"
    [IO.File]::Copy($source, $staged, $false)
    if ((Get-FileHash -LiteralPath $staged -Algorithm SHA256).Hash -ne $hash) {
        throw 'JAR copy verification failed. Runtime JAR unchanged.'
    }
    if (Test-Path -LiteralPath $AppJar -PathType Leaf) {
        $prior = Join-Path $Runtime "backups\app-$tag.jar"
        New-LocalFolder (Split-Path -Parent $prior)
        [IO.File]::Replace($staged, $AppJar, $prior)
        Write-Output "Previous JAR saved as $prior"
    } else {
        [IO.File]::Move($staged, $AppJar)
    }
    Write-Output "Installed $AppJar"
} finally {
    Pop-Location
    $lock.Dispose()
}
