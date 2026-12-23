param(
    [string[]]$Tasks = @('runClient'),
    [string]$JdkPath = $env:DRACONIC_ARSENAL_JAVA_HOME
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot

if (-not $JdkPath) {
    $JdkPath = Join-Path $env:USERPROFILE '.jdks/ms-17.0.16'
}

$javaExecutable = Join-Path $JdkPath 'bin/java.exe'
if (-not (Test-Path -LiteralPath $javaExecutable)) {
    throw 'JDK 17 was not found. Pass -JdkPath or set DRACONIC_ARSENAL_JAVA_HOME.'
}

# Scope Java selection to this process; preserve the machine-wide Java installation.
$previousJavaHome = $env:JAVA_HOME
$previousPath = $env:PATH
Push-Location $projectRoot
try {
    $env:JAVA_HOME = $JdkPath
    $env:PATH = "$(Join-Path $JdkPath 'bin');$previousPath"
    & (Join-Path $projectRoot 'gradlew.bat') @Tasks
    $gradleExitCode = $LASTEXITCODE
} finally {
    $env:JAVA_HOME = $previousJavaHome
    $env:PATH = $previousPath
    Pop-Location
}

exit $gradleExitCode
