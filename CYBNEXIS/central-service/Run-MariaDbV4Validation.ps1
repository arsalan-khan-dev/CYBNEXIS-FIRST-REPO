param(
    [switch]$UseEmptyPassword,
    [switch]$ApplyToCybnexisLocal
)

$ErrorActionPreference = 'Stop'

$jarPath = Join-Path $PSScriptRoot 'target\cybnexis-central-service-0.1.0-SNAPSHOT.jar'
if (-not (Test-Path -LiteralPath $jarPath -PathType Leaf)) {
    throw "Central-service JAR not found at '$jarPath'. Build the central service first."
}

$java = Get-Command java.exe -ErrorAction Stop
$securePassword = $null
$passwordText = $null
if (-not $ApplyToCybnexisLocal) {
    $confirmation = Read-Host 'This starts Flyway against 127.0.0.1:3306/cybnexis_local. Type APPLY to continue'
    if ($confirmation -cne 'APPLY') {
        throw 'Migration startup cancelled.'
    }
}

$passwordPointer = [IntPtr]::Zero
if ($UseEmptyPassword) {
    $passwordText = ''
} else {
    $securePassword = Read-Host 'cybnexis_local database password' -AsSecureString
    if ($null -eq $securePassword -or $securePassword.Length -eq 0) {
        if ($null -ne $securePassword) {
            $securePassword.Dispose()
        }
        throw 'A non-empty database password is required; use -UseEmptyPassword only when explicitly intended.'
    }
}

$jdbcUrl = 'jdbc:mysql://127.0.0.1:3306/cybnexis_local?serverTimezone=UTC&sslMode=DISABLED&useUnicode=true&characterEncoding=UTF-8'
$startInfo = $null
$childEnvironment = $null
$process = $null
$processStarted = $false
try {
    $startInfo = New-Object System.Diagnostics.ProcessStartInfo
    $startInfo.FileName = $java.Source
    $startInfo.WorkingDirectory = $PSScriptRoot
    $startInfo.UseShellExecute = $false
    $startInfo.CreateNoWindow = $false
    $startInfo.Arguments = '-jar "' + $jarPath + '" --spring.profiles.active=dev --spring.datasource.url="' + $jdbcUrl + '" --spring.datasource.username=cybnexis_local --cybnexis.deployment.id=local-dev --spring.flyway.enabled=true --spring.flyway.locations=classpath:db/migration --spring.flyway.validate-on-migrate=true --spring.flyway.baseline-on-migrate=false --spring.flyway.clean-disabled=true --spring.flyway.out-of-order=false --server.address=127.0.0.1 --server.port=8080'

    $childEnvironment = $startInfo.EnvironmentVariables
    foreach ($name in @(
        'SPRING_DATASOURCE_URL',
        'SPRING_DATASOURCE_USERNAME',
        'SPRING_DATASOURCE_PASSWORD',
        'SPRING_FLYWAY_ENABLED',
        'SPRING_FLYWAY_LOCATIONS',
        'SPRING_FLYWAY_BASELINE_ON_MIGRATE',
        'SPRING_FLYWAY_CLEAN_DISABLED',
        'SPRING_FLYWAY_OUT_OF_ORDER',
        'SPRING_APPLICATION_JSON',
        'JAVA_TOOL_OPTIONS',
        'JDK_JAVA_OPTIONS',
        '_JAVA_OPTIONS'
    )) {
        [void]$childEnvironment.Remove($name)
    }
    $childEnvironment['CYBNEXIS_DATABASE_URL'] = $jdbcUrl
    $childEnvironment['CYBNEXIS_DATABASE_USERNAME'] = 'cybnexis_local'

    if ($null -ne $securePassword) {
        $passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
        $passwordText = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPointer)
    }
    $childEnvironment['CYBNEXIS_DATABASE_PASSWORD'] = $passwordText

    $process = New-Object System.Diagnostics.Process
    $process.StartInfo = $startInfo
    if (-not $process.Start()) {
        throw 'The central-service process did not start.'
    }
    $processStarted = $true
    Write-Output "Central-service PID: $($process.Id)"

    if ($null -ne $childEnvironment) {
        [void]$childEnvironment.Remove('CYBNEXIS_DATABASE_PASSWORD')
        [void]$childEnvironment.Remove('CYBNEXIS_DATABASE_URL')
        [void]$childEnvironment.Remove('CYBNEXIS_DATABASE_USERNAME')
    }
    $passwordText = $null
    if ($null -ne $securePassword) {
        $securePassword.Dispose()
        $securePassword = $null
    }

    $process.WaitForExit()
    if ($process.ExitCode -ne 0) {
        throw "The central-service process exited with code $($process.ExitCode). Review its startup output; do not retry with guessed credentials."
    }
} finally {
    if ($null -ne $passwordPointer -and $passwordPointer -ne [IntPtr]::Zero) {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer)
    }
    $passwordText = $null
    if ($null -ne $securePassword) {
        $securePassword.Dispose()
    }
    if ($null -ne $childEnvironment) {
        [void]$childEnvironment.Remove('CYBNEXIS_DATABASE_PASSWORD')
        [void]$childEnvironment.Remove('CYBNEXIS_DATABASE_URL')
        [void]$childEnvironment.Remove('CYBNEXIS_DATABASE_USERNAME')
    }
    if ($null -ne $process -and $processStarted) {
        if (-not $process.HasExited) {
            $process.Kill()
            $process.WaitForExit()
        }
    }
    if ($null -ne $process) {
        $process.Dispose()
    }
}
